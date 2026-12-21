package com.ggscale.client.gui;

import java.util.function.Consumer;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.ggscale.containers.ContainerTarget;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 客户端获取当前打开容器目标的桥接层。
 *
 * <p>
 * <b>当前仅支持单人/整合服（单机整合）</b>
 * 直接取集成服务端上的 {@link ServerPlayerEntity} 与 {@code currentScreenHandler}，
 * 解析出服务端真实容器对象（{@link ContainerTarget}）。这样标签读写落在服务端权威数据上，
 * 而不是客户端世界的副本。
 * </p>
 *
 * <p>
 * 多人专用服（{@link MinecraftClient#getServer()} 为 null）时返回 null，后续接入 C2S/S2C 网络同步。
 * </p>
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
	 * 在集成服务端线程按坐标查询方块实体，并在客户端线程交付查询结果。
	 *
	 * <p>不能从渲染线程直接调用 {@code ServerWorld.getBlockEntity(pos)}：目标版本
	 * {@code World.getBlockEntity} 在非服务端线程访问服务端世界时会直接返回 {@code null}。
	 * 同时 Fabric Data Attachment 的内部存储不是线程安全的，因此附件读取也必须放在
	 * {@code query} 中、由服务端线程执行。</p>
	 *
	 * @param pos      方块实体坐标
	 * @param query    在服务端线程执行的查询；方块实体不存在时会收到 {@code null}
	 * @param callback 在客户端线程接收查询结果的回调；不满足条件时结果为 {@code null}
	 * @param <T>      查询结果类型
	 */
	public static <T> void queryServerBlockEntity(@Nullable BlockPos pos,
			Function<BlockEntity, T> query, Consumer<T> callback) {
		if (query == null || callback == null) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (pos == null || client == null || client.world == null) {
			callback.accept(null);
			return;
		}
		IntegratedServer server = client.getServer();
		if (server == null) {
			callback.accept(null);
			return;
		}
		RegistryKey<World> worldKey = client.world.getRegistryKey();
		server.execute(() -> {
			ServerWorld serverWorld = server.getWorld(worldKey);
			BlockEntity blockEntity = serverWorld == null ? null : serverWorld.getBlockEntity(pos);
			T result = query.apply(blockEntity);
			client.execute(() -> callback.accept(result));
		});
	}
}
