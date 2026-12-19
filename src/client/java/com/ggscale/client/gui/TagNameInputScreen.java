package com.ggscale.client.gui;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import com.ggscale.SimpleContainerSelector;
import com.ggscale.selectTags.SelectTags;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 新建标签名称的输入弹窗。
 *
 * <p>从 {@link TagsDisplayScreen} 的 {@code add_tag} 按钮打开：输入显示名称后确认
 * （{@code allow_use} 或 Enter），自动分配未占用的稳定 ID
 * {@code simple-container-selector:custom_<n>}，调用 {@link SelectTags#create}
 * （内部会立即写回 selectortags.json），并回到标签列表选中新标签。</p>
 */
public class TagNameInputScreen extends Screen {
	private static final int PANEL_WIDTH = 160;
	private static final int PANEL_HEIGHT = 80;

	private final TagsDisplayScreen parent;
	private final List<IconButton> iconButtons = new ArrayList<>();
	@Nullable
	private TextFieldWidget nameField;

	public TagNameInputScreen(TagsDisplayScreen parent) {
		super(Text.translatable("gui.simple-container-selector.input.title"));
		this.parent = parent;
	}

	private int panelX() {
		return (this.width - PANEL_WIDTH) / 2;
	}

	private int panelY() {
		return (this.height - PANEL_HEIGHT) / 2;
	}

	@Override
	protected void init() {
		int px = panelX();
		int py = panelY();

		TextFieldWidget field = new TextFieldWidget(this.textRenderer,
				px + 10, py + 26, PANEL_WIDTH - 20, 18, this.title);
		field.setMaxLength(32);
		field.setPlaceholder(Text.translatable("gui.simple-container-selector.input.placeholder"));
		this.nameField = field;
		addDrawableChild(field);
		this.setFocused(field);

		IconButton confirmButton = new IconButton(px + PANEL_WIDTH - 10 - 14 - 16, py + PANEL_HEIGHT - 10 - 14,
				GuiTextures.ALLOW_USE, null,
				Text.translatable("gui.simple-container-selector.input.confirm"),
				this::confirm);
		IconButton cancelButton = new IconButton(px + PANEL_WIDTH - 10 - 14, py + PANEL_HEIGHT - 10 - 14,
				GuiTextures.DENY_USE, null,
				Text.translatable("gui.simple-container-selector.input.cancel"),
				this::close);
		addDrawableChild(confirmButton);
		addDrawableChild(cancelButton);
		this.iconButtons.clear();
		this.iconButtons.add(confirmButton);
		this.iconButtons.add(cancelButton);
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		int px = panelX();
		int py = panelY();
		// 简化的原版风格凸起面板（无专用纹理）
		context.fill(px - 2, py - 2, px + PANEL_WIDTH + 2, py + PANEL_HEIGHT + 2, 0xFF000000);
		context.fill(px, py, px + PANEL_WIDTH, py + PANEL_HEIGHT, 0xFFC6C6C6);
		context.fill(px, py, px + PANEL_WIDTH, py + 2, 0xFFFFFFFF);
		context.fill(px, py, px + 2, py + PANEL_HEIGHT, 0xFFFFFFFF);
		context.fill(px, py + PANEL_HEIGHT - 2, px + PANEL_WIDTH, py + PANEL_HEIGHT, 0xFF555555);
		context.fill(px + PANEL_WIDTH - 2, py, px + PANEL_WIDTH, py + PANEL_HEIGHT, 0xFF555555);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		int px = panelX();
		int py = panelY();
		context.drawTextWithShadow(this.textRenderer, this.title, px + 10, py + 9, 0xFF404040);
		for (IconButton button : this.iconButtons) {
			button.drawTooltip(context, mouseX, mouseY);
		}
	}

	private void confirm() {
		if (this.nameField == null) {
			return;
		}
		String name = this.nameField.getText().trim();
		if (name.isEmpty()) {
			return;
		}
		SelectTags tags = SelectTags.get();
		Identifier newId = null;
		for (int i = 1; i < 100_000; i++) {
			Identifier candidate = Identifier.of(SimpleContainerSelector.MOD_ID, "custom_" + i);
			if (!tags.exists(candidate)) {
				newId = candidate;
				break;
			}
		}
		if (newId == null) {
			return;
		}
		if (tags.create(newId, Text.literal(name))) {
			this.parent.setSelectedTagId(newId);
		}
		if (this.client != null) {
			this.client.setScreen(this.parent);
		}
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
			confirm();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void close() {
		if (this.client != null && this.parent != null) {
			this.client.setScreen(this.parent);
		} else {
			super.close();
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
