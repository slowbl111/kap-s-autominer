package automine;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * White outlines: one box around the whole region + one per block that still has to be mined.
 * All rendering lives in this one file so it is easy to patch if a mapping name differs.
 */
public final class SelectionRenderer {
    private static final int MAX_BLOCK_OUTLINES = 4000;

    private SelectionRenderer() {}

    public static void render(WorldRenderContext ctx) {
        Selection s = AutoMineClient.SEL;
        if (s.a == null) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d cam = mc.gameRenderer.getCamera().getPos();
        MatrixStack m = ctx.matrices();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getLines());

        m.push();
        m.translate(-cam.x, -cam.y, -cam.z);

        if (s.b == null) {
            VertexRendering.drawBox(m, vc, new Box(s.a).expand(0.003), 1f, 1f, 1f, 1f);
        } else {
            // whole area
            VertexRendering.drawBox(m, vc, s.box().expand(0.004), 1f, 1f, 1f, 1f);
            // every block the miner still has to break
            List<BlockPos> rem = s.remaining;
            int n = Math.min(rem.size(), MAX_BLOCK_OUTLINES);
            for (int i = 0; i < n; i++) {
                VertexRendering.drawBox(m, vc, new Box(rem.get(i)).expand(0.002), 1f, 1f, 1f, 0.8f);
            }
        }

        m.pop();
    }
}
