package com.targethud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public class TargetHudClient implements ClientModInitializer {
    private static boolean enabled = true;
    private static final double RANGE = 64.0;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("targethud").executes(c -> {
                enabled = !enabled;
                c.getSource().sendFeedback(Text.literal("TargetHUD: " + (enabled ? "ON" : "OFF")));
                return 1;
            })));

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            if (!enabled) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
            PlayerEntity target = findTarget(mc);
            if (target != null) draw(ctx, mc, target);
        });
    }

    private static PlayerEntity findTarget(MinecraftClient mc) {
        Entity cam = mc.getCameraEntity();
        if (cam == null) return null;
        Vec3d start = cam.getCameraPosVec(1.0F);
        Vec3d dir = cam.getRotationVec(1.0F);
        Vec3d end = start.add(dir.multiply(RANGE));
        Box box = cam.getBoundingBox().stretch(dir.multiply(RANGE)).expand(1.0);
        EntityHitResult hit = ProjectileUtil.raycast(cam, start, end, box,
            e -> e instanceof PlayerEntity && !e.isSpectator() && e != cam, RANGE * RANGE);
        if (hit == null || !(hit.getEntity() instanceof PlayerEntity p)) return null;
        BlockHitResult block = mc.world.raycast(new RaycastContext(start, hit.getPos(),
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, cam));
        if (block.getType() != HitResult.Type.MISS) return null;
        return p;
    }

    private static void draw(DrawContext ctx, MinecraftClient mc, PlayerEntity t) {
        TextRenderer tr = mc.textRenderer;
        int x = ctx.getScaledWindowWidth() / 2 + 16;
        int y = ctx.getScaledWindowHeight() / 2 - 32;
        int w = 140, h = 64;

        ctx.fill(x, y, x + w, y + h, 0xB0101014);
        ctx.drawText(tr, t.getName().getString(), x + 6, y + 5, 0xFFFFFFFF, true);

        float hp = t.getHealth();
        float max = Math.max(1.0F, t.getMaxHealth());
        ctx.drawText(tr, "HP: " + Math.round(hp), x + 6, y + 17, 0xFFAAAAAA, true);

        float ratio = MathHelper.clamp(hp / max, 0.0F, 1.0F);
        int bx = x + 6, by = y + 30, bw = w - 12;
        ctx.fill(bx, by, bx + bw, by + 4, 0xFF303036);
        int hpColor = 0xFF000000 | MathHelper.hsvToRgb(ratio / 3.0F, 1.0F, 1.0F);
        ctx.fill(bx, by, bx + Math.round(bw * ratio), by + 4, hpColor);

        ItemStack[] items = {
            t.getMainHandStack(),
            t.getOffHandStack(),
            t.getEquippedStack(EquipmentSlot.HEAD),
            t.getEquippedStack(EquipmentSlot.CHEST),
            t.getEquippedStack(EquipmentSlot.LEGS),
            t.getEquippedStack(EquipmentSlot.FEET)
        };
        for (int i = 0; i < items.length; i++) {
            ItemStack s = items[i];
            if (s.isEmpty()) continue;
            int ix = x + 6 + i * 22;
            int iy = y + 38;
            ctx.drawItem(s, ix, iy);
            if (s.isDamageable() && s.getMaxDamage() > 0) {
                float left = 1.0F - (float) s.getDamage() / s.getMaxDamage();
                left = MathHelper.clamp(left, 0.0F, 1.0F);
                ctx.fill(ix, iy + 17, ix + 16, iy + 19, 0xFF000000);
                int c = 0xFF000000 | MathHelper.hsvToRgb(left / 3.0F, 1.0F, 1.0F);
                ctx.fill(ix, iy + 17, ix + Math.round(16 * left), iy + 19, c);
            }
        }
    }
}
