package net.streamlinecloud.backend.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import net.streamlinecloud.api.node.StreamlineNode
import net.streamlinecloud.api.server.StreamlineServer
import net.streamlinecloud.api.session.ActiveBackendSession
import net.streamlinecloud.backend.entity.Credential
import net.streamlinecloud.backend.repository.NodeRepository
import net.streamlinecloud.backend.repository.RunningServerRepository
import net.streamlinecloud.backend.service.ActiveSessionService
import net.streamlinecloud.backend.service.CredentialService
import net.streamlinecloud.backend.service.NodeService
import net.streamlinecloud.backend.util.HumanReadableIdGenerator
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/*
 * Responsible for the current session (and its node if present)
 */

@RestController
@RequestMapping("/session")
class SessionController(
    val nodeRepository: NodeRepository,
    val nodeService: NodeService,
    val credentialService: CredentialService,
    val serverRepository: RunningServerRepository,
    val sessionService: ActiveSessionService,
    val idGenerator: HumanReadableIdGenerator = HumanReadableIdGenerator()
) {

    @Operation(summary = "Generates a session with administration privileges", description = "Can only be executed once and if no other session exists")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "Initial session created"),
        ApiResponse(responseCode = "403", description = "Forbidden, a session already exists")
    )
    @GetMapping("/setup-autoconfigure")
    fun register(): ResponseEntity<Credential> {

        if (!nodeRepository.findAll().toList().isEmpty())
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        return ResponseEntity.ok(
            nodeService.register(idGenerator.next(), isWorker = true, isAdmin = true)
        )

    }

    @Operation(summary = "Provides the principal of the current session.")
    @GetMapping("/principal")
    fun info(authentication: Authentication): ResponseEntity<out Any> {
        if (authentication.principal is StreamlineNode) {
            val node: StreamlineNode = authentication.principal as StreamlineNode

            if (sessionService.getSession(node.uuid) != null)
                return ResponseEntity.status(HttpStatus.CONFLICT).build();

            return ResponseEntity.status(HttpStatus.OK).body(node);

        } else {
            val serverUuid: String = authentication.principal as String

            if (sessionService.getSession(serverUuid) != null)
                return ResponseEntity.status(HttpStatus.CONFLICT).build();

            return ResponseEntity.status(HttpStatus.OK).body(serverRepository.runningServers.firstOrNull { server -> server.uuid == serverUuid })

        }

    }

    @Operation(summary = "Provides information related to the current session")
    @GetMapping("/active-session-info")
    fun activeSessionInfo(authentication: Authentication): ResponseEntity<ActiveBackendSession>? {
        if (authentication.principal is StreamlineNode) {
            val node: StreamlineNode = authentication.principal as StreamlineNode

            return ResponseEntity.status(HttpStatus.OK).body(sessionService.getSession(node.uuid))

        } else {
            return ResponseEntity.status(HttpStatus.OK).body(sessionService.getSession(authentication.principal.toString()))

        }

    }

    @PutMapping("/templates")
    fun templates(
        authentication: Authentication,
        @RequestBody templates: List<String>
    ): ResponseEntity<Void> {
        val node: StreamlineNode = authentication.principal as StreamlineNode
        sessionService.setTemplates(node.uuid, templates)
        return ResponseEntity.ok().build();
    }

    @PutMapping("/servers")
    fun servers(
        authentication: Authentication,
        @RequestBody servers: List<String>
    ): ResponseEntity<Void> {
        val node: StreamlineNode = authentication.principal as StreamlineNode
        sessionService.setServers(node.uuid, servers)
        return ResponseEntity.ok().build();
    }

    @Operation(description = "Generate a session for a server", responses = [
        ApiResponse(description = "Session created successfully", responseCode = "200"),
        ApiResponse(description = "Server does not exist", responseCode = "404"),
        ApiResponse(description = "Session for server already created", responseCode = "409")])
    @PutMapping("/server-session/{serverUuid}")
    fun serverSession(
        @PathVariable serverUuid: String
    ): ResponseEntity<Credential> {

        val server: StreamlineServer? =
            serverRepository.runningServers.firstOrNull() { server -> server.uuid == serverUuid }
        if (server == null)
            return ResponseEntity.notFound().build()

        if (credentialService.findTemporaryByIdentifier(server.uuid) != null)
            return ResponseEntity.status(HttpStatus.CONFLICT).build()

        return ResponseEntity.status(HttpStatus.OK).body(credentialService.registerServer(server.uuid))

    }

}