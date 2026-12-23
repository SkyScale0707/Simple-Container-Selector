package com.ggscale.client;

import com.ggscale.client.gui.ContainerScreenButtons;
import com.ggscale.client.gui.SignEditInjectButton;
import com.ggscale.containers.ContainerTags;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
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
	 * 只写不读阶段的客户端线程接线：容器打开时记录（见 {@link ContainerScreenButtons}），
	 * 玩家破坏方块容器 / 攻击实体容器时删除对应键值。
	 */
	private static void registerContainerStateHooks() {
		// 破坏方块容器（客户端确认方块被破坏后）
		ClientPlayerBlockBreakEvents.AFTER.register((world, player, pos, state) ->
				ContainerTags.deleteContainerTags(world, pos));
		// 摧毁实体容器（玩家攻击运输矿车 / 箱船时）
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (world.isClient && ContainerTags.isSupported(entity)) {
				ContainerTags.deleteContainerEntityTags(world, entity.getUuid());
			}
			return ActionResult.PASS;
		});
	}
}
