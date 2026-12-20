package com.ldtteam.multipiston;

import com.google.common.primitives.Ints;
import com.ldtteam.structurize.api.IRotatableBlockEntity;
import com.ldtteam.structurize.api.RotationMirror;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.level.PistonEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static net.minecraft.core.Direction.*;

/**
 * This Class is about the multipiston TileEntity which takes care of pushing others around (In a non mean way).
 */
public class TileEntityMultiPiston extends BlockEntity implements IRotatableBlockEntity
{
    /**
     * NBT tag constants for multipiston tileEntities.
     */
    public static final String TAG_INPUT            = "input";
    public static final String TAG_RANGE            = "range";
    public static final String TAG_DIRECTION        = "direction";
    public static final String TAG_LENGTH           = "length";
    public static final String TAG_PROGRESS         = "progress";
    public static final String TAG_OUTPUT_DIRECTION = "outputDirection";
    public static final String TAG_SPEED            = "speed";

    /**
     * Volume to play at.
     */
    public static final double VOLUME = 0.5D;

    /**
     * The base pitch, add more to this to change the sound.
     */
    public static final double PITCH = 0.8D;

    /**
     * Min block speed.
     */
    private static final int MIN_SPEED = 1;

    /**
     * Default gate and bridge range.
     */
    public static final int DEFAULT_RANGE = 3;

    /**
     * Default gate and bridge range.
     */
    public static final int DEFAULT_SPEED = 5;

    /**
     * The last redstone state which got in.
     */
    protected boolean on = false;

    /**
     * The direction it should push or pull rom.
     */
    protected Direction input = UP;

    /**
     * The output direction.
     */
    protected Direction output = DOWN;

    /**
     * The range it should pull to.
     */
    protected int range = DEFAULT_RANGE;

    /**
     * The direction it is going to.
     */
    protected Direction currentDirection;

    /**
     * The progress it has made.
     */
    protected int progress = 0;

    /**
     * Amount of ticks passed.
     */
    private int ticksPassed = 0;

    /**
     * Speed of the multipiston, min 1, max see ServerConfig.
     */
    private int speed = DEFAULT_SPEED;

    public TileEntityMultiPiston(final BlockPos pos, final BlockState state)
    {
        super(ModTileEntities.multipiston.get(), pos, state);
    }

    /**
     * Constructor for subclasses that register their own block entity type (e.g. the stack piston).
     *
     * @param type  the block entity type.
     * @param pos   the position.
     * @param state the block state.
     */
    protected TileEntityMultiPiston(final BlockEntityType<?> type, final BlockPos pos, final BlockState state)
    {
        super(type, pos, state);
    }

    /**
     * Handle redstone input.
     *
     * @param signal true if positive.
     */
    public void handleRedstone(final boolean signal)
    {
        if (speed == 0)
        {
            speed = DEFAULT_SPEED;
        }

        if (signal != on && progress == range)
        {
            on = signal;
            // Fixed inverted logic: when powered, blocks are taken from the input side and moved to the output side.
            // When unpowered, they are moved back from the output side to the input side.
            if (signal)
            {
                currentDirection = input;
            }
            else
            {
                currentDirection = output;
            }
            progress = 0;
        }
    }

    /**
     * Local tick method.
     */
    public void tick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        if (currentDirection == null && progress < range)
        {
            progress = range;
        }

        if (progress >= range)
        {
            // Re-sync with the actual redstone state once a movement has finished,
            // so a signal change during the animation is not lost.
            handleRedstone(level.hasNeighborSignal(worldPosition));
        }

