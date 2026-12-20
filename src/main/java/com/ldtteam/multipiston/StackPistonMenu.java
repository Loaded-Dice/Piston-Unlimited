package com.ldtteam.multipiston;

import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Menu of the stack piston: one block slot, the player inventory and the synced piston settings.
 */
public class StackPistonMenu extends AbstractContainerMenu
{
    /**
     * Indices of the synced values.
     */
    public static final int DATA_OUTPUT    = 0;
    public static final int DATA_SPEED     = 1;
    public static final int DATA_EXTENDED  = 2;
    public static final int DATA_MAX_RANGE = 3;
    public static final int DATA_MAX_SPEED = 4;
    public static final int DATA_COUNT     = 5;

    /**
     * Button ids: 0-5 select the output direction, SPEED_BUTTON_BASE + n sets the speed to n.
     */
    private static final int SPEED_BUTTON_BASE = 100;

    /**
     * Positions shared with the screen.
     */
    public static final int PISTON_SLOT_X = 8;
    public static final int PISTON_SLOT_Y = 20;
    public static final int INVENTORY_X   = 8;
    public static final int INVENTORY_Y   = 130;
    public static final int HOTBAR_Y      = 188;

    public static final int PISTON_SLOT = 0;

    /**
     * The piston. Only null on the client if it is not known there.
     */
    @Nullable
    private final TileEntityStackPiston piston;
    private final ContainerData             data;

    /**
     * Client constructor. Content and settings are synced by the server.
     */
    public StackPistonMenu(final int id, final Inventory playerInventory, final RegistryFriendlyByteBuf buf)
    {
        this(id,
          playerInventory,
          playerInventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof TileEntityStackPiston te ? te : null,
          new SimpleContainer(1),
          new SimpleContainerData(DATA_COUNT));
    }

    public StackPistonMenu(
      final int id,
      final Inventory playerInventory,
      @Nullable final TileEntityStackPiston piston,
      final Container container,
      final ContainerData data)
    {
        super(ModMenus.STACK_PISTON.get(), id);
        this.piston = piston;
        this.data = data;

        addSlot(new PistonSlot(container));
        for (int row = 0; row < 3; row++)
        {
            for (int column = 0; column < 9; column++)
            {
                addSlot(new Slot(playerInventory, column + row * 9 + 9, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++)
        {
            addSlot(new Slot(playerInventory, column, INVENTORY_X + column * 18, HOTBAR_Y));
        }
        addDataSlots(data);
    }

    public int getValue(final int index)
    {
        return data.get(index);
    }

    /**
     * Blocks in the slot plus blocks already placed never exceed the maximum distance, so everything fits back in.
     */
    private int slotLimit()
    {
        return Math.max(0, getValue(DATA_MAX_RANGE) - getValue(DATA_EXTENDED));
    }

    /**
     * Check if a stack can be put into the piston slot.
     *
     * @param stack the stack.
     * @return the reason why not, or null if it is accepted.
     */
    @Nullable
    public Component getRejectReason(final ItemStack stack)
    {
        if (!TileEntityStackPiston.isAllowed(stack))
        {
            return Component.translatable("com.ldtteam.multipiston.notmovable", stack.getHoverName());
        }
        if (piston != null && !piston.matchesPlacedBlocks(stack))
        {
            return Component.translatable("com.ldtteam.multipiston.otherblockplaced");
        }
        if (slotLimit() == 0)
        {
            return Component.translatable("com.ldtteam.multipiston.maxdistance", getValue(DATA_MAX_RANGE));
        }
        return null;
    }

    /**
     * Button id which selects an output direction.
     */
    public static int outputButton(final Direction direction)
    {
        return direction.ordinal();
    }

    /**
     * Button id which sets the speed.
     */
    public static int speedButton(final int speed)
    {
        return SPEED_BUTTON_BASE + speed;
    }

    @Override
    public boolean clickMenuButton(@NotNull final Player player, final int id)
    {
        if (id >= 0 && id < Direction.values().length)
        {
            data.set(DATA_OUTPUT, id);
            return true;
        }
        final int speed = id - SPEED_BUTTON_BASE;
        if (speed >= 1 && speed <= getValue(DATA_MAX_SPEED))
        {
            data.set(DATA_SPEED, speed);
            return true;
        }
        return false;
    }

    @NotNull
    @Override
    public ItemStack quickMoveStack(@NotNull final Player player, final int index)
    {
        final Slot slot = slots.get(index);
        if (!slot.hasItem())
        {
            return ItemStack.EMPTY;
        }

        final ItemStack stack = slot.getItem();
        final ItemStack original = stack.copy();
        final boolean moved = index == PISTON_SLOT
                                ? moveItemStackTo(stack, PISTON_SLOT + 1, slots.size(), true)
                                : moveItemStackTo(stack, PISTON_SLOT, PISTON_SLOT + 1, false);
        if (!moved || stack.getCount() == original.getCount())
        {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty())
        {
            slot.setByPlayer(ItemStack.EMPTY);
        }
        else
        {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(@NotNull final Player player)
    {
        return piston != null && !piston.isRemoved() && player.canInteractWithBlock(piston.getBlockPos(), 4.0D);
    }

    /**
     * The slot holding the blocks to place.
     */
    private class PistonSlot extends Slot
    {
        private PistonSlot(final Container container)
        {
            super(container, 0, PISTON_SLOT_X, PISTON_SLOT_Y);
        }

        @Override
        public boolean mayPlace(@NotNull final ItemStack stack)
        {
            return getRejectReason(stack) == null;
        }

        @Override
        public int getMaxStackSize()
        {
            // Never below the current content, it may exceed the limit if the config was lowered afterwards
            return Math.max(getItem().getCount(), slotLimit());
        }
    }
}
