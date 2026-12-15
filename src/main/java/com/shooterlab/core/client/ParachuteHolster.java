package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Freefall / parachute (CodArmor states 7 and 8): the held item is moved out of the hotbar slot with a real
 * inventory swap (so the normal put-away animation plays and the hand is empty), and swapped back after landing.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ParachuteHolster {
    private static int hotbarIdx = -1, menuSlot = -1, outTicks, wait;

    static void reset() { hotbarIdx = -1; menuSlot = -1; outTicks = 0; wait = 0; }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try { onTick0(e); } catch (Throwable ignored) { }
    }

    private static void onTick0(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || !CodArmorLink.present()) { hotbarIdx = -1; return; }
        if (wait > 0) { wait--; return; }
        int st = CodArmorLink.state();
        boolean air = st == 7 || st == 8;
        Inventory inv = p.getInventory();
        if (air) {
            outTicks = 0;
            if (hotbarIdx < 0 && !inv.getItem(inv.selected).isEmpty()) {
                int sel = inv.selected;
                // 1) empty main-inventory slot -> real swap
                int free = -1;
                for (int i = 9; i < 36; i++) if (inv.getItem(i).isEmpty()) { free = i; break; }
                if (free >= 0) {
                    mc.gameMode.handleInventoryMouseClick(0, free, sel, ClickType.SWAP, p);
                    hotbarIdx = sel; menuSlot = free; wait = 2;
                    return;
                }
                // 2) empty hotbar slot -> just select it
                for (int i = 0; i < 9; i++) {
                    if (inv.getItem(i).isEmpty()) { hotbarIdx = sel; menuSlot = -2; inv.selected = i; wait = 2; return; }
                }
            }
        } else if (hotbarIdx >= 0) {
            if (++outTicks >= 3) {
                if (menuSlot >= 0) {
                    if (inv.getItem(hotbarIdx).isEmpty() && !inv.getItem(menuSlot).isEmpty()) {
                        mc.gameMode.handleInventoryMouseClick(0, menuSlot, hotbarIdx, ClickType.SWAP, p);
                    }
                    inv.selected = hotbarIdx;
                } else if (menuSlot == -2) {
                    inv.selected = hotbarIdx;
                }
                hotbarIdx = -1; menuSlot = -1; wait = 2;
            }
        }
    }
}
