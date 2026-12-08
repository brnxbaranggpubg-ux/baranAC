package com.baranac.arena;

import com.baranac.config.BaranConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.network.ServerPlayerEntity;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ArenaManager {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("baranac/arena.properties");
    private static boolean active;
    private static String dimension = "";
    private static int x1, y1, z1, x2, y2, z2;
    private static boolean pos1Set, pos2Set;

    private ArenaManager() {}

    public static synchronized void load() throws IOException {
        if (Files.notExists(FILE)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) { p.load(in); }
        active = Boolean.parseBoolean(p.getProperty("active", "false"));
        dimension = p.getProperty("dimension", "");
        pos1Set = Boolean.parseBoolean(p.getProperty("pos1.set", "false"));
        pos2Set = Boolean.parseBoolean(p.getProperty("pos2.set", "false"));
        x1 = integer(p, "pos1.x"); y1 = integer(p, "pos1.y"); z1 = integer(p, "pos1.z");
        x2 = integer(p, "pos2.x"); y2 = integer(p, "pos2.y"); z2 = integer(p, "pos2.z");
    }

    public static synchronized void setPos1(ServerPlayerEntity player) throws IOException {
        dimension = player.getServerWorld().getRegistryKey().getValue().toString();
        x1 = player.getBlockX(); y1 = player.getBlockY(); z1 = player.getBlockZ();
        pos1Set = true;
        save();
    }

    public static synchronized void setPos2(ServerPlayerEntity player) throws IOException {
        String current = player.getServerWorld().getRegistryKey().getValue().toString();
        if (pos1Set && !dimension.equals(current)) throw new IllegalStateException("İki köşe aynı boyutta olmalı.");
        dimension = current;
        x2 = player.getBlockX(); y2 = player.getBlockY(); z2 = player.getBlockZ();
        pos2Set = true;
        save();
    }

    public static synchronized void create() throws IOException {
        if (!pos1Set || !pos2Set) throw new IllegalStateException("Önce /baranac arena pos1 ve pos2 kullan.");
        active = true;
        save();
    }

    public static synchronized void remove() throws IOException {
        active = false; pos1Set = false; pos2Set = false; save();
    }

    public static synchronized boolean contains(ServerPlayerEntity player) {
        if (!active || !pos1Set || !pos2Set) return false;
        if (!dimension.equals(player.getServerWorld().getRegistryKey().getValue().toString())) return false;
        return player.getBlockX() >= Math.min(x1, x2) && player.getBlockX() <= Math.max(x1, x2)
                && player.getBlockY() >= Math.min(y1, y2) && player.getBlockY() <= Math.max(y1, y2)
                && player.getBlockZ() >= Math.min(z1, z2) && player.getBlockZ() <= Math.max(z1, z2);
    }

    public static boolean allowPvp(ServerPlayerEntity attacker, ServerPlayerEntity victim) {
        return !BaranConfig.restrictPvpToArena() || (contains(attacker) && contains(victim));
    }

    public static synchronized String status() {
        if (!active) return "Arena pasif. pos1/pos2 belirleyip create kullan.";
        return "Arena aktif | Boyut=" + dimension + " | " + x1 + "," + y1 + "," + z1 + " -> " + x2 + "," + y2 + "," + z2;
    }

    private static int integer(Properties p, String key) {
        try { return Integer.parseInt(p.getProperty(key, "0")); }
        catch (RuntimeException ignored) { return 0; }
    }

    private static synchronized void save() throws IOException {
        Files.createDirectories(FILE.getParent());
        Properties p = new Properties();
        p.setProperty("active", Boolean.toString(active));
        p.setProperty("dimension", dimension);
        p.setProperty("pos1.set", Boolean.toString(pos1Set));
        p.setProperty("pos2.set", Boolean.toString(pos2Set));
        p.setProperty("pos1.x", Integer.toString(x1)); p.setProperty("pos1.y", Integer.toString(y1)); p.setProperty("pos1.z", Integer.toString(z1));
        p.setProperty("pos2.x", Integer.toString(x2)); p.setProperty("pos2.y", Integer.toString(y2)); p.setProperty("pos2.z", Integer.toString(z2));
        try (OutputStream out = Files.newOutputStream(FILE)) { p.store(out, "BaranAC PvP arena corners"); }
    }
}