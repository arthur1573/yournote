package com.yournote.app

import android.content.Context
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL

/**
 * On-device LLM (llama.cpp + Qwen2.5 系列 GGUF) manager.
 *
 * - 模型不进 APK：装好软件后在"问我的笔记"里按档位选择下载（增量下载）。
 * - 九个档位：Qwen2.5 0.5B / Qwen3 0.6B / Llama3.2 1B / Qwen2.5 1.5B /
 *   DeepSeek-R1 1.5B / Qwen3 1.7B / Qwen2.5 3B / MiniCPM3 4B / Qwen3 4B
 *   （HuggingFace 直链 + hf-mirror 自动切换，直链支持断点续传）。
 * - 加载后常驻内存，对话全程离线；RAG 上下文由调用方注入提示词。
 */
object LocalLlm {

    data class ModelDef(
        val id: String,
        val label: String,
        val tagline: String,
        val fileName: String,
        val approxBytes: Long,
        /** >0 表示模型在 R2 以 .part0..N 分片存放；0 表示单文件直链。 */
        val r2Parts: Int,
        /** R2 分片基址（分片模式）或 HuggingFace 直链（直链模式）。 */
        val baseUrl: String,
        /** 直链模式的备用源（如 hf-mirror），分片模式为空。 */
        val fallbackUrl: String = ""
    )

    val CATALOG: List<ModelDef> = listOf(
        ModelDef(
            id = "qwen-0.5b",
            label = "Qwen2.5 0.5B",
            tagline = "Lightweight · solid Chinese · fast",
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            approxBytes = 491400032L,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            fallbackUrl = "https://hf-mirror.com/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf"
        ),
        ModelDef(
            id = "qwen3-0.6b",
            label = "Qwen3 0.6B",
            tagline = "Slightly bigger · newer reasoning",
            fileName = "Qwen3-0.6B-Q4_K_M.gguf",
            approxBytes = 396705472L,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf",
            fallbackUrl = "https://hf-mirror.com/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf"
        ),
        ModelDef(
            id = "llama-3.2-1b",
            label = "Llama 3.2 1B",
            tagline = "English all-rounder · light",
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            approxBytes = 807694368L,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/unsloth/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            fallbackUrl = "https://hf-mirror.com/unsloth/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf"
        ),
        ModelDef(
            id = "qwen-1.5b",
            label = "Qwen2.5 1.5B",
            tagline = "Recommended · balanced quality/speed",
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            approxBytes = 986L * 1024 * 1024,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            fallbackUrl = "https://hf-mirror.com/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf"
        ),
        ModelDef(
            id = "deepseek-r1-1.5b",
            label = "DeepSeek-R1 1.5B",
            tagline = "Reasoning · thinks before answering",
            fileName = "DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            approxBytes = 1117321312L,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            fallbackUrl = "https://hf-mirror.com/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf"
        ),
        ModelDef(
            id = "qwen3-1.7b",
            label = "Qwen3 1.7B",
            tagline = "Balanced upgrade · strong Chinese",
            fileName = "Qwen3-1.7B-Q4_K_M.gguf",
            approxBytes = 1107409472L,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/unsloth/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q4_K_M.gguf",
            fallbackUrl = "https://hf-mirror.com/unsloth/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q4_K_M.gguf"
        ),
        ModelDef(
            id = "qwen-3b",
            label = "Qwen2.5 3B",
            tagline = "Best quality · needs a stronger device",
            fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
            approxBytes = 1990L * 1024 * 1024,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
            fallbackUrl = "https://hf-mirror.com/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf"
        ),
        ModelDef(
            id = "minicpm3-4b",
            label = "MiniCPM3 4B",
            tagline = "Best Chinese · by ModelBest",
            fileName = "minicpm3-4b-q4_k_m.gguf",
            approxBytes = 2469791584L,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/openbmb/MiniCPM3-4B-GGUF/resolve/main/minicpm3-4b-q4_k_m.gguf",
            fallbackUrl = "https://hf-mirror.com/openbmb/MiniCPM3-4B-GGUF/resolve/main/minicpm3-4b-q4_k_m.gguf"
        ),
        ModelDef(
            id = "qwen3-4b",
            label = "Qwen3 4B",
            tagline = "High-quality upgrade · needs a stronger device",
            fileName = "Qwen3-4B-Q4_K_M.gguf",
            approxBytes = 2497281312L,
            r2Parts = 0,
            baseUrl = "https://huggingface.co/unsloth/Qwen3-4B-GGUF/resolve/main/Qwen3-4B-Q4_K_M.gguf",
            fallbackUrl = "https://hf-mirror.com/unsloth/Qwen3-4B-GGUF/resolve/main/Qwen3-4B-Q4_K_M.gguf"
        )
    )

