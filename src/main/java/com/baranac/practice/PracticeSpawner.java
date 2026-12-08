package com.baranac.practice;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class PracticeSpawner {
    private static final Set<UUID> BOTS = new HashSet<>();
    private static final String BOT_TAG = "baranac_training_bot";

    private PracticeSpawner() {}

    public static void spawnNpc(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        var pos = player.getPos().add(player.getRotationVec(1.0F).multiply(2.5));
        ArmorStandEntity npc = new ArmorStandEntity(world, pos.x, pos.y, pos.z);
        npc.setCustomName(Text.literal("§6BaranAC • Test NPC"));
        npc.setCustomNameVisible(true);
        npc.setNoGravity(true);
        npc.setInvulnerable(false);
        world.spawnEntity(npc);
        player.sendMessage(Text.literal("[BaranAC] Test NPC oluşturuldu."), false);
    }

    public static void spawnBot(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        var pos = player.getPos().add(player.getRotationVec(1.0F).multiply(3.0));
        ZombieEntity bot = new ZombieEntity(EntityType.ZOMBIE, world);
        bot.refreshPositionAndAngles(pos.x, pos.y, pos.z, player.getYaw(), 0.0F);
        bot.setCustomName(Text.literal("§cBaranAC • PvP Training Bot"));
        bot.setCustomNameVisible(true);
        bot.setCanPickUpLoot(false);
        bot.setPersistent();
        bot.addCommandTag(BOT_TAG);
        world.spawnEntity(bot);
        BOTS.add(bot.getUuid());
        player.sendMessage(Text.literal("[BaranAC] Silahsız AI antrenman botu oluşturuldu."), false);
    }

    public static void clearBots(MinecraftServer server) {
        int removed = 0;
        for (UUID id : Set.copyOf(BOTS)) {
            for (ServerWorld world : server.getWorlds()) {
                Entity entity = world.getEntity(id);
                if (entity != null) {
                    entity.discard();
                    removed++;
                    break;
                }
            }
        }
        BOTS.clear();
        final int count = removed;
        server.getPlayerManager().getPlayerList().stream()
                .filter(p -> p.hasPermissionLevel(2))
                .forEach(p -> p.sendMessage(Text.literal("[BaranAC] " + count + " antrenman botu kaldırıldı."), false));
    }

    public static void givePracticeKit(ServerPlayerEntity player) {
        give(player, new ItemStack(Items.IRON_HELMET));
        give(player, new ItemStack(Items.IRON_CHESTPLATE));
        give(player, new ItemStack(Items.IRON_LEGGINGS));
        give(player, new ItemStack(Items.IRON_BOOTS));
        give(player, new ItemStack(Items.BREAD, 16));
        give(player, new ItemStack(Items.COOKED_BEEF, 8));
        player.sendMessage(Text.literal("[BaranAC] Savunma ve yiyecek antrenman kiti verildi."), false);
    }

    private static void give(ServerPlayerEntity player, ItemStack stack) {
        if (!player.getInventory().insertStack(stack)) player.dropItem(stack, false);
    }
}