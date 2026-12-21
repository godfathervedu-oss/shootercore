package com.shooterlab.hub.lobby;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.shooterlab.hub.ShooterHub;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.function.Predicate;

/** /match join | leave | status   (everyone)   on | off | start | stop | mode | map ...   (op level 2) */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class LobbyCommands {
    private static final Predicate<CommandSourceStack> OP = s -> s.hasPermission(2);

    private LobbyCommands() {}

    private static int out(CommandContext<CommandSourceStack> c, String m) {
        c.getSource().sendSuccess(() -> Component.literal(m), false);
        return 1;
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        var teamSug = (com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack>)
                (c, b) -> SharedSuggestionProvider.suggest(List.of("red", "blue", "ffa"), b);
        var modeSug = (com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack>)
                (c, b) -> SharedSuggestionProvider.suggest(List.of("tdm", "ffa", "hardpoint", "snd"), b);
        var keySug = (com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack>)
                (c, b) -> SharedSuggestionProvider.suggest(List.of("scoreLimit", "timeLimit", "respawn", "maxPlayers", "minPlayers", "hillSeconds"), b);

        e.getDispatcher().register(Commands.literal("match")
                .then(Commands.literal("join").executes(c -> out(c, Lobby.join(c.getSource().getPlayerOrException()))))
                .then(Commands.literal("leave").executes(c -> out(c, Lobby.leave(c.getSource().getPlayerOrException()))))
                .then(Commands.literal("status").executes(c -> out(c, Lobby.status())))
                .then(Commands.literal("on").requires(OP).executes(c -> out(c, Lobby.enable(c.getSource().getServer()))))
                .then(Commands.literal("off").requires(OP).executes(c -> out(c, Lobby.disable(c.getSource().getServer()))))
                .then(Commands.literal("start").requires(OP).executes(c -> out(c, Lobby.forceStart(c.getSource().getServer()))))
                .then(Commands.literal("stop").requires(OP).executes(c -> out(c, Lobby.stop(c.getSource().getServer()))))
                .then(Commands.literal("mode").requires(OP)
                        .then(Commands.argument("mode", StringArgumentType.word()).suggests(modeSug)
                                .executes(c -> out(c, Lobby.setMode(c.getSource().getServer(), StringArgumentType.getString(c, "mode"))))))
                .then(Commands.literal("bots").requires(OP)
                        .then(Commands.argument("total", IntegerArgumentType.integer(0, 24))
                                .executes(c -> {
                                    LobbyConfig.get().botTotal = IntegerArgumentType.getInteger(c, "total");
                                    return out(c, "Bots fill team matches up to " + LobbyConfig.get().botTotal + " players in total (0 = no bots). Applies from the next match.");
                                })
                                .then(Commands.argument("enemy", IntegerArgumentType.integer(0, 24))
                                        .executes(c -> {
                                            LobbyConfig.get().botsAlly = IntegerArgumentType.getInteger(c, "total");
                                            LobbyConfig.get().botsEnemy = IntegerArgumentType.getInteger(c, "enemy");
                                            return out(c, "Bots: " + LobbyConfig.get().botsAlly + " on your team, " + LobbyConfig.get().botsEnemy + " on the enemy team (next match).");
                                        }))))
                .then(Commands.literal("reload").requires(OP).executes(c -> {
                    LobbyConfig.reload();
                    MapRules.forget();
                    return out(c, "Lobby config and map rules reloaded (map rules apply to the next match).");
                }))
                .then(Commands.literal("map").requires(OP)
                        .then(Commands.literal("info").executes(c -> out(c, info(c))))
                        .then(Commands.literal("setspawn")
                                .then(Commands.argument("team", StringArgumentType.word()).suggests(teamSug)
                                        .executes(c -> out(c, setSpawn(c, StringArgumentType.getString(c, "team"))))))
                        .then(Commands.literal("clearspawns")
                                .then(Commands.argument("team", StringArgumentType.word()).suggests(teamSug)
                                        .executes(c -> out(c, clearSpawns(c, StringArgumentType.getString(c, "team"))))))
                        .then(Commands.literal("setlobby").executes(c -> out(c, setLobby(c))))
                        .then(Commands.literal("addhill")
                                .then(Commands.argument("radius", DoubleArgumentType.doubleArg(2, 60))
                                        .executes(c -> out(c, addHill(c, DoubleArgumentType.getDouble(c, "radius"))))))
                        .then(Commands.literal("clearhills").executes(c -> out(c, clearHills(c))))
                        .then(Commands.literal("modes")
                                .then(Commands.argument("list", StringArgumentType.greedyString())
                                        .executes(c -> out(c, setModes(c, StringArgumentType.getString(c, "list"))))))
                        .then(Commands.literal("rule")
                                .then(Commands.argument("mode", StringArgumentType.word()).suggests(modeSug)
                                        .then(Commands.argument("key", StringArgumentType.word()).suggests(keySug)
                                                .then(Commands.argument("value", IntegerArgumentType.integer(1, 100000))
                                                        .executes(c -> out(c, setRule(c)))))))));
    }

    private static MapRules map(CommandContext<CommandSourceStack> c) {
        return MapRules.forServer(c.getSource().getServer());
    }

    private static String info(CommandContext<CommandSourceStack> c) {
        MapRules m = map(c);
        return "Map " + m.name + ": red spawns " + m.red.size() + ", blue " + m.blue.size() + ", ffa " + m.ffa.size()
                + ", hills " + m.hills.size() + ", lobby " + (m.lobby == null ? "not set" : "set")
                + ", modes " + (m.modes.isEmpty() ? "all" : String.join(",", m.modes)) + ", rule overrides " + m.rules.keySet();
    }

    private static String setSpawn(CommandContext<CommandSourceStack> c, String team) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        MapRules m = map(c);
        MapRules.Pt pt = new MapRules.Pt(Math.round(p.getX() * 10) / 10.0, p.getY(), Math.round(p.getZ() * 10) / 10.0, p.getYRot());
        switch (team.toLowerCase()) {
            case "red" -> m.red.add(pt);
            case "blue" -> m.blue.add(pt);
            case "ffa" -> m.ffa.add(pt);
            default -> {
                return "Team must be red, blue or ffa.";
            }
        }
        m.save();
        return "Spawn added for " + team + " (red " + m.red.size() + ", blue " + m.blue.size() + ", ffa " + m.ffa.size() + ").";
    }

    private static String clearSpawns(CommandContext<CommandSourceStack> c, String team) {
        MapRules m = map(c);
        switch (team.toLowerCase()) {
            case "red" -> m.red.clear();
            case "blue" -> m.blue.clear();
            case "ffa" -> m.ffa.clear();
            default -> {
                return "Team must be red, blue or ffa.";
            }
        }
        m.save();
        return "Cleared " + team + " spawns.";
    }

    private static String setLobby(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        MapRules m = map(c);
        m.lobby = new MapRules.Pt(p.getX(), p.getY(), p.getZ(), p.getYRot());
        m.save();
        return "Lobby point set.";
    }

    private static String addHill(CommandContext<CommandSourceStack> c, double r) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        MapRules m = map(c);
        MapRules.Hill h = new MapRules.Hill();
        h.x = p.getX();
        h.y = p.getY();
        h.z = p.getZ();
        h.r = r;
        m.hills.add(h);
        m.save();
        return "Hill " + m.hills.size() + " added (radius " + r + "). Hills rotate in the order you add them.";
    }

    private static String clearHills(CommandContext<CommandSourceStack> c) {
        MapRules m = map(c);
        m.hills.clear();
        m.save();
        return "Hills cleared.";
    }

    private static String setModes(CommandContext<CommandSourceStack> c, String list) {
        MapRules m = map(c);
        m.modes.clear();
        if (!list.trim().equalsIgnoreCase("all")) {
            for (String s : list.split("[ ,]+")) {
                if (s.isEmpty()) continue;
                m.modes.add(s.toUpperCase());
            }
        }
        m.save();
        return "Allowed modes: " + (m.modes.isEmpty() ? "all" : String.join(",", m.modes));
    }

    private static String setRule(CommandContext<CommandSourceStack> c) {
        String mode = StringArgumentType.getString(c, "mode").toUpperCase();
        String key = StringArgumentType.getString(c, "key");
        int v = IntegerArgumentType.getInteger(c, "value");
        MapRules m = map(c);
        LobbyConfig.ModeRules r = m.rules.computeIfAbsent(mode, k -> new LobbyConfig.ModeRules());
        switch (key) {
            case "scoreLimit" -> r.scoreLimit = v;
            case "timeLimit" -> r.timeLimit = v;
            case "respawn" -> r.respawn = v;
            case "maxPlayers" -> r.maxPlayers = v;
            case "minPlayers" -> r.minPlayers = v;
            case "hillSeconds" -> r.hillSeconds = v;
            default -> {
                return "Unknown key. Use scoreLimit, timeLimit (seconds), respawn (seconds), maxPlayers, minPlayers, hillSeconds.";
            }
        }
        m.save();
        return mode + " " + key + " = " + v + " for this map (applies from the next match).";
    }
}
