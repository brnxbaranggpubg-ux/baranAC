package com.baranac;

import com.baranac.checks.CombatRateCheck;
import com.baranac.checks.PlayerViolationService;
import com.baranac.command.BaranCommands;
import com.baranac.config.BaranConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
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
            PlayerViolationService.load();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load BaranAC data", exception);
        }
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                CombatRateCheck.clear(handler.getPlayer().getUuid()));
        BaranCommands.register();
        LOGGER.info("BaranAC initialized. GrimAC={}, PandaAntiExploit={}, autoBan={}",
                FabricLoader.getInstance().isModLoaded("grimac"),
                FabricLoader.getInstance().isModLoaded("panda-anti-exploit"),
                BaranConfig.isAutoBanEnabled());
    }
}