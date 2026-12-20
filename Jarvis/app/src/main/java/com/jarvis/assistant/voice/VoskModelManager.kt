package com.jarvis.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

sealed interface ModelDownloadState {
    data object NotInstalled : ModelDownloadState
    data class Downloading(val progress: Float, val status: String) : ModelDownloadState
    data object Ready : ModelDownloadState
    data class Failed(val message: String) : ModelDownloadState
}

/**
 * Downloads and manages the free, zero-API-key offline Vosk English model (~40 MB)
 * used for true always-on "Hey Jarvis" wake word detection without opening the app
 * or relying on Google SpeechRecognizer in the background.
 */
object VoskModelManager {

    const val MODEL_NAME = "vosk-model-small-en-us-0.15"
    private const val MODEL_URL =
        "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"

    private val _state = MutableStateFlow<ModelDownloadState>(ModelDownloadState.NotInstalled)
    val state: StateFlow<ModelDownloadState> = _state.asStateFlow()

    fun modelDir(context: Context): File = File(context.filesDir, MODEL_NAME)

    fun isModelInstalled(context: Context): Boolean {
        val dir = modelDir(context)
        return dir.isDirectory &&
            File(dir, "am").isDirectory &&
            File(dir, "conf").isDirectory &&
            File(dir, "graph").isDirectory
    }

    fun refreshState(context: Context) {
        if (_state.value is ModelDownloadState.Downloading) return
        _state.value = if (isModelInstalled(context)) {
            ModelDownloadState.Ready
        } else {
            ModelDownloadState.NotInstalled
        }
    }

    suspend fun downloadModel(context: Context): Result<File> = withContext(Dispatchers.IO) {
        if (isModelInstalled(context)) {
            _state.value = ModelDownloadState.Ready
            return@withContext Result.success(modelDir(context))
        }

        val zipFile = File(context.cacheDir, "$MODEL_NAME.zip")
        val targetRoot = context.filesDir
        val canonicalRoot = targetRoot.canonicalPath + File.separator

        runCatching {
            _state.value = ModelDownloadState.Downloading(0.02f, "Connecting to model server…")

            val conn = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("Accept-Encoding", "identity")
            }

            try {
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("Download failed (HTTP ${conn.responseCode}).")
                }

                val totalBytes = conn.contentLengthLong
                var downloaded = 0L

                BufferedInputStream(conn.inputStream, 128 * 1024).use { input ->
                    BufferedOutputStream(FileOutputStream(zipFile), 128 * 1024).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        var lastProgressUpdate = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.nanoTime()
                            if (now - lastProgressUpdate < 250_000_000L &&
                                (totalBytes <= 0L || downloaded < totalBytes)
                            ) {
                                continue
                            }
                            lastProgressUpdate = now
                            val fraction = if (totalBytes > 0L) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0.35f
                            }
                            val mb = downloaded / (1024f * 1024f)
                            _state.value = ModelDownloadState.Downloading(
                                progress = fraction * 0.85f,
                                status = String.format("Downloading offline wake model (%.1f MB)…", mb)
                            )
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }

            _state.value = ModelDownloadState.Downloading(0.9f, "Extracting offline model…")

            val existing = modelDir(context)
            if (existing.exists()) existing.deleteRecursively()

            ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val outFile = File(targetRoot, entry.name)
                    // Zip-slip path traversal guard
                    if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                        zis.closeEntry()
                        throw SecurityException("Invalid archive entry path: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            while (true) {
                                val count = zis.read(buffer)
                                if (count <= 0) break
                                fos.write(buffer, 0, count)
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }

            runCatching { zipFile.delete() }

            if (!isModelInstalled(context)) {
                throw IllegalStateException("Extracted model files were incomplete.")
            }

            _state.value = ModelDownloadState.Ready
            modelDir(context)
        }.onFailure { err ->
            runCatching { zipFile.delete() }
            _state.value = ModelDownloadState.Failed(
                err.message ?: "Failed to download offline wake model."
            )
        }
    }

    fun deleteModel(context: Context) {
        runCatching {
            val dir = modelDir(context)
            if (dir.exists()) dir.deleteRecursively()
        }
        _state.value = ModelDownloadState.NotInstalled
    }
}
