package com.ldtteam.multipiston.client;

import com.ldtteam.multipiston.StackPistonMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.ldtteam.multipiston.StackPistonMenu.*;

/**
 * Screen of the stack piston. All changes are applied immediately.
 */
public class StackPistonScreen extends AbstractContainerScreen<StackPistonMenu>
{
    /**
     * Order and colors of the output directions. The colors are the ones of the piston sides.
     */
    private static final Map<Direction, String> COLORS = new LinkedHashMap<>();
    static
    {
        COLORS.put(Direction.UP, "yellow");
        COLORS.put(Direction.DOWN, "orange");
        COLORS.put(Direction.NORTH, "blue");
        COLORS.put(Direction.EAST, "green");
        COLORS.put(Direction.SOUTH, "red");
        COLORS.put(Direction.WEST, "purple");
    }

    private static final int TEXT_COLOR         = 0xFF404040;
    private static final int LINE_COLOR         = 0xFF555555;
    private static final int MESSAGE_COLOR      = 0xFFFF5555;
    private static final int MESSAGE_BACKGROUND = 0xFF100010;
    private static final int MESSAGE_TIME       = 4000;

    /**
     * Left column: slot, distances and speed.
     */
    private static final int LEFT_X         = 7;
    private static final int LEFT_WIDTH     = 70;
    private static final int MAX_DISTANCE_Y = 41;
    private static final int EXTENDED_Y     = 65;
    private static final int SPEED_Y        = 89;
    private static final int SPEED_BUTTON_Y = 99;
    private static final int BUTTON_SIZE    = 16;

    /**
     * Right column: one color box and button per output direction.
     */
    private static final int COLOR_X       = 83;
    private static final int COLOR_WIDTH   = 9;
    private static final int OUTPUT_X      = 94;
    private static final int OUTPUT_Y      = 19;
    private static final int OUTPUT_WIDTH  = 75;
    private static final int OUTPUT_STEP   = 17;

    private final Map<Direction, Button> outputButtons = new EnumMap<>(Direction.class);
    private       Button                 slower;
    private       Button                 faster;

    @Nullable
    private Component message;
    private long      messageEnd;

    public StackPistonScreen(final StackPistonMenu menu, final Inventory playerInventory, final Component title)
    {
        super(menu, playerInventory, title);
        imageWidth = 176;
        imageHeight = 212;
        inventoryLabelY = INVENTORY_Y - 11;
    }

    @Override
    protected void init()
    {
        super.init();

        outputButtons.clear();
        int y = topPos + OUTPUT_Y;
        for (final Map.Entry<Direction, String> entry : COLORS.entrySet())
        {
            final Direction direction = entry.getKey();
            final Component color = Component.translatable("com.ldtteam.multipiston.color." + entry.getValue());
            final Component name = Component.translatable("com.ldtteam.multipiston.direction." + direction.getName());
            outputButtons.put(direction, addRenderableWidget(Button.builder(color, b -> pressMenuButton(outputButton(direction)))
              .bounds(leftPos + OUTPUT_X, y, OUTPUT_WIDTH, BUTTON_SIZE)
              .tooltip(Tooltip.create(name))
              .build()));
            y += OUTPUT_STEP;
        }

        slower = addRenderableWidget(Button.builder(Component.literal("-"), b -> pressMenuButton(speedButton(menu.getValue(DATA_SPEED) - 1)))
          .bounds(leftPos + LEFT_X, topPos + SPEED_BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE)
          .build());
        faster = addRenderableWidget(Button.builder(Component.literal("+"), b -> pressMenuButton(speedButton(menu.getValue(DATA_SPEED) + 1)))
          .bounds(leftPos + LEFT_X + LEFT_WIDTH - BUTTON_SIZE, topPos + SPEED_BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE)
          .build());
        updateButtons();
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        updateButtons();
    }

    /**
     * The button of the selected direction is inactive.
     */
    private void updateButtons()
    {
        outputButtons.forEach((direction, button) -> button.active = direction.ordinal() != menu.getValue(DATA_OUTPUT));
        slower.active = menu.getValue(DATA_SPEED) > 1;
        faster.active = menu.getValue(DATA_SPEED) < menu.getValue(DATA_MAX_SPEED);
    }

    /**
     * Apply a setting locally and on the server, and remember the settings for the next stack piston.
     */
    private void pressMenuButton(final int id)
    {
        if (menu.clickMenuButton(minecraft.player, id))
        {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            ClientConfig.saveStackPistonPreset(Direction.values()[menu.getValue(DATA_OUTPUT)], menu.getValue(DATA_SPEED));
            updateButtons();
        }
    }

