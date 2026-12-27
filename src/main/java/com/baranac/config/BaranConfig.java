package com.baranac.config;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;\nimport java.util.concurrent.ConcurrentHashMap;\nimport java.util.Map;

public final class BaranConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("baranac.properties");
    private static volatile boolean enabled = true;
    private static volatile int maxAttacksPerSecond = 28;
    private static volatile long alertCooldownMillis = 5_000L;
    private static volatile boolean autoBanEnabled = false;
    private static volatile int autoBanViolations = 14;
    private static volatile boolean antiXrayEnabled = true;
    private static volatile boolean antiXrayOresEnabled = true;
    private static volatile boolean antiXrayContainersEnabled = true;
    private static volatile boolean antiXrayBedsEnabled = true;
    private static volatile boolean antiXrayDetectionEnabled = true;
    private static volatile boolean blockReachCheckEnabled = true;
    private static volatile boolean scaffoldCheckEnabled = true;
    private static volatile boolean fastPlaceCheckEnabled = true;
    private static volatile boolean miningCheckEnabled = true;
    private static volatile boolean movementSetbackEnabled = true;
    private static volatile boolean speedCheckEnabled = true;
    private static volatile boolean spiderCheckEnabled = true;
    private static volatile boolean noWebCheckEnabled = true;\n    private static final Map<String, Boolean> MODULE_CHECKS = new ConcurrentHashMap<>();

    private BaranConfig() {}

    public static synchronized void load() throws IOException {
        Properties p = new Properties();
        if (Files.notExists(FILE)) {
            Files.createDirectories(FILE.getParent());
            p.setProperty("enabled", "true");
            p.setProperty("combat.max-attacks-per-second", "28");
            p.setProperty("alerts.cooldown-ms", "5000");
            p.setProperty("punishment.auto-ban", "false");
            p.setProperty("punishment.auto-ban-violations", "14");
            p.setProperty("antixray.enabled", "true");
            p.setProperty("antixray.ores", "true");
            p.setProperty("antixray.containers", "true");
            p.setProperty("antixray.beds", "true");
            p.setProperty("antixray.detector.enabled", "true");
            p.setProperty("checks.block-reach.enabled", "true");
            p.setProperty("checks.scaffold.enabled", "true");
            p.setProperty("checks.fast-place.enabled", "true");
            p.setProperty("checks.mining.enabled", "true");
            p.setProperty("movement.setback.enabled", "true");
            p.setProperty("checks.movement.speed.enabled", "true");
            p.setProperty("checks.movement.spider.enabled", "true");
            p.setProperty("checks.movement.noweb.enabled", "true");
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "BaranAC configuration. Auto-ban defaults to off.");
            }
        }
        try (InputStream in = Files.newInputStream(FILE)) { p.load(in); }
        enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
        maxAttacksPerSecond = clamp(parseInt(p, "combat.max-attacks-per-second", 28), 12, 60);
        alertCooldownMillis = clamp(parseLong(p, "alerts.cooldown-ms", 5_000L), 1_000L, 60_000L);
        autoBanEnabled = Boolean.parseBoolean(p.getProperty("punishment.auto-ban", "false"));
        autoBanViolations = clamp(parseInt(p, "punishment.auto-ban-violations", 14), 5, 100);
        antiXrayEnabled = Boolean.parseBoolean(p.getProperty("antixray.enabled", "true"));
        antiXrayOresEnabled = Boolean.parseBoolean(p.getProperty("antixray.ores", "true"));
        antiXrayContainersEnabled = Boolean.parseBoolean(p.getProperty("antixray.containers", "true"));
        antiXrayBedsEnabled = Boolean.parseBoolean(p.getProperty("antixray.beds", "true"));
        antiXrayDetectionEnabled = Boolean.parseBoolean(p.getProperty("antixray.detector.enabled", "true"));
        blockReachCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.block-reach.enabled", "true"));
        scaffoldCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.scaffold.enabled", "true"));
        fastPlaceCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.fast-place.enabled", "true"));
        miningCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.mining.enabled", "true"));
        movementSetbackEnabled = Boolean.parseBoolean(p.getProperty("movement.setback.enabled", "true"));
        speedCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.movement.speed.enabled", "true"));
        spiderCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.movement.spider.enabled", "true"));
        noWebCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.movement.noweb.enabled", "true"));\n        MODULE_CHECKS.clear();\n        for (String key : p.stringPropertyNames()) {\n            if (key.startsWith("checks.modules.") && key.endsWith(".enabled")) {\n                String name = key.substring("checks.modules.".length(), key.length() - ".enabled".length());\n                MODULE_CHECKS.put(name.toLowerCase(java.util.Locale.ROOT), Boolean.parseBoolean(p.getProperty(key, "true")));\n            }\n        }
    }

    private static int parseInt(Properties p, String key, int fallback) {
        try { return Integer.parseInt(p.getProperty(key, Integer.toString(fallback)).trim()); }
        catch (RuntimeException ignored) { return fallback; }
    }
    private static long parseLong(Properties p, String key, long fallback) {
        try { return Long.parseLong(p.getProperty(key, Long.toString(fallback)).trim()); }
        catch (RuntimeException ignored) { return fallback; }
    }
    private static int clamp(int n, int min, int max) { return Math.max(min, Math.min(max, n)); }
    private static long clamp(long n, long min, long max) { return Math.max(min, Math.min(max, n)); }

    private static synchronized void update(String key, String value) throws IOException {
        Properties p = new Properties();
        if (Files.exists(FILE)) try (InputStream in = Files.newInputStream(FILE)) { p.load(in); }
        p.setProperty(key, value);
        Files.createDirectories(FILE.getParent());
        try (OutputStream out = Files.newOutputStream(FILE)) { p.store(out, "BaranAC configuration"); }
        load();
    }

    public static void setEnabled(boolean value) throws IOException {\n        update("enabled", Boolean.toString(value));\n    }\n    public static void setModuleEnabled(String module, boolean value) throws IOException {\n        String safe = module.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", "");\n        if (safe.isBlank() || safe.equals("all")) throw new IllegalArgumentException("Invalid module");\n        update("checks.modules." + safe + ".enabled", Boolean.toString(value));\n    }\n    public static boolean isModuleEnabled(String module) {\n        return MODULE_CHECKS.getOrDefault(module.toLowerCase(java.util.Locale.ROOT), true);\n    }\n\n    public static void setAutoBanEnabled(boolean value) throws IOException {
        update("punishment.auto-ban", Boolean.toString(value));
    }
    public static void setAntiXrayEnabled(boolean value) throws IOException {
        update("antixray.enabled", Boolean.toString(value));
    }
    public static void setAntiXrayDetectionEnabled(boolean value) throws IOException {
        update("antixray.detector.enabled", Boolean.toString(value));
    }
    public static boolean isAntiXrayEnabled() { return antiXrayEnabled; }
    public static boolean isAntiXrayOresEnabled() { return antiXrayOresEnabled; }
    public static boolean isAntiXrayContainersEnabled() { return antiXrayContainersEnabled; }
    public static boolean isAntiXrayBedsEnabled() { return antiXrayBedsEnabled; }
    public static boolean isAntiXrayDetectionEnabled() { return antiXrayDetectionEnabled; }
    public static boolean isBlockReachCheckEnabled() { return blockReachCheckEnabled; }
    public static boolean isScaffoldCheckEnabled() { return scaffoldCheckEnabled; }
    public static boolean isFastPlaceCheckEnabled() { return fastPlaceCheckEnabled; }
    public static boolean isMiningCheckEnabled() { return miningCheckEnabled; }
    public static boolean isMovementSetbackEnabled() { return movementSetbackEnabled; }
    public static boolean isSpeedCheckEnabled() { return speedCheckEnabled; }
    public static boolean isSpiderCheckEnabled() { return spiderCheckEnabled; }
    public static boolean isNoWebCheckEnabled() { return noWebCheckEnabled; }

    public static void setMovementSetbackEnabled(boolean value) throws IOException {
        update("movement.setback.enabled", Boolean.toString(value));
    }
    public static boolean isEnabled() { return enabled; }
    public static int maxAttacksPerSecond() { return maxAttacksPerSecond; }
    public static long alertCooldownMillis() { return alertCooldownMillis; }
    public static boolean isAutoBanEnabled() { return autoBanEnabled; }
    public static int autoBanViolations() { return autoBanViolations; }
}
