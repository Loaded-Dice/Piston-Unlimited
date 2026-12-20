package com.ldtteam.multipiston;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import com.ldtteam.structurize.api.RotationMirror;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reference piston.
 * The first block on the input side serves as a template (it is never moved or consumed).
 * Powered:   places copies of the reference block on the output side, one per step, up to "range" blocks.
 * Unpowered: removes the placed copies again, starting with the farthest one.
 */
public class TileEntityReferencePiston extends TileEntityMultiPiston {
    /**
     * NBT tag constants.
     */
    public static final String TAG_PLACED_STATE     = "placedState";
    public static final String TAG_EXTENDED         = "extended";
    public static final String TAG_EXTEND_DIRECTION = "extendDirection";

    /**
     * Block state placed during the current extension (used to remove exactly these blocks again).
     */
    @Nullable
    private BlockState placedState = null;

    /**
     * Direction the copies were placed in (kept separately so a GUI change does not break the retraction).
     */
    @Nullable
    private Direction extendDirection = null;

    /**
     * Number of copies currently placed on the output side.
     */
    private int extended = 0;

    public TileEntityReferencePiston(final BlockPos pos, final BlockState state) {
        super(ModTileEntities.referencepiston.get(), pos, state);
    }

    /**
     * One movement step, called by the parent tick() according to the configured speed.
     */
    @Override
    public void handleTick() {
        if (level == null || progress >= range) { return; }

        if (on) { extendStep(); }
        else { retractStep(); }

        setChanged();
    }

    /**
     * Place the next copy of the reference block on the output side.
     */
    private void extendStep() {
        // Only the first block on the input side is used as reference
        final BlockPos refPos = worldPosition.relative(input, 1);

        // Keep the template of a running extension, so all copies are identical
        final BlockState reference = (extended > 0 && placedState != null) ? placedState : level.getBlockState(refPos);
        final Direction dir = (extended > 0 && extendDirection != null) ? extendDirection : output;

        if (extended >= range || !isValidReference(reference, refPos)) { progress = range; return; }

        final BlockPos target = worldPosition.relative(dir, extended + 1);
        if (!level.hasChunkAt(target)) { progress = range; return; }

        final BlockState targetState = level.getBlockState(target);
        if (!level.isEmptyBlock(target) && !targetState.liquid()) {
            // Path is blocked by a foreign block: stop extending here
            progress = range;
            return;
        }

        pushEntitiesIfNecessary(target, worldPosition);

        final BlockState newState = Block.updateFromNeighbourShapes(reference, level, target);
        level.setBlock(target, newState, Block.UPDATE_ALL);

        placedState = reference;
        extendDirection = dir;
        extended++;
        progress++;

        playPistonSound(SoundEvents.PISTON_EXTEND);
    }

    /**
     * Remove the farthest placed copy from the output side.
     */
    private void retractStep() {
        if (extended <= 0) { resetExtension(); return; }

        final Direction dir = extendDirection != null ? extendDirection : output;
        final BlockPos target = worldPosition.relative(dir, extended);

        // Only remove the block if it is still the one we placed (a player may have replaced it)
        if (placedState != null && level.hasChunkAt(target)
              && level.getBlockState(target).getBlock() == placedState.getBlock()) {
            level.removeBlock(target, false);
        }

        extended--;
        progress++;

        playPistonSound(SoundEvents.PISTON_CONTRACT);

        if (extended == 0) { resetExtension(); }
    }

    /**
     * Clear the extension state and mark the movement as finished.
     */
    private void resetExtension() {
        extended = 0;
        placedState = null;
        extendDirection = null;
        progress = range;
    }

    /**
     * Check whether a block may serve as reference.
     * Block entities (chests etc.) are excluded to avoid duplicating inventories/NBT.
     */
    private boolean isValidReference(final BlockState state, final BlockPos pos) {
        if (state.isAir()) { return false; }
        if (state.getBlock() instanceof EntityBlock) { return false; }
        if (state.getBlock() instanceof LiquidBlock) { return false; }
        if (state.getBlock() == Blocks.BEDROCK) { return false; }

        // Skip unbreakable blocks (barrier, end portal frame, ...)
        return state.getDestroySpeed(level, pos) >= 0;
    }

    @Override
    public void rotateAndMirror(final RotationMirror rotationMirror) {
        super.rotateAndMirror(rotationMirror);
        if (extendDirection != null && extendDirection.getAxis().isHorizontal()) {
            extendDirection = rotationMirror.mirror().mirror(rotationMirror.rotation().rotate(extendDirection));
        }
    }

    @Override
    public void loadAdditional(@NotNull final CompoundTag compound, final HolderLookup.Provider provider) {
        super.loadAdditional(compound, provider);

        extended = compound.getInt(TAG_EXTENDED);

        if (compound.contains(TAG_PLACED_STATE)) {
            placedState = NbtUtils.readBlockState(provider.lookupOrThrow(Registries.BLOCK), compound.getCompound(TAG_PLACED_STATE));
        }
        else {
            placedState = null;
        }

        if (compound.contains(TAG_EXTEND_DIRECTION)) { extendDirection = Direction.values()[compound.getInt(TAG_EXTEND_DIRECTION)]; }
        else { extendDirection = null; }
    }

    @Override
    public void saveAdditional(@NotNull final CompoundTag compound, final HolderLookup.Provider provider) {
        super.saveAdditional(compound, provider);

        compound.putInt(TAG_EXTENDED, extended);
        if (placedState != null) { compound.put(TAG_PLACED_STATE, NbtUtils.writeBlockState(placedState)); }
        if (extendDirection != null) { compound.putInt(TAG_EXTEND_DIRECTION, extendDirection.ordinal()); }
    }
}
