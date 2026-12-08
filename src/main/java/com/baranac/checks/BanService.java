package com.baranac.checks;

import net.minecraft.server.MinecraftServer;

public final class BanService {
    private BanService() {}

    public static boolean ban(MinecraftServer server, String username, String reason) {
        if (server == null) return false;
        String name = safeName(username);
        if (name.isEmpty()) return false;
        String cleanReason = (reason == null ? "BaranAC staff action" : reason)
                .replace('\n', ' ').replace('\r', ' ').replace('"', '\'').trim();
        if (cleanReason.isEmpty()) cleanReason = "BaranAC staff action";
        server.getCommandManager().executeWithPrefix(server.getCommandSource(), "ban " + name + " " + cleanReason);
        return true;
    }

    public static boolean unban(MinecraftServer server, String username) {
        if (server == null) return false;
        String name = safeName(username);
        if (name.isEmpty()) return false;
        server.getCommandManager().executeWithPrefix(server.getCommandSource(), "pardon " + name);
        return true;
    }

    public static boolean teleportStaff(MinecraftServer server, String staff, String target) {
        if (server == null) return false;
        String staffName = safeName(staff);
        String targetName = safeName(target);
        if (staffName.isEmpty() || targetName.isEmpty()) return false;
        server.getCommandManager().executeWithPrefix(server.getCommandSource(), "tp " + staffName + " " + targetName);
        return true;
    }

    private static String safeName(String value) {
        if (value == null) return "";
        String clean = value.trim();
        return clean.matches("[A-Za-z0-9_]{3,16}") ? clean : "";
    }
}