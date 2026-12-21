package com.ggscale.client.gui;

import org.jetbrains.annotations.Nullable;

import com.ggscale.client.mixin.AbstractSignEditScreenAccessor;
import com.ggscale.containers.ContainerTags;
import com.ggscale.selectTags.SelectTag;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

import net.minecraft.block.BlockState;
import net.minecraft.block.SignBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.SignEditScreen;
import net.minecraft.client.util.SelectionManager;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * 告示牌编辑界面左侧的「inject_text」按钮。
 *
 * <p>
 * 当打开立式/墙式告示牌编辑界面（{@link SignEditScreen}，不包含悬挂式
 * {@code HangingSignEditScreen}）时，检查其依附的方块：
 * </p>
 * <ul>
 * <li>墙式告示牌（{@link WallSignBlock}）：依附方块 = 告示牌位置朝 {@code FACING.getOpposite()}
 * 的相邻方块；</li>
 * <li>立式告示牌（{@link SignBlock}）：依附方块 = 告示牌下方方块。</li>
 * </ul>
 * 若依附方块为受支持的方块容器（箱子/陷阱箱、木桶、潜影盒）且已绑定 {@link SelectTag}，则在编辑界面左侧
 * 显示 {@code inject_text} 按钮；点击后把标签的纯文本名称按告示牌单行宽度上限截断，
 * 写入第二行（行索引 1，覆盖原内容），其余行保持不变。
 */
public final class SignEditInjectButton {
	private static final int SECOND_LINE = 1;
	private static boolean registered = false;

	private SignEditInjectButton() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		ScreenEvents.AFTER_INIT.register(SignEditInjectButton::onAfterInit);
	}

	private static void onAfterInit(MinecraftClient client, Screen screen, int scaledWidth, int scaledHeight) {
		// 仅立式/墙式告示牌使用 SignEditScreen；HangingSignEditScreen 不匹配，自动忽略悬挂式
		if (!(screen instanceof SignEditScreen)) {
			return;
		}
		AbstractSignEditScreenAccessor accessor = (AbstractSignEditScreenAccessor) (Object) screen;
		SignBlockEntity signEntity = accessor.getSignBlockEntity();
		BlockEntity container = findAttachedTaggedContainer(client, signEntity);
		if (container == null) {
			return;
		}
		SelectTag tag = ContainerTags.getSelectTag(container);
		if (tag == null) {
			return;
		}

		int buttonX = scaledWidth / 2 - 100 - 4 - GuiTextures.ICON_SIZE;
		int buttonY = scaledHeight / 4 + 144 + (20 - GuiTextures.ICON_SIZE) / 2;
		IconButton injectButton = new IconButton(buttonX, buttonY,
				GuiTextures.INJECT_TEXT,
				null,
				() -> Text.translatable("gui.simple-container-selector.sign_edit.inject_tooltip", tag.getName()),
				() -> injectTagName(client, accessor, tag));
		Screens.getButtons(screen).add(injectButton);

		// Fabric 每次 Screen.init 都会重建 afterRender 事件，因此在 AFTER_INIT 中注册本次的 tooltip 绘制
		ScreenEvents.afterRender(screen)
				.register((s, context, mouseX, mouseY, tickDelta) -> injectButton.drawTooltip(context, mouseX, mouseY));
	}

	/**
	 * 查找告示牌依附的已绑定标签的方块容器。
	 * 支持类型复用
	 * {@link ContainerTags#isSupported(BlockEntity)}：箱子/陷阱箱（{@code ChestBlockEntity}，
	 * 陷阱箱为其子类）、木桶、潜影盒；墙式取背面相邻方块，立式取下方方块；其他告示牌返回 null。
	 */
	@Nullable
	private static BlockEntity findAttachedTaggedContainer(MinecraftClient client, SignBlockEntity signEntity) {
		if (client.world == null) {
			return null;
		}
		BlockPos signPos = signEntity.getPos();
		BlockState state = client.world.getBlockState(signPos);
		BlockPos attachedPos;
		if (state.getBlock() instanceof WallSignBlock) {
			attachedPos = signPos.offset(state.get(WallSignBlock.FACING).getOpposite());
		} else if (state.getBlock() instanceof SignBlock) {
			attachedPos = signPos.down();
		} else {
			return null;
		}
		BlockEntity blockEntity = ClientContainerBridge.serverBlockEntity(attachedPos);
		// 复用 ContainerTags.isSupported() 检查类型，从而便捷检查是否为最初就钦定的受支持容器类型（箱子/陷阱箱、木桶、潜影盒）
		if (blockEntity == null || !ContainerTags.isSupported(blockEntity)) {
			return null;
		}
		if (ContainerTags.getSelectTag(blockEntity) == null) {
			return null;
		}
		return blockEntity;
	}

	/** 把标签名称的纯文本截断到告示牌单行宽度上限内，并写入第二行。 */
	private static void injectTagName(MinecraftClient client, AbstractSignEditScreenAccessor accessor, SelectTag tag) {
		SignBlockEntity signEntity = accessor.getSignBlockEntity();
		if (signEntity == null || client.textRenderer == null) {
			return;
		}
		// 使用 getString() 取无颜色/样式的纯文本（Text.toString() 在带样式时会附带 [style=...] 调试信息）
		String plainName = tag.getName().getString();
		String truncated = truncateToWidth(client.textRenderer, plainName, signEntity.getMaxTextWidth());

		accessor.setCurrentRow(SECOND_LINE);
		accessor.invokeSetCurrentRowMessage(truncated);
		SelectionManager selectionManager = accessor.getSelectionManager();
		if (selectionManager != null) {
			selectionManager.putCursorAtEnd();
		}
	}

	/**
	 * 按渲染宽度截断字符串（与原版告示牌单行字数限制一致：字体宽度不超过 maxWidth，立式/墙式为 90px）。
	 * 按码点遍历，避免截断代理对。
	 */
	private static String truncateToWidth(TextRenderer textRenderer, String text, int maxWidth) {
		if (text == null || text.isEmpty() || textRenderer.getWidth(text) <= maxWidth) {
			return text == null ? "" : text;
		}
		StringBuilder builder = new StringBuilder();
		for (int i = 0; i < text.length();) {
			int codePoint = text.codePointAt(i);
			String candidate = builder.toString() + Character.toString(codePoint);
			if (textRenderer.getWidth(candidate) > maxWidth) {
				break;
			}
			builder.appendCodePoint(codePoint);
			i += Character.charCount(codePoint);
		}
		return builder.toString();
	}
}
