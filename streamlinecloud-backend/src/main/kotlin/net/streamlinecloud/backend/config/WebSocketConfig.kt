package net.streamlinecloud.backend.config

import net.streamlinecloud.api.node.StreamlineNode
import net.streamlinecloud.api.server.StreamlineServer
import net.streamlinecloud.api.session.ActiveBackendSession
import net.streamlinecloud.backend.repository.RunningServerRepository
import net.streamlinecloud.backend.service.ActiveSessionService
import net.streamlinecloud.backend.service.CredentialService
import net.streamlinecloud.backend.service.NodeService
import net.streamlinecloud.backend.service.ServerService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.MessageDeliveryException
import org.springframework.messaging.simp.config.ChannelRegistration
import org.springframework.messaging.simp.config.MessageBrokerRegistry
import org.springframework.messaging.simp.stomp.StompCommand
import org.springframework.messaging.simp.stomp.StompHeaderAccessor
import org.springframework.messaging.support.ChannelInterceptor
import org.springframework.messaging.support.MessageHeaderAccessor
import org.springframework.scheduling.TaskScheduler
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker
import org.springframework.web.socket.config.annotation.StompEndpointRegistry
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer
import java.util.UUID


@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfig(
    val nodeService: NodeService,
    val serverRepository: RunningServerRepository,
    val sessionService: ActiveSessionService,
    val credentialService: CredentialService
) : WebSocketMessageBrokerConfigurer {

    @Bean
    fun stompHeartbeatScheduler(): TaskScheduler {
        val scheduler: ThreadPoolTaskScheduler = ThreadPoolTaskScheduler()

        scheduler.poolSize = 1
        scheduler.setThreadNamePrefix("stomp-heartbeat-")

        return scheduler
    }

    override fun configureMessageBroker(config: MessageBrokerRegistry) {
        config.enableSimpleBroker("/topic")
            .setHeartbeatValue(longArrayOf(10_000, 10_000))
            .setTaskScheduler(stompHeartbeatScheduler())
        config.setApplicationDestinationPrefixes("/app")
    }

    override fun registerStompEndpoints(registry: StompEndpointRegistry) {
        registry.addEndpoint("/socket")
    }


    override fun configureClientInboundChannel(registration: ChannelRegistration) {
        registration.interceptors(object : ChannelInterceptor {
            override fun preSend(message: Message<*>, channel: MessageChannel): Message<*> {
                val accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor::class.java)

                when (accessor?.command) {
                    StompCommand.CONNECT -> {
                        val authHeader = accessor.getFirstNativeHeader("Authorization")
                        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                            throw MessageDeliveryException("Missing or invalid Authorization header")
                        }

                        val token = authHeader.removePrefix("Bearer ").trim()

                        if (!credentialService.isKeyValid(token))
                            throw MessageDeliveryException("Invalid API key")

                        if (token.startsWith("node_") || token.startsWith("user_")) {
                            val nodeUuid: String = credentialService.findPermanentByKey(token)?.identifier!!

                            val node: StreamlineNode = nodeService.getByUuid(nodeUuid)
                                ?: throw MessageDeliveryException("Key valid, no node found")

                            if (sessionService.getSession(node.uuid) != null) {
                                throw MessageDeliveryException("This node is already connected")
                            }

                            sessionService.activeSessions.add(ActiveBackendSession(
                                ActiveBackendSession.SessionType.NODE,
                                accessor.sessionId.toString(),
                                node.uuid)
                            )

                            accessor.user = UsernamePasswordAuthenticationToken(
                                node, null,
                                listOf(SimpleGrantedAuthority("ROLE_API_USER"))
                            )

                        } else if (token.startsWith("server_")) {
                            val serverUuid: String = credentialService.findTemporaryByKey(token)?.identifier!!

                            val server: StreamlineServer =
                                serverRepository.runningServers.firstOrNull() { server -> server.uuid == serverUuid }
                                    ?: throw MessageDeliveryException("Server not found")

                            val session: ActiveBackendSession = ActiveBackendSession(
                                ActiveBackendSession.SessionType.SERVER,
                                accessor.sessionId.toString(),
                                server.uuid)

                            session.associatedServerUuid = server.uuid

                            sessionService.activeSessions.add(session)

                            accessor.user = UsernamePasswordAuthenticationToken(
                                server, null,
                                listOf(SimpleGrantedAuthority("ROLE_API_USER"))
                            )


                        } else {
                            throw MessageDeliveryException("Invalid API token")

                        }

                    }

                    StompCommand.DISCONNECT -> {
                        val sessionId = accessor.sessionId
                        if (sessionId != null) sessionService.killSession(sessionId)
                    }



                    else -> {}
                }

                return message
            }
        })
    }



}

