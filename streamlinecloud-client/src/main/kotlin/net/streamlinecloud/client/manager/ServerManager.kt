package net.streamlinecloud.client.manager

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import net.streamlinecloud.api.group.StreamlineGroup
import net.streamlinecloud.api.server.ServerState
import net.streamlinecloud.api.server.StreamlineServer
import net.streamlinecloud.api.socket.SocketRequest
import net.streamlinecloud.api.socket.SocketResponse
import net.streamlinecloud.api.socket.SocketResponseType
import net.streamlinecloud.client.adapter.SocketAdapter
import net.streamlinecloud.client.core.StreamlineApiClient

class ServerManager(
    val apiClient: StreamlineApiClient
): SocketAdapter {

    override val topic: String = "/topic/servers"
    private val servers: MutableList<StreamlineServer> = mutableListOf()

    /*
     * Fetch existing servers
     */
    suspend fun init() {
        val serverListType = object : TypeToken<List<StreamlineServer>>() {}.type
        val servers: List<StreamlineServer> = Gson().fromJson(apiClient.httpClient.get("/servers").bodyAsText(), serverListType)
        this.servers.addAll(servers)
    }

    override fun receive(response: SocketResponse) {
        if (!response.sender.endsWith("ServerService")) return

        val gson = Gson()
        val contentJson: String = gson.toJson(response.content)
        val new: StreamlineServer = gson.fromJson(contentJson, object : TypeToken<StreamlineServer>() {}.type)

        if (response.responseType == SocketResponseType.UPDATE) {
            if (new.serverState.equals(ServerState.PREPARING) && new.nodeUuid == apiClient.node?.uuid)
                apiClient.receiveServerStart(new)
            servers.removeIf { group -> group.name == new.name }
            servers.add(new)

        } else if (response.responseType == SocketResponseType.DELETE) {
            servers.removeIf { group -> group.name == new.name }

        }

    }

    override suspend fun send(request: SocketRequest?) {
        TODO("Not yet implemented")
    }

    /**
     * Updates a server
     *
     * @param server The StreamlineServer
     * @return True if updated successfully, false otherwise
     */
    fun update(server: StreamlineServer): Boolean {
        return runBlocking {
            if (!groupExists(server.uuid)) return@runBlocking false
            apiClient.httpClient.put("/servers", Gson().toJson(server))
            true
        }
    }

    /**
     * Checks if a server with a specific uuid exists
     *
     * @return True if a [StreamlineServer] with the given uuid exists, otherwise false
     */
    fun groupExists(uuid: String): Boolean {
        return servers.stream().anyMatch { server -> server.uuid == uuid }
    }

    /**
     * @return All [StreamlineServer]'s existing in the current cluster
     */
    fun getServers(): List<StreamlineServer> {
        return servers.toList()
    }

    /*
     * Get a [StreamlineServer] by its uuid
     */
    fun getServerByUuid(uuid: String): StreamlineServer? {
        return servers.firstOrNull { server -> server.uuid == uuid }
    }

}