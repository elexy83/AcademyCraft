package cn.academy.enemy;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * The rare appearances of the bosses who are someone (Sogiita Gunha, Kuroyoru Umidori): anywhere, at any time, near a
 * player, only one of each at a time (UniqueState).
 */
public final class RareAppearances {

    private RareAppearances() {}

    /**
     * Every minute (second: the tick of it, each boss its own), for each player of this world, one chance in chance that the
     * boss appears near him (spawnNear: true if it did), if it isn't already somewhere.
     */
    public static void tick(ServerWorld w, int second, int chance, String who, BiPredicate<ServerWorld, PlayerEntity> spawnNear) {
        if (w.getTime() % 1200 != second || w.getDifficulty() == Difficulty.PEACEFUL ||
                !w.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) {
            return;
        }
        MinecraftServer server = w.getServer();
        if (!UniqueState.get(server, who).isFree(UniqueState.now(server))) {
            return;
        }
        List<ServerPlayerEntity> players = new ArrayList<>(w.getPlayers(p -> p.isAlive() && !p.isSpectator()));
        for (int i = players.size() - 1; i > 0; --i) {   // in a random order
            int j = w.random.nextInt(i + 1);
            ServerPlayerEntity x = players.get(i);
            players.set(i, players.get(j));
            players.set(j, x);
        }
        for (ServerPlayerEntity p : players) {
            if (w.random.nextInt(chance) == 0 && spawnNear.test(w, p)) {
                return;
            }
        }
    }

    /** A place to stand between min and max blocks from the player, on any ground, outside or in a cave (one try). */
    @Nullable
    public static BlockPos findPlace(ServerWorld w, PlayerEntity p, double min, double max) {
        Random r = w.random;
        double a = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min);
        return findGround(w, BlockPos.ofFloored(p.getX() + Math.cos(a) * d, p.getY() + r.nextInt(17) - 8,
                p.getZ() + Math.sin(a) * d), 12);
    }

    /**
     * A place to stand near pos, searching up and down: a full block under two free blocks, no fluid, where the
     * entities tick, inside the border.
     */
    @Nullable
    public static BlockPos findGround(ServerWorld w, BlockPos pos, int range) {
        for (int i = 0; i <= range * 2; ++i) {
            int dy = (i & 1) == 0 ? i / 2 : -(i + 1) / 2;
            BlockPos feet = pos.up(dy), below = feet.down();
            if (feet.getY() <= w.getBottomY() || feet.getY() + 2 >= w.getTopY() || !w.shouldTickEntity(feet) ||
                    !w.getWorldBorder().contains(feet)) {
                continue;
            }
            BlockState b = w.getBlockState(below);
            if (!b.isSideSolidFullSquare(w, below, Direction.UP) || !w.getFluidState(below).isEmpty()) {
                continue;
            }
            if (!w.getBlockState(feet).getCollisionShape(w, feet).isEmpty() ||
                    !w.getBlockState(feet.up()).getCollisionShape(w, feet.up()).isEmpty() || !w.getFluidState(feet).isEmpty()) {
                continue;
            }
            return feet;
        }
        return null;
    }

}
