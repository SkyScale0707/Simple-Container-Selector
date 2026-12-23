package com.ggscale.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.inventory.DoubleInventory;
import net.minecraft.inventory.Inventory;

/** 访问大箱子合并背包的两半，用于解析大箱子两半。 */
@Mixin(DoubleInventory.class)
public interface DoubleInventoryAccessor {
	@Accessor("first")
	Inventory getFirst();

	@Accessor("second")
	Inventory getSecond();
}
