# yournote 本地环境一键配置脚本（新电脑用）
# 用法：
#   1) 先恢复签名文件（把 keystore.properties + yournote-release.keystore 放到项目根）
#   2) 运行本脚本：
#      powershell -ExecutionPolicy Bypass -File tools\setup-local-env.ps1
#   3) 若签名文件尚未恢复，脚本会给出提示，构建 release 前补上即可。
# 本脚本不含任何密码，可安全提交仓库。

param(
    [string]$StoreFile = "",
    [string]$StorePassword = "",
    [string]$KeyAlias = "",
    [string]$KeyPassword = ""
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot
Write-Host "==> yournote 环境配置脚本" -ForegroundColor Cyan
Write-Host "    项目目录: $projectRoot"

# ── 1. 探测 Android SDK ──────────────────────────────────────
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA "Android\Sdk" }
if (-not (Test-Path $sdk)) {
    $sdk = "C:\Android\Sdk"
    if (-not (Test-Path $sdk)) { $sdk = "" }
}

if ($sdk) {
    # 写入 local.properties（转义反斜杠与冒号）
    $escaped = $sdk -replace '\\', '\\' -replace ':', '\:'
    Set-Content -Path (Join-Path $projectRoot "local.properties") -Value "sdk.dir=$escaped" -Encoding ASCII
    Write-Host "    [OK] local.properties -> sdk.dir=$sdk" -ForegroundColor Green
} else {
    Write-Host "    [!!] 未找到 Android SDK，请先安装并在本文件上方手动填写 sdk.dir" -ForegroundColor Yellow
}

# ── 2. 校验 JAVA_HOME / 提示 ─────────────────────────────────
if ($env:JAVA_HOME) {
    Write-Host "    [OK] JAVA_HOME=$env:JAVA_HOME" -ForegroundColor Green
} else {
    $candidates = @(
        "C:\Program Files\Android\Android Studio\jbr",
        "C:\Program Files\Java\jdk-21",
        "C:\Program Files\Eclipse Adoptium\jdk-21*"
    )
    $found = $null
    foreach ($c in $candidates) {
        if (Test-Path $c) { $found = $c; break }
    }
    if ($found) {
        Write-Host "    [提示] 未设置 JAVA_HOME，构建前请执行:" -ForegroundColor Yellow
        Write-Host "           `$env:JAVA_HOME=`"$found`"" -ForegroundColor Yellow
    } else {
        Write-Host "    [!!] 未找到 JDK（需 JDK 21+），请安装 Android Studio（自带 jbr，或装 Temurin JDK 21）" -ForegroundColor Yellow
    }
}

# ── 3. 签名配置检查 / 生成 ───────────────────────────────────
$ksProps = Join-Path $projectRoot "keystore.properties"
if ($StoreFile -and $StorePassword -and $KeyAlias -and $KeyPassword) {
    # 从参数生成（用于自动恢复场景）
    Set-Content -Path $ksProps -Value @(
        "# Local release signing config. DO NOT commit this file.",
        "storeFile=$StoreFile",
        "storePassword=$StorePassword",
        "keyAlias=$KeyAlias",
        "keyPassword=$KeyPassword"
    ) -Encoding ASCII
    Write-Host "    [OK] keystore.properties 已生成" -ForegroundColor Green
} elseif (Test-Path $ksProps) {
    $line = Get-Content $ksProps | Where-Object { $_ -match '^storeFile=' } | Select-Object -First 1
    $ksFile = Join-Path $projectRoot ($line -replace '^storeFile=', '')
    if (Test-Path $ksFile) {
        Write-Host "    [OK] keystore.properties 与密钥文件均已就位，可签名 release" -ForegroundColor Green
    } else {
        Write-Host "    [!!] keystore.properties 存在但密钥文件缺失: $ksFile" -ForegroundColor Yellow
        Write-Host "          请从备份包 yournote-signing-backup.zip 恢复 yournote-release.keystore" -ForegroundColor Yellow
    }
} else {
    Write-Host "    [!!] 缺少 keystore.properties，release 将无法本地签名" -ForegroundColor Yellow
    Write-Host "          从备份包恢复两个文件: yournote-release.keystore + keystore.properties" -ForegroundColor Yellow
    Write-Host "          或运行: powershell -File tools\setup-local-env.ps1 -StoreFile yournote-release.keystore -StorePassword ... -KeyAlias yournote -KeyPassword ..." -ForegroundColor Yellow
}

# ── 4. 验证 Gradle 可执行 ────────────────────────────────────
if (Test-Path (Join-Path $projectRoot "gradlew.bat")) {
    Write-Host "    [OK] gradlew.bat 就位" -ForegroundColor Green
} else {
    Write-Host "    [!!] 缺少 gradlew.bat，请检查克隆是否完整" -ForegroundColor Yellow
}

Write-Host "==> 完成。构建命令示例:" -ForegroundColor Cyan
Write-Host "    .\gradlew.bat assembleDebug"
Write-Host "    .\gradlew.bat assembleRelease --build-cache --parallel -x lintVitalRelease"