        if (progress < range)
        {
            if (ticksPassed % getTicksPerStep() == 0)
            {
                handleTick();
                ticksPassed = 1;
            }
            ticksPassed++;
        }
    }

    /**
     * Ticks between two steps: speed 1 = 20 ticks, speed 11 = every tick.
     *
     * @return the ticks, at least 1.
     */
    protected int getTicksPerStep()
    {
        return Math.max(1, 20 / Math.max(1, speed));
    }

    /**
     * Check if the pistons are able to move a block.
     *
     * @param state the block.
     * @return true if so.
     */
    protected static boolean isMovable(final BlockState state)
    {
        final Block block = state.getBlock();
        final PushReaction reaction = state.getPistonPushReaction();
        if (block == Blocks.AIR || block == Blocks.BEDROCK
              || reaction == PushReaction.IGNORE || reaction == PushReaction.DESTROY || reaction == PushReaction.BLOCK)
        {
            return false;
        }
        return !(block instanceof EntityBlock)
                 || BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("domum_ornamentum")
                 || state.is(ModBlocks.MOVEABLE_ENTITY_BLOCKS);
    }

    /**
     * Handle the tick, to finish the sliding.
     */
    public void handleTick()
    {
        final Direction currentOutPutDirection = currentDirection == input ? output : input;

        if (progress < range)
        {
            final BlockState blockToMove = level.getBlockState(worldPosition.relative(currentDirection, 1));
            if (!isMovable(blockToMove))
            {
                progress++;
                return;
            }


            for (int i = 0; i < Math.min(range, ServerConfig.HARD_MAX_RANGE); i++)
            {
                final int blockToGoTo = i - 1 - progress + (i - 1 - progress >= 0 ? 1 : 0);
                final int blockToGoFrom = i + 1 - progress - (i + 1 - progress <= 0 ? 1 : 0);

                final BlockPos posToGo = blockToGoTo > 0 ? worldPosition.relative(currentDirection, blockToGoTo) : worldPosition.relative(currentOutPutDirection, Math.abs(blockToGoTo));
                final BlockPos posToGoFrom = blockToGoFrom > 0 ? worldPosition.relative(currentDirection, blockToGoFrom) : worldPosition.relative(currentOutPutDirection, Math.abs(blockToGoFrom));
                if (level.isEmptyBlock(posToGo) || level.getBlockState(posToGo).liquid())
                {
                    BlockState tempState = level.getBlockState(posToGoFrom);
                    if (blockToMove.getBlock() == tempState.getBlock() && level.hasChunkAt(posToGoFrom) && level.hasChunkAt(posToGo))
                    {
                        pushEntitiesIfNecessary(posToGo, worldPosition);

                        tempState = Block.updateFromNeighbourShapes(tempState, this.level, posToGo);
                        level.setBlock(posToGo, tempState, 67);
                        if (tempState.getBlock() instanceof BucketPickup)
                        {
                            ((BucketPickup) tempState.getBlock()).pickupBlock(null, level, posToGo, tempState);
                        }
                        this.level.neighborChanged(posToGo, tempState.getBlock(), posToGo);

                        if (tempState.getBlock() instanceof EntityBlock)
                        {
                            final BlockEntity blockEntity = level.getBlockEntity(posToGoFrom);
                            if (blockEntity != null)
                            {
                                final CompoundTag tag = blockEntity.saveWithId(level.registryAccess());
                                final BlockEntity resultEntity = level.getBlockEntity(posToGo);
                                if (resultEntity != null)
                                {
                                    resultEntity.loadWithComponents(tag, level.registryAccess());
                                }
                            }
                        }

                        level.removeBlockEntity(posToGoFrom);
                        level.removeBlock(posToGoFrom, true);
                    }
                }
            }
            playPistonSound(ModSounds.PISTON_EXTEND.get());
            progress++;
        }
    }

    /**
     * Play a piston sound. Every client decides in its config whether it is audible.
     *
     * @param sound the sound to play.
     */
    protected void playPistonSound(final SoundEvent sound)
    {
        if (level != null)
        {
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, (float) VOLUME, (float) PITCH);
        }
    }

    protected void pushEntitiesIfNecessary(final BlockPos posToGo, final BlockPos pos)
    {
        final List<Entity> entities = level.getEntitiesOfClass(Entity.class, new AABB(posToGo));
        final BlockPos vector = posToGo.subtract(pos);
        final BlockPos posTo = posToGo.relative(getNearest(vector.getX(), vector.getY(), vector.getZ()));
        for (final Entity entity : entities)
        {
            entity.teleportTo(posTo.getX() + 0.5D, posTo.getY() + 0.5D, posTo.getZ() + 0.5D);
        }
    }

    @Override
    public void rotateAndMirror(final RotationMirror rotationMirror)
    {
        if (output != UP && output != DOWN)
        {
            output = rotationMirror.rotation().rotate(output);
        }

        if (input != UP && input != DOWN)
        {
            input = rotationMirror.rotation().rotate(input);
        }

        if (output != UP && output != DOWN)
        {
            output = rotationMirror.mirror().mirror(output);
        }

        if (input != UP && input != DOWN)
        {
            input = rotationMirror.mirror().mirror(input);
        }
    }

    /**
     * Check if the redstone is on.
     *
     * @return true if so.
     */
    public boolean isOn()
    {
        return on;
    }

    /**
     * Get the direction the block is facing.
     *
     * @return the EnumFacing.
     */
    public Direction getInput()
    {
        return input;
    }

    /**
     * Get the output direction the block is facing.
     *
     * @return the EnumFacing.
     */
    public Direction getOutput()
    {
        return output;
    }

    /**
     * Set the direction it should be facing.
     *
     * @param direction the direction.
     */
    public void setInput(final Direction direction)
    {
        this.input = direction;
    }

    /**
     * Set the direction it should output to.
     *
     * @param output the direction.
     */
    public void setOutput(final Direction output)
    {
        this.output = output;
    }

    /**
     * Get the range of blocks it should push.
     *
     * @return the range.
     */
    public int getRange()
    {
        return range;
    }

    /**
     * Set the range it should push.
     *
     * @param range the range.
     */
    public void setRange(final int range)
    {
        // Limit from the server config
        this.range = Ints.constrainToRange(range, 1, ServerConfig.maxRange());
        // Use the clamped value, otherwise progress never equals range for clamped inputs and the piston stops reacting
        this.progress = this.range;
    }

    /**
     * Apply the settings a newly placed piston starts with.
     *
     * @param preset the settings.
     */
    public void applyPreset(final PistonPreset preset)
    {
        if (preset.input() != preset.output())
        {
            setInput(preset.input());
            setOutput(preset.output());
        }
        setRange(preset.range());
        setSpeed(preset.speed());
    }

    /**
     * Get the speed of the block.
     *
     * @return the speed.
     */
    public int getSpeed()
    {
        return speed;
    }

    /**
     * Setter for speed.
     *
     * @param speed the speed to set.
     */
    public void setSpeed(final int speed)
    {
        this.speed = Ints.constrainToRange(speed, MIN_SPEED, ServerConfig.maxSpeed());
    }

    @Override
    public void loadAdditional(@NotNull final CompoundTag compound, final HolderLookup.Provider provider)
    {
        super.loadAdditional(compound, provider);

        range = compound.getInt(TAG_RANGE);
        this.progress = compound.getInt(TAG_PROGRESS);
        input = values()[compound.getInt(TAG_DIRECTION)];
        on = compound.getBoolean(TAG_INPUT);
        if (compound.getAllKeys().contains(TAG_OUTPUT_DIRECTION))
        {
            output = values()[compound.getInt(TAG_OUTPUT_DIRECTION)];
        }
        else
        {
            output = input.getOpposite();
        }
        speed = compound.getInt(TAG_SPEED);
    }

    @Override
    public void saveAdditional(@NotNull final CompoundTag compound, final HolderLookup.Provider provider)
    {
        super.saveAdditional(compound, provider);
        compound.putInt(TAG_RANGE, range);
        compound.putInt(TAG_PROGRESS, progress);
        compound.putInt(TAG_DIRECTION, input.ordinal());
        compound.putBoolean(TAG_INPUT, on);
        if (output != null)
        {
            compound.putInt(TAG_OUTPUT_DIRECTION, output.ordinal());
        }
        compound.putInt(TAG_SPEED, speed);
    }

    @Override
    public void handleUpdateTag(final CompoundTag tag, final HolderLookup.Provider provider)
    {
        this.loadAdditional(tag, provider);
    }

    @Override
    public void onDataPacket(final Connection net, final ClientboundBlockEntityDataPacket pkt, final HolderLookup.Provider provider)
    {
        this.loadAdditional(pkt.getTag(), provider);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket()
    {
        CompoundTag nbt = new CompoundTag();
        this.saveAdditional(nbt, level.registryAccess());
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @NotNull
    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider provider)
    {
        return saveWithId(provider);
    }


}
