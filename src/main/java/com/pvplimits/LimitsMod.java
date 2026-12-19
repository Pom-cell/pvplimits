package com.pvplimits;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Limits: Protection max 3, Sharpness max 4, Strength max level 1 (no Strength II).
 * Every few ticks each player's items are checked and anything above the caps is lowered.
 */
public class LimitsMod implements ModInitializer {
    public static final int MAX_PROTECTION = 3;
    public static final int MAX_SHARPNESS = 4;
    public static final int MAX_STRENGTH_AMPLIFIER = 0;   // 0 = Strength I

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 5 != 0) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                capStrength(p);
                for (int i = 0; i < p.getInventory().getContainerSize(); i++) capStack(p.getInventory().getItem(i));
                for (EquipmentSlot s : EquipmentSlot.values()) capStack(p.getItemBySlot(s));
                capStack(p.containerMenu.getCarried());                      // item held on the cursor
            }
        });
    }

    private static void capStack(ItemStack s) {
        if (s == null || s.isEmpty()) return;
        cap(s, DataComponents.ENCHANTMENTS);          // tools and armor
        cap(s, DataComponents.STORED_ENCHANTMENTS);   // enchanted books
    }

    private static void cap(ItemStack s, DataComponentType<ItemEnchantments> type) {
        ItemEnchantments e = s.get(type);
        if (e == null || e.isEmpty()) return;
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(e);
        boolean changed = false;
        for (Holder<Enchantment> h : e.keySet()) {
            int lvl = e.getLevel(h);
            if (h.is(Enchantments.PROTECTION) && lvl > MAX_PROTECTION) { m.set(h, MAX_PROTECTION); changed = true; }
            else if (h.is(Enchantments.SHARPNESS) && lvl > MAX_SHARPNESS) { m.set(h, MAX_SHARPNESS); changed = true; }
        }
        if (changed) s.set(type, m.toImmutable());
    }

    /** Strength II (potions, beacons, anything) is turned back into Strength I with the same time left. */
    private static void capStrength(ServerPlayer p) {
        MobEffectInstance inst = p.getEffect(MobEffects.STRENGTH);
        if (inst == null || inst.getAmplifier() <= MAX_STRENGTH_AMPLIFIER) return;
        int duration = inst.getDuration();
        boolean ambient = inst.isAmbient(), visible = inst.isVisible(), icon = inst.showIcon();
        p.removeEffect(MobEffects.STRENGTH);       // must be removed first, or the stronger level is kept hidden underneath
        p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, duration, MAX_STRENGTH_AMPLIFIER, ambient, visible, icon));
    }
}
