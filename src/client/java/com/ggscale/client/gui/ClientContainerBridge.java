package com.ggscale.client.gui;

import org.jetbrains.annotations.Nullable;

import com.ggscale.containers.ContainerTags;
import com.ggscale.containers.ContainerTarget;

import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 纯客户端容器目标定位桥接层。
 *
 * <p>客户端 {@code ScreenHandler} 里的容器 Inventory 只有 {@code SimpleInventory}，
 * 无法反查方块坐标/UUID。因此客户端交互 Mixin 在右键方块/实体时记录最近一次受支持的
 * 容器交互；本类在容器界面初始化时再按界面类型、行数与距离校验该记录，返回对应的
 * {@link ContainerTarget}。</p>
 *
 * <p>在单机/整合服中，数据存于当前存档目录的
 * {@code simple-container-selector/containertags.json} / {@code containerentitytags.json}。</p>
 */
public final class ClientContainerBridge {
	private static final double MAX_DISTANCE_SQUARED = 64.0;

	@Nullable
	private static World pendingWorld;
	@Nullable
	private static BlockPos pendingBlockPos;
	@Nullable
	private static Entity pendingEntity;

	private ClientContainerBridge() {
	}

	/** 记录一次受支持的方块容器右键交互；传入不支持的方块时会清空旧记录。 */
	public static void recordBlockInteraction(@Nullable World world, @Nullable BlockPos pos) {
		clearPending();
		if (world == null || pos == null || !world.isClient) {
			return;
		}
		BlockEntity blockEntity = world.getBlockEntity(pos);
		if (blockEntity != null && ContainerTags.isSupported(blockEntity)) {
			pendingWorld = world;
			pendingBlockPos = pos;
		}
	}

	/** 记录一次受支持的实体容器右键交互；传入不支持的实体会清空旧记录。 */
	public static void recordEntityInteraction(@Nullable World world, @Nullable Entity entity) {
		clearPending();
		if (world == null || entity == null || !world.isClient || entity.isRemoved() || !entity.isAlive()
				|| !ContainerTags.isSupported(entity)) {
			return;
		}
		pendingWorld = world;
		pendingEntity = entity;
	}

	public static void clearPending() {
		pendingWorld = null;
		pendingBlockPos = null;
		pendingEntity = null;
	}

	/**
	 * 校验当前打开的界面并解析纯客户端容器目标。
	 *
	 * @return 非受支持容器界面、无有效交互记录、界面行数/距离不匹配时返回 null
	 */
	@Nullable
	public static ContainerTarget currentTarget(Screen screen) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.player == null || client.world == null || pendingWorld != client.world) {
			return null;
		}
		if (screen instanceof ShulkerBoxScreen shulkerScreen) {
			if (pendingBlockPos == null || pendingEntity != null) {
				return null;
			}
			BlockPos pos = ContainerTags.resolveBlockPosition(pendingWorld, pendingBlockPos);
			BlockEntity blockEntity = pos == null ? null : pendingWorld.getBlockEntity(pos);
			if (!(blockEntity instanceof ShulkerBoxBlockEntity)
					|| !withinReach(client.player, pos)
					|| shulkerScreen.getScreenHandler().slots.size() != 63) {
				return null;
			}
			return ContainerTarget.ofBlock(pendingWorld, pos);
		}
		if (screen instanceof GenericContainerScreen genericScreen) {
			int rows = genericScreen.getScreenHandler().getRows();
			if (pendingBlockPos != null && pendingEntity == null) {
				BlockPos pos = ContainerTags.resolveBlockPosition(pendingWorld, pendingBlockPos);
				BlockEntity blockEntity = pos == null ? null : pendingWorld.getBlockEntity(pos);
				if (blockEntity == null || !ContainerTags.isSupported(blockEntity)
						|| !withinReach(client.player, pos)
						|| expectedGenericRows(pendingWorld, pos, blockEntity) != rows) {
					return null;
				}
				return ContainerTarget.ofBlock(pendingWorld, pos);
			}
			if (pendingEntity != null && pendingBlockPos == null) {
				if (!pendingEntity.isAlive() || pendingEntity.isRemoved()
						|| !ContainerTags.isSupported(pendingEntity)
						|| !withinReach(client.player, pendingEntity)
						|| rows != 3) {
					return null;
				}
				return ContainerTarget.ofEntity(pendingWorld, pendingEntity);
			}
		}
		return null;
	}

	/** 方块容器对应的原版 GenericContainerScreen 行数；不支持返回 -1。 */
	private static int expectedGenericRows(World world, BlockPos pos, BlockEntity blockEntity) {
		if (blockEntity instanceof ChestBlockEntity) {
			BlockState state = world.getBlockState(pos);
			if (state.getBlock() instanceof ChestBlock && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
				return 6;
			}
			return 3;
		}
		if (blockEntity instanceof BarrelBlockEntity) {
			return 3;
		}
		return -1;
	}

	private static boolean withinReach(PlayerEntity player, BlockPos pos) {
		return player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
				<= MAX_DISTANCE_SQUARED;
	}

	private static boolean withinReach(PlayerEntity player, Entity entity) {
		return player.squaredDistanceTo(entity) <= MAX_DISTANCE_SQUARED;
	}
}