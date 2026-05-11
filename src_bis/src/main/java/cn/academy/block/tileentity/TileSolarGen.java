package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.block.screen.SolarGenScreenHandler;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Solar Generator tile entity.
 * Literally ported from 1.12.2.
 */
public class TileSolarGen extends TileGeneratorBase implements ExtendedScreenHandlerFactory<BlockPos> {

    public TileSolarGen(BlockPos pos, BlockState state) {
        // bufferSize = 1000, bandwidth = 100 (MK2)
        super(ACBlockEntities.SOLAR_GEN, 1000, 100, pos, state);
    }

    @Override
    public double getGeneration(double required) {
        World world = this.getWorld();
        if (world == null) return 0;
        double brightLev = canGenerate() ? 1.0 : 0.0;
        brightLev *= world.isRaining() ? 0.2 : 1.0;

        return Math.min(required, brightLev * 3.0);
    }

    private boolean canGenerate() {
        World world = getWorld();
        if (world == null) return false;
        long time = world.getTimeOfDay() % 24000;
        boolean isDay = time >= 0 && time <= 12500;
        return isDay && world.isSkyVisible(getPos().up());
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayerEntity player) {
        return getPos();
    }

    @Override
    public Text getDisplayName() {
        return Text.translatable("block.academy.solar_gen");
    }

    @Nullable
    @Override
    public ScreenHandler createMenu(int syncId, PlayerInventory playerInventory, PlayerEntity player) {
        return new SolarGenScreenHandler(syncId, playerInventory, this);
    }
}
