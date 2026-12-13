package net.streamlinecloud.main.core.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import net.streamlinecloud.api.exception.SoftwareNotInstalledException;
import net.streamlinecloud.api.group.StreamlineGroup;
import net.streamlinecloud.api.rest.RconData;
import net.streamlinecloud.api.exception.TooManyAttemptsException;
import net.streamlinecloud.api.extension.event.server.*;
import net.streamlinecloud.api.packet.StaticServerDataPacket;
import net.streamlinecloud.api.server.ServerRuntime;
import net.streamlinecloud.api.server.ServerState;
import net.streamlinecloud.api.server.StreamlineServer;
import net.streamlinecloud.api.server.StreamlineServerSerializer;
import net.streamlinecloud.api.socket.SocketMessage;
import net.streamlinecloud.api.terminal.ReplacePaket;
import net.streamlinecloud.main.CloudMain;
import net.streamlinecloud.main.StreamlineCloud;
import net.streamlinecloud.main.backend.LoadBalancer;
import net.streamlinecloud.main.core.software.SoftwareManager;
import net.streamlinecloud.main.terminal.NodeLogger;
import net.streamlinecloud.main.utils.Cache;
import net.streamlinecloud.main.utils.Utils;
import lombok.Getter;
import lombok.Setter;
import org.apache.commons.io.FileUtils;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

import static net.streamlinecloud.main.extension.ExtensionManager.eventManager;

@Getter @Setter
@RequiredArgsConstructor
public class RunningServer {

    @NonNull
    String uuid;

    long startupTime = Calendar.getInstance().getTimeInMillis();
    List<String> logs = new ArrayList<>();
    Thread thread;
    Process process;
    List<String> commandQueue = new ArrayList<>();
    final String address = "localhost";
    File serverFolder;
    String startedBy;

    List<String> customTemplates = new ArrayList<>();

    boolean output = false;
    boolean staticServer = false;
    boolean isRestarting = false;

