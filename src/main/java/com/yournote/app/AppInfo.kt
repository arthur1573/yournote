package com.yournote.app

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Everything the About screen shows about the installed binary.
 *
 * This exists so a user can answer "did the update actually land?" without
 * leaving the app: the version code the build carries, the size of the APK
 * that is really on disk, when it was installed and updated, which installer
 * put it there, and the signing fingerprint — the four things that decide
 * whether an overwrite install succeeded.
 */
object AppInfo {

    data class Info(
        val versionName: String,
        val versionCode: Long,
        val packageName: String,
        val apkBytes: Long,
        val firstInstall: Long,
        val lastUpdate: Long,
        val installer: String?,
        val signature: String?,
        val abi: String,
        val minSdk: Int,
        val targetSdk: Int
    )

    fun read(context: Context): Info {
        val pm = context.packageManager
        val pkg = context.packageName
        val pi = packageInfo(pm, pkg)
        val app = pi?.applicationInfo
        val apkBytes = runCatching {
            app?.sourceDir?.let { File(it).length() } ?: 0L
        }.getOrDefault(0L)
        return Info(
            versionName = pi?.versionName ?: DebugLog.appVersion(context),
            versionCode = versionCodeOf(pi),
            packageName = pkg,
            apkBytes = apkBytes,
            firstInstall = pi?.firstInstallTime ?: 0L,
            lastUpdate = pi?.lastUpdateTime ?: 0L,
            installer = installerOf(pm, pkg),
            signature = signatureOf(pm, pkg),
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "—",
            minSdk = app?.minSdkVersion ?: 0,
            targetSdk = app?.targetSdkVersion ?: 0
        )
    }

    private fun packageInfo(pm: PackageManager, pkg: String) = runCatching {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(pkg, 0)
    }.getOrNull()

    private fun versionCodeOf(pi: android.content.pm.PackageInfo?): Long {
        if (pi == null) return 0L
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode
        else {
            @Suppress("DEPRECATION")
            pi.versionCode.toLong()
        }
    }

    private fun installerOf(pm: PackageManager, pkg: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= 30) {
            pm.getInstallSourceInfo(pkg).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(pkg)
        }
    }.getOrNull()

    /** SHA-256 of the APK signing certificate, first 8 bytes, colon-separated.
     *  Signing info is only exposed from API 28 on; older devices show a dash. */
    private fun signatureOf(pm: PackageManager, pkg: String): String? {
        if (Build.VERSION.SDK_INT < 28) return null
        val pi = runCatching {
            pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        }.getOrNull() ?: return null
        val signer = pi.signingInfo?.apkContentsSigners?.firstOrNull() ?: return null
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest(signer.toByteArray())
            digest.take(8).joinToString(":") { String.format("%02X", it) }
        }.getOrNull()
    }

    fun sizeText(bytes: Long): String = when {
        bytes <= 0L -> "—"
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
        bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    fun dateText(millis: Long): String =
        if (millis <= 0L) "—"
        else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}
