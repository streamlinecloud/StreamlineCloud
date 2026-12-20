package net.streamlinecloud.backend.service

import net.streamlinecloud.backend.entity.Credential
import net.streamlinecloud.backend.repository.CredentialRepository
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlin.jvm.optionals.getOrNull

/*
 * Responsible for managing all credentials / api keys.
 * User-Credentials and Node-Credentials are stored permanently in the database.
 * Credentials for Server-Sessions are cached temporary.
 */
@Service
class CredentialService(
    private val credentialRepository: CredentialRepository,
) {

    var temporaryCredentials: MutableList<Credential> = mutableListOf()

    fun findPermanentByKey(key: String): Credential? =
        credentialRepository.findByKey(key.hash())

    fun findPermanentByIdentifier(identifier: String): Credential? =
        credentialRepository.findByIdentifier(identifier)

    fun findTemporaryByKey(key: String): Credential? =
        temporaryCredentials.stream().filter { credential -> credential.key == key}.findFirst().getOrNull()

    fun findTemporaryByIdentifier(identifier: String): Credential? =
        temporaryCredentials.stream().filter { credential -> credential.identifier == identifier}.findFirst().getOrNull()

    fun isKeyValid(key: String): Boolean {
        if (findTemporaryByKey(key) != null) return true
        if (findPermanentByKey(key) != null) return true
        return false
    }

    private fun register(prefix: String, permanent: Boolean, identifier: String): Credential {
        val credential = Credential(
            identifier,
            prefix + "_" + generateApiKey(48)
        )

        if (permanent) {
            val hashedCredential = Credential(credential.identifier, credential.key.hash())
            credentialRepository.save(hashedCredential)
        } else {
            temporaryCredentials.add(credential)
        }

        return credential
    }

    fun registerNode(identifier: String): Credential =
        register("node", true, identifier)

    fun registerServer(identifier: String): Credential =
        register("server", false, identifier)

    fun registerUser(identifier: String): Credential =
        register("user", true, identifier)


    fun String.hash(): String {
        return MessageDigest
            .getInstance("SHA-256")
            .digest(this.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    fun generateApiKey(length: Int = 32): String {
        val random = SecureRandom()
        val bytes = ByteArray(length)
        random.nextBytes(bytes)

        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(bytes)
    }



}