    public void start(File javaExec) throws Exception {

        /*
        TODO: Auto-Restart
        if (getGroupDirect().getAutoRestartMinutes() != -1)
            setStopTime(System.currentTimeMillis() + getGroupDirect().getAutoRestartMinutes() * 60 * 1000L);

         */

        if (getGroupDirect().getSoftwareName() == null) {
            StreamlineCloud.log("The group " + getStreamlineServer().getGroup() + " does not have a software defined.");
            return;

        }

        if (getGroupDirect().getSoftwareName().equals("default")) getGroupDirect().setSoftwareName(Cache.i().getConfig().getDefaultSoftwareName());

        if (SoftwareManager.getInstance().getSoftware(getGroupDirect().getSoftwareName()) == null) {
            throw new SoftwareNotInstalledException("The software " + getGroupDirect().getSoftwareName() + " is not installed");
        }

        setStaticServer(getGroupDirect().isStaticGroup());
        getStreamlineServer().setServerState(ServerState.STARTING);
        //TODO: setPort(getFreePort());

        if (!isStaticServer()) {

            StreamlineCloud.log("sc.server.starting", new ReplacePaket[]{
                    new ReplacePaket("%1", getStreamlineServer().getName() + "-" + getUuid()),
                    new ReplacePaket("%2", "temp/" + getStreamlineServer().getName())
            });
        } else {

            StreamlineCloud.log("sc.server.starting", new ReplacePaket[]{
                    new ReplacePaket("%1", getStreamlineServer().getName()),
                    new ReplacePaket("%2", "static/" + getUuid())
            });
        }

        Gson gson = new GsonBuilder()
                .registerTypeAdapter(RunningServer.class, new StreamlineServerSerializer())
                .create();

        //Cache.i().getServerSocket().sendUpdate(this);

        File file;
        StreamlineGroup group = getGroupDirect();
        ServerStartEvent serverStartEvent = eventManager.callEvent(new ServerStartEvent(
                getStreamlineServer().getName(),
                getUuid(),
                getStreamlineServer().getGroup(),
                getStreamlineServer().getServerState(),
                isStaticServer(),
                getStreamlineServer().getPort()));

        if (serverStartEvent.isCancelled()) return;

        file = isStaticServer() ? new File(Cache.i().homeFile + "/static/" + getStreamlineServer().getName()) : new File(Cache.i().homeFile + "/temp/" + getStreamlineServer().getName() + "-" + getUuid());
        Utils.runMkdir(file.mkdirs());

        serverFolder = file;

        //Eula
        try {
            File eula = new File(file.getAbsolutePath() + "/eula.txt");
            if (!eula.exists()) Files.createFile(eula.toPath());
            Files.writeString(eula.toPath(), "eula=true");
        } catch (IOException e) {
            StreamlineCloud.getLogger().error(e.getMessage());
        }

        //Copy Templates
        List<String> t = new ArrayList<>();
        StreamlineGroup g = StreamlineCloud.getGroupManager().getGroup(getStreamlineServer().getGroup());

        assert g != null;
        customTemplates.addAll(g.getTemplates());

        t.add(Cache.i().homeFile.getPath() + "/templates/default/" + getStreamlineServer().getRuntime().toString().toLowerCase());
        for (String s : customTemplates) t.add(Cache.i().homeFile.getPath() + "/templates/" + s);
        t.add(Cache.i().homeFile.getPath() + "/data/software/" + SoftwareManager.getInstance().getSoftware(getGroupDirect().getSoftwareName()).getFolder());
        Utils.copyFolder(t, file.getPath());

        File propertiesFile = new File(file.getAbsolutePath() + "/server.properties");
        Properties properties = new Properties();

        if (propertiesFile.exists()) properties.load(Files.newBufferedReader(Path.of(propertiesFile.toURI())));
        else Utils.runMkdir(propertiesFile.createNewFile());
        String rconpw = StreamlineCloud.generateApiKey();
        Cache.i().getRconDetails().put(getStreamlineServer().getRconUuid(), new RconData(getStreamlineServer().getIp(), getStreamlineServer().getPort() + 1, rconpw));

        properties.setProperty("server-port", String.valueOf(getStreamlineServer().getPort()));
        properties.setProperty("online-mode", String.valueOf(false));
        properties.setProperty("enforce-secure-profile", String.valueOf(false));
        properties.setProperty("enable-rcon", "true");
        properties.setProperty("rcon.port", String.valueOf(getStreamlineServer().getPort() + 1));
        properties.setProperty("rcon.password", rconpw);

        properties.store(Files.newBufferedWriter(Path.of(propertiesFile.toURI())), null);

        Cache.i().rconDetails.put(getStreamlineServer().getRconUuid(), new RconData(getStreamlineServer().getIp(), getStreamlineServer().getPort() + 1, rconpw));

        //Template From Resources
        if (getStreamlineServer().getRuntime().equals(ServerRuntime.SERVER)) {

            File paperYml = new File(file.getAbsolutePath() + "/paper.yml");
            File paperGlobalYml = new File(file.getAbsolutePath() + "/paper/config/paper-global.yml");

            Utils.copyResources(Utils.getResourceFile("spigot/spigot.yml", "yml"), new File(file.getAbsolutePath() + "/spigot.yml"));
            Utils.copyResources(Utils.getResourceFile("paper/paper.yml", "yml"), paperYml);

            boolean success = new File(file.getAbsolutePath() + "/paper/config").mkdirs();
            if (!success) StreamlineCloud.log("Could not create paper config folder. If this is a static server you can ignore this message.");
            Utils.copyResources(Utils.getResourceFile("paper/config/paper-global.yml", "yml"), paperGlobalYml);

            Utils.replaceFileVariable(paperYml, "velocity_secret", Utils.getVelocitySecret());
            Utils.replaceFileVariable(paperGlobalYml, "velocity_secret", Utils.getVelocitySecret());

        } else {
            Utils.copyResources(Utils.getResourceFile("bungee/config.yml", "yml"), new File(file.getAbsolutePath() + "/config.yml"));
        }

        File velocityFile = new File(file.getAbsolutePath() + "/velocity.toml");

        if (velocityFile.exists()) {
            String content = new String(Files.readAllBytes(velocityFile.toPath()));
            content = content.replace("%port", getStreamlineServer().getPort() + "");
            Files.write(velocityFile.toPath(), content.getBytes());
        }

        File f = new File(file.getPath() + "/.apikey");
        System.out.println(f.getAbsolutePath());

        if (f.exists()) {
            FileUtils.forceDelete(f);
        }

        Files.createFile(f.toPath());
        FileUtils.writeStringToFile(f, Cache.i().getApiKey() + ",_," + Cache.i().getGson().toJson(new StaticServerDataPacket(getStreamlineServer().getName(), getStreamlineServer().getPort(), getStreamlineServer().getIp(), getStreamlineServer().getGroup(), getUuid(), -1)), Charset.defaultCharset());

        if (!new File(file.getPath() + "/server.jar").exists()) {

            StreamlineCloud.log("sc.server.jarNotFound", new ReplacePaket[]{
                    new ReplacePaket("%0", getStreamlineServer().getName()),
                    new ReplacePaket("%1", getStreamlineServer().getGroup()),
            });

            Cache.i().getDataCache().add("blacklistGroup:" + getStreamlineServer().getGroup());

            kill();
            return;
        }

        if (!deployPlugin()) {
            StreamlineCloud.getLogger().error("Failed to deploy plugin: " + file.getAbsolutePath());
            return;
        }

        ScheduledExecutorService scheduler1 = Executors.newScheduledThreadPool(1);
        File finalFile = file;
        Runnable runnable = () -> {

            Thread jarThread = new Thread(() -> {
                try {
                    ProcessBuilder processBuilder = new ProcessBuilder(
                        javaExec.getAbsolutePath(), 
                        "-jar", 
                        "-Xms" + getGroupDirect().getMinimumHeap() + "m",
                        "-Xmx" + getGroupDirect().getMaximumHeap() + "m", 
                        finalFile + "/server.jar", 
                        "nogui"
                    );
                    
                    
                    processBuilder.redirectErrorStream(true); // Combine stderr and stdout
                    processBuilder.directory(finalFile);
                    Process process = processBuilder.start();
                    this.process = process;

                    BufferedReader inputReader = new BufferedReader(new InputStreamReader(process.getInputStream()));
                    ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

                    // Command scheduler
                    scheduler.scheduleAtFixedRate(() -> {
                        if (!commandQueue.isEmpty()) {
                            String command = commandQueue.remove(0);
                            OutgoingServerMessageEvent outgoingEvent = eventManager.callEvent(
                                    new OutgoingServerMessageEvent(getStreamlineServer().getName(), getUuid(), getStreamlineServer().getGroup(), getStreamlineServer().getServerState(), isStaticServer(), getStreamlineServer().getPort(), command)
                            );
                            if (!outgoingEvent.isCancelled()) {
                                executeCommand(command, process.getOutputStream());
                            }
                        }
                    }, 500, 500, TimeUnit.MILLISECONDS);

                    String line;
                    try {
                        while (!getStreamlineServer().getServerState().equals(ServerState.STOPPING)) {
                            if (!getProcess().isAlive()) {
                                delete();
                                return;
                            }

                            if ((line = inputReader.readLine()) != null) {
                                addLog(line);
                                if (output) {
                                    IncommingServerMessageEvent incomingEvent = eventManager.callEvent(
                                            new IncommingServerMessageEvent(getStreamlineServer().getName(), getUuid(), getStreamlineServer().getGroup(), getStreamlineServer().getServerState(), isStaticServer(), getStreamlineServer().getPort(), line)
                                    );
                                    if (!incomingEvent.isCancelled()) {
                                        StreamlineCloud.log(getStreamlineServer().getName() + " " + line);
                                    }
                                }
                            }
                        }
                    } catch (IOException ignored) {
                        return;
                    }

                    process.waitFor();

                } catch (Exception e) {
                    if (!getStreamlineServer().getServerState().equals(ServerState.STOPPING)) NodeLogger.printError("Failed to start server", e);
                } finally {
                    task();
                }
            });

            jarThread.start();
            thread = jarThread;
            scheduler1.shutdown();

        };

        scheduler1.scheduleWithFixedDelay(runnable, 3, 3, TimeUnit.SECONDS);

    }

