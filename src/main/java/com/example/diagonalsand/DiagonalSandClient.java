package com.example.diagonalsand;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Diagonal Sand: elindeki kumu zemine çapraz (dama tahtası) düzeninde koyar.
 * R tuşu ile açılır/kapanır (Ayarlar > Kontroller'den değiştirilebilir).
 */
public class DiagonalSandClient implements ClientModInitializer {

    private static final int RADIUS = 4;          // etrafta kaç blok tarasın
    private static final double REACH = 4.5;      // en fazla erişim mesafesi
    private static final int DELAY_TICKS = 2;     // iki koyuş arası bekleme (sunucu için yavaş tut)

    private static KeyMapping toggleKey;
    private static boolean enabled = false;
    private static int cooldown = 0;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("diagonalsand", "main"));
        toggleKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.diagonalsand.toggle", GLFW.GLFW_KEY_R, category));

        ClientTickEvents.END_CLIENT_TICK.register(DiagonalSandClient::onTick);
    }

    private static void onTick(Minecraft mc) {
        while (toggleKey.consumeClick()) {
            enabled = !enabled;
            if (mc.player != null) {
                mc.player.displayClientMessage(
                        Component.literal("Diagonal Sand: " + (enabled ? "AÇIK" : "KAPALI")), true);
            }
        }

        if (!enabled || mc.player == null || mc.level == null || mc.gameMode == null) return;
        if (cooldown > 0) { cooldown--; return; }

        ItemStack held = mc.player.getMainHandItem();
        if (!held.is(Items.SAND) && !held.is(Items.RED_SAND)) return;

        BlockPos floorCenter = mc.player.blockPosition().below();
        Vec3 eye = mc.player.getEyePosition();

        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                BlockPos floor = floorCenter.offset(dx, 0, dz);

                // Çapraz düzen: sadece x+z çift olan bloklara koy
                if (((floor.getX() + floor.getZ()) & 1) != 0) continue;

                BlockPos target = floor.above();

                // Zemin dolu, hedef boş olmalı
                if (mc.level.getBlockState(floor).isAir()) continue;
                if (!mc.level.getBlockState(target).canBeReplaced()) continue;

                // Oyuncunun içine koymaya çalışma
                if (mc.player.getBoundingBox().intersects(new AABB(target))) continue;

                Vec3 hit = Vec3.atCenterOf(floor).add(0, 0.5, 0);
                if (eye.distanceToSqr(hit) > REACH * REACH) continue;

                BlockHitResult result = new BlockHitResult(hit, Direction.UP, floor, false);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, result);
                mc.player.swing(InteractionHand.MAIN_HAND);
                cooldown = DELAY_TICKS;
                return; // tick başına 1 blok
            }
        }
    }
}
