package com.ggscale.client.gui;

import com.ggscale.SimpleContainerSelector;

import net.minecraft.util.Identifier;

/**
 * 本模组 GUI 纹理与布局常量。
 *
 * <p>面板纹理画布均为 256×256，有效区域在左上角；14×14 的 sprite 图标各自为独立小图，
 * 绘制时需指定 textureWidth/textureHeight = 14，否则会按 256×256 采样。</p>
 */
public final class GuiTextures {
	private GuiTextures() {
	}

	private static Identifier tex(String path) {
		return Identifier.of(SimpleContainerSelector.MOD_ID, path);
	}

	// ---- 面板 ----
	/** 标签物品配置面板：有效区域 195×136。 */
	public static final Identifier CONFIG_TABLE = tex("textures/gui/config/config_table.png");
	public static final int CONFIG_TABLE_WIDTH = 195;
	public static final int CONFIG_TABLE_HEIGHT = 136;

	/** 标签列表面板：有效区域 111×166。 */
	public static final Identifier TAGS_DISPLAY = tex("textures/gui/config/tags_display.png");
	public static final int TAGS_DISPLAY_WIDTH = 111;
	public static final int TAGS_DISPLAY_HEIGHT = 166;

	// ---- 14×14 图标按钮 ----
	public static final Identifier BLANK = tex("textures/gui/sprites/blank.png");
	public static final Identifier ADD_TAG = tex("textures/gui/sprites/add_tag.png");
	public static final Identifier ADD_TAG_HIGHLIGHTED = tex("textures/gui/sprites/add_tag_highlighted.png");
	public static final Identifier ALLOW_SELECT_TAGS = tex("textures/gui/sprites/allow_sellecttags.png");
	public static final Identifier ALLOW_SELECT_TAGS_HIGHLIGHTED = tex("textures/gui/sprites/allow_sellecttags_highlighted.png");
	public static final Identifier SORT_BY_TAG = tex("textures/gui/sprites/sort_by_tag.png");
	public static final Identifier SORT_BY_TAG_HIGHLIGHTED = tex("textures/gui/sprites/sort_by_tag_highlighted.png");
	public static final Identifier ALLOW_USE = tex("textures/gui/sprites/allow_use.png");
	public static final Identifier DENY_USE = tex("textures/gui/sprites/deny_use.png");

	public static final int ICON_SIZE = 14;
}
