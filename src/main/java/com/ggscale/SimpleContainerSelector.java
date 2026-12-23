package com.ggscale;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;

import com.ggscale.containers.ContainerTags;
import com.ggscale.selectTags.SelectTags;
import com.ggscale.selectTags.SelectTagsCommands;

import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SimpleContainerSelector implements ModInitializer {
	public static final String MOD_ID = "simple-container-selector";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ContainerTags.register();
		ServerWorldEvents.LOAD.register((server, world) ->
				ContainerTags.bindSaveDirectory(server.getSavePath(WorldSavePath.ROOT)));
		SelectTags.load();
		SelectTagsCommands.register();
		LOGGER.info("Simple Container Selector initialized.");
	}

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}
}