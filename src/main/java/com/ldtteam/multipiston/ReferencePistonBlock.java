package com.ldtteam.multipiston;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reference piston block: same GUI and redstone handling as the multipiston,
 * but copies the first input block to the output side instead of moving blocks.
 */
public class ReferencePistonBlock extends MultiPistonBlock {
    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull final BlockPos blockPos, @NotNull final BlockState blockState) {
        return new TileEntityReferencePiston(blockPos, blockState);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull final Level level, @NotNull final BlockState state, @NotNull final BlockEntityType<T> type) {
        // Own block entity type, otherwise the parent ticker would never match
        return createTickerHelper(type, ModTileEntities.referencepiston.get(), (l, pos, s, te) -> te.tick());
    }
}
