package com.ggscale.client;

import com.ggscale.client.gui.ContainerScreenButtons;
import com.ggscale.client.gui.SignEditInjectButton;
import com.ggscale.containers.SaveDirectory;

import net.fabricmc.api.ClientModInitializer;

public class SimpleContainerSelectorClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		SaveDirectory.registerClient();
		ContainerScreenButtons.register();
		SignEditInjectButton.register();
	}
}