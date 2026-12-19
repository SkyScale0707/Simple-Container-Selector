package com.ggscale;

import net.fabricmc.api.ModInitializer;

import com.ggscale.containers.ContainerTags;
import com.ggscale.selectTags.SelectTags;
import com.ggscale.selectTags.SelectTagsCommands;

import net.minecraft.util.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SimpleContainerSelector implements ModInitializer {
	public static final String MOD_ID = "simple-container-selector";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		SelectTags.load();
		ContainerTags.register();
		SelectTagsCommands.register();
		LOGGER.info("Simple Container Selector initialized.");
	}

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}
}
