package net.streamlinecloud.client.core

import com.google.gson.Gson
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import net.streamlinecloud.api.node.StreamlineNode
import net.streamlinecloud.api.server.StreamlineServer
import net.streamlinecloud.api.terminal.StreamlineLogger
import net.streamlinecloud.client.manager.GroupManager
import net.streamlinecloud.client.manager.HeartbeatManager
import net.streamlinecloud.client.manager.ServerManager

class StreamlineApiClient(
    val url: String,
    val socketUrl: String,
    val key: String,
    val logger: StreamlineLogger,
    val receiveServerStart: (StreamlineServer) -> Unit,
    private val onError: (String) -> Unit,
) {

    var connected = false
    var node: StreamlineNode? = null

    val groupManager: GroupManager = GroupManager(this)
    val heartbeatManager: HeartbeatManager = HeartbeatManager(this)
    val serverManager: ServerManager = ServerManager(this)

    val socketClient: StreamlineSocketClient = StreamlineSocketClient(
        this,
        socketUrl,
        onSuccess = {
            connected = true
            logger.info("Backend connection established as ${node?.displayname}")
            heartbeatManager.startHeartbeatJob()
        },
        onError = {
            logger.info("Backend connection error: ${it.message}")
        },
        onDisconnect = {
            if (connected) {
                connected = false
                logger.warning("Disconnected from backend")
                heartbeatManager.stopHeartbeatJob()
                onError("Socket connection error")
            }
        }
    )

    val httpClient: StreamlineHttpClient = StreamlineHttpClient(url, key)

    fun connect() {
        runBlocking {
            if (connected) return@runBlocking "done"

            try {
                val res: HttpResponse = httpClient.get("/session/principal")
                if (res.status.value != 200) {
                    onError("Initial handshake failed with status code " + res.status)
                    return@runBlocking "done"
                }

                node = Gson().fromJson(res.bodyAsText(), StreamlineNode::class.java)
                logger.debug("Connected with node ${node?.uuid} (admin=${node?.isAdmin}) (worker=${node?.isWorker})")

                connectSocket()

            } catch (e: Exception) {
                onError("Connection lost: ${e.message}")
            }
        }
    }

    private suspend fun connectSocket() {
        groupManager.init()
        serverManager.init()

        socketClient.connect(key)
        socketClient.inject(groupManager)
        socketClient.inject(heartbeatManager)
        socketClient.inject(serverManager)
    }

    suspend fun disconnect() {
        heartbeatManager.stopHeartbeatJob()
        socketClient.disconnect()
        connected = false
    }

    private suspend fun reconnect() {
        println("reconnecting...")
        connected = false
        socketClient.disconnect()

        connect()
    }

}