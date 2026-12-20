package com.maritime.app.map

import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import okhttp3.Request
import java.net.ConnectException
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MapHttpTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val tile = ByteArray(5_000) { it.toByte() }
    private val asked = AtomicInteger()
    private val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                socket.use {
                    val request = it.getInputStream().bufferedReader()
                    while (request.readLine().orEmpty().isNotEmpty()) Unit
                    asked.incrementAndGet()
                    // The headers OpenFreeMap sends.
                    val head = "HTTP/1.1 200 OK\r\nContent-Length: ${tile.size}\r\nCache-Control: max-age=86400\r\nCache-Control: public\r\nConnection: close\r\n\r\n"
                    it.getOutputStream().run { write(head.toByteArray()); write(tile); flush() }
                }
            }
        }
    }

    @Before
    fun setUp() = MapHttp.allowRequests(true)

    @After
    fun tearDown() {
        server.close()
        MapHttp.onTile = null
    }

    @Test
    fun onlineMapOff_sendsNothing() {
        MapHttp.allowRequests(false)
        val call = MapHttp.build(folder.root).newCall(Request.Builder().url("http://127.0.0.1:${server.localPort}/14/1/1.pbf").build())
        // MapLibre waits after a ConnectException. Any other error would count against the download.
        assertThrows(ConnectException::class.java) { call.execute() }
        assertEquals(0, asked.get())
    }

    /** MapLibre drops up to 63 fetched tiles on a pause and asks for them again on a resume. */
    @Test
    fun tileAskedForAgainAfterARestart_comesFromThePhone() {
        val arrived = mutableListOf<Pair<MapTile, Long>>()
        MapHttp.onTile = { tile, bytes -> arrived += tile to bytes }
        repeat(2) {
            val client = MapHttp.build(folder.root)
            val url = "http://127.0.0.1:${server.localPort}/planet/latest/14/13830/7721.pbf"
            client.newCall(Request.Builder().url(url).build()).execute().use { assertArrayEquals(tile, it.body!!.bytes()) }
            client.cache!!.close()
        }
        assertEquals(1, asked.get())
        assertEquals(List(2) { MapTile(14, 13830, 7721) to 5_000L }, arrived)
    }
}
