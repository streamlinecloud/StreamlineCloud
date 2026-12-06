package net.streamlinecloud.client.core

import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import net.streamlinecloud.api.socket.SocketRequest
import net.streamlinecloud.api.socket.SocketResponse
import net.streamlinecloud.client.adapter.SocketAdapter
import org.hildan.krossbow.stomp.StompClient
import org.hildan.krossbow.stomp.StompSession
import org.hildan.krossbow.stomp.WebSocketClosedUnexpectedly
import org.hildan.krossbow.stomp.sendText
import org.hildan.krossbow.stomp.subscribeText
import org.hildan.krossbow.websocket.ktor.KtorWebSocketClient
import java.util.concurrent.ConcurrentHashMap

class StreamlineSocketClient(
    val apiClient: StreamlineApiClient,
    val url: String,
    private val onSuccess: () -> Unit,
    private val onError: (Throwable) -> Unit,
    private val onDisconnect: () -> Unit
) {

    var client: StompClient? = null
    var session: StompSession? = null

    val adapters: MutableList<SocketAdapter> = mutableListOf()
    private val subscribedTopics: MutableList<String> = mutableListOf()
    private val jobs = ConcurrentHashMap<String, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun connect(key: String) {

        try {
            client = StompClient(KtorWebSocketClient(
            ))
            session = client?.connect(
                url = "$url/socket",
                customStompConnectHeaders = mapOf("Authorization" to "Bearer $key")
            )
        } catch (e: Exception) {
            onError(e)
            return
        }

        onSuccess()
    }

    suspend fun send(topic: String, request: SocketRequest?) {
        session?.sendText("/app${topic}", request?.let { Gson().toJson(it) } ?: "")
    }

    private fun subscribe(topic: String) {
        subscribedTopics.add(topic)

        jobs[topic] = scope.launch {
            try {
                session?.subscribeText(topic)?.collect { msg ->
                    run {
                        adapters.stream().filter { it.topic == topic }.toList().forEach { adapter ->
                            adapter.receive(Gson().fromJson(msg, SocketResponse::class.java))
                        }
                    }
                }
            } catch (exception: WebSocketClosedUnexpectedly) {
                cancel()
                jobs.remove(topic)
                onError(exception)
                onDisconnect()
            }
        }

    }

    fun inject(adapter: SocketAdapter) {
        adapters.add(adapter)
        if (!subscribedTopics.contains(adapter.topic)) subscribe(adapter.topic)
        apiClient.logger.debug("${adapter.javaClass.simpleName} -> subscribed to: ${adapter.topic}")
    }

    suspend fun disconnect() {
        jobs.forEach { it.value.cancel() }
        session?.disconnect()
        onDisconnect()
    }

}