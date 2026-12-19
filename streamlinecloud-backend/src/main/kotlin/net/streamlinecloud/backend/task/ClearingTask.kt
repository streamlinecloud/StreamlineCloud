package net.streamlinecloud.backend.task

import net.streamlinecloud.api.server.ServerState
import net.streamlinecloud.api.server.StreamlineServer
import net.streamlinecloud.api.session.ActiveBackendSession
import net.streamlinecloud.backend.service.ActiveSessionService
import net.streamlinecloud.backend.service.ServerService
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/*
 * Removes servers without an online node so they can be restarted
 */
@Component
class ClearingTask(
    private val sessionService: ActiveSessionService,
    private val serverService: ServerService
) {

    @Scheduled(fixedRate = 2_000)
    fun removeOfflineServers() {
        val toRemoveSessions = ArrayList<ActiveBackendSession>()

        for (deadSession in sessionService.deadSessions) {
            val toRemoveServers = ArrayList<String>()

            for (serverName in deadSession.onlineServers) {
                try {
                    val server: StreamlineServer = serverService.getServerByFullName(serverName)!!
                    server.serverState = ServerState.DELETING
                    serverService.delete(server)
                    toRemoveServers.add(serverName)
                } catch (e: NullPointerException) {
                    println("Clearing: failed to remove $serverName")
                }
            }

            deadSession.onlineServers.removeAll(toRemoveServers)

            if (deadSession.onlineServers.isEmpty()) toRemoveSessions.add(deadSession)
        }

        sessionService.deadSessions.removeAll(toRemoveSessions.toSet())
    }
}