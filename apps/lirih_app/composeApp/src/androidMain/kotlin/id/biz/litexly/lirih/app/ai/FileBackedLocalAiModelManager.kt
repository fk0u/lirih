package id.biz.litexly.lirih.app.ai

import id.biz.litexly.lirih.core.codec.toHexString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

/**
 * Shared streaming HTTPS model downloader storing files in an app-private directory.
 * Computes SHA-256 on the fly and renames atomically only after transfer completes.
 * Enforces HTTPS-only URLs (I-17). Never transmits any note content.
 */
class FileBackedLocalAiModelManager(
    private val modelsDir: File,
) : LocalAiModelManager {
    override fun listInstalled(): Map<String, ModelInstallState.Installed> {
        if (!modelsDir.exists()) return emptyMap()
        val result = LinkedHashMap<String, ModelInstallState.Installed>()
        for (spec in LocalAiModelCatalog.MODELS) {
            if (spec.builtIn || spec.fileName.isBlank()) continue
            val file = File(modelsDir, spec.fileName)
            if (file.exists() && file.length() > 0L) {
                val hashFile = File(modelsDir, "${spec.fileName}.sha256")
                val sha = if (hashFile.exists()) hashFile.readText().trim() else ""
                result[spec.id] =
                    ModelInstallState.Installed(
                        filePath = file.absolutePath,
                        sha256Hex = sha,
                        sizeBytes = file.length(),
                    )
            }
        }
        return result
    }

    override suspend fun downloadModel(
        spec: LocalAiModelSpec,
        downloadUrl: String,
        onProgress: (fraction: Float, bytesRead: Long) -> Unit,
    ): Result<ModelInstallState.Installed> =
        withContext(Dispatchers.IO) {
            val trimmed = downloadUrl.trim()
            if (!trimmed.startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("Only HTTPS model URLs are allowed."))
            }
            if (spec.fileName.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Built-in model does not require download."))
            }
            modelsDir.mkdirs()
            val target = File(modelsDir, spec.fileName)
            val tmp = File(modelsDir, "${spec.fileName}.tmp")
            val hashFile = File(modelsDir, "${spec.fileName}.sha256")
            var conn: HttpURLConnection? = null
            try {
                conn =
                    (URI(trimmed).toURL().openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 60_000
                        instanceFollowRedirects = true
                        requestMethod = "GET"
                    }
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)."))
                }
                val contentLen = conn.contentLengthLong
                val digest = MessageDigest.getInstance("SHA-256")
                var totalRead = 0L
                val buf = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    tmp.outputStream().use { output ->
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            totalRead += n
                            val frac =
                                if (contentLen > 0L) {
                                    (totalRead.toFloat() / contentLen.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    -1f
                                }
                            onProgress(frac, totalRead)
                        }
                    }
                }
                val shaHex = digest.digest().toHexString()
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                hashFile.writeText(shaHex)
                Result.success(
                    ModelInstallState.Installed(
                        filePath = target.absolutePath,
                        sha256Hex = shaHex,
                        sizeBytes = totalRead,
                    ),
                )
            } catch (e: Exception) {
                if (tmp.exists()) tmp.delete()
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

    override fun deleteModel(spec: LocalAiModelSpec): Boolean {
        if (spec.fileName.isBlank()) return false
        val target = File(modelsDir, spec.fileName)
        val hashFile = File(modelsDir, "${spec.fileName}.sha256")
        if (hashFile.exists()) hashFile.delete()
        return !target.exists() || target.delete()
    }
}
