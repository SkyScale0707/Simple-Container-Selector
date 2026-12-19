package com.ggscale.client.gui;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.ggscale.containers.ContainerTarget;
import com.ggscale.selectTags.SelectTag;
import com.ggscale.selectTags.SelectTags;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 标签选择界面（使用 {@code tags_display.png}，面板 111×166）。
 *
 * <ul>
 *   <li>左侧 6px 滚动条轨道（轨道区 x=9..14，y=18..157），右侧 88×140 列表视口；</li>
 *   <li>列表展示 {@link SelectTags} 中现有标签的显示名称（{@link SelectTag#getName()}）；</li>
 *   <li>左键选中标签，绿色对勾确认后应用到当前容器并返回；</li>
 *   <li>右键标签打开 {@link ConfigTableScreen} 编辑该标签允许存放的物品；</li>
 *   <li>左上角 {@code add_tag} 按钮弹出名称输入框新建标签；右上角 {@code deny_use} 返回。</li>
 * </ul>
 */
public class TagsDisplayScreen extends Screen {
	private static final int LIST_X = 16;
	private static final int LIST_Y = 18;
	private static final int LIST_W = 88;
	private static final int LIST_H = 140;
	private static final int SCROLLBAR_X = 9;
	private static final int SCROLLBAR_Y = 18;
	private static final int SCROLLBAR_W = 6;
	private static final int SCROLLBAR_H = 140;
	private static final int ROW_HEIGHT = 14;
	private static final int MIN_THUMB_HEIGHT = 16;

	private final Screen parent;
	private final ContainerTarget target;
	private final List<IconButton> iconButtons = new ArrayList<>();

	private double scroll = 0;
	private boolean draggingScrollbar = false;
	@Nullable
	private Identifier selectedTagId;

	public TagsDisplayScreen(Screen parent, ContainerTarget target) {
		super(Text.translatable("gui.simple-container-selector.tags_display.title"));
		this.parent = parent;
		this.target = target;
		Identifier current = target.getTagId();
		if (current != null && SelectTags.get().exists(current)) {
			this.selectedTagId = current;
		}
	}

	public void setSelectedTagId(@Nullable Identifier id) {
		this.selectedTagId = id;
	}

	private int panelX() {
		return (this.width - GuiTextures.TAGS_DISPLAY_WIDTH) / 2;
	}

	private int panelY() {
		return (this.height - GuiTextures.TAGS_DISPLAY_HEIGHT) / 2;
	}

	@Override
	protected void init() {
		int px = panelX();
		int py = panelY();

		IconButton addButton = new IconButton(px + 3, py + 2,
				GuiTextures.ADD_TAG, GuiTextures.ADD_TAG_HIGHLIGHTED,
				Text.translatable("gui.simple-container-selector.tags_display.add"),
				() -> this.client.setScreen(new TagNameInputScreen(this)));
		IconButton confirmButton = new IconButton(px + 111 - 3 - 14 - 16, py + 2,
				GuiTextures.ALLOW_USE, null,
				Text.translatable("gui.simple-container-selector.tags_display.confirm"),
				this::confirmSelection);
		IconButton cancelButton = new IconButton(px + 111 - 3 - 14, py + 2,
				GuiTextures.DENY_USE, null,
				Text.translatable("gui.simple-container-selector.tags_display.cancel"),
				this::close);

		addDrawableChild(addButton);
		addDrawableChild(confirmButton);
		addDrawableChild(cancelButton);
		this.iconButtons.clear();
		this.iconButtons.add(addButton);
		this.iconButtons.add(confirmButton);
		this.iconButtons.add(cancelButton);
	}

	@Override
	public void onDisplayed() {
		super.onDisplayed();
		// 返回该界面时重新校正滚动范围并清理已不存在的选中项
		if (this.selectedTagId != null && !SelectTags.get().exists(this.selectedTagId)) {
			this.selectedTagId = null;
		}
		this.scroll = clampScroll(this.scroll);
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		context.drawTexture(GuiTextures.TAGS_DISPLAY, panelX(), panelY(), 0, 0,
				GuiTextures.TAGS_DISPLAY_WIDTH, GuiTextures.TAGS_DISPLAY_HEIGHT);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);

		int px = panelX();
		int py = panelY();
		int listX = px + LIST_X;
		int listY = py + LIST_Y;

		// 标题（位于左上 + 按钮与右上勾/叉按钮之间）
		context.drawTextWithShadow(this.textRenderer, this.title, px + 21, py + 5, 0xFF404040);

		List<SelectTag> tags = getTagList();
		this.scroll = clampScroll(this.scroll);

		if (tags.isEmpty()) {
			context.drawCenteredTextWithShadow(this.textRenderer,
					Text.translatable("gui.simple-container-selector.tags_display.empty"),
					listX + LIST_W / 2, listY + LIST_H / 2 - 4, 0xFFFFFFFF);
		} else {
			Identifier currentTagId = this.target.getTagId();
			context.enableScissor(listX, listY, listX + LIST_W, listY + LIST_H);
			for (int i = 0; i < tags.size(); i++) {
				int rowY = listY + i * ROW_HEIGHT - (int) this.scroll;
				if (rowY + ROW_HEIGHT <= listY || rowY >= listY + LIST_H) {
					continue;
				}
				SelectTag tag = tags.get(i);
				boolean selected = tag.getId().equals(this.selectedTagId);
				boolean isCurrent = tag.getId().equals(currentTagId);
				boolean hoveredRow = mouseX >= listX && mouseX < listX + LIST_W
						&& mouseY >= rowY && mouseY < rowY + ROW_HEIGHT
						&& mouseY >= listY && mouseY < listY + LIST_H;
				if (selected) {
					context.fill(listX, rowY, listX + LIST_W, rowY + ROW_HEIGHT, 0x6688A0FF);
				} else if (isCurrent) {
					context.fill(listX, rowY, listX + LIST_W, rowY + ROW_HEIGHT, 0x5544CC55);
				} else if (hoveredRow) {
					context.fill(listX, rowY, listX + LIST_W, rowY + ROW_HEIGHT, 0x55FFFFFF);
				}
				int color = selected ? 0xFFFFF060 : 0xFFFFFFFF;
				context.drawTextWithShadow(this.textRenderer, tag.getName(), listX + 3, rowY + 3, color);
			}
			context.disableScissor();
		}

		drawScrollbar(context, px, py, tags.size());

		// 按钮提示
		boolean widgetTooltipDrawn = false;
		for (IconButton button : this.iconButtons) {
			if (button.isHovered() && button.getTooltipText() != null) {
				button.drawTooltip(context, mouseX, mouseY);
				widgetTooltipDrawn = true;
			}
		}
		// 列表行提示（未悬停在按钮上时）
		if (!widgetTooltipDrawn) {
			int row = rowAt(mouseX, mouseY);
			if (row >= 0 && row < tags.size()) {
				SelectTag tag = tags.get(row);
				context.drawTooltip(this.textRenderer, List.of(
						tag.getName(),
						Text.translatable("gui.simple-container-selector.tags_display.row_items", tag.getItems().size()),
						Text.translatable("gui.simple-container-selector.tags_display.row_hint")), mouseX, mouseY);
			}
		}
	}

	private void drawScrollbar(DrawContext context, int px, int py, int tagCount) {
		int trackX = px + SCROLLBAR_X;
		int trackY = py + SCROLLBAR_Y;
		int contentHeight = tagCount * ROW_HEIGHT;
		int maxScroll = Math.max(0, contentHeight - LIST_H);
		int thumbHeight = contentHeight <= LIST_H
				? SCROLLBAR_H
				: Math.max(MIN_THUMB_HEIGHT, SCROLLBAR_H * LIST_H / contentHeight);
		int thumbY = trackY;
		if (maxScroll > 0) {
			thumbY = trackY + (int) Math.round((SCROLLBAR_H - thumbHeight) * (this.scroll / maxScroll));
		}
		// 凹陷槽中自绘浅色滑块
		context.fill(trackX, thumbY, trackX + SCROLLBAR_W, thumbY + thumbHeight, 0xFFC6C6C6);
		context.fill(trackX, thumbY, trackX + SCROLLBAR_W, thumbY + 1, 0xFFFFFFFF);
		context.fill(trackX, thumbY, trackX + 1, thumbY + thumbHeight, 0xFFFFFFFF);
		context.fill(trackX + SCROLLBAR_W - 1, thumbY + 1, trackX + SCROLLBAR_W, thumbY + thumbHeight, 0xFF555555);
		context.fill(trackX + 1, thumbY + thumbHeight - 1, trackX + SCROLLBAR_W - 1, thumbY + thumbHeight, 0xFF555555);
	}

	// ---------------------------------------------------------------------
	// 数据与几何辅助
	// ---------------------------------------------------------------------

	private List<SelectTag> getTagList() {
		return new ArrayList<>(SelectTags.get().getTags());
	}

	private int maxScroll() {
		return Math.max(0, getTagList().size() * ROW_HEIGHT - LIST_H);
	}

	private double clampScroll(double value) {
		return Math.max(0, Math.min(maxScroll(), value));
	}

	/** 返回鼠标所在的标签行下标；不在列表视口内返回 -1。 */
	private int rowAt(double mouseX, double mouseY) {
		int listX = panelX() + LIST_X;
		int listY = panelY() + LIST_Y;
		if (mouseX < listX || mouseX >= listX + LIST_W || mouseY < listY || mouseY >= listY + LIST_H) {
			return -1;
		}
		int row = (int) ((mouseY - listY + this.scroll) / ROW_HEIGHT);
		return row >= 0 && row < getTagList().size() ? row : -1;
	}

	private boolean isOverScrollbar(double mouseX, double mouseY) {
		int trackX = panelX() + SCROLLBAR_X;
		int trackY = panelY() + SCROLLBAR_Y;
		return mouseX >= trackX && mouseX < trackX + SCROLLBAR_W
				&& mouseY >= trackY && mouseY < trackY + SCROLLBAR_H;
	}

	private void updateScrollFromMouse(double mouseY) {
		int maxScroll = maxScroll();
		if (maxScroll <= 0) {
			this.scroll = 0;
			return;
		}
		int trackY = panelY() + SCROLLBAR_Y;
		int contentHeight = getTagList().size() * ROW_HEIGHT;
		int thumbHeight = Math.max(MIN_THUMB_HEIGHT, SCROLLBAR_H * LIST_H / Math.max(contentHeight, 1));
		double usable = Math.max(1, SCROLLBAR_H - thumbHeight);
		double ratio = (mouseY - trackY - thumbHeight / 2.0) / usable;
		ratio = Math.max(0, Math.min(1, ratio));
		this.scroll = Math.round(ratio * maxScroll);
	}

	// ---------------------------------------------------------------------
	// 交互
	// ---------------------------------------------------------------------

	private void confirmSelection() {
		if (this.selectedTagId != null && SelectTags.get().exists(this.selectedTagId)) {
			if (this.target.setTagId(this.selectedTagId) && this.client != null && this.client.player != null) {
				SelectTag tag = SelectTags.get().getTag(this.selectedTagId);
				if (tag != null) {
					this.client.player.sendMessage(
							Text.translatable("message.simple-container-selector.tag_set", tag.getName()), true);
				}
			}
		}
		close();
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (super.mouseClicked(mouseX, mouseY, button)) {
			return true;
		}
		if (isOverScrollbar(mouseX, mouseY)) {
			this.draggingScrollbar = true;
			updateScrollFromMouse(mouseY);
			return true;
		}
		int row = rowAt(mouseX, mouseY);
		if (row >= 0) {
			List<SelectTag> tags = getTagList();
			if (row < tags.size()) {
				SelectTag tag = tags.get(row);
				if (button == 0) {
					this.selectedTagId = tag.getId();
					return true;
				}
				if (button == 1) {
					this.selectedTagId = tag.getId();
					if (this.client != null) {
						this.client.setScreen(new ConfigTableScreen(this, tag.getId()));
					}
					return true;
				}
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		int listX = panelX() + LIST_X;
		int listY = panelY() + LIST_Y;
		if (mouseX >= listX && mouseX < listX + LIST_W && mouseY >= listY && mouseY < listY + LIST_H) {
			this.scroll = clampScroll(this.scroll - verticalAmount * ROW_HEIGHT);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (this.draggingScrollbar) {
			updateScrollFromMouse(mouseY);
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (this.draggingScrollbar) {
			this.draggingScrollbar = false;
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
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
