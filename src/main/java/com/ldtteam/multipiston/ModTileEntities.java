package com.ldtteam.multipiston;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.ldtteam.multipiston.MultiPiston.MOD_ID;

public final class ModTileEntities
{
    public static final DeferredRegister<BlockEntityType<?>> TILE_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);

    static
    {
        // The stack piston was called reference piston before, keep existing worlds working
        TILE_ENTITIES.addAlias(ResourceLocation.fromNamespaceAndPath(MOD_ID, "referencepistonte"), ResourceLocation.fromNamespaceAndPath(MOD_ID, "stackpistonte"));
    }

    private ModTileEntities() { /* prevent construction */ }

    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileEntityMultiPiston>>
      multipiston = TILE_ENTITIES.register("multipistonte", () -> BlockEntityType.Builder.of(TileEntityMultiPiston::new, ModBlocks.multipiston.get()).build(null));

    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileEntityStackPiston>>
      stackpiston = TILE_ENTITIES.register("stackpistonte", () -> BlockEntityType.Builder.of(TileEntityStackPiston::new, ModBlocks.stackpiston.get()).build(null));
}
