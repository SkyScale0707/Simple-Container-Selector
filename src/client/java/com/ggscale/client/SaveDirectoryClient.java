package com.ggscale.client;

import com.ggscale.containers.SaveDirectory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.WorldSavePath;

/** 客户端侧的存档目录注册；客户端专用类必须放在 client source set，避免主端引用客户端类。 */
public final class SaveDirectoryClient {
	private SaveDirectoryClient() {
	}

	public static void register() {
		SaveDirectory.setSaveRootProvider(() -> {
			MinecraftClient client = MinecraftClient.getInstance();
			IntegratedServer server = client == null ? null : client.getServer();
			return server == null ? null : server.getSavePath(WorldSavePath.ROOT);
		});
	}
}
