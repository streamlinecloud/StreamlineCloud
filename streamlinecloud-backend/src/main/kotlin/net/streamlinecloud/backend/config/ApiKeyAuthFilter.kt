package net.streamlinecloud.backend.config

import io.swagger.v3.core.util.Json
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import net.streamlinecloud.api.node.StreamlineNode
import net.streamlinecloud.api.server.StreamlineServer
import net.streamlinecloud.backend.repository.RunningServerRepository
import net.streamlinecloud.backend.service.ActiveSessionService
import net.streamlinecloud.backend.service.CredentialService
import net.streamlinecloud.backend.service.NodeService
import org.springframework.http.HttpHeaders
import org.springframework.messaging.MessageDeliveryException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.util.AntPathMatcher
import org.springframework.web.filter.OncePerRequestFilter

@Component
class ApiKeyAuthFilter(
    val nodeService: NodeService,
    val credentialService: CredentialService,
    val serverRepository: RunningServerRepository,
) : OncePerRequestFilter() {

    val publicPaths = listOf(
        "/session/setup-autoconfigure",
        "/swagger-ui/**",
        "/v3/api-docs/**",
        "/public/**",
        "/socket/**"
    )

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val path = request.requestURI
        return publicPaths.any { AntPathMatcher().match(it, path) }
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val authHeader = request.getHeader(HttpHeaders.AUTHORIZATION)

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED)
            return
        }

        val token = authHeader.removePrefix("Bearer ").trim()

        if (!credentialService.isKeyValid(token)) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED)
            return
        }

        if (token.startsWith("node_") || token.startsWith("user_")) {
            val uuid: String? = credentialService.findPermanentByKey(token)?.identifier
            if (uuid == null) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED)
                return
            }

            val node: StreamlineNode? = nodeService.getByUuid(uuid)
            if (node == null) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED)
                return
            }

            val auth = UsernamePasswordAuthenticationToken(
                node, null,
                listOf(SimpleGrantedAuthority("ROLE_API_USER"))
            )
            SecurityContextHolder.getContext().authentication = auth

        } else if (token.startsWith("server_")) {

            val uuid: String? = credentialService.findTemporaryByKey(token)?.identifier
            if (uuid == null) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED)
                return
            }

            val server: StreamlineServer? =
                serverRepository.runningServers.firstOrNull() { server -> server.uuid == uuid }
            if (server == null) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED)
                return
            }

            val auth = UsernamePasswordAuthenticationToken(
                server.uuid, null,
                listOf(SimpleGrantedAuthority("ROLE_API_USER"))
            )
            SecurityContextHolder.getContext().authentication = auth

        }

        filterChain.doFilter(request, response)
    }
}