    sealed class State {
        object Idle : State()
        object NeedDownload : State()
        object Downloading : State()
        object LoadingModel : State()
        object Ready : State()
        data class Error(val message: String) : State()
    }

    /** Bytes downloaded so far (for progress UI while Downloading). */
    val progressBytes = MutableStateFlow(0L)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private const val PREFS = "llm_prefs"
    private const val KEY_SELECTED = "selected_model_id"
    private const val SYSTEM_PROMPT =
        "你是一个完全离线的本地笔记助手，使用中文回答。" +
        "根据用户提供的笔记内容回答问题；笔记中没有的信息，直接说明“笔记中没有找到”，不要编造。" +
        "当用户要求创建一篇笔记时（例如“创建一篇关于小狗的介绍”或英文 “create a note about dogs”），严格按下面格式输出，不要用其他格式：" +
        "[创建笔记: 标题]笔记正文内容[笔记结束]"

    private var engine: InferenceEngine? = null
    private var appContext: Context? = null
    private var modelFile: File? = null

    @Volatile
    private var cancelRequested = false

    @Volatile
    private var activeConn: HttpURLConnection? = null

    /** 请求取消当前下载；立即断开网络连接并在下一个分块处中止，清理半成品。 */
    fun cancelDownload() {
        cancelRequested = true
        runCatching { activeConn?.disconnect() }
    }

    // ---------- 模型目录 ----------

    fun defFor(id: String): ModelDef = CATALOG.find { it.id == id } ?: CATALOG.first()

    fun selectedModel(context: Context): ModelDef {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = prefs.getString(KEY_SELECTED, null)
        return CATALOG.find { it.id == id } ?: CATALOG.first()
    }

