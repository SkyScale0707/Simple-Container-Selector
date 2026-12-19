package com.ggscale.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.ggscale.client.mixin.HandledScreenAccessor;
import com.ggscale.client.quickMove.QuickMoveScheduler;
import com.ggscale.containers.ContainerTarget;
import com.ggscale.selectTags.SelectTag;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

/**
 * 给受支持的容器界面注入本模组的三个图标按钮：
 * <ol>
 *   <li>{@code allow_sellecttags}：切换当前容器的「按标签分类/存入」开关；</li>
 *   <li>{@code add_tag}：打开 {@link TagsDisplayScreen} 为当前容器设置标签；</li>
 *   <li>{@code sort_by_tag}：按当前容器标签，把玩家背包中匹配的物品 QUICK_MOVE 存入容器。</li>
 * </ol>
 * 按钮放在容器面板右侧外缘，垂直排列，避免遮挡槽位与 IPN 默认按钮区。
 * 仅在单人整合环境下、且服务端当前打开的是受支持容器时注入。
 */
public final class ContainerScreenButtons {
	/** 每个已注入按钮的屏幕 → 按钮列表，防止屏幕重新显示时重复注入。 */
	private static final Map<Screen, List<IconButton>> INJECTED = new WeakHashMap<>();
	private static final int VERTICAL_GAP = 16;
	private static boolean registered = false;

	private ContainerScreenButtons() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		ScreenEvents.AFTER_INIT.register(ContainerScreenButtons::onAfterInit);
	}

	private static void onAfterInit(MinecraftClient client, Screen screen, int scaledWidth, int scaledHeight) {
		if (!(screen instanceof HandledScreen<?> handledScreen)) {
			return;
		}
		if (INJECTED.containsKey(screen)) {
			return;
		}
		ContainerTarget target = ClientContainerBridge.currentTarget();
		if (target == null) {
			return;
		}

		HandledScreenAccessor accessor = (HandledScreenAccessor) handledScreen;
		int buttonX = accessor.getScreenX() + accessor.getBackgroundWidth() + 4;
		buttonX = Math.min(buttonX, scaledWidth - 4 - GuiTextures.ICON_SIZE);
		buttonX = Math.max(4, buttonX);
		int buttonY = accessor.getScreenY() + 4;

		IconButton toggleButton = new IconButton(buttonX, buttonY,
				() -> target.isTagModeEnabled()
						? GuiTextures.ALLOW_SELECT_TAGS_HIGHLIGHTED
						: GuiTextures.ALLOW_SELECT_TAGS,
				() -> GuiTextures.ALLOW_SELECT_TAGS_HIGHLIGHTED,
				() -> Text.translatable(target.isTagModeEnabled()
						? "gui.simple-container-selector.toggle.on"
						: "gui.simple-container-selector.toggle.off"),
				() -> target.setTagModeEnabled(!target.isTagModeEnabled()));
		buttonY += VERTICAL_GAP;

		IconButton setTagButton = new IconButton(buttonX, buttonY,
				GuiTextures.ADD_TAG,
				GuiTextures.ADD_TAG_HIGHLIGHTED,
				() -> {
					SelectTag tag = target.getSelectTag();
					return tag == null
							? Text.translatable("gui.simple-container-selector.set_tag.tooltip.none")
							: Text.translatable("gui.simple-container-selector.set_tag.tooltip.current", tag.getName());
				},
				() -> client.setScreen(new TagsDisplayScreen(screen, target)));
		buttonY += VERTICAL_GAP;

		IconButton depositButton = new IconButton(buttonX, buttonY,
				GuiTextures.SORT_BY_TAG,
				GuiTextures.SORT_BY_TAG_HIGHLIGHTED,
				() -> Text.translatable("gui.simple-container-selector.deposit.tooltip"),
				() -> depositByTag(client, target));

		List<IconButton> buttons = new ArrayList<>();
		buttons.add(toggleButton);
		buttons.add(setTagButton);
		buttons.add(depositButton);

		// Fabric Screen API：加入屏幕按钮列表即同时加入 drawables / selectables / children
		Screens.getButtons(screen).addAll(buttons);
		INJECTED.put(screen, buttons);

		// 在 HandledScreen 完成全部绘制（槽位、物品）之后绘制按钮提示
		ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, tickDelta) -> {
			for (IconButton button : buttons) {
				button.drawTooltip(context, mouseX, mouseY);
			}
		});
	}

	/** 按当前容器标签，把玩家背包中匹配物品的槽位加入 QUICK_MOVE 限速队列。 */
	private static void depositByTag(MinecraftClient client, ContainerTarget target) {
		if (client.player == null) {
			return;
		}
		if (!target.isTagModeEnabled()) {
			client.player.sendMessage(Text.translatable("message.simple-container-selector.no_mode"), true);
			return;
		}
		SelectTag tag = target.getSelectTag();
		if (tag == null) {
			client.player.sendMessage(Text.translatable("message.simple-container-selector.no_tag"), true);
			return;
		}
		ScreenHandler handler = client.player.currentScreenHandler;
		if (handler == null) {
			return;
		}
		PlayerInventory playerInventory = client.player.getInventory();
		List<Integer> slotIds = new ArrayList<>();
		for (Slot slot : handler.slots) {
			// 只处理玩家背包槽位（main + hotbar），不碰容器内已有物品
			if (slot.inventory != playerInventory) {
				continue;
			}
			ItemStack stack = slot.getStack();
			if (stack.isEmpty() || !tag.matches(stack)) {
				continue;
			}
			slotIds.add(slot.id);
		}
		if (slotIds.isEmpty()) {
			client.player.sendMessage(
					Text.translatable("message.simple-container-selector.no_items", tag.getName()), true);
			return;
		}
		QuickMoveScheduler.enqueue(handler.syncId, slotIds, QuickMoveScheduler.DEFAULT_CLICKS_PER_TICK);
		client.player.sendMessage(
				Text.translatable("message.simple-container-selector.deposit_started", tag.getName(), slotIds.size()),
				true);
	}
}