    @Override
    protected void slotClicked(@Nullable final Slot slot, final int slotId, final int mouseButton, @NotNull final ClickType type)
    {
        final ItemStack inserted = getInsertedStack(slot, mouseButton, type);
        if (!inserted.isEmpty())
        {
            message = menu.getRejectReason(inserted);
            messageEnd = Util.getMillis() + MESSAGE_TIME;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    /**
     * Find out which stack a click tries to put into the piston slot.
     */
    private ItemStack getInsertedStack(@Nullable final Slot slot, final int mouseButton, final ClickType type)
    {
        if (slot == null)
        {
            return ItemStack.EMPTY;
        }
        final boolean isPistonSlot = slot.index == PISTON_SLOT;
        return switch (type)
        {
            case PICKUP -> isPistonSlot ? menu.getCarried() : ItemStack.EMPTY;
            case QUICK_MOVE -> isPistonSlot ? ItemStack.EMPTY : slot.getItem();
            case SWAP -> isPistonSlot ? minecraft.player.getInventory().getItem(mouseButton) : ItemStack.EMPTY;
            default -> ItemStack.EMPTY;
        };
    }

    @Override
    public void render(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderMessage(graphics);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull final GuiGraphics graphics, final float partialTick, final int mouseX, final int mouseY)
    {
        final int right = leftPos + imageWidth;
        final int bottom = topPos + imageHeight;
        graphics.fill(leftPos, topPos, right, bottom, 0xFF000000);
        graphics.fill(leftPos + 1, topPos + 1, right - 1, bottom - 1, 0xFF555555);
        graphics.fill(leftPos + 1, topPos + 1, right - 3, bottom - 3, 0xFFFFFFFF);
        graphics.fill(leftPos + 3, topPos + 3, right - 3, bottom - 3, 0xFFC6C6C6);

        for (final Slot slot : menu.slots)
        {
            final int x = leftPos + slot.x;
            final int y = topPos + slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFFFFFFFF);
            graphics.fill(x - 1, y - 1, x + 16, y + 16, 0xFF373737);
            graphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
        }

        int colorY = topPos + OUTPUT_Y;
        for (final Map.Entry<Direction, String> entry : COLORS.entrySet())
        {
            // The selected direction gets a white frame
            final int x = leftPos + COLOR_X;
            final boolean selected = entry.getKey().ordinal() == menu.getValue(DATA_OUTPUT);
            graphics.fill(x, colorY, x + COLOR_WIDTH, colorY + BUTTON_SIZE, selected ? 0xFFFFFFFF : 0xFF000000);
            graphics.blit(ResourceLocation.withDefaultNamespace("textures/block/" + entry.getValue() + "_concrete.png"),
              x + 1, colorY + 1, 0, 0, COLOR_WIDTH - 2, BUTTON_SIZE - 2, 16, 16);
            colorY += OUTPUT_STEP;
        }

        graphics.hLine(leftPos + LEFT_X, leftPos + LEFT_X + LEFT_WIDTH - 1, topPos + EXTENDED_Y - 4, LINE_COLOR);
        graphics.hLine(leftPos + LEFT_X, leftPos + LEFT_X + LEFT_WIDTH - 1, topPos + SPEED_Y - 4, LINE_COLOR);
    }

    @Override
    protected void renderLabels(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY)
    {
        super.renderLabels(graphics, mouseX, mouseY);

        drawText(graphics, Component.translatable("com.ldtteam.multipiston.gui.maxdistance"), LEFT_X, MAX_DISTANCE_Y);
        drawText(graphics, Component.translatable("com.ldtteam.multipiston.gui.blocks", menu.getValue(DATA_MAX_RANGE)), LEFT_X, MAX_DISTANCE_Y + 10);
        drawText(graphics, Component.translatable("com.ldtteam.multipiston.gui.extended"), LEFT_X, EXTENDED_Y);
        drawText(graphics, Component.translatable("com.ldtteam.multipiston.gui.blocks", menu.getValue(DATA_EXTENDED)), LEFT_X, EXTENDED_Y + 10);
        drawText(graphics, Component.translatable("com.ldtteam.multipiston.gui.speed"), LEFT_X, SPEED_Y);

        final Component speed = Component.literal(menu.getValue(DATA_SPEED) + " / " + menu.getValue(DATA_MAX_SPEED));
        drawText(graphics, speed, LEFT_X + (LEFT_WIDTH - font.width(speed)) / 2, SPEED_BUTTON_Y + 4);

        final Component output = Component.translatable("com.ldtteam.multipiston.gui.output");
        drawText(graphics, output, OUTPUT_X + (OUTPUT_WIDTH - font.width(output)) / 2, titleLabelY + 1);
    }

    /**
     * Show why an item was rejected, next to the slot and in front of everything else.
     */
    private void renderMessage(final GuiGraphics graphics)
    {
        if (message == null || Util.getMillis() >= messageEnd)
        {
            return;
        }

        final List<FormattedCharSequence> lines = font.split(message, imageWidth - 2 * LEFT_X - 6);
        final int boxWidth = lines.stream().mapToInt(font::width).max().orElse(0) + 6;
        final int x = leftPos + LEFT_X;
        final int y = topPos + PISTON_SLOT_Y + 19;

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 350);
        graphics.fill(x, y, x + boxWidth, y + lines.size() * 10 + 5, MESSAGE_COLOR);
        graphics.fill(x + 1, y + 1, x + boxWidth - 1, y + lines.size() * 10 + 4, MESSAGE_BACKGROUND);
        for (int i = 0; i < lines.size(); i++)
        {
            graphics.drawString(font, lines.get(i), x + 3, y + 3 + i * 10, MESSAGE_COLOR, false);
        }
        graphics.pose().popPose();
    }

    private void drawText(final GuiGraphics graphics, final Component text, final int x, final int y)
    {
        graphics.drawString(font, text, x, y, TEXT_COLOR, false);
    }
}
