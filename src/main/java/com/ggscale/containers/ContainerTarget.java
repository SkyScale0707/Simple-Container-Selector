package com.ggscale.containers;

import org.jetbrains.annotations.Nullable;

import com.ggscale.mixin.DoubleInventoryAccessor;
import com.ggscale.selectTags.SelectTag;
import com.ggscale.selectTags.SelectTags;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.DoubleInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Identifier;

/**
 * 当前打开的容器目标的统一封装（服务端对象），支持方块容器与实体容器。
 *
 * <p>
 * 用于把 {@link ScreenHandler} 解析回承载标签附件的 {@link BlockEntity} / {@link Entity}：
 * 遍历菜单槽位的 {@link Slot#inventory}；大箱子的 {@link DoubleInventory} 通过
 * {@link DoubleInventoryAccessor} 取出两半并取受支持的箱子方块实体
 * （写回时 {@link ContainerTags} 会自动归一化到主半箱）。
 * </p>
 *
 * <p>
 * 只处理被 {@link ContainerTags#isSupported} 认可的容器；玩家背包、熔炉等返回 null。
 * </p>
 */
public final class ContainerTarget {
	@Nullable
	private final BlockEntity blockEntity;
	@Nullable
	private final Entity entity;

	private ContainerTarget(@Nullable BlockEntity blockEntity, @Nullable Entity entity) {
		this.blockEntity = blockEntity;
		this.entity = entity;
	}

	/**
	 * 从菜单解析当前容器目标。
	 *
	 * @return 不支持的容器 / 空菜单 → null
	 */
	@Nullable
	public static ContainerTarget of(@Nullable ScreenHandler handler) {
		if (handler == null) {
			return null;
		}
		for (Slot slot : handler.slots) {
			Inventory inventory = slot.inventory;
			if (inventory instanceof BlockEntity blockEntity && ContainerTags.isSupported(blockEntity)) {
				return new ContainerTarget(blockEntity, null);
			}
			if (inventory instanceof Entity entity && ContainerTags.isSupported(entity)) {
				return new ContainerTarget(null, entity);
			}
			if (inventory instanceof DoubleInventory doubleInventory) {
				DoubleInventoryAccessor accessor = (DoubleInventoryAccessor) doubleInventory;
				Inventory first = accessor.getFirst();
				if (first instanceof BlockEntity blockEntity && ContainerTags.isSupported(blockEntity)) {
					return new ContainerTarget(blockEntity, null);
				}
				Inventory second = accessor.getSecond();
				if (second instanceof BlockEntity blockEntity && ContainerTags.isSupported(blockEntity)) {
					return new ContainerTarget(blockEntity, null);
				}
			}
		}
		return null;
	}

	public boolean isBlock() {
		return blockEntity != null;
	}

	public boolean isEntity() {
		return entity != null;
	}

	/** 目标对象是否仍然有效（未被移除）。 */
	public boolean isValid() {
		if (blockEntity != null) {
			return !blockEntity.isRemoved();
		}
		return entity != null && entity.isAlive() && !entity.isRemoved();
	}

	@Nullable
	public BlockEntity getBlockEntity() {
		return blockEntity;
	}

	@Nullable
	public Entity getEntity() {
		return entity;
	}

	@Nullable
	public Identifier getTagId() {
		return blockEntity != null ? ContainerTags.getTag(blockEntity)
				: entity != null ? ContainerTags.getTag(entity) : null;
	}

	@Nullable
	public SelectTag getSelectTag() {
		Identifier tagId = getTagId();
		return tagId == null ? null : SelectTags.get().getTag(tagId);
	}

	public boolean setTagId(@Nullable Identifier tagId) {
		if (blockEntity != null) {
			return ContainerTags.setTag(blockEntity, tagId);
		}
		return entity != null && ContainerTags.setTag(entity, tagId);
	}

	public boolean clearTag() {
		return setTagId(null);
	}

	public boolean hasTag() {
		return getTagId() != null;
	}

	public boolean isTagModeEnabled() {
		if (blockEntity != null) {
			return ContainerTags.isTagModeEnabled(blockEntity);
		}
		return entity != null && ContainerTags.isTagModeEnabled(entity);
	}

	public boolean setTagModeEnabled(boolean enabled) {
		if (blockEntity != null) {
			return ContainerTags.setTagModeEnabled(blockEntity, enabled);
		}
		return entity != null && ContainerTags.setTagModeEnabled(entity, enabled);
	}
}
