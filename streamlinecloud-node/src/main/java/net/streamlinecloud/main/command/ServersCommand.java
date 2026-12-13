package net.streamlinecloud.main.command;

import com.google.gson.Gson;
import net.streamlinecloud.api.group.StreamlineGroup;
import net.streamlinecloud.api.server.ServerRuntime;
import net.streamlinecloud.api.server.StreamlineServer;
import net.streamlinecloud.api.terminal.ReplacePaket;
import net.streamlinecloud.main.StreamlineCloud;
import net.streamlinecloud.main.core.group.CloudGroup;
import net.streamlinecloud.main.core.server.RunningServer;
import net.streamlinecloud.main.core.server.RunningServerManager;
import net.streamlinecloud.main.terminal.api.CloudCommand;
import net.streamlinecloud.main.terminal.command.StreamlineCommand;
import net.streamlinecloud.main.terminal.command.StreamlineCommandTree;
import net.streamlinecloud.main.terminal.command.StreamlineSubcommand;
import net.streamlinecloud.main.utils.Cache;
import net.streamlinecloud.main.utils.Utils;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ServersCommand extends StreamlineCommand {

    public ServersCommand() {
        super("servers", "Mange all servers", new StreamlineCommandTree()
                        .add(new StreamlineSubcommand("list", ((variables, logger) -> {
                            logger.info("Servers Running on this node:");

                            for (RunningServer server : RunningServerManager.getInstance().getRunningServers()) {
                                logger.info("- " + server.getStreamlineServer().getName());
                            }

                            logger.info("Servers Running on the current cluster:");
                            for (StreamlineServer server : StreamlineCloud.getServerManager().getServers()) {
                                logger.info("- " + server.getName() + " - " + server.getServerState());
                            }

                        })))
                );
        setDefaultSubCommand("list");
        setAliases(new String[]{"s"});
        addCompleter();
    }

    public void sendHelp() {
        StreamlineCloud.log("Unknown Subcommand");
        StreamlineCloud.log("-> servers help");
    }

    public void execute(String[] args) {

        /*

        if (args.length == 1) {  
            sendHelp();
            return;
        }

        String sub = args[1];

        switch (sub) {
            case "start":

                if (args.length == 3) {

                    StreamlineGroup group = StreamlineCloud.getGroupManager().getGroup(args[2]);

                    if (group == null) {
                        StreamlineCloud.log("The group " + args[2] + " doesn't exist. Starting a new server with the default template named " + args[2] + "...");

                        RunningServer server = new RunningServer(args[2], ServerRuntime.SERVER, "User (start command)");
                        File javaExec = new File(Cache.i().getConfig().getDefaultJavaPath());
                        try {
                            server.start(javaExec);
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                        return;
                    }

                    //TODO: Use the new server manager
                    //RunningServerManager.getInstance().startServerByGroup(group, "User (start command)");

                }  else {
                    StreamlineCloud.log("sc.command.server.start.enterName");
                }
                break;

            case "list":

                StreamlineCloud.log("Running servers:");
                for (RunningServer ser : RunningServerManager.getInstance().getRunningServers()) {
                    StreamlineCloud.log(ser.getName() + "-" + ser.getUuid() + " | " + ser.getServerState() + " - " + ser.getOnlinePlayers().size() + "/" + ser.getMaxOnlineCount() + " | PORT: " + ser.getPort() + " | GROUP: " + ser.getGroupDirect().getName());
                }

                break;

            default:
                List<RunningServer> servers = new ArrayList<>();

                if (servers != null) {

                    if (!(args.length >= 3)) {
                        StreamlineCloud.log("Please specify an action");
                        return;
                    }

                    String serverSub = args[2];

                    switch (serverSub) {
                        case "stop":
                            servers.forEach(RunningServer::stop);
                            break;

                            case "kill":

                                servers.forEach(server -> {
                                    server.disableScreen();
                                    server.kill();
                                });
                                break;

                        case "restart":
                            servers.forEach(RunningServer::restart);
                            break;

                        case "command":
                        case "cmd":
                        case "c":

                            if (args.length >= 4) {
                                servers.forEach(server -> {
                                    if (args.length >= 5) {

                                        StringBuilder sb = new StringBuilder();

                                        for (int i = 0; i <= args.length; i++) {

                                            if (i < 4) continue;

                                            sb.append(args[i - 1]).append(" ");
                                        }

                                        sb.deleteCharAt(sb.length() - 1);

                                        server.addCommand(sb.toString());
                                    }
                                });

                            } else {
                                StreamlineCloud.log("sc.command.servers.command.enterCommand");
                            }
                            break;
                    }

                } else {
                    StreamlineCloud.log("sc.command.servers.serverNotFound");
                }
                break;
        }

        if (args[1].equals("help")) {
            StreamlineCloud.log("Start:");
            StreamlineCloud.log("- servers start <groupName/name>");
            StreamlineCloud.log("Manage:");
            StreamlineCloud.log("- servers list");
            StreamlineCloud.log("- servers <name> stop");
            StreamlineCloud.log("- servers <name> kill");
            StreamlineCloud.log("- servers <name> restart");
        }

         */
    }


}
