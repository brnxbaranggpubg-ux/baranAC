package com.baranac.config;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class BaranConfig {
    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("baranac.properties");

    private static volatile boolean enabled = true;
    private static volatile int maxAttacksPerSecond = 28;
    private static volatile long alertCooldownMillis = 5_000L;

    private BaranConfig() {
    }

    public static synchronized void load() throws IOException {
        Properties properties = new Properties();
        if (Files.notExists(FILE)) {
            Files.createDirectories(FILE.getParent());
            properties.setProperty("enabled", "true");
            properties.setProperty("combat.max-attacks-per-second", "28");
            properties.setProperty("alerts.cooldown-ms", "5000");
            try (OutputStream output = Files.newOutputStream(FILE)) {
                properties.store(output, "BaranAC configuration. Detection is alert-only; no automatic punishments.");
            }
        }

        try (InputStream input = Files.newInputStream(FILE)) {
            properties.load(input);
        }

        enabled = Boolean.parseBoolean(properties.getProperty("enabled", "true"));
        maxAttacksPerSecond = clamp(parseInt(properties, "combat.max-attacks-per-second", 28), 12, 60);
        alertCooldownMillis = clamp(parseLong(properties, "alerts.cooldown-ms", 5_000L), 1_000L, 60_000L);
    }

    private static int parseInt(Properties properties, String key, int fallback) {
        try {
            return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long parseLong(Properties properties, String key, long fallback) {
        try {
            return Long.parseLong(properties.getProperty(key, Long.toString(fallback)).trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static int maxAttacksPerSecond() {
        return maxAttacksPerSecond;
    }

    public static long alertCooldownMillis() {
        return alertCooldownMillis;
    }
}
