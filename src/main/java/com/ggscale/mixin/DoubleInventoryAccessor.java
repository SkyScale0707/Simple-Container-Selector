package com.ggscale.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.inventory.DoubleInventory;
import net.minecraft.inventory.Inventory;

/** 访问双箱合并背包的两半，用于把双箱菜单解析回箱子方块实体。 */
@Mixin(DoubleInventory.class)
public interface DoubleInventoryAccessor {
	@Accessor("first")
	Inventory getFirst();

	@Accessor("second")
	Inventory getSecond();
}
