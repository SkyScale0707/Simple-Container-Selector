package com.ggscale.client.gui;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.ggscale.mixin.DoubleInventoryAccessor;

import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.SignBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.inventory.DoubleInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * 告示牌与容器标签名称之间的「读取（get）」辅助方法。
 *
 * <p>与 {@link SignEditInjectButton} 的注入方向相反：从依附在容器上的立式/墙式告示牌
 * （忽略悬挂式）读取其第二行文本作为标签命名建议。仅在玩家点击
 * {@code set_the_current_as_tag} 时调用，避免每帧扫描的性能开销。</p>
 */
public final class SignTagText {
	/** 标签名称写入/读取的行：第二行（索引 1）。 */
	private static final int NAME_LINE = 1;

	private SignTagText() {
	}

	/**
	 * 读取依附在指定方块容器上的告示牌第二行文本（供命名框预填）。
	 *
	 * @param world 客户端世界
	 * @param containerPos 容器方块坐标（大箱子会自动同时检查两半）
	 * @return 找到的非空第二行纯文本（去除首尾空白）；没有则返回 {@code null}
	 */
	@Nullable
	public static String getAttachedSignName(World world, BlockPos containerPos) {
		if (world == null || containerPos == null) {
			return null;
		}
		List<BlockPos> containerPositions = new ArrayList<>();
		containerPositions.add(containerPos);
		// 大箱子：把另一半也纳入扫描范围（告示牌可能贴在副半箱侧面）
		BlockState containerState = world.getBlockState(containerPos);
		if (containerState.getBlock() instanceof ChestBlock chestBlock
				&& containerState.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
			Inventory inventory = ChestBlock.getInventory(chestBlock, containerState, world, containerPos, true);
			if (inventory instanceof DoubleInventory doubleInventory) {
				DoubleInventoryAccessor accessor = (DoubleInventoryAccessor) doubleInventory;
				addBlockEntityPos(containerPositions, accessor.getFirst());
				addBlockEntityPos(containerPositions, accessor.getSecond());
			}
		}

		for (BlockPos cpos : containerPositions) {
			for (Direction direction : Direction.values()) {
				BlockPos signPos = cpos.offset(direction);
				BlockState signState = world.getBlockState(signPos);
				if (!isSignAttachedTo(signPos, signState, cpos)) {
					continue;
				}
				if (!(world.getBlockEntity(signPos) instanceof SignBlockEntity signEntity)) {
					continue;
				}
				String name = readSecondLine(signEntity);
				if (name != null) {
					return name;
				}
			}
		}
		return null;
	}

	private static void addBlockEntityPos(List<BlockPos> positions, @Nullable Inventory inventory) {
		if (inventory instanceof BlockEntity blockEntity && !positions.contains(blockEntity.getPos())) {
			positions.add(blockEntity.getPos());
		}
	}

	/** 告示牌（立式/墙式，忽略悬挂式）是否依附于指定容器坐标。 */
	private static boolean isSignAttachedTo(BlockPos signPos, BlockState signState, BlockPos containerPos) {
		if (signState.getBlock() instanceof WallSignBlock) {
			return signPos.offset(signState.get(WallSignBlock.FACING).getOpposite()).equals(containerPos);
		}
		if (signState.getBlock() instanceof SignBlock) {
			return signPos.down().equals(containerPos);
		}
		return false;
	}

	/** 读取告示牌第二行纯文本；正面为空时回退背面；均为空白返回 null。 */
	@Nullable
	private static String readSecondLine(SignBlockEntity signEntity) {
		String front = signEntity.getFrontText().getMessage(NAME_LINE, false).getString();
		if (!front.isBlank()) {
			return front.trim();
		}
		String back = signEntity.getBackText().getMessage(NAME_LINE, false).getString();
		if (!back.isBlank()) {
			return back.trim();
		}
		return null;
	}
}
