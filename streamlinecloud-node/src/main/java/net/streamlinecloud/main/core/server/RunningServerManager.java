package net.streamlinecloud.main.core.server;

import com.google.gson.Gson;
import kotlin.Unit;
import lombok.Getter;
import net.streamlinecloud.api.server.ServerState;
import net.streamlinecloud.api.server.StreamlineServer;
import net.streamlinecloud.api.server.impl.StreamlineServerImpl;
import net.streamlinecloud.api.util.StreamlineState;
import net.streamlinecloud.main.CloudMain;
import net.streamlinecloud.main.StreamlineCloud;
import net.streamlinecloud.main.core.group.CloudGroup;
import net.streamlinecloud.main.utils.Cache;

import java.io.File;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Responsible for managing all servers running on the current node
 */
@Getter
public class RunningServerManager {

    List<RunningServer> runningServers = new ArrayList<>();
    List<RunningServer> serversWaitingForStart = new ArrayList<>();
    HashMap<RunningServer, RunningServer> restartingServers = new HashMap<>();

    @Getter
    private static RunningServerManager instance;

    boolean firstStartup = true;

    public RunningServerManager() {
        instance = this;

        if (Cache.i().isFirstLaunch()) return;
        task();
    }

    public void task() {

        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

        Runnable runnable = () -> {

            if (Cache.i().getStreamlineState().equals(StreamlineState.STOPPING)) return;

            try {

                //startServersIfNeeded();
                startNextServer();

                if (getServersWaitingForStart().isEmpty() && firstStartup) firstStartup = false;

                for (RunningServer server : new ArrayList<>(getRunningServers())) {

                    if (server.getStreamlineServer().getStopTime() == -1) continue;
                    if (System.currentTimeMillis() >= server.getStreamlineServer().getStopTime() && !server.isRestarting()) server.restart();

                }

                updateNodeServerList();

            } catch (Exception e) {
                e.printStackTrace();
            }

        };

        scheduler.scheduleAtFixedRate(runnable, 0, 3, TimeUnit.SECONDS);
    }

    public void updateNodeServerList() {
        StreamlineCloud.getHttpClient().runBlockingPut("/session/servers", new Gson().toJson(runningServers.stream().map(server -> server.getStreamlineServer().getName()).toList()));
    }

    public StreamlineServer getStreamlineServerByUuid(String uuid) throws NullPointerException {
        return StreamlineCloud.getServerManager().getServerByUuid(uuid);
    }


    public void startNextServer() {
        if (!getServersWaitingForStart().isEmpty()) {
            RunningServer server = getServersWaitingForStart().getFirst();

            for (String s : Cache.i().getDataCache()) {
                if (s.startsWith("blacklistGroup:") && s.endsWith(server.getStreamlineServer().getGroup())) return;
            }

            try {
                server.start(new File(server.getGroupDirect().getJavaExec().equals("%default") ? Cache.i().getConfig().getDefaultJavaPath() : server.getGroupDirect().getJavaExec()));
            } catch (Exception e) {
                StreamlineCloud.getLogger().error("Failed to start " + server.getStreamlineServer().getName() + ": " + e.getClass().getName() + ": " + e.getMessage());
                getServersWaitingForStart().remove(server);
                server.kill();

                StreamlineServer streamlineServer = getStreamlineServerByUuid(server.uuid);
                streamlineServer.setServerState(ServerState.START_REJECTED_BY_NODE);

                StreamlineCloud.getServerManager().update(streamlineServer);
            }

            getServersWaitingForStart().remove(server);
        }
    }

    /**
     * Register a StreamlineServer that should start on this node
     * @param server The server that should start
     */
    public void register(StreamlineServer server) {
        if (!server.getNodeUuid().equals(CloudMain.getInstance().getApiClient().getNode().getUuid())) {
            StreamlineCloud.getLogger().debug("Received server start call but this node is not responsible!");
            return;
        }

        RunningServer runningServer = new RunningServer(server.getUuid());
        serversWaitingForStart.add(runningServer);

    }

    /**
     * @param fullName The full name of the server (name + "-" + uuid)
     */
    public RunningServer getServerByFullName(String fullName) {
        return getRunningServers().stream().filter(server -> server.getStreamlineServer().getName().equals(fullName)).toList().getFirst();
    }

    /**
     * @param uuid The uuid of the wanted server
     * @return Returns the unique server with the same uuid
     */
    public RunningServer getServerByUuid(String uuid) {

        for (RunningServer ser : getRunningServers()) {
            if (ser.getUuid().equals(uuid) || (ser.getStreamlineServer().getName() + "-" + ser.getUuid()).equals(uuid)) {
                return ser;
            }
        }
        return null;
    }

    /**
     * Starts a new server of a group if needed to reach the minOnlineCount of the group
     * @param group The target group
     */
    private void startServersIfNeeded(CloudGroup group) {
        /*List<RunningServer> allServers = new ArrayList<>(CloudGroupManager.getInstance().getGroupOnlineServers(group));

        for (RunningServer s : RunningServerManager.getInstance().getServersWaitingForStart()) {
            if (s.getGroupDirect().equals(group)) {
                allServers.add(s);
            }
        }

        if (allServers.size() < group.getMinOnlineCount()) {
            startServerByGroup(group, "Autostart (based on group min online count)");
        }*/
    }

    public String starServer(StreamlineServer server, String startedBy) {
        /*RunningServer server = new RunningServer(cloudGroup.getName() + "-" + calculateServerNumber(cloudGroup), cloudGroup.getRuntime(), startedBy);
        server.setGroup(cloudGroup.getName());
        server.setCustomTemplates(templates);
        getServersWaitingForStart().add(server);
        return server.getUuid();*/
        return "";
    }

}
