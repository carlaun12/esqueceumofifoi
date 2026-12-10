package com.esqueceu.app

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

data class SyncPeer(val hostId: String, val address: String, val port: Int)

object SyncWire {

    const val MAX_BODY = 2 * 1024 * 1024
    const val SERVICE_TYPE = "_esqueceu._tcp.local."
    const val PATH = "/v1/sync"

    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val CODE_LENGTH = 16
    private const val NONCE_LENGTH = 12
    private const val TAG_BITS = 128
    private const val AAD_PREFIX = "esqueceu-sync/1"
    private const val CONNECT_TIMEOUT_MS = 3000
    private const val READ_TIMEOUT_MS = 5000
    private const val MAX_HOST_ID = 64
    private const val DIR_REQUEST = "request"
    private const val DIR_RESPONSE = "response"
    private val IPV4_REGEX = Regex("^([0-9]{1,3})\\.([0-9]{1,3})\\.([0-9]{1,3})\\.([0-9]{1,3})$")

    private val random = SecureRandom()

    fun newCode(): String {
        val builder = StringBuilder(CODE_LENGTH + 3)
        for (index in 0 until CODE_LENGTH) {
            if (index > 0 && index % 4 == 0) builder.append('-')
            builder.append(ALPHABET[random.nextInt(ALPHABET.length)])
        }
        return builder.toString()
    }

