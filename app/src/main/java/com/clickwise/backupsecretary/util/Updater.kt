package com.clickwise.backupsecretary.util

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException

private const val RELEASES = "https://github.com/cyberse-kid/BackupSecretary/releases"

/** Versiones publicadas en las releases de GitHub. Las llamadas bloquean: hay que hacerlas fuera del hilo principal. */
class Updater(private val client: OkHttpClient = OkHttpClient()) {

    /** La última versión publicada, o null si no se puede saber. */
    fun latestVersion(): Int? = try {
        get("/latest/download/version.txt").use {
            if (it.isSuccessful) it.peekBody(16).string().trim().toIntOrNull() else null
        }
    } catch (_: IOException) {
        null
    }

    /**
     * Deja en [target] el APK de [version]; si ya está no lo vuelve a bajar. Borra lo demás de su carpeta.
     * El avance es null si el servidor no dice cuánto ocupa. Para cancelar, [onProgress] lanza.
     */
    fun download(version: Int, target: File, onProgress: (percent: Int?) -> Unit) {
        val dir = target.absoluteFile.parentFile!!
        dir.mkdirs()
        dir.listFiles()?.filter { it.name != target.name }?.forEach { it.delete() }
        if (target.exists()) return
        // Temporal y renombrado: el APK nunca queda a medias
        val temp = File(target.path + ".tmp")
        try {
            get("/download/v$version/backup-secretary.apk").use { response ->
                if (!response.isSuccessful) throw IOException("Respuesta ${response.code}")
                val body = response.body!!
                val length = body.contentLength()
                var done = 0L
                temp.outputStream().use { output ->
                    val input = body.byteStream()
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        onProgress(if (length > 0) (done * 100 / length).toInt() else null)
                    }
                }
                if (length >= 0 && done != length) throw IOException("Descarga incompleta")
            }
            if (!temp.renameTo(target)) throw IOException("No se pudo mover la descarga")
        } finally {
            temp.delete()
        }
    }

    private fun get(path: String): Response = client.newCall(Request.Builder().url(RELEASES + path).build()).execute()
}
