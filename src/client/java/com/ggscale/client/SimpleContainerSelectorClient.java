package com.ggscale.client;

import com.ggscale.client.gui.ContainerScreenButtons;
import com.ggscale.client.gui.SignEditInjectButton;
import com.ggscale.containers.ContainerTags;

import net.fabricmc.api.ClientModInitializer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.WorldSavePath;

public class SimpleContainerSelectorClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ContainerTags.setSaveRootProvider(() -> {
			MinecraftClient client = MinecraftClient.getInstance();
			IntegratedServer server = client == null ? null : client.getServer();
			return server == null ? null : server.getSavePath(WorldSavePath.ROOT);
		});
		ContainerScreenButtons.register();
		SignEditInjectButton.register();
	}
}