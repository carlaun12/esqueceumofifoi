package com.esqueceu.app

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions
import java.util.UUID
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.jmdns.JmDNS
import javax.jmdns.ServiceInfo

data class DesktopSyncConfig(val hostId: String, val code: String, val port: Int)

fun readDesktopSyncConfig(directory: Path = defaultDataFile().parent!!): DesktopSyncConfig {
    val file = directory.toAbsolutePath().resolve("host.json")
    if (Files.notExists(file)) throw IOException("host.json ausente em $directory")
    val root = JSONObject(Files.readString(file, StandardCharsets.UTF_8))
    val hostId = root.optString("hostId")
    if (hostId.isBlank()) throw IOException("host.json incompleto em $directory")
    // Códigos de pareamento são de sessão e não são persistidos; ler o campo opcional
    // mantém compatibilidade com host.json de versões anteriores sem reutilizá-lo.
    return DesktopSyncConfig(hostId, root.optString("code"), root.optInt("port", 0))
}

/**
 * Dono do estado local (sync-state.json), do lock do diretório e do host de rede em
 * processo. A construção já abre o repository para edição offline, sem iniciar HTTP,
 * mDNS ou qualquer serviço. A escuta só começa em [start] e é encerrada por [stopSession].
 */
class DesktopSyncHost(
    dataDirectory: Path = defaultDataFile().parent!!,
    private val port: Int = 0,
    private val advertise: Boolean = true,
    private val bindAddress: InetAddress = InetAddress.getByName("0.0.0.0"),
    private val newSessionCode: () -> String = { SyncWire.newCode() },
) : AutoCloseable {

    private val directory: Path = dataDirectory.toAbsolutePath()
    private val stateFile: Path = directory.resolve("sync-state.json")
    private val configFile: Path = directory.resolve("host.json")
    private val lockFile: Path = directory.resolve("sync-service.lock")

    private var lockChannel: FileChannel? = null
    private var lock: FileLock? = null
    private var server: HttpServer? = null
    private var pool: ThreadPoolExecutor? = null
    private var scheduler: ScheduledExecutorService? = null
    private val instances = HashMap<InetAddress, Pair<JmDNS, ServiceInfo>>()
    private val lifecycle = Any()
    private var closed = false
    private val instanceName = "Esqueceu-" + UUID.randomUUID().toString().take(8)
    private val lastSync = AtomicLong(0L)

    val repository: SyncRepository

    @Volatile
    var config: DesktopSyncConfig
        private set

    val sessionActive: Boolean
        get() = synchronized(lifecycle) { !closed && server != null && config.code.isNotBlank() }

    init {
        Files.createDirectories(directory)
        runCatching { Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwx------")) }
        val stored: DesktopSyncConfig
        val document: SyncDoc
        try {
            acquireLock()
            stored = readStoredConfig()
            document = loadDocument()
            if (stored.hostId.isNotBlank() && stored.hostId != document.deviceId) {
                throw IOException("host.json pertence a ${stored.hostId} e o estado a ${document.deviceId}")
            }
        } catch (failure: Exception) {
            releaseLock()
            throw failure
        }
        repository = SyncRepository(document) { persistState(it) }
        config = DesktopSyncConfig(
            hostId = stored.hostId.ifBlank { document.deviceId },
            code = "",
            port = if (port != 0) port else stored.port,
        )
        try {
            writeConfig(config)
        } catch (failure: Exception) {
            releaseLock()
            throw failure
        }
    }

    /** Abre a escuta e o anúncio mDNS com um código novo para esta sessão. */
    fun start() = synchronized(lifecycle) {
        check(!closed) { "Host de sync já foi encerrado" }
        check(server == null) { "Host de sync já está iniciado" }
        val sessionCode = SyncWire.normalizeCode(newSessionCode())
        if (System.getProperty("sun.net.httpserver.maxReqTime") == null) {
            System.setProperty("sun.net.httpserver.maxReqTime", "10")
        }
        if (System.getProperty("sun.net.httpserver.maxRspTime") == null) {
            System.setProperty("sun.net.httpserver.maxRspTime", "10")
        }
        val workers = ThreadPoolExecutor(
            2, 4, 30L, TimeUnit.SECONDS, ArrayBlockingQueue(64),
            Executors.defaultThreadFactory(), ThreadPoolExecutor.CallerRunsPolicy(),
        )
        var created: HttpServer? = null
        try {
            val newServer = try {
                HttpServer.create(InetSocketAddress(bindAddress, config.port), 32)
            } catch (failure: java.net.BindException) {
                if (port != 0 || config.port <= 0) throw failure
                HttpServer.create(InetSocketAddress(bindAddress, 0), 32)
            }
            created = newServer
            pool = workers
            newServer.executor = workers
            newServer.createContext(SyncWire.PATH, this::handle)
            val startedConfig = config.copy(code = sessionCode, port = newServer.address.port)
            config = startedConfig
            writeConfig(startedConfig)
            newServer.start()
            server = newServer
            if (advertise) {
                val runner = Executors.newSingleThreadScheduledExecutor { task ->
                    Thread(task, "esqueceu-mdns").apply { isDaemon = true }
                }
                scheduler = runner
                runner.scheduleWithFixedDelay({ refreshAdvertising() }, 0L, 10L, TimeUnit.SECONDS)
            }
        } catch (failure: Throwable) {
            stopNetworkLocked()
            config = config.copy(code = "")
            runCatching { created?.stop(0) }
            workers.shutdownNow()
            throw failure
        }
    }

    /** Encerra apenas a sessão de rede; o repository e o lock continuam ativos para edição offline. */
    fun stopSession() {
        synchronized(lifecycle) {
            if (closed) return
            stopNetworkLocked()
            config = config.copy(code = "")
        }
    }

    override fun close() {
        synchronized(lifecycle) {
            if (closed) return
            stopNetworkLocked()
            config = config.copy(code = "")
            closed = true
            releaseLock()
        }
    }

    private fun stopNetworkLocked() {
        runCatching { scheduler?.shutdownNow() }
        scheduler = null
        instances.values.forEach { (jmdns, info) ->
            runCatching { jmdns.unregisterService(info) }
            runCatching { jmdns.close() }
        }
        instances.clear()
        runCatching { server?.stop(0) }
        server = null
        runCatching { pool?.shutdownNow() }
        pool = null
    }

    private fun acquireLock() {
        val channel = FileChannel.open(
            lockFile, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE,
        )
        val held = try {
            channel.tryLock()
        } catch (failure: OverlappingFileLockException) {
            channel.close()
            throw IllegalStateException("Outro host de sync já usa $directory (sync-service.lock)", failure)
        }
        if (held == null) {
            channel.close()
            throw IllegalStateException("Outro host de sync já usa $directory (sync-service.lock)")
        }
        lockChannel = channel
        lock = held
    }

    private fun releaseLock() = synchronized(lifecycle) {
        runCatching { lock?.release() }
        runCatching { lockChannel?.close() }
        lock = null
        lockChannel = null
    }

    private fun readStoredConfig(): DesktopSyncConfig {
        if (Files.notExists(configFile)) {
            return DesktopSyncConfig("", "", port)
        }
        val stored = readDesktopSyncConfig(directory)
        require(stored.port in 0..65535) { "Porta fora de faixa em host.json" }
        return DesktopSyncConfig(stored.hostId, "", stored.port)
    }

    private fun loadDocument(): SyncDoc {
        if (Files.exists(stateFile)) return decodeSyncDoc(Files.readString(stateFile, StandardCharsets.UTF_8))
        val migrated = migrateSync(DesktopShoppingStore(directory.resolve("shopping.json")).load())
        if (!persistState(migrated)) throw IOException("Falha ao gravar estado inicial em $stateFile")
        return migrated
    }

    private fun persistState(document: SyncDoc): Boolean = try {
        writeAtomic(stateFile, encodeSyncDoc(document), "rw-------")
        true
    } catch (failure: IOException) {
        System.err.println("Falha ao gravar $stateFile: ${failure.message}")
        false
    }

    private fun writeConfig(value: DesktopSyncConfig) {
        // O código de pareamento é somente de sessão e nunca é gravado.
        val body = JSONObject()
            .put("hostId", value.hostId)
            .put("port", value.port)
            .toString()
        writeAtomic(configFile, body, "rw-------")
    }

    private fun writeAtomic(target: Path, content: String, permissions: String? = null) {
        val parent = target.parent ?: directory
        Files.createDirectories(parent)
        val temporary = Files.createTempFile(parent, target.fileName.toString(), ".tmp")
        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8)
            if (permissions != null) {
                Files.setPosixFilePermissions(temporary, PosixFilePermissions.fromString(permissions))
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (failure: AtomicMoveNotSupportedException) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            runCatching { Files.deleteIfExists(temporary) }
        }
    }

    private fun handle(exchange: HttpExchange) {
        try {
            val active = config
            if (active.code.isBlank()) { fail(exchange, 403); return }
            if (exchange.requestURI.path != SyncWire.PATH) { fail(exchange, 404); return }
            if (exchange.requestMethod != "POST") { fail(exchange, 405); return }
            val remote = exchange.remoteAddress.address
            if (!allowedAddress(remote)) { fail(exchange, 403); return }
            val body = readBody(exchange)
            if (body == null) { fail(exchange, 413); return }
            val request = try {
                SyncWire.open(active.code, active.hostId, body, "request")
            } catch (failure: Exception) {
                fail(exchange, 403); return
            }
            val response = try {
                dispatch(request, remote.isLoopbackAddress)
            } catch (failure: Exception) {
                JSONObject()
                    .put("requestId", request.optString("requestId"))
                    .put("ok", false)
                    .put("error", "Requisição inválida")
            }
            respond(exchange, SyncWire.seal(active.code, active.hostId, response, "response"))
        } catch (failure: Exception) {
            runCatching { fail(exchange, 500) }
        } finally {
            runCatching { exchange.close() }
        }
    }

    private fun dispatch(request: JSONObject, loopback: Boolean): JSONObject {
        val id = request.optString("requestId")
        val canonical = runCatching { UUID.fromString(id).toString() }.getOrNull()
        require(canonical != null) { "requestId inválido" }
        val payload = JSONObject().put("requestId", canonical)
        when (request.optString("op")) {
            "state" -> {
                require(loopback) { "state exige laço local" }
                payload.put("ok", true).put("doc", JSONObject(encodeSyncDoc(repository.snapshot()))).put("lastSync", lastSync.get())
            }
            "edit" -> {
                require(loopback) { "edit exige laço local" }
                val base = decodeShoppingData(request.getJSONObject("base").toString())
                val next = decodeShoppingData(request.getJSONObject("next").toString())
                if (repository.edit(base, next)) {
                    payload.put("ok", true).put("doc", JSONObject(encodeSyncDoc(repository.snapshot()))).put("lastSync", lastSync.get())
                } else {
                    payload.put("ok", false).put("error", "Falha ao gravar edição")
                }
            }
            "exchange" -> {
                val remote = decodeSyncDoc(request.getJSONObject("doc").toString())
                if (remote.deviceId == config.hostId) {
                    payload.put("ok", false).put("error", "Dispositivo de origem é este host")
                } else {
                    val merged = repository.merge(remote)
                    lastSync.set(System.currentTimeMillis())
                    payload.put("ok", true).put("doc", JSONObject(encodeSyncDoc(merged))).put("lastSync", lastSync.get())
                }
            }
            else -> payload.put("ok", false).put("error", "Operação desconhecida")
        }
        return payload
    }

    private fun readBody(exchange: HttpExchange): ByteArray? {
        exchange.requestHeaders.getFirst("Content-Length")?.toIntOrNull()?.let { if (it > SyncWire.MAX_BODY) return null }
        val source = exchange.requestBody
        val collected = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val read = source.read(buffer)
            if (read < 0) break
            if (collected.size() + read > SyncWire.MAX_BODY) return null
            collected.write(buffer, 0, read)
        }
        return collected.toByteArray()
    }

    private fun allowedAddress(address: InetAddress): Boolean {
        if (address.isLoopbackAddress || address.isLinkLocalAddress) return true
        val bytes = address.address
        if (address is Inet4Address) {
            val first = bytes[0].toInt() and 0xFF
            val second = bytes[1].toInt() and 0xFF
            return first == 10 || (first == 172 && second in 16..31) || (first == 192 && second == 168)
        }
        return (bytes[0].toInt() and 0xFE) == 0xFC
    }

    private fun respond(exchange: HttpExchange, body: ByteArray) {
        exchange.responseHeaders.set("Content-Type", "application/json")
        exchange.sendResponseHeaders(200, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
    }

    private fun fail(exchange: HttpExchange, status: Int) {
        exchange.sendResponseHeaders(status, -1)
        exchange.close()
    }

    private fun refreshAdvertising() = synchronized(lifecycle) {
        if (closed || server == null || config.code.isBlank()) return@synchronized
        try {
            val wanted = privateAddresses()
            (instances.keys - wanted).toList().forEach { address ->
                val (jmdns, info) = instances.remove(address) ?: return@forEach
                runCatching { jmdns.unregisterService(info) }
                runCatching { jmdns.close() }
            }
            wanted.forEach { address ->
                if (instances.containsKey(address)) return@forEach
                val jmdns = try {
                    JmDNS.create(address, instanceName)
                } catch (failure: Exception) {
                    System.err.println("mDNS indisponível em $address: ${failure.message}")
                    return@forEach
                }
                try {
                    val info = ServiceInfo.create(
                        SyncWire.SERVICE_TYPE, instanceName, config.port, 0, 0,
                        mapOf("hostId" to config.hostId, "v" to "1"),
                    )
                    jmdns.registerService(info)
                    instances[address] = jmdns to info
                } catch (failure: Exception) {
                    runCatching { jmdns.close() }
                    System.err.println("Falha ao anunciar em $address: ${failure.message}")
                }
            }
        } catch (failure: Exception) {
            // Interfaces subindo e caindo não podem derrubar o host nem a edição local.
        }
    }

    private fun privateAddresses(): List<InetAddress> {
        val found = LinkedHashMap<InetAddress, Boolean>()
        NetworkInterface.getNetworkInterfaces().asSequence().forEach { nic ->
            if (!nic.isUp || nic.isLoopback || nic.isVirtual || !nic.supportsMulticast()) return@forEach
            nic.inetAddresses.asSequence()
                .filter { it is Inet4Address && it.isSiteLocalAddress && !it.isLinkLocalAddress }
                .forEach { found[it] = true }
        }
        return found.keys.toList()
    }
}
