package com.hro.serverstasis;

import com.mojang.logging.LogUtils;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import org.slf4j.Logger;

/**
 * Server Stasis 1.1.0 - Stability Edition (maintenance line)
 *
 * Based on Server Stasis 1.0.0 by Hrodebert81.
 * Distributed under the MIT License.
 *
 * Round 3 review fixes applied:
 *  A. player activity grace window
 *  B. external unfreeze detection moved before leave-time guard
 *  C. server reference released early in stopping()
 *  D. failure logging no longer retains exception objects
 *  E. defensive event bus unregister
 *
 * Maintenance backport (first shipped in 1.2.0):
 *  V. onServerStopped unregisters this mod instance (the object which was
 *     registered on the event bus), then clears the controller.
 */
@Mod(ServerStasis.MODID)
public final class ServerStasis {

    public static final String MODID = "serverstasis";

    public static final Logger LOGGER = LogUtils.getLogger();

    private final StasisController controller = new StasisController();

    public ServerStasis(ModContainer container) {

        container.registerConfig(
            ModConfig.Type.COMMON,
            StasisConfig.SPEC,
            "serverstasis-common.toml"
        );

        // Fix E: defensive unregister before register.
        NeoForge.EVENT_BUS.unregister(this);
        NeoForge.EVENT_BUS.register(this);

        LOGGER.info("[ServerStasis] Server Stasis 1.1.0 (maintenance) initialized.");
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        controller.start(event.getServer());
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        controller.tick(event.getServer());
    }

    @SubscribeEvent
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        controller.playerJoined();
    }

    @SubscribeEvent
    public void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        controller.playerLeft();
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        controller.stopping();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        try {
            // Fix V: this is the object registered in the constructor.
            NeoForge.EVENT_BUS.unregister(this);
        } finally {
            controller.stop();
        }
    }

    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("stasis")
                .requires(source -> source.hasPermission(3))

                .then(
                    Commands.literal("status")
                        .executes(context -> {
                            String message = controller.status();
                            context.getSource().sendSuccess(
                                () -> Component.literal(message), false);
                            return 1;
                        })
                )

                .then(
                    Commands.literal("enable")
                        .executes(context -> {
                            String message = controller.enable();
                            context.getSource().sendSuccess(
                                () -> Component.literal(message), true);
                            return 1;
                        })
                )

                .then(
                    Commands.literal("disable")
                        .executes(context -> {
                            String message = controller.disable();
                            context.getSource().sendSuccess(
                                () -> Component.literal(message), true);
                            return 1;
                        })
                )

                .then(
                    Commands.literal("resume")
                        .executes(context -> {
                            String message = controller.resume();
                            context.getSource().sendSuccess(
                                () -> Component.literal(message), true);
                            return 1;
                        })
                )
        );
    }
}
