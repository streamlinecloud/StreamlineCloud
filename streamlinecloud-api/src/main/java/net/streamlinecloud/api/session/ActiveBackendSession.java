package net.streamlinecloud.api.session;

import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * A session associated with a node, server or user that is currently connected to the backend
 */
@Getter @Setter
@RequiredArgsConstructor
public class ActiveBackendSession {

    /**
     * The type of the session.
     * Node-Sessions have full privileges, User-Sessions need permissions
     * and Server-Sessions have full Read-Rights but can only update the
     * server associated to the session
     */
    @NonNull
    SessionType type;

    /**
     * The id of the socket session
     */
    @NonNull
    String socketSessionId;

    /**
     * The object attached to the session could be a node or a user.
     * Node ids start with "node_" and user ids with "user_".
     */
    @NonNull
    String childId;

    /**
     * The templates that can be provided by the node.
     */
    List<String> templates = new ArrayList<>();

    /**
     * All online servers. Includes the starting servers.
     */
    List<String> onlineServers = new ArrayList<>();

    /**
     * The last time the node sent a heartbeat to the server.
     */
    long lastHeartbeat = System.currentTimeMillis();

    /**
     * ONLY FOR SERVER-SESSIONS!
     * The uuid of the associated StreamlineServer.
     */
    String associatedServerUuid;

    /**
     * ONLY FOR USER-SESSIONS!
     * A list of endpoints.
     */
    List<String> permissions = new ArrayList<>();

    public enum SessionType {
        NODE,
        SERVER,
        USER
    }


}
