package com.clickwise.backupsecretary.util

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class UpdaterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val requests = mutableListOf<String>()

    private fun updater(code: Int, body: ResponseBody) = Updater(
        OkHttpClient.Builder().addInterceptor {
            requests += it.request().url.encodedPath.substringAfter("/releases")
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(code).message("").body(body).build()
        }.build()
    )

    @Test
    fun `lee la ultima version y da null si no es un numero o falla`() {
        assertEquals(12, updater(200, "12\n".toResponseBody()).latestVersion())
        assertNull(updater(200, "<html>".toResponseBody()).latestVersion())
        assertNull(updater(404, "12".toResponseBody()).latestVersion())
    }

    @Test
    fun `descarga una vez y borra las versiones anteriores`() {
        val old = folder.newFile("backup-secretary-11.apk")
        val target = File(folder.root, "backup-secretary-12.apk")
        val updater = updater(200, "contenido".toResponseBody())

        var last: Int? = null
        updater.download(12, target) { last = it }
        updater.download(12, target) { }

        assertEquals("contenido", target.readText())
        assertEquals(100, last)
        assertFalse(old.exists())
        assertEquals(listOf("/download/v12/backup-secretary.apk"), requests)
    }

    @Test
    fun `una descarga cortada o con error no deja ningun archivo`() {
        val target = File(folder.root, "backup-secretary-12.apk")
        val cut = Buffer().writeUtf8("medio").asResponseBody(null, 100)

        assertThrows(IOException::class.java) { updater(200, cut).download(12, target) { } }
        assertThrows(IOException::class.java) { updater(404, "no".toResponseBody()).download(12, target) { } }

        assertEquals(0, folder.root.listFiles()!!.size)
    }
}
