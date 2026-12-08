package com.baranac.command;

import com.baranac.arena.ArenaManager;
import com.baranac.checks.BanService;
import com.baranac.checks.PlayerViolationService;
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
                        .then(CommandManager.literal("menu").executes(ctx -> {
                            BaranMenu.open(ctx.getSource().getPlayerOrThrow()); return 1;
                        }))
                        .then(CommandManager.literal("status").executes(ctx -> {
                            boolean grim = FabricLoader.getInstance().isModLoaded("grimac");
                            boolean panda = FabricLoader.getInstance().isModLoaded("panda-anti-exploit");
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                    "[BaranAC] Active | GrimAC=" + grim + " | Panda=" + panda
                                            + " | AutoBan=" + BaranConfig.isAutoBanEnabled()
                                            + " | " + ArenaManager.status()), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("reload").executes(ctx -> {
                            try {
                                BaranConfig.load(); ArenaManager.load(); PlayerViolationService.load();
                                ctx.getSource().sendFeedback(() -> Text.literal("[BaranAC] Config yeniden yüklendi."), false);
                                return 1;
                            } catch (IOException e) {
                                ctx.getSource().sendError(Text.literal("[BaranAC] Reload başarısız: " + e.getMessage())); return 0;
                            }
                        }))
                        .then(CommandManager.literal("inspect")
                                .then(CommandManager.argument("target", StringArgumentType.word()).executes(ctx -> {
                                    String target = StringArgumentType.getString(ctx, "target");
                                    ServerPlayerEntity staff = ctx.getSource().getPlayerOrThrow();
                                    ServerPlayerEntity offender = staff.getServer().getPlayerManager().getPlayer(target);
                                    if (offender == null) {
                                        ctx.getSource().sendError(Text.literal("Oyuncu çevrimiçi değil.")); return 0;
                                    }
                                    BanService.teleportStaff(staff.getServer(), staff.getGameProfile().getName(), target);
                                    staff.sendMessage(Text.literal("[BaranAC] " + PlayerViolationService.summary(offender.getUuid())), false);
                                    BaranMenu.openInspect(staff, target);
                                    return 1;
                                })))
                        .then(CommandManager.literal("punish")
                                .then(CommandManager.argument("target", StringArgumentType.word())
                                        .then(CommandManager.argument("reason", StringArgumentType.greedyString()).executes(ctx -> {
                                            boolean done = BanService.ban(ctx.getSource().getServer(),
                                                    StringArgumentType.getString(ctx, "target"),
                                                    StringArgumentType.getString(ctx, "reason"));
                                            ctx.getSource().sendFeedback(() -> Text.literal(done ? "[BaranAC] Ban komutu gönderildi." : "Geçersiz oyuncu adı."), false);
                                            return done ? 1 : 0;
                                        }))))
                        .then(CommandManager.literal("unban")
                                .then(CommandManager.argument("target", StringArgumentType.word()).executes(ctx -> {
                                    boolean done = BanService.unban(ctx.getSource().getServer(), StringArgumentType.getString(ctx, "target"));
                                    ctx.getSource().sendFeedback(() -> Text.literal(done ? "[BaranAC] Pardon komutu gönderildi." : "Geçersiz oyuncu adı."), false);
                                    return done ? 1 : 0;
                                })))
                        .then(CommandManager.literal("autoban")
                                .then(CommandManager.literal("on").executes(ctx -> setAutoBan(ctx.getSource(), true)))
                                .then(CommandManager.literal("off").executes(ctx -> setAutoBan(ctx.getSource(), false))))
                        .then(CommandManager.literal("npc").then(CommandManager.literal("spawn").executes(ctx -> {
                            PracticeSpawner.spawnNpc(ctx.getSource().getPlayerOrThrow()); return 1;
                        })))
                        .then(CommandManager.literal("bot")
                                .then(CommandManager.literal("spawn").executes(ctx -> {
                                    PracticeSpawner.spawnBot(ctx.getSource().getPlayerOrThrow()); return 1;
                                }))
                                .then(CommandManager.literal("clear").executes(ctx -> {
                                    PracticeSpawner.clearBots(ctx.getSource().getServer()); return 1;
                                })))
                        .then(CommandManager.literal("kit").then(CommandManager.literal("practice").executes(ctx -> {
                            PracticeSpawner.givePracticeKit(ctx.getSource().getPlayerOrThrow()); return 1;
                        })))
                        .then(CommandManager.literal("arena")
                                .then(CommandManager.literal("pos1").executes(ctx -> arenaPos(ctx.getSource(), true)))
                                .then(CommandManager.literal("pos2").executes(ctx -> arenaPos(ctx.getSource(), false)))
                                .then(CommandManager.literal("create").executes(ctx -> arenaCreate(ctx.getSource())))
                                .then(CommandManager.literal("remove").executes(ctx -> arenaRemove(ctx.getSource())))
                                .then(CommandManager.literal("info").executes(ctx -> {
                                    ctx.getSource().sendFeedback(() -> Text.literal(ArenaManager.status()), false); return 1;
                                })))));
    }

    private static int setAutoBan(ServerCommandSource source, boolean enabled) {
        try {
            BaranConfig.setAutoBanEnabled(enabled);
            source.sendFeedback(() -> Text.literal("[BaranAC] Auto-ban " + (enabled ? "açıldı." : "kapatıldı.")), false);
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("[BaranAC] Ayar kaydedilemedi: " + e.getMessage())); return 0;
        }
    }

    private static int arenaPos(ServerCommandSource source, boolean first) {
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            if (first) ArenaManager.setPos1(player); else ArenaManager.setPos2(player);
            source.sendFeedback(() -> Text.literal("[BaranAC] Arena pos" + (first ? "1" : "2") + " kaydedildi."), false);
            return 1;
        } catch (Exception e) {
            source.sendError(Text.literal("[BaranAC] " + e.getMessage())); return 0;
        }
    }

    private static int arenaCreate(ServerCommandSource source) {
        try {
            ArenaManager.create(); source.sendFeedback(() -> Text.literal("[BaranAC] Arena oluşturuldu."), false); return 1;
        } catch (Exception e) {
            source.sendError(Text.literal("[BaranAC] " + e.getMessage())); return 0;
        }
    }

    private static int arenaRemove(ServerCommandSource source) {
        try {
            ArenaManager.remove(); source.sendFeedback(() -> Text.literal("[BaranAC] Arena kaldırıldı."), false); return 1;
        } catch (Exception e) {
            source.sendError(Text.literal("[BaranAC] " + e.getMessage())); return 0;
        }
    }
}