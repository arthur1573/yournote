package com.yournote.app

import android.content.Context
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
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
import java.net.HttpURLConnection
import java.net.URL

/**
 * On-device LLM (llama.cpp + Qwen2-0.5B) manager.
 *
 * The model is downloaded once from the project's GitHub release (the APK
 * stays small); afterwards everything runs fully offline. The model is loaded
 * once and kept resident for chat. Generation streams tokens via [generate];
 * RAG context is prepared by the caller and wrapped into the prompt.
 */
object LocalLlm {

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

    // One-time model download from the project's public R2 bucket (346 MB,
    // Q4_K_M). The model is stored as 3 shards (each < 300 MiB, the wrangler
    // upload limit); the app downloads all shards and concatenates them into
    // one GGUF file. After the first download everything runs fully offline.
    private const val MODEL_BASE_URL =
        "https://pub-a307354ef46d491a977537361a335951.r2.dev/models/qwen2-0_5b-instruct-q4_k_m.gguf"
    private const val MODEL_PARTS = 3
    private const val MODEL_NAME = "qwen2-0_5b-instruct-q4_k_m.gguf"
    private const val SYSTEM_PROMPT =
        "你是一个完全离线的本地笔记助手，使用中文回答。" +
        "根据用户提供的笔记内容回答问题；笔记中没有的信息，直接说明“笔记中没有找到”，不要编造。"

    private var engine: InferenceEngine? = null
    private var appContext: Context? = null
    private var modelFile: File? = null

    /** Kick off the async pipeline: check local model → download if needed →
     *  load. Idempotent; safe to call on app start. */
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
        val dest = File(ctx.filesDir, MODEL_NAME)
        modelFile = dest
        if (!dest.exists() || dest.length() < 100_000_000) {
            _state.value = State.NeedDownload
            return
        }
        loadFrom(dest, ctx)
    }

    /** Downloads the model shards (one time) with progress in [progressBytes]. */
    suspend fun downloadModel(): Boolean {
        val ctx = appContext ?: return false
        val dest = modelFile ?: File(ctx.filesDir, MODEL_NAME)
        if (dest.exists() && dest.length() >= 300_000_000) {
            loadFrom(dest, ctx)
            return true
        }
        _state.value = State.Downloading
        return try {
            val ok = withContext(Dispatchers.IO) {
                dest.parentFile?.mkdirs()
                // Shard 0 creates/overwrites the file; shards 1..N append.
                var mode = false
                for (i in 0 until MODEL_PARTS) {
                    val conn = URL("$MODEL_BASE_URL.part$i").openConnection() as HttpURLConnection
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
                                output.write(buf, 0, read)
                                progressBytes.value += read
                            }
                        }
                    }
                    conn.disconnect()
                    mode = true
                }
                true
            }
            if (ok) loadFrom(dest, ctx)
            ok
        } catch (t: Throwable) {
            _state.value = State.Error(t.message ?: t.javaClass.simpleName)
            false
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
        return sb.toString()
    }

    fun release() {
        runCatching { engine?.cleanUp() }
        engine = null
    }
}
