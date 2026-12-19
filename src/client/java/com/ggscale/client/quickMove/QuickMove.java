package com.ggscale.client.quickMove;

import java.util.Collection;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/**
 * 客户端 QUICK_MOVE（原版 Shift + 左键「快速移动」）工具。
 *
 * <p>模仿 IPN 的 {@code ContainerClicker.shiftClick(slotId)}：向当前打开的 {@link ScreenHandler}
 * 的指定槽位发送标准 {@code SlotActionType.QUICK_MOVE} 点击，由客户端 {@code ScreenHandler#onSlotClick}
 * 同步更新本地预测并发出 {@code ClickSlotC2SPacket}，物品的实际移动由服务端原版逻辑执行。</p>
 *
 * <p>为什么调用 {@link ClientPlayerInteractionManager#clickSlot} 而不是自己拼包：
 * <ul>
 *   <li>这是玩家手动 Shift+左键走的同一条路径，服务端看到的是完全合法的原版操作；</li>
 *   <li>IPN 等模组的 Mixin 注入在 {@code ClientPlayerInteractionManager#clickSlot} 的 HEAD，
 *       会在此处按需取消被锁定槽位的 QUICK_MOVE，因此本模组无需依赖 IPN 也能自动尊重其锁槽规则；</li>
 *   <li>客户端本地槽位状态会同步变化，便于连续移动时判断剩余物品。</li>
 * </ul>
 *
 * <p>注意：槽位号 {@code slotId} 是 {@link ScreenHandler#slots} 的下标（即 {@link Slot#id}），
 * 不是玩家背包索引。</p>
 */
public final class QuickMove {
	private QuickMove() {
	}

	/** 对当前打开的 ScreenHandler 的指定槽位执行一次 QUICK_MOVE。 */
	public static boolean quickMoveSlot(int slotId) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.player.currentScreenHandler == null) {
			return false;
		}
		return quickMove(client.player.currentScreenHandler.syncId, slotId);
	}

	/** 对指定槽位执行一次 QUICK_MOVE（槽位必须属于当前打开的 ScreenHandler）。 */
	public static boolean quickMoveSlot(Slot slot) {
		return slot != null && quickMoveSlot(slot.id);
	}

	/**
	 * 对指定 syncId 的屏幕处理器的槽位执行一次 QUICK_MOVE。
	 *
	 * <p>会校验：客户端与玩家存在、syncId 与玩家当前 ScreenHandler 一致、槽位号合法、槽位非空。
	 * 校验通过后调用 {@link ClientPlayerInteractionManager#clickSlot}。</p>
	 *
	 * @return 是否已发起点击
	 */
	public static boolean quickMove(int syncId, int slotId) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		ClientPlayerInteractionManager interactionManager = client.interactionManager;
		if (player == null || interactionManager == null || player.currentScreenHandler == null) {
			return false;
		}
		ScreenHandler handler = player.currentScreenHandler;
		if (handler.syncId != syncId) {
			return false;
		}
		if (slotId < 0 || slotId >= handler.slots.size()) {
			return false;
		}
		Slot slot = handler.slots.get(slotId);
		if (slot == null || slot.getStack().isEmpty()) {
			return false;
		}
		// button = 0；QUICK_MOVE 即原版 Shift + 左键
		interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.QUICK_MOVE, player);
		return true;
	}

	/**
	 * 立即依次对多个槽位执行 QUICK_MOVE（同一 tick 内全部发出）。
	 * 适合少量槽位；大量槽位建议使用 {@link QuickMoveScheduler} 分 tick 限速发送。
	 *
	 * @return 实际发起点击的次数
	 */
	public static int quickMoveSlots(int syncId, Collection<Integer> slotIds) {
		if (slotIds == null || slotIds.isEmpty()) {
			return 0;
		}
		int count = 0;
		for (int slotId : slotIds) {
			if (!quickMove(syncId, slotId)) {
				// 若 syncId 已不匹配（界面关闭/切换），后续也不可能成功，直接停止
				MinecraftClient client = MinecraftClient.getInstance();
				if (client.player == null
						|| client.player.currentScreenHandler == null
						|| client.player.currentScreenHandler.syncId != syncId) {
					break;
				}
				continue;
			}
			count++;
		}
		return count;
	}

	/** 当前打开界面是否仍是指定的 syncId。 */
	public static boolean isSyncIdActive(int syncId) {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.player != null
				&& client.player.currentScreenHandler != null
				&& client.player.currentScreenHandler.syncId == syncId;
	}

	/** 取得当前打开的 ScreenHandler；没有玩家时返回 null。 */
	@Nullable
	public static ScreenHandler currentHandler() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.player == null ? null : client.player.currentScreenHandler;
	}
}
