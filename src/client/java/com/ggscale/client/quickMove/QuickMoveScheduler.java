package com.ggscale.client.quickMove;

import java.util.Collection;

/**
 * QUICK_MOVE 批量执行入口（无限速）。
 *
 * <p>已移除原先的分 tick 限速队列：给出的槽位会在同一帧内尽快全部发送 QUICK_MOVE。
 * 若执行过程中界面关闭或 syncId 改变，{@link QuickMove#quickMoveSlots(int, Collection)}
 * 会自动停止后续点击。</p>
 */
public final class QuickMoveScheduler {
	private QuickMoveScheduler() {
	}

	/**
	 * 立即对一批槽位执行 QUICK_MOVE（同一帧内依次全部发出）。
	 *
	 * @param syncId  目标 ScreenHandler 的 syncId
	 * @param slotIds 要执行 QUICK_MOVE 的槽位号（ScreenHandler 槽位下标）
	 * @return 实际发起点击的次数
	 */
	public static int quickMoveAll(int syncId, Collection<Integer> slotIds) {
		return QuickMove.quickMoveSlots(syncId, slotIds);
	}
}
