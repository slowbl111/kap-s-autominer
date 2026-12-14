package automine;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.List;

/** The two corners the player sets, plus the cached lists the planner fills in. */
public class Selection {
    public BlockPos a, b;

    /** Every solid, breakable block still inside the region (drawn as white outlines). */
    public volatile List<BlockPos> remaining = List.of();
    /** Blocks the miner will actually aim at (1x1: every block, 3x3: drill centers). */
    public volatile List<BlockPos> targets = List.of();

    public boolean complete() {
        return a != null && b != null;
    }

    public void clear() {
        a = null;
        b = null;
        remaining = List.of();
        targets = List.of();
    }

    public BlockPos min() {
        return new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
    }

    public BlockPos max() {
        return new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
    }

    public long volume() {
        BlockPos mn = min(), mx = max();
        return (long) (mx.getX() - mn.getX() + 1) * (mx.getY() - mn.getY() + 1) * (mx.getZ() - mn.getZ() + 1);
    }

    public Box box() {
        BlockPos mn = min(), mx = max();
        return new Box(mn.getX(), mn.getY(), mn.getZ(), mx.getX() + 1, mx.getY() + 1, mx.getZ() + 1);
    }
}
