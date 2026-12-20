package com.ldtteam.multipiston;

import com.ldtteam.structurize.api.RotationMirror;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Stack piston.
 * Powered:   places the blocks from its item slot on the output side, one per step, until the slot is empty,
 *            the way is blocked or the maximum distance is reached.
 * Unpowered: takes the placed blocks back into the slot, starting with the farthest one.
 * Every placed block costs one item and every returned item removes one block, so nothing is duplicated.
 */
public class TileEntityStackPiston extends TileEntityMultiPiston implements MenuProvider
{
    /**
     * NBT tag constants.
     */
    public static final String TAG_ITEM             = "item";
    public static final String TAG_PLACED_ITEM      = "placedItem";
    public static final String TAG_EXTENDED         = "extended";
    public static final String TAG_EXTEND_DIRECTION = "extendDirection";
    public static final String TAG_MOVING           = "moving";

    /**
     * The item slot.
     */
    private final SimpleContainer inventory = new SimpleContainer(1)
    {
        @Override
        public void setChanged()
        {
            super.setChanged();
            TileEntityStackPiston.this.setChanged();
        }
    };

    /**
     * Single item of the blocks placed by the current extension, empty if retracted.
     */
    private ItemStack placedItem = ItemStack.EMPTY;

    /**
     * Direction the blocks were placed in (kept separately so a GUI change does not break the retraction).
     */
    private Direction extendDirection = output;

    /**
     * Distance currently extended.
     */
    private int extended = 0;

    /**
     * Whether an extension or retraction is running.
     */
    private boolean moving = false;

    /**
     * Ticks to wait until the next step.
     */
    private int cooldown = 0;

    /**
     * Values shown and changed in the menu.
     */
    private final ContainerData data = new ContainerData()
    {
        @Override
        public int get(final int index)
        {
            return switch (index)
            {
                case StackPistonMenu.DATA_OUTPUT -> getOutput().ordinal();
                case StackPistonMenu.DATA_SPEED -> getSpeed();
                case StackPistonMenu.DATA_EXTENDED -> extended;
                case StackPistonMenu.DATA_MAX_RANGE -> ServerConfig.maxRange();
                case StackPistonMenu.DATA_MAX_SPEED -> ServerConfig.maxSpeed();
                default -> 0;
            };
        }

        @Override
        public void set(final int index, final int value)
        {
            switch (index)
            {
                case StackPistonMenu.DATA_OUTPUT -> setOutput(Direction.values()[value]);
                case StackPistonMenu.DATA_SPEED -> setSpeed(value);
                default -> { /* read only */ }
            }
            setChanged();
        }

        @Override
        public int getCount()
        {
            return StackPistonMenu.DATA_COUNT;
        }
    };

    public TileEntityStackPiston(final BlockPos pos, final BlockState state)
    {
        super(ModTileEntities.stackpiston.get(), pos, state);
    }

    /**
     * Check if an item can be used by the stack piston: it has to be a block which the multi-piston could move as well.
     * Blocks with a block entity (chests etc.) are excluded, because their content would be lost.
     *
     * @param stack the item.
     * @return true if so.
     */
    public static boolean isAllowed(final ItemStack stack)
    {
        if (!(stack.getItem() instanceof BlockItem blockItem) || blockItem.getBlock() instanceof EntityBlock)
        {
            return false;
        }
        final BlockState state = blockItem.getBlock().defaultBlockState();
        return isMovable(state) && state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0;
    }

    /**
     * While extended, only more of the placed blocks fit into the slot.
     *
     * @param stack the item to check.
     * @return true if nothing is placed or the item is the same.
     */
    public boolean matchesPlacedBlocks(final ItemStack stack)
    {
        return placedItem.isEmpty() || ItemStack.isSameItemSameComponents(placedItem, stack);
    }

    public SimpleContainer getInventory()
    {
        return inventory;
    }

    /**
     * @return the distance currently extended.
     */
    public int getExtended()
    {
        return extended;
    }

    @Override
    public void applyPreset(final PistonPreset preset)
    {
        setOutput(preset.output());
        setSpeed(preset.speed());
    }

    @Override
    public void handleRedstone(final boolean signal)
    {
        if (signal != on && !moving)
        {
            on = signal;
            moving = true;
            cooldown = 0;
            setChanged();
        }
    }