    fun normalizeCode(raw: String): String {
        val cleaned = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch == '-' || ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') continue
            cleaned.append(ch.uppercaseChar())
        }
        val code = cleaned.toString()
        require(code.length == CODE_LENGTH) { "Codigo deve ter 16 caracteres" }
        for (ch in code) require(ALPHABET.indexOf(ch) >= 0) { "Codigo fora do alfabeto" }
        return code
    }

    fun seal(code: String, hostId: String, payload: JSONObject, direction: String): ByteArray {
        val normalized = normalizeCode(code)
        val id = requireHostId(hostId)
        val dir = requireDirection(direction)
        val body = payload.toString().toByteArray(Charsets.UTF_8)
        require(body.size <= MAX_BODY) { "Corpo excede MAX_BODY" }
        val nonce = ByteArray(NONCE_LENGTH)
        random.nextBytes(nonce)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(normalized), GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(aad(id, dir))
        val encrypted = cipher.doFinal(body)
        val envelope = JSONObject()
        envelope.put("version", 1)
        envelope.put("hostId", id)
        envelope.put("nonce", Base64.getEncoder().encodeToString(nonce))
        envelope.put("body", Base64.getEncoder().encodeToString(encrypted))
        val sealed = envelope.toString().toByteArray(Charsets.UTF_8)
        require(sealed.size <= MAX_BODY) { "Envelope final excede MAX_BODY" }
        return sealed
    }

    fun open(code: String, hostId: String, body: ByteArray, direction: String): JSONObject {
        require(body.size <= MAX_BODY) { "Corpo excede MAX_BODY" }
        val normalized = normalizeCode(code)
        val id = requireHostId(hostId)
        val dir = requireDirection(direction)
        val envelope = JSONObject(String(body, Charsets.UTF_8))
        require(envelope.optInt("version", -1) == 1) { "Versao de envelope invalida" }
        require(envelope.optString("hostId", "") == id) { "hostId do envelope divergente" }
        val nonce = decodeBase64(envelope.optString("nonce", ""))
        require(nonce.size == NONCE_LENGTH) { "Nonce invalido" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(normalized), GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(aad(id, dir))
        val plain = cipher.doFinal(decodeBase64(envelope.optString("body", "")))
        return JSONObject(String(plain, Charsets.UTF_8))
    }

    @JvmOverloads
    fun request(
        peer: SyncPeer,
        code: String,
        payload: JSONObject,
        connectionFactory: ((URL) -> HttpURLConnection)? = null
    ): JSONObject {
        val normalized = normalizeCode(code)
        val localId = requireHostId(peer.hostId)
        val literal = requireLocalLiteral(peer.address)
        require(peer.port in 1..65535) { "Porta invalida" }
        val requestId = UUID.randomUUID().toString()
        val outgoing = JSONObject(payload.toString())
        outgoing.put("requestId", requestId)
        val sealed = seal(normalized, localId, outgoing, DIR_REQUEST)
        val url = URL("http://${hostLiteral(literal)}:${peer.port}$PATH")
        val factory = connectionFactory
            ?: { target: URL -> target.openConnection(Proxy.NO_PROXY) as HttpURLConnection }
        val connection = factory(url)
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.doInput = true
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setFixedLengthStreamingMode(sealed.size)
            connection.outputStream.use { it.write(sealed) }
            val status = connection.responseCode
            val raw = readBounded(if (status in 200..299) connection.inputStream else connection.errorStream)
            if (status !in 200..299) throw IOException("Erro informado pelo par: HTTP $status")
            val response = open(normalized, localId, raw, DIR_RESPONSE)
            require(response.optString("requestId", "") == requestId) { "requestId divergente na resposta" }
            if (!response.optBoolean("ok", false)) {
                throw IOException("Erro informado pelo par: " + response.optString("error", "sem detalhe"))
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun requireHostId(hostId: String): String {
        val id = hostId.trim()
        require(id.isNotEmpty() && id.length <= MAX_HOST_ID) { "hostId obrigatorio (max $MAX_HOST_ID)" }
        require(id.none { it.isWhitespace() }) { "hostId nao pode ter espacos" }
        return id
    }

    private fun requireDirection(direction: String): String {
        require(direction == DIR_REQUEST || direction == DIR_RESPONSE) { "Direcao invalida" }
        return direction
    }

    private fun deriveKey(normalizedCode: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256").digest(normalizedCode.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(digest, "AES")
    }

    private fun aad(hostId: String, direction: String): ByteArray =
        "$AAD_PREFIX|$hostId|$direction".toByteArray(Charsets.UTF_8)

    private fun decodeBase64(value: String): ByteArray =
        try {
            Base64.getDecoder().decode(value)
        } catch (error: IllegalArgumentException) {
            throw IOException("Base64 invalido no envelope")
        }

    private fun readBounded(stream: InputStream?): ByteArray {
        if (stream == null) return ByteArray(0)
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        stream.use { source ->
            DataInputStream(source).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    require(out.size() + read <= MAX_BODY) { "Resposta excede MAX_BODY" }
                    out.write(buffer, 0, read)
                }
            }
        }
        return out.toByteArray()
    }

    private fun hostLiteral(address: String): String =
        if (address.indexOf(':') >= 0) "[$address]" else address

    private fun requireLocalLiteral(address: String): String {
        val raw = address.trim()
        require(raw.isNotEmpty() && raw.none { it == '/' || it == '?' || it == '#' }) { "Endereco deve ser IP literal" }
        val host = if (raw.startsWith("[")) {
            require(
                raw.length > 2 && raw.endsWith("]") &&
                    raw.count { it == '[' } == 1 && raw.count { it == ']' } == 1
            ) { "Colchetes do endereco invalidos" }
            raw.removeSurrounding("[", "]")
        } else raw
        require(host.isNotEmpty() && host.none { it.isWhitespace() }) { "Endereco vazio" }
        val ipv4 = IPV4_REGEX.matchEntire(host)
        if (ipv4 != null) {
            require(ipv4.groupValues.drop(1).all { it.toInt() in 0..255 }) { "Octeto IPv4 fora de faixa" }
            require(isLocalIpv4(host)) { "Endereco IPv4 fora de rede local" }
            return host
        }
        require(host.indexOf(':') >= 0) { "Endereco deve ser IP literal local" }
        val base = host.substringBefore('%')
        require(base.isNotEmpty()) { "Endereco IPv6 invalido" }
        require(base.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }) {
            "Endereco IPv6 invalido"
        }
        val scope = host.substringAfter('%', "")
        require(scope.isEmpty() || scope.all { it.isLetterOrDigit() || it == '.' }) { "Scope IPv6 invalido" }
        val resolved = InetAddress.getByName(host)
        require(resolved is Inet6Address) { "Endereco IPv6 invalido" }
        require(!resolved.isMulticastAddress) { "Endereco IPv6 multicast" }
        val ula = (resolved.address[0].toInt() and 0xfe) == 0xfc
        require(resolved.isLoopbackAddress || resolved.isLinkLocalAddress || ula) {
            "Endereco IPv6 fora de rede local"
        }
        return host
    }

    private fun isLocalIpv4(host: String): Boolean {
        val parts = host.split('.').map { it.toInt() }
        val first = parts[0]
        val second = parts[1]
        return first == 10 || first == 127 ||
            (first == 169 && second == 254) ||
            (first == 172 && second in 16..31) ||
            (first == 192 && second == 168)
    }

}
