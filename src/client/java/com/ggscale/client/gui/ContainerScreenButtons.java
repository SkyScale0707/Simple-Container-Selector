package com.ggscale.client.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 在受支持的容器界面<b>左侧</b>注入一列图标按钮（自上而下）：
 * <ol>
 *   <li>状态显示：允许标签（标签模式开启）显示 {@code allow_use}，否则显示 {@code deny_use}（仅显示）；</li>
 *   <li>allow_selector（{@code allow_sellecttags}）：切换当前容器的「按标签分类/存入」开关；</li>
 *   <li>add_tags（{@code add_tag}）：打开合体 {@link ConfigTableScreen} 管理/选择标签；</li>
 *   <li>sort_by_tag：按当前容器标签把玩家背包中匹配的物品 QUICK_MOVE 存入；</li>
 *   <li>set_the_current_as_tag：导出当前容器已有物品为新标签 → 进入 {@link ConfigTableScreen} 草稿模式，
 *       输入名称后点加号创建。</li>
 * </ol>
 * 仅在单人整合环境下、且服务端当前打开的是受支持容器时注入。
 */
public final class ContainerScreenButtons {
	/** 每个屏幕当前生效的按钮列表（afterRender 工具提示监听器动态读取它）。 */
	private static final Map<Screen, List<IconButton>> ACTIVE_BUTTONS = new WeakHashMap<>();
	/** 已给哪些屏幕注册过 afterRender 监听器（每个屏幕只注册一次，避免重复绘制 tooltip）。 */
	private static final Set<Screen> TOOLTIP_HOOKED = Collections.newSetFromMap(new WeakHashMap<>());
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
		ContainerTarget target = ClientContainerBridge.currentTarget();
		if (target == null) {
			ACTIVE_BUTTONS.remove(screen);
			return;
		}
		// 注意：Screen 再次显示（如从 ConfigTableScreen 关闭返回）时，原版 Screen.init 会走
		// initTabNavigation() -> clearAndInit() -> clearChildren()，清空之前的按钮；
		// 因此这里每次 AFTER_INIT 都必须重新注入，而不能因为“注入过”就跳过。

		HandledScreenAccessor accessor = (HandledScreenAccessor) handledScreen;
		int buttonX = accessor.getScreenX() - 4 - GuiTextures.ICON_SIZE;
		buttonX = Math.max(4, Math.min(buttonX, scaledWidth - 4 - GuiTextures.ICON_SIZE));
		int buttonY = accessor.getScreenY() + 4;

		// 1. 状态显示（纯显示，不可点击）
		IconButton statusIcon = new IconButton(buttonX, buttonY,
				() -> target.isTagModeEnabled() ? GuiTextures.ALLOW_USE : GuiTextures.DENY_USE,
				null,
				() -> Text.translatable(target.isTagModeEnabled()
						? "gui.simple-container-selector.status.on"
						: "gui.simple-container-selector.status.off"),
				null);
		statusIcon.active = false;
		statusIcon.setDimWhenInactive(false);
		buttonY += VERTICAL_GAP;

		// 2. allow_selector：切换标签模式
		IconButton allowSelectorButton = new IconButton(buttonX, buttonY,
				GuiTextures.ALLOW_SELECT_TAGS,
				GuiTextures.ALLOW_SELECT_TAGS_HIGHLIGHTED,
				() -> Text.translatable(target.isTagModeEnabled()
						? "gui.simple-container-selector.allow_selector.tooltip.on"
						: "gui.simple-container-selector.allow_selector.tooltip.off"),
				() -> target.setTagModeEnabled(!target.isTagModeEnabled()));
		buttonY += VERTICAL_GAP;

		// 3. add_tags：打开合体配置界面
		IconButton addTagsButton = new IconButton(buttonX, buttonY,
				GuiTextures.ADD_TAG,
				GuiTextures.ADD_TAG_HIGHLIGHTED,
				() -> {
					SelectTag tag = target.getSelectTag();
					return tag == null
							? Text.translatable("gui.simple-container-selector.add_tags.tooltip.none")
							: Text.translatable("gui.simple-container-selector.add_tags.tooltip.current", tag.getName());
				},
				() -> client.setScreen(new ConfigTableScreen(screen, target)));
		buttonY += VERTICAL_GAP;

		// 4. sort_by_tag：按标签存入
		IconButton sortByTagButton = new IconButton(buttonX, buttonY,
				GuiTextures.SORT_BY_TAG,
				GuiTextures.SORT_BY_TAG_HIGHLIGHTED,
				() -> Text.translatable("gui.simple-container-selector.deposit.tooltip"),
				() -> depositByTag(client, target));
		buttonY += VERTICAL_GAP;

		// 5. set_the_current_as_tag：导出当前容器已有物品为新标签草稿
		IconButton exportButton = new IconButton(buttonX, buttonY,
				GuiTextures.SET_CURRENT_AS_TAG,
				GuiTextures.SET_CURRENT_AS_TAG_HIGHLIGHTED,
				Text.translatable("gui.simple-container-selector.set_current_as_tag.tooltip"),
				() -> openDraftConfigFromContainer(client, screen, target));

		List<IconButton> buttons = new ArrayList<>();
		buttons.add(statusIcon);
		buttons.add(allowSelectorButton);
		buttons.add(addTagsButton);
		buttons.add(sortByTagButton);
		buttons.add(exportButton);

		Screens.getButtons(screen).addAll(buttons);
		ACTIVE_BUTTONS.put(screen, buttons);

		// 在 HandledScreen 完成全部绘制（槽位、物品）之后绘制按钮提示；
		// 每个屏幕只注册一次监听器，内部读取 ACTIVE_BUTTONS 以适配重新注入的新按钮。
		if (TOOLTIP_HOOKED.add(screen)) {
			ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, tickDelta) -> {
				List<IconButton> active = ACTIVE_BUTTONS.get(s);
				if (active == null) {
					return;
				}
				for (IconButton button : active) {
					button.drawTooltip(context, mouseX, mouseY);
				}
			});
		}
	}

	/** 收集当前打开容器内（非玩家背包槽位）已有的去重物品 ID，进入 config_table 草稿模式。 */
	private static void openDraftConfigFromContainer(MinecraftClient client, Screen screen, ContainerTarget target) {
		LinkedHashSet<Identifier> items = new LinkedHashSet<>();
		if (client.player != null) {
			ScreenHandler handler = client.player.currentScreenHandler;
			if (handler != null) {
				PlayerInventory playerInventory = client.player.getInventory();
				for (Slot slot : handler.slots) {
					if (slot.inventory == playerInventory) {
						continue;
					}
					ItemStack stack = slot.getStack();
					if (stack.isEmpty()) {
						continue;
					}
					Identifier itemId = Registries.ITEM.getId(stack.getItem());
					if (itemId != null) {
						items.add(itemId);
					}
				}
			}
		}
		client.setScreen(new ConfigTableScreen(screen, target, items));
	}

	/** 按当前容器标签，立即对玩家背包中匹配物品的槽位执行 QUICK_MOVE（无限速）。 */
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
		QuickMoveScheduler.quickMoveAll(handler.syncId, slotIds);
		client.player.sendMessage(
				Text.translatable("message.simple-container-selector.deposit_started", tag.getName(), slotIds.size()),
				true);
	}
}