    @Override
    public void tick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        if (!moving)
        {
            // Catch signal changes which happened during the last movement
            handleRedstone(level.hasNeighborSignal(worldPosition));
        }
        if (!moving)
        {
            return;
        }
        if (cooldown > 0)
        {
            cooldown--;
            return;
        }
        cooldown = getTicksPerStep() - 1;
        handleTick();
    }

    @Override
    public void handleTick()
    {
        moving = on ? extendStep() : retractStep();
        setChanged();
    }

    /**
     * Place the next block on the output side.
     *
     * @return true to continue, false if the extension is finished.
     */
    private boolean extendStep()
    {
        final ItemStack stack = inventory.getItem(0);
        if (extended >= ServerConfig.maxRange() || !isAllowed(stack) || !matchesPlacedBlocks(stack))
        {
            return false;
        }

        final Direction direction = extended > 0 ? extendDirection : output;
        final BlockPos target = worldPosition.relative(direction, extended + 1);
        if (!level.isInWorldBounds(target) || !level.hasChunkAt(target) || !(level.isEmptyBlock(target) || level.getBlockState(target).liquid()))
        {
            return false;
        }

        final BlockState state = getStateToPlace(stack, target, direction);
        if (state == null)
        {
            return false;
        }

        pushEntitiesIfNecessary(target, worldPosition);

        // Update the own state first, placing the block can already trigger other blocks
        final boolean first = extended == 0;
        if (first)
        {
            placedItem = stack.copyWithCount(1);
            extendDirection = direction;
        }
        extended++;
        inventory.removeItem(0, 1);
        level.setBlock(target, state, Block.UPDATE_ALL);
        if (first)
        {
            syncToClients();
        }

        playPistonSound(ModSounds.PISTON_EXTEND.get());
        return true;
    }

    /**
     * Get the state the block would have if it was placed by a dispenser.
     *
     * @return the state or null if the block can't exist there.
     */
    @Nullable
    private BlockState getStateToPlace(final ItemStack stack, final BlockPos target, final Direction direction)
    {
        final Block block = ((BlockItem) stack.getItem()).getBlock();
        final BlockState state = block.getStateForPlacement(new DirectionalPlaceContext(level, target, direction, stack, direction));
        if (state == null || !state.canSurvive(level, target))
        {
            return null;
        }
        final BlockState updated = Block.updateFromNeighbourShapes(state, level, target);
        return updated.isAir() ? null : updated;
    }

    /**
     * Take the farthest placed block back.
     *
     * @return true to continue, false if the retraction is finished.
     */
    private boolean retractStep()
    {
        if (extended > 0)
        {
            final BlockPos target = worldPosition.relative(extendDirection, extended);
            if (!level.hasChunkAt(target))
            {
                // Wait until the chunk is loaded again, otherwise the block would be left behind
                return true;
            }

            // Only take the block if it is still there, the player may have mined or replaced it
            final BlockState state = level.getBlockState(target);
            if (placedItem.getItem() instanceof BlockItem blockItem && state.is(blockItem.getBlock()) && level.removeBlock(target, false))
            {
                // A player can turn a placed slab into a double slab, which is worth two items
                final boolean isDouble = state.hasProperty(SlabBlock.TYPE) && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
                returnItems(isDouble ? 2 : 1);
            }
            extended--;
            playPistonSound(ModSounds.PISTON_RETRACT.get());
        }

        if (extended > 0)
        {
            return true;
        }
        placedItem = ItemStack.EMPTY;
        syncToClients();
        return false;
    }

    /**
     * Put items back into the slot. Whatever does not fit is dropped.
     */
    private void returnItems(final int count)
    {
        final ItemStack rest = inventory.addItem(placedItem.copyWithCount(count));
        if (!rest.isEmpty())
        {
            Block.popResource(level, worldPosition, rest);
        }
    }

    /**
     * Clients need to know which block is placed to validate the item slot.
     */
    private void syncToClients()
    {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @NotNull
    @Override
    public Component getDisplayName()
    {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(final int id, @NotNull final Inventory playerInventory, @NotNull final Player player)
    {
        return new StackPistonMenu(id, playerInventory, this, inventory, data);
    }

    @Override
    public void rotateAndMirror(final RotationMirror rotationMirror)
    {
        super.rotateAndMirror(rotationMirror);
        if (extendDirection.getAxis().isHorizontal())
        {
            extendDirection = rotationMirror.mirror().mirror(rotationMirror.rotation().rotate(extendDirection));
        }
    }

    @Override
    public void loadAdditional(@NotNull final CompoundTag compound, final HolderLookup.Provider provider)
    {
        super.loadAdditional(compound, provider);

        inventory.setItem(0, ItemStack.parseOptional(provider, compound.getCompound(TAG_ITEM)));
        placedItem = ItemStack.parseOptional(provider, compound.getCompound(TAG_PLACED_ITEM));
        // Without a placed item there is nothing to take back (also covers pistons saved before the item slot existed)
        extended = placedItem.isEmpty() ? 0 : compound.getInt(TAG_EXTENDED);
        extendDirection = compound.contains(TAG_EXTEND_DIRECTION) ? Direction.from3DDataValue(compound.getInt(TAG_EXTEND_DIRECTION)) : output;
        moving = compound.getBoolean(TAG_MOVING);
    }

    @Override
    public void saveAdditional(@NotNull final CompoundTag compound, final HolderLookup.Provider provider)
    {
        super.saveAdditional(compound, provider);

        compound.put(TAG_ITEM, inventory.getItem(0).saveOptional(provider));
        compound.put(TAG_PLACED_ITEM, placedItem.saveOptional(provider));
        compound.putInt(TAG_EXTENDED, extended);
        compound.putInt(TAG_EXTEND_DIRECTION, extendDirection.get3DDataValue());
        compound.putBoolean(TAG_MOVING, moving);
    }
}
