package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** While freefalling / parachuting (CodArmor states 7 and 8) put the held item away; take it back on landing. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ParachuteHolster {
    private static int saved = -1;
    private static int outTicks;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !CodArmorLink.present()) { saved = -1; return; }
        int st = CodArmorLink.state();
        boolean air = st == 7 || st == 8;
        Inventory inv = p.getInventory();
        if (air) {
            outTicks = 0;
            if (saved < 0 && !inv.getItem(inv.selected).isEmpty()) {
                for (int i = 0; i < 9; i++) {
                    if (inv.getItem(i).isEmpty()) { saved = inv.selected; inv.selected = i; break; }
                }
            }
        } else if (saved >= 0) {
            if (++outTicks >= 3) {
                if (inv.selected != saved && inv.getItem(inv.selected).isEmpty()) inv.selected = saved;
                saved = -1;
            }
        }
    }
}
