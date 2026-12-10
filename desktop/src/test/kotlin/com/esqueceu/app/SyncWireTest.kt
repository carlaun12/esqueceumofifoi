package com.esqueceu.app

import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import java.util.Base64

class SyncWireTest {

    private val code = "ABCD-EFGH-JKLM-PQRS"
    private val host = "dev-1"

    private fun payload() = JSONObject().put("hello", "mundo")

    private fun stub(server: HttpServer) {
        server.createContext(SyncWire.PATH) { exchange ->
            val request = SyncWire.open(code, host, exchange.requestBody.readBytes(), "request")
            val out = SyncWire.seal(code, host, JSONObject()
                .put("ok", true).put("requestId", request.getString("requestId")), "response")
            exchange.sendResponseHeaders(200, out.size.toLong())
            exchange.responseBody.use { it.write(out) }
        }
    }

    @Test
    fun sealOpenRoundTripKeepsEnvelopeFormat() {
        val sealed = SyncWire.seal(code, host, payload(), "request")
        val envelope = JSONObject(String(sealed, Charsets.UTF_8))
        assertEquals(1, envelope.getInt("version"))
        assertEquals(host, envelope.getString("hostId"))
        assertEquals(12, Base64.getDecoder().decode(envelope.getString("nonce")).size)
        assertEquals("mundo", SyncWire.open(code, host, sealed, "request").getString("hello"))
    }

    @Test
    fun wrongCodeFailsAuthentication() {
        val sealed = SyncWire.seal(code, host, payload(), "request")
        assertThrows(Exception::class.java) { SyncWire.open("WXYZ-ABCD-EFGH-JKMN", host, sealed, "request") }
    }

    @Test
    fun tamperHostAndDirectionRejected() {
        val sealed = SyncWire.seal(code, host, payload(), "request")
        assertThrows(IllegalArgumentException::class.java) { SyncWire.open(code, "outro", sealed, "request") }
        assertThrows(Exception::class.java) { SyncWire.open(code, host, sealed, "response") }
        val envelope = JSONObject(String(sealed, Charsets.UTF_8))
        val body = envelope.getString("body").toCharArray()
        body[body.size - 1] = if (body[body.size - 1] == 'A') 'B' else 'A'
        envelope.put("body", String(body))
        assertThrows(Exception::class.java) {
            SyncWire.open(code, host, envelope.toString().toByteArray(Charsets.UTF_8), "request")
        }
    }

    @Test
    fun oversizePayloadAndFinalEnvelopeRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            SyncWire.seal(code, host, JSONObject().put("blob", "x".repeat(SyncWire.MAX_BODY)), "request")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SyncWire.seal(code, host, JSONObject().put("blob", "x".repeat(SyncWire.MAX_BODY - 200)), "request")
        }
    }

    @Test
    fun requestUsesPostAndCorrelatesRequestId() {
        val methods = mutableListOf<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext(SyncWire.PATH) { exchange ->
            methods.add(exchange.requestMethod)
            val request = SyncWire.open(code, host, exchange.requestBody.readBytes(), "request")
            val out = SyncWire.seal(code, host, JSONObject()
                .put("ok", true).put("requestId", request.getString("requestId")), "response")
            exchange.sendResponseHeaders(200, out.size.toLong())
            exchange.responseBody.use { it.write(out) }
        }
        server.start()
        try {
            val reply = SyncWire.request(SyncPeer(host, "127.0.0.1", server.address.port), code, payload())
            assertTrue(reply.getBoolean("ok"))
            assertEquals(listOf("POST"), methods)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun ipv6LiteralBecomesBracketedUrlHost() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        stub(server)
        server.start()
        try {
            val reply = SyncWire.request(SyncPeer(host, "::1", server.address.port), code, payload()) { url ->
                assertTrue(url.toString().startsWith("http://[::1]:"))
                URL("http://127.0.0.1:${server.address.port}${SyncWire.PATH}")
                    .openConnection() as HttpURLConnection
            }
            assertTrue(reply.getBoolean("ok"))
        } finally {
            server.stop(0)
        }
    }
}
