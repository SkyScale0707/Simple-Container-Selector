package com.ggscale.client;

import net.fabricmc.api.ClientModInitializer;

import com.ggscale.client.gui.ContainerScreenButtons;
import com.ggscale.client.quickMove.QuickMoveScheduler;

public class SimpleContainerSelectorClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		QuickMoveScheduler.register();
		ContainerScreenButtons.register();
	}
}
