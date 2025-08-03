package com.hro.serverstasis;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.tick.ServerTickEvent;


@Mod(ServerStasis.MODID)
public class ServerStasis {
    public static final String MODID = "serverstasis";
    private int logoutDelay = -1;
    private MinecraftServer server;
    private boolean paused = false;

    public ServerStasis() {
        // Register this class to receive NeoForge events
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onServerStart(ServerStartingEvent event) {
        // Save reference to the server instance
        server = event.getServer();
        
        int players = server.getPlayerList().getPlayerCount();
    if (players == 0) {
        paused = true;
        freezeServer(); // Freeze server in start
        System.out.println("[ServerStasis] Server started with no players. Freezing tick.");
      }
    }
    
    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
    if (logoutDelay > 0) {
        logoutDelay--;
    } else if (logoutDelay == 0) {
        logoutDelay = -1;
        updateTicking(); // Now safe to check player count
    }
}

    @SubscribeEvent
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        updateTicking();
    }

    @SubscribeEvent
    public void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (server == null) return;
        logoutDelay = 20; // wait 1 second before checking player count
    }

    private void updateTicking() {
        if (server == null) return;

        int players = server.getPlayerList().getPlayerCount();

        if (players == 0 && !paused) {
            paused = true;
            System.out.println("[ServerStasis] No players online. Freezing tick.");
            freezeServer(); // Freeze
        } else if (players > 0 && paused) {
            paused = false;
            System.out.println("[ServerStasis] Player joined. Unfreezing tick.");
            unfreezeServer(); // Unfreeze
        }
    }
    
private void freezeServer() {
    if (server == null) return;
    CommandSourceStack commandSource = server.createCommandSourceStack();
    server.getCommands().performPrefixedCommand(commandSource, "tick freeze");
}

private void unfreezeServer() {
    if (server == null) return;
    CommandSourceStack commandSource = server.createCommandSourceStack();
    server.getCommands().performPrefixedCommand(commandSource, "tick unfreeze");
   
}
    
}

