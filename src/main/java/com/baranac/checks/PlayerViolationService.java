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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
    private static volatile MinecraftServer server;
    private static volatile String lastPlayerName = "";

    private PlayerViolationService() {}

    public static synchronized void load() throws IOException {
        Files.createDirectories(DIRECTORY);
        if (Files.exists(DATA_FILE)) {
            try (var in = Files.newInputStream(DATA_FILE)) { DATA.load(in); }
        }
        lastPlayerName = DATA.getProperty("last.player", "");
    }

    public static void setServer(MinecraftServer startedServer) {
        server = startedServer;
    }

    public static void clearServer(MinecraftServer stoppingServer) {
        if (server == stoppingServer) server = null;
    }

    /** Forward actual GrimAC flags to the server thread before touching Minecraft state. */
    public static void flagFromGrim(UUID playerId, String playerName, String checkName, String evidence) {
        MinecraftServer current = server;
        if (current == null || !BaranConfig.isEnabled()) return;

        Runnable task = () -> {
            if (server != current) return;
            ServerPlayerEntity player = current.getPlayerManager().getPlayer(playerId);
            if (player != null) flag(player, "Grim_" + safeModule(checkName), evidence);
        };

        if (current.isOnThread()) task.run();
        else current.execute(task);
    }

    /** All detector outputs enter the shared multi-model adjudication pipeline here. */
    public static void flag(ServerPlayerEntity player, String module, String evidence) {
        if (!BaranConfig.isEnabled() || player == null) return;
        UnifiedDetectionEngine.submit(player, safeModule(module), evidence);
    }

    public static void recordUnifiedFlag(ServerPlayerEntity player, String module, String evidence) {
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

        // Shared cooldown per player keeps simultaneous check families from stacking alerts.
        String alertKey = id.toString();
        long now = System.currentTimeMillis();
        long previous = ALERT_TIMES.getOrDefault(alertKey, 0L);
        boolean urgentMovement = "Unified_Movement".equals(keyModule)
                && evidence != null
                && (evidence.contains("Physics_NoWeb")
                || evidence.contains("Physics_Speed")
                || evidence.contains("Physics_Spider"));
        long effectiveCooldown = urgentMovement
                ? 300L : BaranConfig.alertCooldownMillis();
        if (now - previous >= effectiveCooldown) {
            ALERT_TIMES.put(alertKey, now);
            String displayModule = displayModule(keyModule);
            String detail = clean(evidence);
            if (detail.length() > 120) detail = detail.substring(0, 117) + "...";

            Text message = Text.literal("[BaranAC • ÖZEL UYARI] ")
                    .styled(s -> s.withColor(Formatting.RED).withBold(true))
                    .append(Text.literal(player.getGameProfile().getName() + " ")
                            .styled(s -> s.withColor(Formatting.WHITE)))
                    .append(Text.literal(displayModule + " şüphesi ")
                            .styled(s -> s.withColor(Formatting.YELLOW)))
                    .append(Text.literal(count + "X")
                            .styled(s -> s.withColor(Formatting.RED)))
                    .append(Text.literal(detail.isBlank() ? "" : " | " + detail)
                            .styled(s -> s.withColor(Formatting.GRAY)))
                    .append(Text.literal("  [Işınlan ve incele]")
                            .styled(s -> s.withColor(Formatting.GREEN).withUnderline(true)
                                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                            "/baranac inspect " + player.getGameProfile().getName()))));

            MinecraftServer current = player.getServer();
            if (current != null) {
                // Each operator receives their own message; this is not a public broadcast.
                current.getPlayerManager().getPlayerList().stream()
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
            if (key.startsWith(prefix)
                    && key.substring(prefix.length()).startsWith("Unified_")) {
                result += parse(DATA.getProperty(key, "0"));
            }
        }
        return result;
    }

    public static synchronized String summary(UUID id) {
        String name = DATA.getProperty("player." + id + ".name", id.toString());
        String prefix = "player." + id + ".";
        List<String> signals = new ArrayList<>();
        for (String key : DATA.stringPropertyNames()) {
            if (key.startsWith(prefix)
                    && key.substring(prefix.length()).startsWith("Unified_")) {
                signals.add(key.substring(prefix.length()) + "=" + parse(DATA.getProperty(key, "0")) + "X");
            }
        }
        signals.sort(Comparator.naturalOrder());
        return name + " | " + (signals.isEmpty() ? "Henüz sinyal yok" : String.join(", ", signals))
                + " | Total=" + total(id) + "X";
    }

    public static void sendTestAlert(ServerPlayerEntity staff) {
        Text message = Text.literal("[BaranAC • ÖZEL TEST] ")
                .styled(s -> s.withColor(Formatting.AQUA).withBold(true))
                .append(Text.literal(staff.getGameProfile().getName() + " ")
                        .styled(s -> s.withColor(Formatting.WHITE)))
                .append(Text.literal("personel bildirimi önizlemesi — incelemek için tıkla")
                        .styled(s -> s.withColor(Formatting.GREEN).withUnderline(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                        "/baranac inspect " + staff.getGameProfile().getName()))));
        staff.getServer().getPlayerManager().getPlayerList().stream()
                .filter(player -> player.hasPermissionLevel(2))
                .forEach(player -> player.sendMessage(message, false));
    }

    public static String lastPlayerName() { return lastPlayerName; }

    private static String displayModule(String module) {
        if (module.equals("Unified_Movement")) return "Birleşik Hareket";
        if (module.equals("Unified_Combat")) return "Birleşik Combat";
        if (module.equals("Unified_Interaction")) return "Birleşik Etkileşim";
        if (module.equals("Unified_Protocol")) return "Birleşik Paket/Protokol";
        if (module.equals("Unified_World")) return "Birleşik Dünya Kontrolü";
        if (module.equals("Grim_Simulation")) return "Speed / Elytra Simulation";
        if (module.equals("Grim_NoSlow")) return "NoSlow";
        if (module.equals("Grim_Timer") || module.equals("Grim_TimerLimit")
                || module.equals("Grim_TickTimer") || module.equals("Grim_VehicleTimer")) return "Timer";
        if (module.startsWith("Grim_")) return "Grim " + module.substring(5);
        return module;
    }

    private static String safeModule(String module) {
        if (module == null || module.isBlank()) return "Unknown";
        return module.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    private static int parse(String value) {
        try { return Math.max(0, Integer.parseInt(value)); }
        catch (RuntimeException ignored) { return 0; }
    }

    private static String clean(String value) {
        return value == null ? "" : value.replace((char) 10, ' ').replace((char) 13, ' ').replace('|', '/');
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
