package com.ldtteam.multipiston;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * This Class is about the multipiston which takes care of pushing others around (In a non mean way).
 */
public class MultiPistonBlock extends BaseEntityBlock
{
    /**
     * The hardness this block has.
     */
    private static final float BLOCK_HARDNESS = 1F;

    /**
     * The resistance this block has.
     */
    private static final float RESISTANCE = 1F;

    /**
     * Constructor for the Substitution block.
     * sets the creative tab, as well as the resistance and the hardness.
     */
    public MultiPistonBlock()
    {
        super(Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(BLOCK_HARDNESS, RESISTANCE).isRedstoneConductor((a,b,c) -> true));
    }

    /**
     * The blocks shape.
     */
    private static final VoxelShape SHAPE = Block.box(0.01D, 0.01D, 0.01D, 15.99D, 15.99D, 15.99D);

    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hitResult)
    {
        // Empty main hand: only open the edit GUI when sneaking or holding a multi-piston in the off hand
        if (!player.isShiftKeyDown() && !isHoldingPiston(player))
        {
            return InteractionResult.PASS;
        }

        openGui(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(
      final ItemStack stack,
      final BlockState state,
      final Level level,
      final BlockPos pos,
      final Player player,
      final InteractionHand hand,
      final BlockHitResult hitResult)
    {
        // Item in hand: only open the edit GUI when any multi-piston type is held,
        // otherwise skip the block interaction so the item is used normally (e.g. block placement)
        if (!isHoldingPiston(player))
        {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }

        openGui(level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Open the GUI of this piston type. Called on both sides.
     *
     * @param level  the level.
     * @param pos    the position of the piston.
     * @param player the player.
     */
    protected void openGui(final Level level, final BlockPos pos, final Player player)
    {
        if (level.isClientSide)
        {
            new WindowMultiPiston(pos).open();
        }
    }

    /**
     * Check if the player holds any multi-piston block item (multipiston or stack piston) in either hand.
     *
     * @param player the player.
     * @return true if so.
     */
    private static boolean isHoldingPiston(final Player player)
    {
        for (final InteractionHand h : InteractionHand.values())
        {
            final ItemStack stack = player.getItemInHand(h);
            if (stack.getItem() instanceof BlockItem && ((BlockItem) stack.getItem()).getBlock() instanceof MultiPistonBlock)
            {
                return true;
            }
        }
        return false;
    }

    @Override
    public void setPlacedBy(@NotNull final Level level, @NotNull final BlockPos pos, @NotNull final BlockState state, @Nullable final LivingEntity placer, @NotNull final ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);

        // Start a newly placed piston with the settings the player used last for this type (from the client config)
        if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof TileEntityMultiPiston te)
        {
            te.applyPreset(PlayerPresets.get(player, te));
            te.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
        }
    }

    @NotNull
    @Override
    public VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext ctx)
    {
        return Shapes.block();
    }

    @Override
    public void neighborChanged(@NotNull final BlockState state, final Level level, @NotNull final BlockPos pos, @NotNull final Block block, @NotNull final BlockPos fromPos, final boolean isMoving)
    {
        if(level.isClientSide)
        {
            return;
        }
        final BlockEntity te = level.getBlockEntity(pos);
        if(te instanceof TileEntityMultiPiston)
        {
            ((TileEntityMultiPiston) te).handleRedstone(level.hasNeighborSignal(pos));
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull final BlockPos blockPos, @NotNull final BlockState blockState)
    {
        return new TileEntityMultiPiston(blockPos, blockState);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull final Level level, @NotNull final BlockState state, @NotNull final BlockEntityType<T> type)
    {
        return createTickerHelper(type, ModTileEntities.multipiston.get(), (l, pos, s, te) -> te.tick());
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec()
    {
        return null;
    }

    @NotNull
    @Override
    public RenderShape getRenderShape(@NotNull BlockState state)
    {
        return RenderShape.MODEL;
    }

    @NotNull
    @Override
    public VoxelShape getShape(@NotNull final BlockState state, @NotNull final BlockGetter getter, @NotNull final BlockPos pos, @NotNull final CollisionContext context)
    {
        return SHAPE;
    }
}
