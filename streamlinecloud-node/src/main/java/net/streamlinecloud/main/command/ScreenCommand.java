package net.streamlinecloud.main.command;

import net.streamlinecloud.main.core.server.RunningServer;
import net.streamlinecloud.main.core.server.RunningServerManager;
import net.streamlinecloud.main.terminal.command.StreamlineCommand;
import net.streamlinecloud.main.terminal.command.StreamlineCommandTree;
import net.streamlinecloud.main.terminal.command.StreamlineSubcommand;
import net.streamlinecloud.main.utils.Cache;

public class ScreenCommand extends StreamlineCommand {

    public ScreenCommand() {
        super(
                "screen", "Open the console of a server running on this node",
                new StreamlineCommandTree()
                        .add(
                                new StreamlineSubcommand("open %name", (vars, logger) -> {
                                    RunningServer server = RunningServerManager.getInstance().getServerByFullName(vars.get("name").toString());

                                    logger.info("Opening screen of " + server.getStreamlineServer().getName());

                                    if (server.isOutput()) {
                                        server.disableScreen();
                                    } else {
                                        if (Cache.i().getCurrentScreenServerName() != null)
                                            RunningServerManager.getInstance().getServerByFullName(Cache.i().getCurrentScreenServerName()).disableScreen();
                                        server.enableScreen();
                                    }
                                })
                        ).addCompleter("open %name", () ->
                                RunningServerManager.getInstance().getRunningServers().stream().map(server -> server.getStreamlineServer().getName()).toList()
                        ).add(new StreamlineSubcommand("close", ((variables, logger) -> {
                            RunningServerManager.getInstance().getServerByFullName(Cache.i().getCurrentScreenServerName()).disableScreen();
                        })))
        );
        addCompleter();
        setDefaultSubCommand("help");
    }

}
