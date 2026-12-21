package com.ggscale.client.gui;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 14×14 图标按钮（使用 {@code textures/gui/sprites} 下的按钮 sprite）。
 *
 * <p>支持：普通/悬停两套纹理（静态或动态 Supplier）、悬停提示文本、点击回调；
 * 点击音效与左键判定沿用 {@link ClickableWidget} 默认行为。</p>
 *
 * <p>提示文本不在 renderWidget 中直接绘制，而是由所在屏幕在所有内容绘制完成后调用
 * {@link #drawTooltip(DrawContext, int, int)}，避免被后续绘制的面板/物品遮挡。</p>
 */
public class IconButton extends ClickableWidget {
	private final Supplier<Identifier> textureSupplier;
	@Nullable
	private final Supplier<Identifier> hoveredTextureSupplier;
	@Nullable
	private final Supplier<Text> tooltipSupplier;
	@Nullable
	private final Runnable onPress;
	private boolean dimWhenInactive = true;

	public IconButton(int x, int y,
			Supplier<Identifier> textureSupplier,
			@Nullable Supplier<Identifier> hoveredTextureSupplier,
			@Nullable Supplier<Text> tooltipSupplier,
			@Nullable Runnable onPress) {
		super(x, y, GuiTextures.ICON_SIZE, GuiTextures.ICON_SIZE, Text.empty());
		this.textureSupplier = textureSupplier;
		this.hoveredTextureSupplier = hoveredTextureSupplier;
		this.tooltipSupplier = tooltipSupplier;
		this.onPress = onPress;
	}

	/** 静态纹理 + 悬停纹理的便捷构造。 */
	public IconButton(int x, int y, Identifier texture, @Nullable Identifier hoveredTexture,
			@Nullable Supplier<Text> tooltipSupplier, @Nullable Runnable onPress) {
		this(x, y, () -> texture, hoveredTexture == null ? null : () -> hoveredTexture, tooltipSupplier, onPress);
	}

	/** 静态纹理 + 固定提示文本的便捷构造。 */
	public IconButton(int x, int y, Identifier texture, @Nullable Identifier hoveredTexture,
			@Nullable Text tooltip, @Nullable Runnable onPress) {
		this(x, y, () -> texture, hoveredTexture == null ? null : () -> hoveredTexture,
				tooltip == null ? null : () -> tooltip, onPress);
	}

	/** 设置 active=false 时是否叠加暗色遮罩（纯状态显示图标设为 false）。 */
	public IconButton setDimWhenInactive(boolean dimWhenInactive) {
		this.dimWhenInactive = dimWhenInactive;
		return this;
	}

	@Nullable
	public Text getTooltipText() {
		return tooltipSupplier == null ? null : tooltipSupplier.get();
	}

	public void drawTooltip(DrawContext context, int mouseX, int mouseY) {
		if (!this.visible || !this.isHovered()) {
			return;
		}
		Text tooltip = getTooltipText();
		if (tooltip != null && !tooltip.getString().isEmpty()) {
			context.drawTooltip(net.minecraft.client.MinecraftClient.getInstance().textRenderer, tooltip, mouseX, mouseY);
		}
	}

	@Override
	protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
		Identifier id = this.textureSupplier.get();
		if (this.isHovered() && this.hoveredTextureSupplier != null) {
			Identifier hovered = this.hoveredTextureSupplier.get();
			if (hovered != null) {
				id = hovered;
			}
		}
		context.drawTexture(RenderLayer::getGuiTextured, id, getX(), getY(), 0.0F, 0.0F,
				GuiTextures.ICON_SIZE, GuiTextures.ICON_SIZE,
				GuiTextures.ICON_SIZE, GuiTextures.ICON_SIZE);
		if (!this.active && this.dimWhenInactive) {
			context.fill(getX(), getY(), getX() + GuiTextures.ICON_SIZE, getY() + GuiTextures.ICON_SIZE, 0x88000000);
		}
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		if (this.onPress != null) {
			this.onPress.run();
		}
	}

	@Override
	protected void appendClickableNarrations(NarrationMessageBuilder builder) {
		this.appendDefaultNarrations(builder);
	}
}
