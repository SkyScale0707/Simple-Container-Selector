package com.ggscale;

import net.fabricmc.api.ModInitializer;

import com.ggscale.containers.ContainerTags;
import com.ggscale.containers.SaveDirectory;
import com.ggscale.selectTags.SelectTags;
import com.ggscale.selectTags.SelectTagsCommands;

import net.minecraft.util.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SimpleContainerSelector implements ModInitializer {
	public static final String MOD_ID = "simple-container-selector";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		SaveDirectory.registerServer();

		ContainerTags.register();
		SelectTags.load();
		SelectTagsCommands.register();
		LOGGER.info("Simple Container Selector initialized.");
	}

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}
}