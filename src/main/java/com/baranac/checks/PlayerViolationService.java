package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public final class PlayerViolationService {
    private static final Path DIRECTORY = FabricLoader.getInstance().getConfigDir().resolve("baranac");
    private static final Path DATA_FILE = DIRECTORY.resolve("violations.properties");
    private static final Path LOG_FILE = DIRECTORY.resolve("violations.log");
    private static final Properties DATA = new Properties();
    private static final Map<String, Long> ALERT_TIMES = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> autoBanned = new ConcurrentHashMap<>();
    private static volatile String lastPlayerName = "";

    private PlayerViolationService() {}

    public static synchronized void load() throws IOException {
        Files.createDirectories(DIRECTORY);
        if (Files.exists(DATA_FILE)) {
            try (var in = Files.newInputStream(DATA_FILE)) { DATA.load(in); }
        }
        lastPlayerName = DATA.getProperty("last.player", "");
    }

    public static void flag(ServerPlayerEntity player, String module, String evidence) {
        if (!BaranConfig.isEnabled()) return;
        UUID id = player.getUuid();
        String keyModule = safeModule(module);
        int count;
        synchronized (PlayerViolationService.class) {
            String key = "player." + id + "." + keyModule;
            count = parse(DATA.getProperty(key, "0")) + 1;
            DATA.setProperty(key, Integer.toString(count));
            DATA.setProperty("player." + id + ".name", player.getGameProfile().getName());
            DATA.setProperty("last.player", player.getGameProfile().getName());
            lastPlayerName = player.getGameProfile().getName();
            save();
            appendLog(Instant.now() + " | " + player.getGameProfile().getName() + " | "
                    + keyModule + " | " + count + "X | " + clean(evidence));
        }

        String alertKey = id + ":" + keyModule;
        long now = System.currentTimeMillis();
        long previous = ALERT_TIMES.getOrDefault(alertKey, 0L);
        if (now - previous >= BaranConfig.alertCooldownMillis()) {
            ALERT_TIMES.put(alertKey, now);
            Text message = Text.literal("[BaranAC] ").styled(s -> s.withColor(Formatting.RED))
                    .append(Text.literal(player.getGameProfile().getName() + " ").styled(s -> s.withColor(Formatting.WHITE)))
                    .append(Text.literal(keyModule + " modülü şüphesi ").styled(s -> s.withColor(Formatting.YELLOW)))
                    .append(Text.literal(count + "X ").styled(s -> s.withColor(Formatting.RED)))
                    .append(Text.literal("incelemek için tıkla")
                            .styled(s -> s.withColor(Formatting.GREEN).withUnderline(true)
                                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                            "/baranac inspect " + player.getGameProfile().getName()))));
            MinecraftServer server = player.getServer();
            if (server != null) {
                server.getPlayerManager().getPlayerList().stream()
                        .filter(staff -> staff.hasPermissionLevel(2))
                        .forEach(staff -> staff.sendMessage(message, false));
            }
        }

        if (BaranConfig.isAutoBanEnabled() && total(id) >= BaranConfig.autoBanViolations()
                && autoBanned.putIfAbsent(id, Boolean.TRUE) == null) {
            BanService.ban(player.getServer(), player.getGameProfile().getName(),
                    "BaranAC configured violation threshold reached");
        }
    }

    public static synchronized int count(UUID id, String module) {
        return parse(DATA.getProperty("player." + id + "." + safeModule(module), "0"));
    }

    public static synchronized int total(UUID id) {
        int result = 0;
        String prefix = "player." + id + ".";
        for (String key : DATA.stringPropertyNames()) {
            if (key.startsWith(prefix) && !key.endsWith(".name")) result += parse(DATA.getProperty(key, "0"));
        }
        return result;
    }

    public static synchronized String summary(UUID id) {
        String name = DATA.getProperty("player." + id + ".name", id.toString());
        int aura = count(id, "KillAura");
        int clicker = count(id, "AutoClicker");
        return name + " | KillAura=" + aura + "X | AutoClicker=" + clicker + "X | Total=" + total(id) + "X";
    }

    public static void sendTestAlert(ServerPlayerEntity staff) {
        Text message = Text.literal("[BaranAC TEST] ").styled(s -> s.withColor(Formatting.AQUA))
                .append(Text.literal(staff.getGameProfile().getName() + " ").styled(s -> s.withColor(Formatting.WHITE)))
                .append(Text.literal("personel bildirimi önizlemesi — incelemek için tıkla")
                        .styled(s -> s.withColor(Formatting.GREEN).withUnderline(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                        "/baranac inspect " + staff.getGameProfile().getName()))));
        staff.getServer().getPlayerManager().getPlayerList().stream()
                .filter(player -> player.hasPermissionLevel(2))
                .forEach(player -> player.sendMessage(message, false));
    }

    public static String lastPlayerName() { return lastPlayerName; }

    private static String safeModule(String module) { return module.replaceAll("[^A-Za-z0-9_-]", "_"); }
    private static int parse(String value) {
        try { return Math.max(0, Integer.parseInt(value)); }
        catch (RuntimeException ignored) { return 0; }
    }
    private static String clean(String value) {
        return value == null ? "" : value.replace('\n', ' ').replace('\r', ' ').replace('|', '/');
    }
    private static synchronized void save() {
        try {
            Files.createDirectories(DIRECTORY);
            try (OutputStream out = Files.newOutputStream(DATA_FILE)) {
                DATA.store(out, "BaranAC staff review counters. Counts are signals, not proof.");
            }
        } catch (IOException ignored) {}
    }
    private static void appendLog(String line) {
        try {
            Files.createDirectories(DIRECTORY);
            Files.writeString(LOG_FILE, line + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {}
    }
}