package com.ggscale.client;

import com.ggscale.client.gui.ContainerScreenButtons;
import com.ggscale.client.gui.SignEditInjectButton;

import net.fabricmc.api.ClientModInitializer;

public class SimpleContainerSelectorClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		SaveDirectoryClient.register();
		ContainerScreenButtons.register();
		SignEditInjectButton.register();
	}
}