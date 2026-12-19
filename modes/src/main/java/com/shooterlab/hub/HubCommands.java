package com.shooterlab.hub;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.shooterlab.hub.zone.ZoneManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /hub zone start <radius> [x z] | stop | skip | info  (op level 2) */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public class HubCommands {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("hub").requires(s -> s.hasPermission(2))
                .then(Commands.literal("border")
                        .then(Commands.literal("info").executes(c -> say(c, com.shooterlab.hub.border.MapBorder.info())))
                        .then(Commands.literal("on").executes(c -> {
                            com.shooterlab.hub.border.MapBorder.setEnabled(c.getSource().getServer(), true);
                            return say(c, com.shooterlab.hub.border.MapBorder.info());
                        }))
                        .then(Commands.literal("off").executes(c -> {
                            com.shooterlab.hub.border.MapBorder.setEnabled(c.getSource().getServer(), false);
                            return say(c, "border off");
                        })))
                .then(Commands.literal("mapreset")
                        .then(Commands.literal("now").executes(c -> {
                            com.shooterlab.hub.match.MapReset.begin(c.getSource().getServer());
                            return say(c, "map reset started");
                        }))
                        .then(Commands.literal("arm").executes(c -> {
                            com.shooterlab.hub.match.MapReset.arm();
                            return say(c, "recording block changes");
                        }))
                        .then(Commands.literal("disarm").executes(c -> {
                            com.shooterlab.hub.match.MapReset.disarm();
                            return say(c, "recording stopped");
                        }))
                        .then(Commands.literal("status").executes(c -> say(c, com.shooterlab.hub.match.MapReset.status()))))
                .then(Commands.literal("zone")
                        .then(Commands.literal("start")
                                .executes(c -> {
                                    if (!com.shooterlab.hub.border.MapBorder.active()) return say(c, "no shooter_map.json here: use /hub zone start <radius>");
                                    ZoneManager.start(c.getSource().getLevel(), com.shooterlab.hub.border.MapBorder.centerX(),
                                            com.shooterlab.hub.border.MapBorder.centerZ(), com.shooterlab.hub.border.MapBorder.radius());
                                    return say(c, "zone started over the whole map");
                                })
                                .then(Commands.argument("radius", DoubleArgumentType.doubleArg(20))
                                        .executes(c -> start(c, c.getSource().getPosition().x, c.getSource().getPosition().z))
                                        .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                        .executes(c -> start(c, DoubleArgumentType.getDouble(c, "x"), DoubleArgumentType.getDouble(c, "z")))))))
                        .then(Commands.literal("stop").executes(c -> {
                            ZoneManager.stop(c.getSource().getServer());
                            return say(c, "zone stopped");
                        }))
                        .then(Commands.literal("skip").executes(c -> {
                            ZoneManager.skip(c.getSource().getServer());
                            return say(c, "zone skipped to next phase");
                        }))
                        .then(Commands.literal("info").executes(c -> say(c, ZoneManager.info())))));
    }

    private static int start(CommandContext<CommandSourceStack> c, double x, double z) {
        double radius = DoubleArgumentType.getDouble(c, "radius");
        ZoneManager.start(c.getSource().getLevel(), x, z, radius);
        return say(c, String.format("zone started: radius %.0f at %.0f %.0f (config/shooterhub-zone.json)", radius, x, z));
    }

    private static int say(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }
}
