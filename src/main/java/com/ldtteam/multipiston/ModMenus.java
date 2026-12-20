package com.ldtteam.multipiston;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.ldtteam.multipiston.MultiPiston.MOD_ID;

public final class ModMenus
{
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<StackPistonMenu>> STACK_PISTON =
      MENUS.register("stackpiston", () -> IMenuTypeExtension.create(StackPistonMenu::new));

    private ModMenus() { /* prevent construction */ }
}
