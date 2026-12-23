package com.ggscale.containers;

import org.jetbrains.annotations.Nullable;

import com.ggscale.selectTags.SelectTag;
import com.ggscale.selectTags.SelectTags;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 当前打开的容器目标的纯客户端封装。
 *
 * <p>客户端 {@link net.minecraft.screen.ScreenHandler} 内只有 {@code SimpleInventory}，
 * 不携带方块坐标或实体 UUID。因此本类只保存客户端交互阶段记录下来的目标位置 / 实体引用，
 * 再由 {@link ContainerTags} 按方块 {@code dimension + worldpos}、实体 {@code uuid} 读写 JSON 状态。</p>
 */
public final class ContainerTarget {
	@Nullable
	private final World world;
	@Nullable
	private final BlockPos blockPos;
	@Nullable
	private final Entity entity;

	private ContainerTarget(@Nullable World world, @Nullable BlockPos blockPos, @Nullable Entity entity) {
		this.world = world;
		this.blockPos = blockPos;
		this.entity = entity;
	}

	/** 从客户端世界中的方块容器坐标创建目标；不支持的方块返回 null。 */
	@Nullable
	public static ContainerTarget ofBlock(@Nullable World world, @Nullable BlockPos pos) {
		if (world == null || pos == null) {
			return null;
		}
		BlockPos normalized = ContainerTags.resolveBlockPosition(world, pos);
		if (normalized == null || !ContainerTags.isSupported(world.getBlockEntity(normalized))) {
			return null;
		}
		return new ContainerTarget(world, normalized, null);
	}

	/** 从客户端世界中的实体容器创建目标；不支持的实体返回 null。 */
	@Nullable
	public static ContainerTarget ofEntity(@Nullable World world, @Nullable Entity entity) {
		if (world == null || entity == null || entity.isRemoved() || !entity.isAlive() || !ContainerTags.isSupported(entity)) {
			return null;
		}
		return new ContainerTarget(world, null, entity);
	}

	public boolean isBlock() {
		return blockPos != null;
	}

	public boolean isEntity() {
		return entity != null;
	}

	/** 目标对象是否仍然有效（方块实体仍存在 / 实体仍存活）。 */
	public boolean isValid() {
		if (blockPos != null) {
			BlockEntity blockEntity = world == null ? null : world.getBlockEntity(blockPos);
			return blockEntity != null && ContainerTags.isSupported(blockEntity);
		}
		return entity != null && entity.isAlive() && !entity.isRemoved() && ContainerTags.isSupported(entity);
	}

	@Nullable
	public World getWorld() {
		if (world != null) {
			return world;
		}
		return entity == null ? null : entity.getWorld();
	}

	@Nullable
	public BlockPos getBlockPos() {
		return blockPos;
	}

	@Nullable
	public BlockEntity getBlockEntity() {
		return world == null || blockPos == null ? null : world.getBlockEntity(blockPos);
	}

	@Nullable
	public Entity getEntity() {
		return entity;
	}

	@Nullable
	public Identifier getTagId() {
		if (blockPos != null) {
			return ContainerTags.getTag(world, blockPos);
		}
		return entity == null ? null : ContainerTags.getTag(entity);
	}

	@Nullable
	public SelectTag getSelectTag() {
		Identifier tagId = getTagId();
		return tagId == null ? null : SelectTags.get().getTag(tagId);
	}

	public boolean setTagId(@Nullable Identifier tagId) {
		if (blockPos != null) {
			return ContainerTags.setTag(world, blockPos, tagId);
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
		if (blockPos != null) {
			return ContainerTags.isTagModeEnabled(world, blockPos);
		}
		return entity != null && ContainerTags.isTagModeEnabled(entity);
	}

	public boolean setTagModeEnabled(boolean enabled) {
		if (blockPos != null) {
			return ContainerTags.setTagModeEnabled(world, blockPos, enabled);
		}
		return entity != null && ContainerTags.setTagModeEnabled(entity, enabled);
	}
}