package com.ggscale.client.quickMove;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Queue;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.ScreenHandler;

/**
 * QUICK_MOVE 分 tick 限速队列。
 *
 * <p>大量槽位若在同一 tick 内连续发出大量 QUICK_MOVE 点击，容易被服务端判定为宏或异常点击；
 * 本类把槽位加入队列，每个客户端 tick 最多发送 {@code clicksPerTick} 次（默认 1 次）。
 * 以下情况会自动取消剩余队列：
 * <ul>
 *   <li>界面关闭（{@link MinecraftClient#currentScreen} 为 null）；</li>
 *   <li>当前 ScreenHandler 的 syncId 改变（换容器/关闭容器）；</li>
 *   <li>玩家退出/死亡导致 player 或 interactionManager 为空。</li>
 * </ul>
 * 单个槽位在执行时已为空或非法会被跳过，不视为失败。</p>
 *
 * <p>用法：在客户端初始化时调用 {@link #register()} 一次；之后点击「按标签存入」时
 * {@link #enqueue(int, Collection, int)} 即可，由客户端 tick 自动推进。</p>
 */
public final class QuickMoveScheduler {
	/** 默认每个 tick 发送的点击次数（保守值，降低被反作弊误判的风险）。 */
	public static final int DEFAULT_CLICKS_PER_TICK = 1;

	private static final Queue<Integer> PENDING = new ArrayDeque<>();
	private static int expectedSyncId = -1;
	private static int clicksPerTick = DEFAULT_CLICKS_PER_TICK;
	private static boolean registered = false;

	private QuickMoveScheduler() {
	}

	/** 注册客户端 tick 回调（幂等，可重复调用）。 */
	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		ClientTickEvents.END_CLIENT_TICK.register(QuickMoveScheduler::onEndTick);
	}

	/**
	 * 把一批槽位加入队列（会先清空之前未完成的队列）。
	 *
	 * @param syncId        目标 ScreenHandler 的 syncId
	 * @param slotIds       要执行 QUICK_MOVE 的槽位号（ScreenHandler 槽位下标）
	 * @param clicksPerTick 每 tick 最多发送次数，<= 0 时使用默认值 1
	 */
	public static void enqueue(int syncId, Collection<Integer> slotIds, int clicksPerTick) {
		PENDING.clear();
		expectedSyncId = syncId;
		QuickMoveScheduler.clicksPerTick = Math.max(1, clicksPerTick <= 0 ? DEFAULT_CLICKS_PER_TICK : clicksPerTick);
		if (slotIds == null) {
			return;
		}
		for (Integer slotId : slotIds) {
			if (slotId != null) {
				PENDING.add(slotId);
			}
		}
		if (PENDING.isEmpty()) {
			expectedSyncId = -1;
		}
	}

	/** 使用默认限速把一批槽位加入队列。 */
	public static void enqueue(int syncId, Collection<Integer> slotIds) {
		enqueue(syncId, slotIds, DEFAULT_CLICKS_PER_TICK);
	}

	/** 取消所有尚未执行的点击。 */
	public static void cancel() {
		PENDING.clear();
		expectedSyncId = -1;
	}

	/** 队列是否还有待执行的点击。 */
	public static boolean isActive() {
		return !PENDING.isEmpty();
	}

	/** 当前待执行的数量。 */
	public static int pendingCount() {
		return PENDING.size();
	}

	private static void onEndTick(MinecraftClient client) {
		if (PENDING.isEmpty()) {
			return;
		}
		ClientPlayerEntity player = client.player;
		if (player == null || client.interactionManager == null || client.currentScreen == null) {
			cancel();
			return;
		}
		ScreenHandler handler = player.currentScreenHandler;
		if (handler == null || handler.syncId != expectedSyncId) {
			cancel();
			return;
		}

		int syncId = expectedSyncId;
		int budget = clicksPerTick;
		while (budget-- > 0 && !PENDING.isEmpty()) {
			// 再次确认界面没有在本次 tick 中变化
			if (client.currentScreen == null
					|| client.player == null
					|| client.player.currentScreenHandler == null
					|| client.player.currentScreenHandler.syncId != syncId) {
				cancel();
				return;
			}
			Integer slotId = PENDING.poll();
			if (slotId == null) {
				continue;
			}
			// 返回 false（槽位已空/非法）时跳过，继续下一个
			QuickMove.quickMove(syncId, slotId);
		}

		if (PENDING.isEmpty()) {
			expectedSyncId = -1;
		}
	}
}
