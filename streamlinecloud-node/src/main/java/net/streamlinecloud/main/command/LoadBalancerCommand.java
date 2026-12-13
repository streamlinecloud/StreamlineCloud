package net.streamlinecloud.main.command;

import net.streamlinecloud.api.group.StreamlineGroup;
import net.streamlinecloud.main.StreamlineCloud;
import net.streamlinecloud.main.backend.LoadBalancer;
import net.streamlinecloud.main.config.MainConfig;
import net.streamlinecloud.main.terminal.command.StreamlineCommand;
import net.streamlinecloud.main.terminal.command.StreamlineCommandTree;
import net.streamlinecloud.main.terminal.command.StreamlineSubcommand;
import net.streamlinecloud.main.utils.Cache;

import java.io.IOException;
import java.util.List;

public class LoadBalancerCommand extends StreamlineCommand {

    public LoadBalancerCommand() {
        super("loadbalancer", "Manage the load balancers", new StreamlineCommandTree()

                .add(new StreamlineSubcommand("list", (vars, logger) -> {
                    logger.info("Load balancers:");
                    for (LoadBalancer loadBalancer : loadBalancers()) {
                        logger.info("- " + loadBalancer.getName() + " - " + loadBalancer.getPort() + " (" + loadBalancer.getGroup() + ")");
                    }
                }))

                .addCompleter("create %name %port %group", () -> StreamlineCloud.getGroupManager().getGroups().stream()
                        .map(StreamlineGroup::getName).toList())
                .addCheck("create %name %port %group", (vars, logger) -> {
                    String name = vars.get("name").toString();
                    String group = vars.get("group").toString();

                    if (loadBalancers().stream().anyMatch(lb -> lb.getName().equals(name))) {
                        logger.info("LoadBalancer " + name + " already exists");
                        return abort();
                    }

                    if (!StreamlineCloud.getGroupManager().groupExists(group)) {
                        logger.info("The group " + group + " does not exist");
                        return abort();
                    }

                    try {
                        return data("portNumber", Integer.parseInt(vars.get("port").toString()));
                    } catch (NumberFormatException e) {
                        logger.info("Please enter a valid number");
                        return abort();
                    }
                })
                .add(new StreamlineSubcommand("create %name %port %group", (vars, logger) -> {
                    String name = vars.get("name").toString();
                    String group = vars.get("group").toString();
                    int port = (int) vars.get("portNumber");

                    try {
                        LoadBalancer loadBalancer = new LoadBalancer(name, group, port);
                        loadBalancers().add(loadBalancer);
                        MainConfig.saveConfig();
                        logger.info("LoadBalancer " + name + " created.");

                        loadBalancer.start();
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }))

                .addCompleter("delete %name", () -> loadBalancers().stream().map(LoadBalancer::getName).toList())
                .addCheck("delete %name", (vars, logger) -> {
                    String name = vars.get("name").toString();
                    LoadBalancer loadBalancer = loadBalancers().stream()
                            .filter(lb -> lb.getName().equals(name))
                            .findFirst()
                            .orElse(null);

                    if (loadBalancer == null) {
                        logger.info("The load balancer " + name + " does not exist");
                        return abort();
                    }
                    return data("loadBalancer", loadBalancer);
                })
                .add(new StreamlineSubcommand("delete %name", (vars, logger) -> {
                    LoadBalancer loadBalancer = (LoadBalancer) vars.get("loadBalancer");

                    loadBalancers().remove(loadBalancer);
                    MainConfig.saveConfig();
                    logger.info("LoadBalancer " + loadBalancer.getName() + " deleted. Please restart StreamlineCloud.");
                }))
        );

        setAliases(new String[]{"lb"});
        addCompleter();
    }

    private static List<LoadBalancer> loadBalancers() {
        return Cache.i().getConfig().getNetwork().getLoadBalancers();
    }

}