    public boolean deployPlugin() {
        String pluginFileName = "streamlinecloud-mc";
        try {
            File file;
            if (isStaticServer()) file = new File(Cache.i().homeFile + "/static/" + getStreamlineServer().getName() + "/plugins");
            else file = new File(Cache.i().homeFile + "/temp/" + getStreamlineServer().getName() + "-" + getUuid() + "/plugins");
            if (new File(file + "/streamlinecloud-mc.jar").exists()) return true;
            file.mkdirs();
            Files.copy(Objects.requireNonNull(Utils.getResourceFile(pluginFileName, "")).toPath(), Path.of(file + "/streamlinecloud-mc.jar"));
        } catch (IOException e) {
            StreamlineCloud.getLogger().error(e.getMessage());
            return false;
        } catch (NullPointerException e) {
            StreamlineCloud.getLogger().error("We could not find the StreamlineCloudMC plugin");
            return false;
        }
        return true;
    }

    public StreamlineServer getStreamlineServer() {
        return RunningServerManager.getInstance().getStreamlineServerByUuid(uuid);
    }

    public void setOnline() {

        String lb = null;

        for (LoadBalancer loadBalancer : Cache.i().getConfig().getNetwork().getLoadBalancers()) {
            if (loadBalancer.getGroup().equals(getStreamlineServer().getGroup())) {
                loadBalancer.registerServer(this);
                lb = loadBalancer.getName();
            }
        }

        if (RunningServerManager.getInstance().getRestartingServers().containsKey(this)) {
            RunningServer oldServer = RunningServerManager.getInstance().getRestartingServers().get(this);
            //Cache.i().getServerSocket().sendTo(oldServer, new SocketMessage(SocketMessage.SocketMessageType.MOVE_SERVER, getUuid()));

            StreamlineCloud.log(getStreamlineServer().getName() + " restarted");
            return;
        }

        SoftwareManager.getInstance().copyCache(getGroupDirect().getSoftwareName(), this);

        if (lb == null) StreamlineCloud.log("sc.server.online", new ReplacePaket[]{new ReplacePaket("%1", getStreamlineServer().getName())});
        else StreamlineCloud.log("sc.server.online.withLB", new ReplacePaket[]{new ReplacePaket("%1", getStreamlineServer().getName()), new ReplacePaket("%2", lb)});
    }

