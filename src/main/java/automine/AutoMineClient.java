package automine;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class AutoMineClient implements ClientModInitializer {
    public enum Mode { AUTO, ONE_BY_ONE, THREE_BY_THREE }

    public static final Selection SEL = new Selection();
    public static boolean enabled = false;
    public static Mode mode = Mode.AUTO;

    private static Direction.Axis axis = Direction.Axis.Z;
    private static BlockPos current;
    private static int tickCounter, msgCooldown;

    private static KeyBinding setA, setB, toggle, clear, cycle;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("automine", "main"));
        setA = key("set_corner_1", GLFW.GLFW_KEY_Z, cat);
        setB = key("set_corner_2", GLFW.GLFW_KEY_X, cat);
        toggle = key("toggle", GLFW.GLFW_KEY_V, cat);
        clear = key("clear", GLFW.GLFW_KEY_C, cat);
        cycle = key("cycle_mode", GLFW.GLFW_KEY_M, cat);

        ClientTickEvents.END_CLIENT_TICK.register(AutoMineClient::onTick);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(SelectionRenderer::render);
    }

    private static KeyBinding key(String id, int code, KeyBinding.Category cat) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.automine." + id, InputUtil.Type.KEYSYM, code, cat));
    }

    // ------------------------------------------------------------------ tick

    private static void onTick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p == null || w == null) {
            enabled = false;
            return;
        }

        while (setA.wasPressed()) setCorner(mc, p, true);
        while (setB.wasPressed()) setCorner(mc, p, false);
        while (cycle.wasPressed()) {
            mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
            msg(p, "AutoMine mode: " + mode.name().toLowerCase(Locale.ROOT).replace('_', ' '));
        }
        while (clear.wasPressed()) {
            SEL.clear();
            enabled = false;
            current = null;
            msg(p, "AutoMine: selection cleared");
        }
        while (toggle.wasPressed()) {
            if (!SEL.complete()) {
                msg(p, "Set both corners first (Z and X)");
            } else {
                enabled = !enabled;
                current = null;
                if (enabled) {
                    axis = dominantAxis(p.getRotationVec(1f));
                    Planner.refresh(w, SEL, isThree(p), axis);
                }
                msg(p, enabled ? "AutoMine ON (" + (isThree(p) ? "3x3" : "1x1") + ")" : "AutoMine OFF");
            }
        }

        if (!SEL.complete()) return;

        boolean three = isThree(p);
        if (tickCounter++ % 4 == 0) Planner.refresh(w, SEL, three, axis);

        if (!enabled || mc.currentScreen != null || mc.interactionManager == null) return;

        if (SEL.targets.isEmpty()) {
            enabled = false;
            current = null;
            mc.interactionManager.cancelBlockBreaking();
            msg(p, "AutoMine: area is cleared");
            return;
        }

        mine(mc, p, w);
    }

    // ---------------------------------------------------------------- mining

    private static void mine(MinecraftClient mc, ClientPlayerEntity p, ClientWorld w) {
        Vec3d eye = p.getEyePos();
        double reach = p.getBlockInteractionRange() - 0.2;

        BlockPos target = null;
        Direction face = null;

        // keep the block we are already breaking
        if (current != null && !w.getBlockState(current).isAir()) {
            BlockHitResult hit = check(w, p, eye, current, reach);
            if (hit != null) {
                target = current;
                face = hit.getSide();
            }
        }

        // otherwise pick the nearest reachable, unobstructed target
        if (target == null) {
            List<BlockPos> sorted = new ArrayList<>(SEL.targets);
            sorted.sort(Comparator.comparingDouble(b -> Vec3d.ofCenter(b).squaredDistanceTo(eye)));
            int tries = 0;
            for (BlockPos b : sorted) {
                if (tries++ > 300) break;
                BlockHitResult hit = check(w, p, eye, b, reach);
                if (hit != null) {
                    target = b;
                    face = hit.getSide();
                    break;
                }
            }
        }

        if (target == null) {
            current = null;
            mc.interactionManager.cancelBlockBreaking();
            if (msgCooldown-- <= 0) {
                msg(p, "AutoMine: nothing in reach - move closer (" + SEL.remaining.size() + " blocks left)");
                msgCooldown = 40;
            }
            return;
        }

        current = target;
        aim(p, eye, Vec3d.ofCenter(target)); // crosshair dead-center on the block (drill center in 3x3)
        mc.interactionManager.updateBlockBreakingProgress(target, face);
        p.swingHand(Hand.MAIN_HAND);
    }

    private static BlockHitResult check(ClientWorld w, ClientPlayerEntity p, Vec3d eye, BlockPos pos, double reach) {
        Vec3d c = Vec3d.ofCenter(pos);
        if (eye.squaredDistanceTo(c) > reach * reach) return null;
        BlockHitResult h = w.raycast(new RaycastContext(eye, c,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, p));
        return h.getType() == HitResult.Type.BLOCK && h.getBlockPos().equals(pos) ? h : null;
    }

    private static void aim(ClientPlayerEntity p, Vec3d eye, Vec3d to) {
        double dx = to.x - eye.x, dy = to.y - eye.y, dz = to.z - eye.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90f;
        float pitch = (float) -(MathHelper.atan2(dy, h) * 180.0 / Math.PI);
        p.setYaw(yaw);
        p.setPitch(MathHelper.clamp(pitch, -90f, 90f));
    }

    // --------------------------------------------------------------- helpers

    private static void setCorner(MinecraftClient mc, ClientPlayerEntity p, boolean first) {
        if (mc.crosshairTarget instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = h.getBlockPos();
            if (first) SEL.a = pos; else SEL.b = pos;
            if (SEL.complete() && SEL.volume() > Planner.MAX_VOLUME) {
                msg(p, "Area too big (max " + Planner.MAX_VOLUME + " blocks)");
                if (first) SEL.a = null; else SEL.b = null;
                return;
            }
            msg(p, "Corner " + (first ? "1" : "2") + " set: " + pos.toShortString());
            Planner.refresh(mc.world, SEL, isThree(p), axis);
        } else {
            msg(p, "Look at a block to set a corner");
        }
    }

    private static boolean isThree(ClientPlayerEntity p) {
        switch (mode) {
            case ONE_BY_ONE: return false;
            case THREE_BY_THREE: return true;
            default:
                ItemStack s = p.getMainHandStack();
                String id = Registries.ITEM.getId(s.getItem()).getPath().toLowerCase(Locale.ROOT);
                String name = s.getName().getString().toLowerCase(Locale.ROOT);
                return id.contains("drill") || id.contains("hammer") || name.contains("drill") || name.contains("hammer");
        }
    }

    private static Direction.Axis dominantAxis(Vec3d look) {
        double ax = Math.abs(look.x), ay = Math.abs(look.y), az = Math.abs(look.z);
        if (ay >= ax && ay >= az) return Direction.Axis.Y;
        return ax >= az ? Direction.Axis.X : Direction.Axis.Z;
    }

    private static void msg(ClientPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s), true);
    }
}
