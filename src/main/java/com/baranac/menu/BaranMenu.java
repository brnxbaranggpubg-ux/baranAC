package com.baranac.menu;

import com.baranac.arena.ArenaManager;
import com.baranac.checks.BanService;
import com.baranac.checks.PlayerViolationService;
import com.baranac.config.BaranConfig;
import com.baranac.practice.PracticeSpawner;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.io.IOException;
import java.util.function.BiConsumer;

public final class BaranMenu {
    private BaranMenu() {}

    public static void open(ServerPlayerEntity player) {
        SimpleInventory inventory = new SimpleInventory(27);
        fill(inventory);
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, playerInventory, user) ->
                new GenericContainerScreenHandler(ScreenHandlerType.GENERIC_9X3, syncId, playerInventory, inventory, 3) {
                    @Override public boolean canUse(PlayerEntity p) { return true; }
                    @Override public ItemStack quickMove(PlayerEntity p, int slot) { return ItemStack.EMPTY; }
                    @Override public void onSlotClick(int slot, int button, SlotActionType action, PlayerEntity p) {
                        if (action == SlotActionType.PICKUP && slot >= 0 && slot < 27 && p instanceof ServerPlayerEntity staff) {
                            handleMain(staff, slot);
                        }
                    }
                }, Text.literal("BaranAC • Yönetim Paneli")));
    }

    public static void openInspect(ServerPlayerEntity staff, String targetName) {
        SimpleInventory inventory = new SimpleInventory(27);
        item(inventory, 11, Items.COMPASS, "Oyuncuya ışınlan: " + targetName);
        item(inventory, 13, Items.BARRIER, "Oyuncuyu yasakla: " + targetName);
        item(inventory, 15, Items.ARROW, "Yönetim paneline dön");
        playerMenu(staff, inventory, (user, slot) -> {
            if (slot == 11) {
                BanService.teleportStaff(user.getServer(), user.getGameProfile().getName(), targetName);
                user.sendMessage(Text.literal("[BaranAC] " + targetName + " oyuncusuna ışınlandın."), false);
                user.closeHandledScreen();
            } else if (slot == 13) {
                BanService.ban(user.getServer(), targetName, "BaranAC staff review");
                user.sendMessage(Text.literal("[BaranAC] " + targetName + " için ban komutu gönderildi."), false);
                user.closeHandledScreen();
            } else if (slot == 15) {
                open(user);
            }
        }, "BaranAC • İnceleme: " + targetName);
    }

    private static void playerMenu(ServerPlayerEntity player, SimpleInventory inventory,
                                   BiConsumer<ServerPlayerEntity, Integer> click, String title) {
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, playerInventory, user) ->
                new GenericContainerScreenHandler(ScreenHandlerType.GENERIC_9X3, syncId, playerInventory, inventory, 3) {
                    @Override public boolean canUse(PlayerEntity p) { return true; }
                    @Override public ItemStack quickMove(PlayerEntity p, int slot) { return ItemStack.EMPTY; }
                    @Override public void onSlotClick(int slot, int button, SlotActionType action, PlayerEntity p) {
                        if (action == SlotActionType.PICKUP && slot >= 0 && slot < 27 && p instanceof ServerPlayerEntity staff) {
                            click.accept(staff, slot);
                        }
                    }
                }, Text.literal(title)));
    }

    private static void fill(SimpleInventory inv) {
        for (int i = 0; i < 27; i++) item(inv, i, Items.GRAY_STAINED_GLASS_PANE, " ");
        item(inv, 4, Items.BOOK, "BaranAC durumunu göster");
        item(inv, 10, Items.ARMOR_STAND, "Test NPC oluştur");
        item(inv, 11, Items.ZOMBIE_HEAD, "Silahsız PvP antrenman botu");
        item(inv, 12, Items.BARRIER, "Antrenman botlarını kaldır");
        item(inv, 13, Items.IRON_CHESTPLATE, "Savunma antrenman kiti");
        item(inv, 14, Items.BLUE_WOOL, "Arena köşe 1 (pos1)");
        item(inv, 15, Items.RED_WOOL, "Arena köşe 2 (pos2)");
        item(inv, 16, Items.EMERALD_BLOCK, "Arena oluştur");
        item(inv, 17, Items.MAP, "Arena durumunu göster");
        item(inv, 18, Items.ANVIL, "Otomatik ban: " + (BaranConfig.isAutoBanEnabled() ? "AÇIK" : "KAPALI"));
        item(inv, 20, Items.SPYGLASS, "Son işaretlenen oyuncuyu incele");
    }

    private static void item(SimpleInventory inventory, int slot, Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name).styled(style -> style.withColor(Formatting.YELLOW)));
        inventory.setStack(slot, stack);
    }

    private static void handleMain(ServerPlayerEntity player, int slot) {
        try {
            switch (slot) {
                case 4 -> {
                    player.sendMessage(Text.literal("[BaranAC] GrimAC=" +
                            (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("grimac") ? "OK" : "YOK")
                            + " | Panda=" +
                            (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("panda-anti-exploit") ? "OK" : "YOK")
                            + " | Arena=" + ArenaManager.status()), false);
                    player.closeHandledScreen();
                }
                case 10 -> { player.closeHandledScreen(); PracticeSpawner.spawnNpc(player); }
                case 11 -> { player.closeHandledScreen(); PracticeSpawner.spawnBot(player); }
                case 12 -> { player.closeHandledScreen(); PracticeSpawner.clearBots(player.getServer()); }
                case 13 -> { player.closeHandledScreen(); PracticeSpawner.givePracticeKit(player); }
                case 14 -> { ArenaManager.setPos1(player); player.sendMessage(Text.literal("[BaranAC] Arena pos1 kaydedildi."), false); open(player); }
                case 15 -> { ArenaManager.setPos2(player); player.sendMessage(Text.literal("[BaranAC] Arena pos2 kaydedildi."), false); open(player); }
                case 16 -> { ArenaManager.create(); player.sendMessage(Text.literal("[BaranAC] Arena oluşturuldu."), false); open(player); }
                case 17 -> { player.sendMessage(Text.literal("[BaranAC] " + ArenaManager.status()), false); player.closeHandledScreen(); }
                case 18 -> {
                    BaranConfig.setAutoBanEnabled(!BaranConfig.isAutoBanEnabled());
                    player.sendMessage(Text.literal("[BaranAC] Otomatik ban " +
                            (BaranConfig.isAutoBanEnabled() ? "açıldı." : "kapatıldı.")), false);
                    open(player);
                }
                case 20 -> {
                    String target = PlayerViolationService.lastPlayerName();
                    if (target.isBlank()) {
                        player.sendMessage(Text.literal("[BaranAC] Henüz işaretlenen oyuncu yok."), false);
                        player.closeHandledScreen();
                    } else {
                        player.closeHandledScreen();
                        BanService.teleportStaff(player.getServer(), player.getGameProfile().getName(), target);
                        openInspect(player, target);
                    }
                }
                default -> { }
            }
        } catch (IOException | IllegalStateException exception) {
            player.sendMessage(Text.literal("[BaranAC] İşlem başarısız: " + exception.getMessage()), false);
        }
    }
}