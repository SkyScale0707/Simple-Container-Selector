package com.ggscale.client.gui;

import org.jetbrains.annotations.Nullable;

import com.ggscale.containers.ContainerTarget;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * 客户端获取当前打开容器目标的桥接层。
 *
 * <p><b>当前仅支持单人/整合服（单机整合）</b>：客户端与集成服务端处于同一 JVM，
 * 直接取集成服务端上的 {@link ServerPlayerEntity} 与 {@code currentScreenHandler}，
 * 解析出服务端真实容器对象（{@link ContainerTarget}）。这样标签读写落在服务端权威数据上，
 * 而不是客户端世界的副本。</p>
 *
 * <p>多人专用服（{@link MinecraftClient#getServer()} 为 null）时返回 null，后续接入 C2S/S2C 网络同步。</p>
 */
public final class ClientContainerBridge {
	private ClientContainerBridge() {
	}

	/**
	 * 取得当前玩家所打开容器的服务端目标。
	 *
	 * @return 非单人/未打开受支持容器/解析失败时返回 null
	 */
	@Nullable
	public static ContainerTarget currentTarget() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.player == null) {
			return null;
		}
		IntegratedServer server = client.getServer();
		if (server == null) {
			return null;
		}
		ServerPlayerEntity serverPlayer = server.getPlayerManager().getPlayer(client.player.getUuid());
		if (serverPlayer == null) {
			return null;
		}
		return ContainerTarget.of(serverPlayer.currentScreenHandler);
	}

	/**
	 * 按坐标取得集成服务端的真实方块实体。
	 *
	 * <p>1.21.2 的 Fabric Data Attachment 不会同步到客户端，因此客户端侧容器副本读不到
	 * 服务端附件；需要读取绑定关系的界面（如告示牌注入按钮）应使用此方法取得服务端对象。</p>
	 */
	@Nullable
	public static BlockEntity serverBlockEntity(BlockPos pos) {
		if (pos == null) {
			return null;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.world == null) {
			return null;
		}
		IntegratedServer server = client.getServer();
		if (server == null) {
			return null;
		}
		ServerWorld serverWorld = server.getWorld(client.world.getRegistryKey());
		return serverWorld == null ? null : serverWorld.getBlockEntity(pos);
	}
}
