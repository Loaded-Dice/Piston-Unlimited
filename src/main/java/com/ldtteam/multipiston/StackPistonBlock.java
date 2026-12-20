package com.ldtteam.multipiston;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Stack piston block: same redstone handling as the multi-piston,
 * but places the blocks from its item slot instead of moving blocks of the world.
 */
public class StackPistonBlock extends MultiPistonBlock
{
    @Override
    protected void openGui(final Level level, final BlockPos pos, final Player player)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TileEntityStackPiston te)
        {
            player.openMenu(te, pos);
        }
    }

    @Override
    protected void onRemove(
      @NotNull final BlockState state,
      @NotNull final Level level,
      @NotNull final BlockPos pos,
      @NotNull final BlockState newState,
      final boolean movedByPiston)
    {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TileEntityStackPiston te)
        {
            // Blocks already placed stay in the world, only the rest is dropped
            Containers.dropContents(level, pos, te.getInventory());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull final BlockPos blockPos, @NotNull final BlockState blockState)
    {
        return new TileEntityStackPiston(blockPos, blockState);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull final Level level, @NotNull final BlockState state, @NotNull final BlockEntityType<T> type)
    {
        // Own block entity type, otherwise the parent ticker would never match
        return createTickerHelper(type, ModTileEntities.stackpiston.get(), (l, pos, s, te) -> te.tick());
    }
}
