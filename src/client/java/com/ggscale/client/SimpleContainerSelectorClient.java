package com.ggscale.client;

import net.fabricmc.api.ClientModInitializer;

import com.ggscale.client.gui.ContainerScreenButtons;

public class SimpleContainerSelectorClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ContainerScreenButtons.register();
	}
}
