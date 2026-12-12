package com.baranac;

import com.baranac.checks.CombatRateCheck;
import com.baranac.checks.MovementPredictionEngine;
import com.baranac.checks.PlayerViolationService;
import com.baranac.checks.WorldInteractionCheck;
import com.baranac.checks.WorldMiningCheck;
import com.baranac.checks.XrayMiningCheck;
import com.baranac.checks.UnifiedDetectionEngine;
import com.baranac.antixray.AntiXray;
import com.baranac.command.BaranCommands;
import com.baranac.config.BaranConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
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

        ServerLifecycleEvents.SERVER_STARTED.register(PlayerViolationService::setServer);
        ServerLifecycleEvents.SERVER_STOPPING.register(PlayerViolationService::clearServer);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                {
            CombatRateCheck.clear(handler.getPlayer().getUuid());
            WorldInteractionCheck.clear(handler.getPlayer().getUuid());
            WorldMiningCheck.clear(handler.getPlayer().getUuid());
            XrayMiningCheck.clear(handler.getPlayer().getUuid());
            UnifiedDetectionEngine.clear(handler.getPlayer().getUuid());
            MovementPredictionEngine.clear(handler.getPlayer().getUuid());
        });

        BaranCommands.register();
        UnifiedDetectionEngine.register();
        WorldInteractionCheck.register();
        WorldMiningCheck.register();
        XrayMiningCheck.register();
        AntiXray.register();

        boolean grimMeta = FabricLoader.getInstance().isModLoaded("grimac");
        boolean grimRuntime = FabricLoader.getInstance().isModLoaded("grimac-fabric-intermediary")
                || FabricLoader.getInstance().isModLoaded("grimac-fabric-official");

        LOGGER.info("BaranAC initialized. GrimAC meta={}, runtime={}, unifiedEngine=active, domains=Movement/Combat/Interaction/Protocol/World, AntiXray=active, xrayEvidence={}, autoBan={}",
                grimMeta, grimRuntime, BaranConfig.isAntiXrayDetectionEnabled(), BaranConfig.isAutoBanEnabled());
        if (!grimMeta || !grimRuntime) {
            LOGGER.warn("GrimAC Fabric runtime was not detected. Speed/Simulation and NoSlow checks may not be active.");
        }
    }
}
