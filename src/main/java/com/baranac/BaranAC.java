package com.baranac;

import com.baranac.checks.CombatRateCheck;
import com.baranac.config.BaranConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public final class BaranAC implements ModInitializer {
    public static final String MOD_ID = "baranac";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        try {
            BaranConfig.load();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load BaranAC configuration", exception);
        }

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                CombatRateCheck.clear(handler.getPlayer().getUuid()));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("baranac")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("status").executes(context -> {
                            boolean grimLoaded = FabricLoader.getInstance().isModLoaded("grimac");
                            context.getSource().sendFeedback(() -> Text.literal(
                                    "[BaranAC] Active | CombatRate=" + (BaranConfig.isEnabled() ? "enabled" : "disabled")
                                            + " | GrimAC=" + (grimLoaded ? "loaded" : "NOT FOUND")), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("reload").executes(context -> {
                            try {
                                BaranConfig.load();
                                context.getSource().sendFeedback(
                                        () -> Text.literal("[BaranAC] Configuration reloaded."), false);
                                return 1;
                            } catch (IOException exception) {
                                context.getSource().sendError(Text.literal(
                                        "[BaranAC] Reload failed: " + exception.getMessage()));
                                return 0;
                            }
                        }))));

        LOGGER.info("BaranAC {} initialized for Minecraft 1.21.4. Nested GrimAC detected: {}",
                FabricLoader.getInstance().getModContainer(MOD_ID).map(container -> container.getMetadata().getVersion()).orElse(null),
                FabricLoader.getInstance().isModLoaded("grimac"));
    }
}
