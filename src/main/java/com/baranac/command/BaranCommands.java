package com.baranac.command;

import com.baranac.antixray.AntiXray;
import com.baranac.checks.BanService;
import com.baranac.checks.GrimFlagBridge;
import com.baranac.checks.MovementPredictionEngine;
import com.baranac.checks.PlayerViolationService;
import com.baranac.checks.UnifiedDetectionEngine;
import com.baranac.config.BaranConfig;
import com.baranac.menu.BaranMenu;
import com.baranac.practice.PracticeSpawner;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import java.io.IOException;

public final class BaranCommands {
    private BaranCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("baranac")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("Close")
                                .then(CommandManager.argument("module", StringArgumentType.word())
                                        .executes(ctx -> setModule(ctx.getSource(), StringArgumentType.getString(ctx, "module"), false))))
                        .then(CommandManager.literal("Open")
                                .then(CommandManager.argument("module", StringArgumentType.word())
                                        .executes(ctx -> setModule(ctx.getSource(), StringArgumentType.getString(ctx, "module"), true))))
                        .then(CommandManager.literal("close")
                                .then(CommandManager.argument("module", StringArgumentType.word())
                                        .executes(ctx -> setModule(ctx.getSource(), StringArgumentType.getString(ctx, "module"), false))))
                        .then(CommandManager.literal("open")
                                .then(CommandManager.argument("module", StringArgumentType.word())
                                        .executes(ctx -> setModule(ctx.getSource(), StringArgumentType.getString(ctx, "module"), true))))
                        .then(CommandManager.literal("menu").executes(ctx -> {
                            BaranMenu.open(ctx.getSource().getPlayerOrThrow());
                            return 1;
                        }))
                        .then(CommandManager.literal("status").executes(ctx -> {
                            boolean grimMeta = FabricLoader.getInstance().isModLoaded("grimac");
                            boolean grimRuntime = FabricLoader.getInstance().isModLoaded("grimac-fabric-intermediary")
                                    || FabricLoader.getInstance().isModLoaded("grimac-fabric-official");
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                    "[BaranAC] GrimAC=" + (grimMeta && grimRuntime)
                                            + " (meta=" + grimMeta + ", runtime=" + grimRuntime + ")"
                                            + " | Speed/Simulation + NoSlow=" + (grimMeta && grimRuntime)
                                            + " | UnifiedEngine=" + UnifiedDetectionEngine.status()
                                            + " | AutoBan=" + BaranConfig.isAutoBanEnabled()
                                            + " | NativeMovement=Speed/Spider/NoWeb"
                                            + " | MovementSetback=" + BaranConfig.isMovementSetbackEnabled()
                                            + " | AntiXray=" + (BaranConfig.isEnabled() && BaranConfig.isAntiXrayEnabled())
                                            + " | XrayDetector=" + BaranConfig.isAntiXrayDetectionEnabled()
                                            + " | ChunkPaletteFallbacks=" + AntiXray.getChunkPaletteFallbackCount()
                                            + " | ChunkBufferResizes=" + AntiXray.getChunkSectionBufferResizeCount()), false);
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                    "[BaranAC] GrimBridge: " + GrimFlagBridge.diagnostics()), false);
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                    "[BaranAC] NativeMovement: " + MovementPredictionEngine.diagnostics()), false);
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                    "[BaranAC] UnifiedPipeline: " + UnifiedDetectionEngine.diagnostics()), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("reload").executes(ctx -> {
                            try {
                                BaranConfig.load();
                                PlayerViolationService.load();
                                ctx.getSource().sendFeedback(() -> Text.literal("[BaranAC] Config yeniden yüklendi."), false);
                                return 1;
                            } catch (IOException e) {
                                ctx.getSource().sendError(Text.literal("[BaranAC] Reload başarısız: " + e.getMessage()));
                                return 0;
                            }
                        }))
                        .then(CommandManager.literal("inspect")
                                .then(CommandManager.argument("target", StringArgumentType.word()).executes(ctx -> {
                                    String target = StringArgumentType.getString(ctx, "target");
                                    ServerPlayerEntity staff = ctx.getSource().getPlayerOrThrow();
                                    ServerPlayerEntity offender = staff.getServer().getPlayerManager().getPlayer(target);
                                    if (offender == null) {
                                        ctx.getSource().sendError(Text.literal("Oyuncu çevrimiçi değil."));
                                        return 0;
                                    }
                                    BanService.teleportStaff(staff.getServer(), staff.getGameProfile().getName(), target);
                                    staff.sendMessage(Text.literal("[BaranAC] " +
                                            PlayerViolationService.summary(offender.getUuid())), false);
                                    BaranMenu.openInspect(staff, target);
                                    return 1;
                                })))
                        .then(CommandManager.literal("punish")
                                .then(CommandManager.argument("target", StringArgumentType.word())
                                        .then(CommandManager.argument("reason", StringArgumentType.greedyString()).executes(ctx -> {
                                            boolean done = BanService.ban(ctx.getSource().getServer(),
                                                    StringArgumentType.getString(ctx, "target"),
                                                    StringArgumentType.getString(ctx, "reason"));
                                            ctx.getSource().sendFeedback(() -> Text.literal(done
                                                    ? "[BaranAC] Ban komutu gönderildi." : "Geçersiz oyuncu adı."), false);
                                            return done ? 1 : 0;
                                        }))))
                        .then(CommandManager.literal("unban")
                                .then(CommandManager.argument("target", StringArgumentType.word()).executes(ctx -> {
                                    boolean done = BanService.unban(ctx.getSource().getServer(),
                                            StringArgumentType.getString(ctx, "target"));
                                    ctx.getSource().sendFeedback(() -> Text.literal(done
                                            ? "[BaranAC] Pardon komutu gönderildi." : "Geçersiz oyuncu adı."), false);
                                    return done ? 1 : 0;
                                })))
                        .then(CommandManager.literal("autoban")
                                .then(CommandManager.literal("on").executes(ctx -> setAutoBan(ctx.getSource(), true)))
                                .then(CommandManager.literal("off").executes(ctx -> setAutoBan(ctx.getSource(), false))))
                        .then(CommandManager.literal("setback")
                                .then(CommandManager.literal("on").executes(ctx -> setMovementSetback(ctx.getSource(), true)))
                                .then(CommandManager.literal("off").executes(ctx -> setMovementSetback(ctx.getSource(), false))))
                        .then(CommandManager.literal("antixray")
                                .then(CommandManager.literal("on").executes(ctx -> setAntiXray(ctx.getSource(), true)))
                                .then(CommandManager.literal("off").executes(ctx -> setAntiXray(ctx.getSource(), false))))
                        .then(CommandManager.literal("antixray-detection")
                                .then(CommandManager.literal("on").executes(ctx -> setAntiXrayDetection(ctx.getSource(), true)))
                                .then(CommandManager.literal("off").executes(ctx -> setAntiXrayDetection(ctx.getSource(), false))))
                        .then(CommandManager.literal("npc")
                                .then(CommandManager.literal("spawn").executes(ctx -> {
                                    PracticeSpawner.spawnTestPlayer(ctx.getSource().getPlayerOrThrow());
                                    return 1;
                                }))
                                .then(CommandManager.literal("remove").executes(ctx -> {
                                    PracticeSpawner.removeTestPlayer(ctx.getSource().getPlayerOrThrow());
                                    return 1;
                                })))));
    }

    private static int setModule(ServerCommandSource source, String module, boolean enabled) {
        String normalized = module.toLowerCase(java.util.Locale.ROOT);
        if (!normalized.equals("all") && !normalized.equals("nofall")) {
            source.sendError(Text.literal("[BaranAC] Bilinmeyen modül: " + module
                    + ". Şimdilik desteklenenler: nofall, All."));
            return 0;
        }
        try {
            if (normalized.equals("all")) {
                BaranConfig.setEnabled(enabled);
                source.sendFeedback(() -> Text.literal("[BaranAC] Tüm kontroller " 
                        + (enabled ? "açıldı." : "kapatıldı.")
                        + " (Auto-Ban ayarı değiştirilmedi)."), false);
            } else {
                BaranConfig.setModuleEnabled("nofall", enabled);
                source.sendFeedback(() -> Text.literal("[BaranAC] NoFall kontrolü "
                        + (enabled ? "açıldı" : "kapatıldı") + "."), false);
            }
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("[BaranAC] Modül ayarı kaydedilemedi: " + e.getMessage()));
            return 0;
        }
    }

    private static int setAntiXray(ServerCommandSource source, boolean enabled) {
        try {
            BaranConfig.setAntiXrayEnabled(enabled);
            source.sendFeedback(() -> Text.literal("[BaranAC] Anti-Xray " + (enabled ? "açıldı." : "kapatıldı.")), false);
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("[BaranAC] Anti-Xray ayarı kaydedilemedi: " + e.getMessage()));
            return 0;
        }
    }

    private static int setAntiXrayDetection(ServerCommandSource source, boolean enabled) {
        try {
            BaranConfig.setAntiXrayDetectionEnabled(enabled);
            source.sendFeedback(() -> Text.literal("[BaranAC] X-ray kanıt toplama " + (enabled ? "açıldı." : "kapatıldı.")), false);
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("[BaranAC] X-ray dedektör ayarı kaydedilemedi: " + e.getMessage()));
            return 0;
        }
    }

    private static int setMovementSetback(ServerCommandSource source, boolean enabled) {
        try {
            BaranConfig.setMovementSetbackEnabled(enabled);
            source.sendFeedback(() -> Text.literal("[BaranAC] Hareket setback " + (enabled ? "açıldı." : "kapatıldı.")), false);
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("[BaranAC] Setback ayarı kaydedilemedi: " + e.getMessage()));
            return 0;
        }
    }

    private static int setAutoBan(ServerCommandSource source, boolean enabled) {
        try {
            BaranConfig.setAutoBanEnabled(enabled);
            source.sendFeedback(() -> Text.literal("[BaranAC] Auto-ban " + (enabled ? "açıldı." : "kapatıldı.")), false);
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("[BaranAC] Ayar kaydedilemedi: " + e.getMessage()));
            return 0;
        }
    }
}
