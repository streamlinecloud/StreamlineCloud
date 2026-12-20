package net.streamlinecloud.backend.service

import net.streamlinecloud.api.group.StreamlineGroup
import net.streamlinecloud.api.node.StreamlineNode
import net.streamlinecloud.api.server.ServerState
import net.streamlinecloud.api.server.StreamlineServer
import net.streamlinecloud.api.socket.SocketResponse
import net.streamlinecloud.api.socket.SocketResponseType
import net.streamlinecloud.backend.repository.RunningServerRepository
import net.streamlinecloud.backend.socket.ServerSocket
import org.springframework.stereotype.Service
import kotlin.jvm.optionals.getOrNull

@Service
class ServerService(
    private val activeSessionService: ActiveSessionService,
    private val nodeService: NodeService,
    private val serverSocket: ServerSocket,
    val repo: RunningServerRepository
) {

    //TODO: Re-implement restart feature
    var restartingServers: HashMap<StreamlineServer?, StreamlineServer?> =
        HashMap<StreamlineServer?, StreamlineServer?>()

    /**
     * @return The node with the fewest servers online.
     * Has to be in the ServerService because it uses the runningServers List.
     */
    fun findNodeWithFewestServersOnline(nodes: List<StreamlineNode>): StreamlineNode? =
        nodes.stream().min(Comparator.comparingInt{ node -> getNodeOnlineCount(node)}).getOrNull()

    /**
     * Runs findNodeWithFewestServersOnline() but with every online node.
     */
    fun findNodeWithFewestServersOnline(): StreamlineNode? =
        findNodeWithFewestServersOnline(nodeService.getAll())

    /**
     * @return The number of online servers that are online on the given node
     */
    fun getNodeOnlineCount(node: StreamlineNode): Int =
        repo.runningServers.count { server -> server.nodeUuid.equals(node.uuid) }

    /**
     * Adds a new server or updates an existing one
     */
    fun update(server: StreamlineServer): StreamlineServer {
        repo.runningServers.removeIf { it.nodeUuid.equals(server.nodeUuid) }
        repo.runningServers.add(server)
        serverSocket.sendToAll(SocketResponse(server, this.javaClass.name, SocketResponseType.UPDATE))
        return server
    }

    /**
     * Delets a new server or updates an existing one
     */
    fun delete(server: StreamlineServer): StreamlineServer {
        repo.runningServers.removeIf { it.nodeUuid.equals(server.nodeUuid) }
        serverSocket.sendToAll(SocketResponse(server, this.javaClass.name, SocketResponseType.DELETE))
        return server
    }

    fun getServersByGroup(group: StreamlineGroup): List<StreamlineServer> =
        repo.runningServers.stream().filter{ streamlineServer -> streamlineServer.group.equals(group.name) }.toList()

    fun startServer(server: StreamlineServer) {
        val node: StreamlineNode? = findNodeWithFewestServersOnline(nodeService.findSuitableNodesForGroup(server.group))
        if (node == null) {
            activeSessionService.groupsWithoutSuitableNode.add(server.group)
        } else {
            activeSessionService.groupsWithoutSuitableNode.remove(server.group)

            server.nodeUuid = node.uuid
            server.serverState = ServerState.PREPARING
            repo.runningServers.add(server)

            println("Server " + server.name + " prepared (group:  " + server.group + " node: " + node.displayname + ")")

            serverSocket.sendToAll(SocketResponse(server, this.javaClass.name, SocketResponseType.UPDATE))
        }
    }

    fun getServerByFullName(name: String): StreamlineServer? =
        repo.runningServers.stream().filter { server -> server.name.equals(name) }.toList().firstOrNull()


}