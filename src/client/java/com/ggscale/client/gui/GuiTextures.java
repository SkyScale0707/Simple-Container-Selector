package com.ggscale.client.gui;

import com.ggscale.SimpleContainerSelector;

import net.minecraft.util.Identifier;

/**
 * 本模组 GUI 纹理与尺寸常量。
 *
 * <p>14×14 的 sprite 图标各自为独立小图，绘制时需指定 textureWidth/textureHeight = 14；
 * 合体 {@code config_table.png} 画布为 512×256，有效内容区域为 (97,39) 起 308×166。</p>
 */
public final class GuiTextures {
	private GuiTextures() {
	}

	private static Identifier tex(String path) {
		return new Identifier(SimpleContainerSelector.MOD_ID, path);
	}

	// ---- 合体配置面板（左栏标签列表 + 加减按钮 + 右栏原配置表）----
	public static final Identifier CONFIG_TABLE = tex("textures/gui/config/config_table.png");
	public static final int CONFIG_TABLE_TEXTURE_WIDTH = 512;
	public static final int CONFIG_TABLE_TEXTURE_HEIGHT = 256;
	/** 有效内容在画布中的起点 (u, v)。 */
	public static final int CONFIG_TABLE_SHEET_U = 97;
	public static final int CONFIG_TABLE_SHEET_V = 39;
	/** 有效内容尺寸（绘制尺寸）。 */
	public static final int CONFIG_TABLE_WIDTH = 308;
	public static final int CONFIG_TABLE_HEIGHT = 166;

	// ---- 14×14 图标按钮 / 状态图标 ----
	public static final Identifier BLANK = tex("textures/gui/sprites/blank.png");
	public static final Identifier ADD_TAG = tex("textures/gui/sprites/add_tag.png");
	public static final Identifier ADD_TAG_HIGHLIGHTED = tex("textures/gui/sprites/add_tag_highlighted.png");
	public static final Identifier ALLOW_SELECT_TAGS = tex("textures/gui/sprites/allow_sellecttags.png");
	public static final Identifier ALLOW_SELECT_TAGS_HIGHLIGHTED = tex("textures/gui/sprites/allow_sellecttags_highlighted.png");
	public static final Identifier SORT_BY_TAG = tex("textures/gui/sprites/sort_by_tag.png");
	public static final Identifier SORT_BY_TAG_HIGHLIGHTED = tex("textures/gui/sprites/sort_by_tag_highlighted.png");
	public static final Identifier SET_CURRENT_AS_TAG = tex("textures/gui/sprites/set_the_current_as_tag.png");
	public static final Identifier SET_CURRENT_AS_TAG_HIGHLIGHTED = tex("textures/gui/sprites/set_the_current_as_tag_highlighted.png");
	/** 状态显示：允许标签时显示 allow_use，否则 deny_use。 */
	public static final Identifier ALLOW_USE = tex("textures/gui/sprites/allow_use.png");
	public static final Identifier DENY_USE = tex("textures/gui/sprites/deny_use.png");
	/** 告示牌编辑界面「注入标签名称」按钮。 */
	public static final Identifier INJECT_TEXT = tex("textures/gui/sprites/inject_text.png");

	public static final int ICON_SIZE = 14;
}
