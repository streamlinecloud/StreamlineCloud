package net.streamlinecloud.backend.service

import net.streamlinecloud.api.group.StreamlineGroup
import net.streamlinecloud.api.node.StreamlineNode
import net.streamlinecloud.backend.entity.Credential
import net.streamlinecloud.backend.repository.CredentialRepository
import net.streamlinecloud.backend.repository.GroupRepository
import net.streamlinecloud.backend.repository.NodeRepository
import org.hibernate.Session
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Optional
import java.util.UUID

@Service
class NodeService(
    val nodeRepository: NodeRepository,
    val credentialService: CredentialService,
    val sessionService: ActiveSessionService,
    val groupRepository: GroupRepository
) {

    fun getAll(): List<StreamlineNode> = nodeRepository.findAll();

    fun getAllWithOnlineInf(): List<StreamlineNode> {
        val nodes: List<StreamlineNode> = nodeRepository.findAll();
        nodes.forEach { node -> node.status = if (isOnline(node)) "ONLINE" else "OFFLINE"}
        return nodes
    }

    fun isOnline(node: StreamlineNode) = sessionService.getSession(node.uuid) != null

    fun getByUuid(uuid: String): StreamlineNode? {
        return nodeRepository.findByUuid(uuid);
    }

    fun register(displayName: String, isWorker: Boolean, isAdmin: Boolean): Credential {
        val uuid = UUID.randomUUID().toString()

        nodeRepository.save(
            StreamlineNode(
                uuid,
                displayName,
                isWorker,
                isAdmin,
                ""
            )
        )

        val credential: Credential = if (isWorker) credentialService.registerNode(uuid)
        else credentialService.registerUser(uuid)

        return credential
    }

    /**
     * @return All node(s) that can start a server of the specified group based on the templates.
     */
    fun findSuitableNodesForGroup(groupName: String): List<StreamlineNode> {
        val suitableNodes: MutableList<StreamlineNode> = ArrayList()

        for (node in getAll()) {
            var add = true
            val templates = sessionService.getSession(node.uuid)?.templates?.toList()

            if (templates.isNullOrEmpty()) continue
            for (template in groupRepository.findByName(groupName).templates)
                templates.contains(template).let { if (!it) add = false }
            if (add) suitableNodes.add(node)
        }

        return suitableNodes
    }

}