    fun selectModel(context: Context, id: String) {
        if (CATALOG.none { it.id == id }) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SELECTED, id).apply()
    }

    /**
     * Switch selection to [id] and, if that model is already downloaded,
     * tear down any old engine and load it immediately. Without this,
     * switching from a not-downloaded tier back to a downloaded one leaves
     * the UI stuck on "Local model unavailable" until app restart.
     */
    fun switchToDownloaded(context: Context, id: String) {
        if (CATALOG.none { it.id == id }) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SELECTED, id).apply()
        val ctx = appContext ?: return
        val def = defFor(id)
        val dest = localFile(ctx, def)
        if (dest.exists() && File(dest.path + ".done").exists() && validateModel(dest, def)) {
            scope.launch {
                if (engine != null) {
                    runCatching { engine?.cleanUp() }
                    engine = null
                }
                loadFrom(dest, ctx)
            }
        }
    }

    /** 各档位本地文件（可能不存在）。 */
    fun localFile(context: Context, def: ModelDef): File = File(context.filesDir, def.fileName)

    /** 已下载完成的档位（文件存在且体积达标）。 */
    fun downloaded(context: Context): List<ModelDef> =
        CATALOG.filter { d ->
            val f = localFile(context, d)
            f.length() >= 100_000_000 && File(f.path + ".done").exists()
        }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val mb = bytes / 1024.0 / 1024.0
        return if (mb >= 1024) String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0)
        else String.format(java.util.Locale.US, "%.0f MB", mb)
    }

    /**
     * Cheap sanity check that [file] is a usable model for [def]: starts with
     * the GGUF magic bytes and its size is close to the expected model size
     * (a truncated stream or an HTML error page served with HTTP 200 fails).
     */
    fun validateModel(file: File, def: ModelDef): Boolean {
        return try {
            if (!file.exists() || file.length() < 10_000_000) return false
            RandomAccessFile(file, "r").use { raf ->
                val magic = ByteArray(4)
                raf.readFully(magic)
                if (!magic.contentEquals("GGUF".toByteArray(Charsets.US_ASCII))) return false
            }
            // Tolerate real-world size variance, but flag clearly-truncated files.
            file.length() >= def.approxBytes * 9 / 10
        } catch (t: Throwable) {
            false
        }
    }

    // ---------- 生命周期 ----------

    /** Kick off the async pipeline: check local model → load if present.
     *  Never auto-downloads; the user picks a tier in the sheet. */
    fun warmUp(context: Context) {
        appContext = context.applicationContext
        if (engine != null) return
        if (_state.value is State.Downloading || _state.value is State.LoadingModel) return
        scope.launch { ensureReady() }
    }

    suspend fun ensureReady() {
        val engine = engine
        if (engine != null) return
        val ctx = appContext ?: return
        val def = selectedModel(ctx)
        val dest = localFile(ctx, def)
        modelFile = dest
        if (dest.exists() && File(dest.path + ".done").exists()) {
            // A completed download: keep it only when it really is a valid
            // GGUF of the expected size; otherwise clear it so the user gets
            // a clean "need download" (no resuming of a corrupt file).
            if (validateModel(dest, def)) {
                loadFrom(dest, ctx)
            } else {
                runCatching { dest.delete() }
                runCatching { File(dest.path + ".done").delete() }
                DebugLog.log("llm", "model corrupt, cleared: ${def.id}")
                _state.value = State.NeedDownload
            }
        } else {
            // No .done marker: never finished (or partial resume file) — keep
            // it so a re-download can resume, and ask the user to download.
            _state.value = State.NeedDownload
        }
    }

    /** 下载当前选中模型（分片或直链），带进度。 */
    suspend fun downloadModel(): Boolean {
        val ctx = appContext ?: return false
        val def = selectedModel(ctx)
        val dest = localFile(ctx, def)
        modelFile = dest
        // Guard against duplicate concurrent downloads from repeat taps.
        if (_state.value is State.Downloading) return false
        DebugLog.log("llm", "download start: ${def.id} ${def.fileName}")
        // After a previous load failure, or when the existing file fails the
        // GGUF sanity check, start from scratch instead of resuming a bad file.
        if (_state.value is State.Error || !validateModel(dest, def)) {
            runCatching { dest.delete() }
            runCatching { File(dest.path + ".done").delete() }
        }
        if (dest.exists() && dest.length() >= 100_000_000 && File(dest.path + ".done").exists()) {
            loadFrom(dest, ctx)
            return true
        }
        cancelRequested = false
        _state.value = State.Downloading
        progressBytes.value = 0
        return try {
            val ok = if (def.r2Parts > 0) downloadShards(def, dest) else downloadDirect(def, dest)
            if (ok && !cancelRequested) {
                if (!validateModel(dest, def)) {
                    // Downloaded something, but it is not a usable model
                    // (truncated stream, error page served as 200, …).
                    runCatching { dest.delete() }
                    runCatching { File(dest.path + ".done").delete() }
                    DebugLog.log("llm", "download invalid file: ${def.id}")
                    _state.value = State.Error("Model file check failed (incomplete download); please retry")
                    return false
                }
                runCatching { File(dest.path + ".done").writeText("ok") }
                DebugLog.log("llm", "download done: ${def.id} ${dest.length()} bytes")
                loadFrom(dest, ctx)
            } else {
                // 取消：清理半成品，回到可重下状态
                runCatching { dest.delete() }
                runCatching { File(dest.path + ".done").delete() }
                DebugLog.log("llm", "download cancelled: ${def.id}")
                _state.value = State.NeedDownload
            }
            ok && !cancelRequested
        } catch (t: CancellationException) {
            runCatching { dest.delete() }
            runCatching { File(dest.path + ".done").delete() }
            _state.value = State.NeedDownload
            false
        } catch (t: Throwable) {
            DebugLog.log("llm", "download failed: ${def.id} ${t.message}")
            _state.value = State.Error(t.message ?: t.javaClass.simpleName)
            false
        }
    }

    /** 下载指定档位（可在 UI 中切换档位后调用）。 */
    suspend fun downloadModel(def: ModelDef): Boolean {
        if (CATALOG.none { it.id == def.id }) return false
        val ctx = appContext ?: return false
        selectModel(ctx, def.id)
        return downloadModel()
    }

    fun deleteModel(def: ModelDef) {
        val ctx = appContext ?: return
        runCatching { localFile(ctx, def).delete() }
        runCatching { File(localFile(ctx, def).path + ".done").delete() }
        if (selectedModel(ctx).id == def.id) {
            modelFile = null
            if (engine != null) {
                runCatching { engine?.cleanUp() }
                engine = null
            }
            _state.value = State.NeedDownload
        }
    }

    private suspend fun downloadShards(def: ModelDef, dest: File): Boolean = withContext(Dispatchers.IO) {
        dest.parentFile?.mkdirs()
        // Shard 0 creates/overwrites the file; shards 1..N append.
        var mode = false
        for (i in 0 until def.r2Parts) {
            if (cancelRequested) return@withContext false
            val conn = URL("${def.baseUrl}.part$i").openConnection() as HttpURLConnection
            activeConn = conn
            conn.connectTimeout = 30_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            conn.connect()
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@withContext false
            }
            conn.inputStream.use { input ->
                java.io.FileOutputStream(dest, mode).use { output ->
                    val buf = ByteArray(128 * 1024)
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        if (cancelRequested) throw CancellationException("download cancelled")
                        output.write(buf, 0, read)
                        progressBytes.value = dest.length()
                    }
                }
            }
            if (activeConn === conn) activeConn = null
            conn.disconnect()
            mode = true
        }
        true
    }

    /** 直链单文件下载：断点续传（Range）。镜像源（国内可达）优先，
     *  失败自动切回 HuggingFace 原站；连接超时短，卡住时能快速切换。 */
    private suspend fun downloadDirect(def: ModelDef, dest: File): Boolean = withContext(Dispatchers.IO) {
        dest.parentFile?.mkdirs()
        // Mirror first: huggingface.co is often unreachable from CN networks
        // and would stall the start of every download for the connect timeout.
        val sources = if (def.fallbackUrl.isNotBlank()) {
            listOf(def.fallbackUrl, def.baseUrl)
        } else {
            listOf(def.baseUrl)
        }
        var lastError: Throwable? = null
        for (url in sources) {
            if (cancelRequested) return@withContext false
            try {
                DebugLog.log("llm", "download source: $url")
                if (downloadRange(url, dest)) return@withContext true
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                lastError = t
                DebugLog.log("llm", "source failed: $url ${t.message}")
            }
        }
        lastError?.let { throw it }
        false
    }

    private fun downloadRange(url: String, dest: File): Boolean {
        var downloaded = dest.length()
        val conn = URL(url).openConnection() as HttpURLConnection
        activeConn = conn
        try {
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "yournote-model-downloader/0.6")
            if (downloaded > 0) conn.setRequestProperty("Range", "bytes=$downloaded-")
            // Short connect timeout: on blocked networks the first source must
            // fail fast so the download can move to the mirror without a long
            // frozen "downloading…" state.
            conn.connectTimeout = 10_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            val code = conn.responseCode
            if (code == 206) {
                // 服务器支持续传
                val total = (conn.contentLength + downloaded).coerceAtLeast(downloaded)
                RandomAccessFile(dest, "rw").use { raf ->
                    raf.seek(downloaded)
                    val buf = ByteArray(128 * 1024)
                    conn.inputStream.use { input ->
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            if (cancelRequested) throw CancellationException("download cancelled")
                            raf.write(buf, 0, read)
                            downloaded += read
                            progressBytes.value = downloaded
                        }
                    }
                }
                return true
            } else if (code == 200) {
                // 不支持 Range，从头下
                if (downloaded > 0) {
                    dest.delete()
                    downloaded = 0
                }
                val total = conn.contentLength.toLong().coerceAtLeast(1)
                java.io.FileOutputStream(dest).use { output ->
                    val buf = ByteArray(128 * 1024)
                    conn.inputStream.use { input ->
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            if (cancelRequested) throw CancellationException("download cancelled")
                            output.write(buf, 0, read)
                            downloaded += read
                            progressBytes.value = downloaded
                        }
                    }
                }
                return true
            } else {
                throw IllegalStateException("HTTP $code")
            }
        } finally {
            if (activeConn === conn) activeConn = null
            conn.disconnect()
        }
    }

    private suspend fun loadFrom(file: File, ctx: Context) {
        _state.value = State.LoadingModel
        try {
            val e = AiChat.getInferenceEngine(ctx)
            e.loadModel(file.absolutePath)
            e.setSystemPrompt(SYSTEM_PROMPT)
            engine = e
            _state.value = State.Ready
        } catch (t: Throwable) {
            _state.value = State.Error(t.message ?: t.javaClass.simpleName)
        }
    }

    /** Streams a generated answer for [prompt]. Requires state == Ready. */
    fun generate(prompt: String): Flow<String>? {
        val e = engine ?: return null
        return e.sendUserPrompt(prompt, 512)
    }

    /**
     * One-shot generation that collects the whole streamed answer (used for
     * short structured outputs like tags). Returns null when the model is
     * not loaded.
     */
    suspend fun generateOnce(prompt: String, maxTokens: Int = 256): String? {
        val e = engine ?: return null
        val sb = StringBuilder()
        val flow = runCatching { e.sendUserPrompt(prompt, maxTokens) }.getOrNull() ?: return null
        runCatching { flow.collect { sb.append(it) } }
        return sb.toString().trim()
    }

    /** Asks the model to suggest a short Chinese title for a draft note. */
    suspend fun suggestTitle(body: String): String? {
        val clean = body.replace(Regex("\\s+"), " ").trim().take(1500)
        if (clean.isBlank()) return null
        val prompt =
            "你是笔记助手。阅读下面草稿内容，为它起一个简短、准确的中文标题。\n" +
            "要求：10-20 个字，概括主题；不要书名号、引号、句号；不要解释，只输出标题本身。\n\n" +
            "草稿内容：\n$clean\n\n标题："
        val out = generateOnce(prompt, 64) ?: return null
        return out
            .lines().firstOrNull()?.trim()
            ?.trim('"', '“', '”', '《', '》', '。', '.', '，', ',', '!', '！', '?', '？')
            ?.take(30)
            ?.ifBlank { null }
    }

    /** Asks the model to suggest 3-5 short Chinese tags for [content]. */
    suspend fun suggestTags(content: String): List<String> {
        val body = content.replace(Regex("\\s+"), " ").trim().take(1500)
        if (body.isBlank()) return emptyList()
        val prompt =
            "你是笔记整理助手。阅读下面笔记内容，提取 3 到 5 个最合适的标签。\n" +
            "要求：每个标签是 2-6 个汉字的中文词语；不要带 # 号；不要重复；用顿号“、”分隔；只输出标签本身，不要任何解释。\n\n" +
            "笔记内容：\n$body\n\n标签："
        val out = generateOnce(prompt, 192) ?: return emptyList()
        return out
            .split(Regex("[、,，\\s;；]+"))
            .map { it.trim().trimStart('#', '-', '*', '·').trim('"', '“', '”', '。', '.', '，', ',') }
            .filter { it.isNotBlank() && it.length in 1..12 && !it.contains(Regex("[a-zA-Z]{4,}")) }
            .distinct()
            .take(5)
    }

    /**
     * Builds the one-tap summary prompt from the note's plain text.
     * Blank input yields an empty string (caller shows the failure message);
     * long bodies are trimmed to 3000 chars so the prompt stays in context.
     */
    fun buildSummaryPrompt(body: String): String {
        val clean = body.replace(Regex("\\s+"), " ").trim().take(3000)
        if (clean.isBlank()) return ""
        return "你是笔记摘要助手。阅读下面笔记内容，用中文输出一段简洁摘要：" +
            "3 到 6 句话，不超过 150 字，概括核心要点、待办与结论。" +
            "只输出摘要正文，不要任何前缀或解释。\n\n笔记内容：\n$clean\n\n摘要："
    }

    /**
     * Builds a prompt to extract action items / todos from a note.
     * Each item is returned on its own line, prefixed with "- " (so the caller
     * can append them as todo blocks). Returns "" for blank input.
     */
    fun buildActionItemsPrompt(body: String): String {
        val clean = body.replace(Regex("\\s+"), " ").trim().take(3000)
        if (clean.isBlank()) return ""
        return "你是笔记行动项助手。阅读下面笔记内容，提取出明确的待办、行动项、要做的事" +
            "（不要提取观点、定义、背景）。每条一行，以“- ”开头，每条不超过 30 字。" +
            "如果没有明确待办，输出一行“- （无）”。只输出列表，不要解释。\n\n" +
            "笔记内容：\n$clean\n\n行动项："
    }

    /** RAG: build the model prompt from the user question + retrieved notes. */
    fun buildRagPrompt(question: String, hits: List<LocalAnswerEngine.Hit>, notesById: Map<Int, Note>): String {
        if (hits.isEmpty()) return question
        val sb = StringBuilder("以下是用户笔记中的相关内容：\n")
        hits.take(6).forEach { hit ->
            val note = notesById[hit.noteId]
            sb.append("【").append(hit.title).append("】")
            if (note != null) {
                val body = note.content.trim().take(600)
                if (body.isNotBlank()) sb.append("\n").append(body)
            }
            sb.append("\n")
        }
        sb.append("\n请根据以上笔记内容回答用户问题：").append(question)
        sb.append("\n\n（可选能力：若需要查看更多笔记，可先输出[搜索:关键词]；若用户要求创建笔记，可输出[创建笔记:标题]和正文后以[笔记结束]结尾。若不需要直接回答，不要输出任何标记。）")
        return sb.toString()
    }

    fun release() {
        runCatching { engine?.cleanUp() }
        engine = null
    }
}
