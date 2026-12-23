package com.ggscale.client;

import com.ggscale.client.gui.ContainerScreenButtons;
import com.ggscale.client.gui.SignEditInjectButton;
import com.ggscale.containers.ContainerTags;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.util.ActionResult;

public class SimpleContainerSelectorClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ContainerScreenButtons.register();
		SignEditInjectButton.register();
		registerContainerStateHooks();
	}

	/**
	 * 1.20.1 纯客户端方案：方块破坏清理由客户端 {@code ClientPlayerInteractionManagerMixin} 完成；
	 * 这里监听攻击实体容器，按 UUID 清理 containerentitytags.json 条目。
	 */
	private static void registerContainerStateHooks() {
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (world.isClient && ContainerTags.isSupported(entity)) {
				ContainerTags.deleteContainerEntityTags(world, entity.getUuid());
			}
			return ActionResult.PASS;
		});
	}
}