package net.streamlinecloud.main.command;

import net.streamlinecloud.api.group.StreamlineGroup;
import net.streamlinecloud.api.server.ServerRuntime;
import net.streamlinecloud.api.software.StreamlineSoftware;
import net.streamlinecloud.main.StreamlineCloud;
import net.streamlinecloud.main.core.software.SoftwareCatalogItem;
import net.streamlinecloud.main.core.software.SoftwareConfig;
import net.streamlinecloud.main.core.software.SoftwareManager;
import net.streamlinecloud.main.terminal.command.StreamlineCommand;
import net.streamlinecloud.main.terminal.command.StreamlineCommandTree;
import net.streamlinecloud.main.terminal.command.StreamlineSubcommand;
import net.streamlinecloud.main.utils.Cache;
import org.apache.commons.io.FileUtils;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class SoftwareCommand extends StreamlineCommand {

    public SoftwareCommand() {
        super("software", "Manage server software", new StreamlineCommandTree()

                .add(new StreamlineSubcommand("list", (vars, logger) -> {
                    logger.info("Installed software:");
                    SoftwareConfig config = (SoftwareConfig) SoftwareManager.getInstance().config.getData();
                    for (StreamlineSoftware software : config.software) {
                        logger.info("- " + software.getName());
                    }
                }))

                .addCompleter("add %name %type:server/proxy", () -> List.of("server", "proxy"))
                .add(new StreamlineSubcommand("add %name %type:server/proxy %url", (vars, logger) -> {
                    String name = vars.get("name").toString();
                    String runtimeStr = vars.get("type:server/proxy").toString();
                    String uri = vars.get("url").toString();

                    ServerRuntime runtime;
                    if (runtimeStr.equalsIgnoreCase("server")) runtime = ServerRuntime.SERVER;
                    else if (runtimeStr.equalsIgnoreCase("proxy")) runtime = ServerRuntime.PROXY;
                    else {
                        logger.info("Please enter a valid runtime");
                        return;
                    }

                    SoftwareManager.getInstance().add(name, runtime, uri);
                }))

                .addCompleter("delete %name", SoftwareCommand::softwareNames)
                .add(new StreamlineSubcommand("delete %name", (vars, logger) -> {
                    String softwareName = vars.get("name").toString();

                    List<String> groups = new ArrayList<>();
                    for (StreamlineGroup activeGroup : StreamlineCloud.getGroupManager().getGroups()) {
                        if (activeGroup.getName().equals(softwareName)) {
                            groups.add(activeGroup.getName());
                        }
                    }

                    if (!groups.isEmpty()) {
                        logger.warning("WARNING! The following groups are currently using this software:");
                        for (String group : groups) logger.warning("- " + group);
                        logger.warning("Please make sure this software is not used by any group before you delete it");
                        return;
                    }

                    SoftwareManager.getInstance().delete(softwareName);
                    logger.info("Software " + softwareName + " deleted");
                }))

                .addCompleter("clearCache %name", SoftwareCommand::softwareNames)
                .addCheck("clearCache %name", (vars, logger) -> {
                    StreamlineSoftware software = SoftwareManager.getInstance().getSoftware(vars.get("name").toString());
                    if (software == null) {
                        logger.info("The software " + vars.get("name") + " does not exist");
                        return abort();
                    }
                    return data("software", software);
                })
                .add(new StreamlineSubcommand("clearCache %name", (vars, logger) -> {
                    StreamlineSoftware software = (StreamlineSoftware) vars.get("software");
                    String softwareName = vars.get("name").toString();

                    software.setCached(false);
                    try {
                        FileUtils.delete(new File(Cache.i().getHomeFile() + "/data/software/" + software.getFolder() + "/cache"));
                    } catch (IOException e) {
                        logger.warning("Could not delete the cache folder: " + e.getMessage());
                        return;
                    }
                    SoftwareManager.getInstance().replace(softwareName, software);

                    logger.info("The cache for " + softwareName + " has been cleared");
                }))

                .add(new StreamlineSubcommand("catalog list", (vars, logger) -> {
                    logger.info("This is the full software catalog:");
                    for (SoftwareCatalogItem item : SoftwareManager.getInstance().getCatalog()) {
                        boolean installed = SoftwareManager.getInstance()
                                .getSoftware(item.getSoftware() + "-" + item.getVersion()) != null;
                        logger.info(item.getSoftware() + " - " + item.getVersion()
                                + " (" + (installed ? "installed" : "not installed") + ")");
                    }
                }))

                .addCompleter("catalog install %software", () -> SoftwareManager.getInstance().getCatalog().stream()
                        .map(SoftwareCatalogItem::getSoftware).distinct().toList())
                .addCompleter("catalog install %software %version", () -> SoftwareManager.getInstance().getCatalog().stream()
                        .map(SoftwareCatalogItem::getVersion).distinct().toList())
                .add(new StreamlineSubcommand("catalog install %software %version", (vars, logger) -> {
                    String serverSoftware = vars.get("software").toString();
                    String version = vars.get("version").toString();

                    for (SoftwareCatalogItem item : SoftwareManager.getInstance().getCatalog()) {
                        if (item.getSoftware().equals(serverSoftware) && item.getVersion().equals(version)) {
                            ServerRuntime runtime = item.getSoftware().equals("velocity")
                                    ? ServerRuntime.PROXY
                                    : ServerRuntime.SERVER;
                            SoftwareManager.getInstance().add(item.getSoftware() + "-" + item.getVersion(), runtime, item.getUrl());
                            logger.info("Installed successful");
                            return;
                        }
                    }

                    logger.info("This software is not available");
                }))
        );

        setAliases(new String[]{"serverSoftware"});
        addCompleter();
    }

    private static List<String> softwareNames() {
        SoftwareConfig config = (SoftwareConfig) SoftwareManager.getInstance().config.getData();
        return config.software.stream().map(StreamlineSoftware::getName).toList();
    }

}