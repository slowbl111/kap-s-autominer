package automine;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * The "math" part.
 *
 * 1x1 (normal pickaxe): every solid block in the region is its own target.
 *
 * 3x3 (drill): the region is cut into 3x3 tiles in the plane you are mining
 * (perpendicular to the mining axis). The target for each tile is its CENTER
 * block, so the crosshair always sits in the middle of the 3x3 the drill breaks.
 * Edge tiles are shifted inward so they overlap instead of leaving gaps.
 * Any block a tile didn't cover (e.g. the center was already air) becomes a
 * 1x1 fallback target so nothing is left behind.
 */
public final class Planner {
    public static final long MAX_VOLUME = 40_000;

    private Planner() {}

    public static void refresh(ClientWorld w, Selection s, boolean three, Direction.Axis axis) {
        if (!s.complete() || s.volume() > MAX_VOLUME) {
            s.remaining = List.of();
            s.targets = List.of();
            return;
        }

        BlockPos mn = s.min(), mx = s.max();
        LongOpenHashSet rem = new LongOpenHashSet();
        List<BlockPos> remaining = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();

        for (int x = mn.getX(); x <= mx.getX(); x++) {
            for (int y = mn.getY(); y <= mx.getY(); y++) {
                for (int z = mn.getZ(); z <= mx.getZ(); z++) {
                    m.set(x, y, z);
                    BlockState st = w.getBlockState(m);
                    if (st.isAir() || !st.getFluidState().isEmpty()) continue;
                    if (st.getHardness(w, m) < 0) continue; // bedrock etc.
                    rem.add(m.asLong());
                    remaining.add(m.toImmutable());
                }
            }
        }

        List<BlockPos> targets = new ArrayList<>();

        if (!three) {
            targets.addAll(remaining);
        } else {
            int ax = axis.ordinal(); // X=0, Y=1, Z=2
            int u = (ax + 1) % 3, v = (ax + 2) % 3;
            int[] lo = {mn.getX(), mn.getY(), mn.getZ()};
            int[] hi = {mx.getX(), mx.getY(), mx.getZ()};

            List<Integer> us = centers(lo[u], hi[u]);
            List<Integer> vs = centers(lo[v], hi[v]);
            LongOpenHashSet covered = new LongOpenHashSet();

            for (int layer = lo[ax]; layer <= hi[ax]; layer++) {
                for (int cu : us) {
                    for (int cv : vs) {
                        int[] c = new int[3];
                        c[ax] = layer;
                        c[u] = cu;
                        c[v] = cv;
                        long key = BlockPos.asLong(c[0], c[1], c[2]);
                        if (!rem.contains(key)) continue; // center must be solid to aim at it
                        targets.add(new BlockPos(c[0], c[1], c[2]));
                        for (int du = -1; du <= 1; du++) {
                            for (int dv = -1; dv <= 1; dv++) {
                                int[] q = c.clone();
                                q[u] += du;
                                q[v] += dv;
                                covered.add(BlockPos.asLong(q[0], q[1], q[2]));
                            }
                        }
                    }
                }
            }
            // anything a drill tile did not reach -> mine it 1x1
            for (BlockPos p : remaining) {
                if (!covered.contains(p.asLong())) targets.add(p);
            }
        }

        s.remaining = remaining;
        s.targets = targets;
    }

    /** Tile centers along one dimension, 3 apart, last one pulled inward so the edge is covered. */
    static List<Integer> centers(int min, int max) {
        List<Integer> out = new ArrayList<>();
        int len = max - min + 1;
        if (len <= 3) {
            out.add(min + len / 2);
            return out;
        }
        int c = min + 1;
        while (true) {
            out.add(c);
            if (c + 1 >= max) break;
            c += 3;
            if (c + 1 > max) c = max - 1;
        }
        return out;
    }
}