    private int getFreePort()   {

        int attempts = 0;
        int port = -1;

        while (attempts < 10) {
            port = StreamlineCloud.generateUniquePort();
            if (StreamlineCloud.isPortAvailable(port)) return port;
            attempts++;
        }
        StreamlineCloud.getLogger().error("Failed to find a free port after " + attempts + " attempts. Using port: " + port);
        throw new TooManyAttemptsException(attempts, this.getClass());
    }

    public void addCommand(String command) {
        commandQueue.add(command);
    }

    public void task() {
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

        Runnable aufgabe = () -> {

            if (!Utils.isProcessRunning(getProcess()) && !getStreamlineServer().getServerState().equals(ServerState.ONLINE)) {
                kill();
                scheduler.shutdown();
            }
        };
        scheduler.scheduleWithFixedDelay(aufgabe, 3, 3, TimeUnit.SECONDS);
    }

    private void delete() {

        //TODO: Cache.i().serverSocket.sendUpdate(this);

        for (LoadBalancer loadBalancer : Cache.i().getConfig().getNetwork().getLoadBalancers()) {
            loadBalancer.getServers().stream().filter(server -> server.getUuid().equals(getUuid())).findFirst().ifPresent(server -> loadBalancer.getServers().remove(server));
        }

        RunningServerManager.getInstance().getRunningServers().remove(this);
        StreamlineCloud.log("sc.server.deleted", new ReplacePaket[]{new ReplacePaket("%1", getStreamlineServer().getName())});
    }

    public void restart() {
        /*
        if (isStaticServer()) {
            StreamlineCloud.log("The restart feature is not compatible with static servers.");
            return;
        }

        if (isRestarting) return;
        setRestarting(true);

        RunningServerManager serverManager = RunningServerManager.getInstance();
        RunningServer newServer = new RunningServer(getStreamlineServer().getName(), getStreamlineServer().getRuntime(), "Server restart feature");
        newServer.setGroup(getStreamlineServer().getGroup());
        serverManager.restartingServers.put(newServer, this);
        serverManager.getServersWaitingForStart().add(newServer);

        StreamlineCloud.log("Restarting " + getStreamlineServer().getName());
         */
    }

    public void kill() {

        getStreamlineServer().setServerState(ServerState.STOPPING);

        if (thread != null) thread.interrupt();

        if (isOutput()) disableScreen();

        if (process != null) {
            process.destroyForcibly();
        }
        delete();
    }

    public void stop() {
        addCommand("stop");
    }

    public void enableScreen() {
        for (String log : getLogs()) {
            StreamlineCloud.log(log);
        }
        setOutput(true);
        CloudMain.getInstance().getTerminal().getRunner().setScreenIndicator(getStreamlineServer().getName());
        Cache.i().setCurrentScreenServerName(getStreamlineServer().getName());
        StreamlineCloud.log("sc.server.screen.enabled", new ReplacePaket[]{new ReplacePaket("%1", getStreamlineServer().getName())});
    }

    public void send(SocketMessage message) {
        //Cache.i().getServerSocket().sendTo(this, message);
    }

    public void disableScreen() {
        if (!isOutput()) return;
        setOutput(false);
        CloudMain.getInstance().getTerminal().getRunner().setScreenIndicator("");
        Cache.i().setCurrentScreenServerName(null);
        StreamlineCloud.log("sc.server.screen.disabled", new ReplacePaket[]{new ReplacePaket("%1", getStreamlineServer().getName())});
    }

    public StreamlineGroup getGroupDirect() {
        return StreamlineCloud.getGroupManager().getGroup(getStreamlineServer().getGroup());
    }

    private void executeCommand(String command, OutputStream outputStream) {
        try {

            outputStream.write((command + System.lineSeparator()).getBytes());
            outputStream.flush();

        } catch (IOException e) {
            StreamlineCloud.log("Error executing command: " + e.getMessage());
        }
    }

    private void addLog(String str) {

        if (logs.size() > 300) {
            logs.removeFirst();
        }
        logs.add(str);

    }

}
