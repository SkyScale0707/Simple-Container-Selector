package com.ggscale.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.ggscale.selectTags.SelectTag;
import com.ggscale.selectTags.SelectTags;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 标签物品配置界面（使用 {@code config_table.png}，面板 195×136）。
 *
 * <ul>
 *   <li>顶部凹陷条：搜索框（按物品 ID / 显示名过滤，透明背景覆盖在纹理凹槽上）；</li>
 *   <li>主网格 9×5：可滚动的注册表物品列表，点击切换物品是否属于当前编辑的标签（绿色半透明标记=已加入）；</li>
 *   <li>底部 9 槽：玩家当前快捷栏（hotbar）物品，点击同样可切换该物品是否属于标签；</li>
 *   <li>右侧竖条：网格滚动条（滚轮 / 拖动滑块）；</li>
 *   <li>右上角 {@code deny_use}：返回标签列表。</li>
 * </ul>
 *
 * <p>所有修改直接作用于 {@link SelectTags}（单机整合环境与集成服务端共享同一 JVM 单例），
 * 立即生效并触发配置文件保存。</p>
 */
public class ConfigTableScreen extends Screen {
	private static final int GRID_COLS = 9;
	private static final int GRID_ROWS = 5;
	private static final int CELL = 18;
	private static final int ITEM_SIZE = 16;
	private static final int GRID_X = 9;
	private static final int GRID_Y = 18;
	private static final int HOTBAR_X = 9;
	private static final int HOTBAR_Y = 112;
	private static final int SCROLL_X = 175;
	private static final int SCROLL_Y = 18;
	private static final int SCROLL_W = 12;
	private static final int SCROLL_H = 110;
	private static final int MIN_THUMB_HEIGHT = 14;

	private final TagsDisplayScreen parent;
	private final Identifier tagId;

	private final List<Identifier> allItems = new ArrayList<>();
	private final List<Identifier> filteredItems = new ArrayList<>();
	private String query = "";
	private int scrollRows = 0;
	private boolean draggingScrollbar = false;

	@Nullable
	private TextFieldWidget searchField;

	public ConfigTableScreen(TagsDisplayScreen parent, Identifier tagId) {
		super(Text.translatable("gui.simple-container-selector.config_table.title"));
		this.parent = parent;
		this.tagId = tagId;
	}

	private int panelX() {
		return (this.width - GuiTextures.CONFIG_TABLE_WIDTH) / 2;
	}

	private int panelY() {
		return (this.height - GuiTextures.CONFIG_TABLE_HEIGHT) / 2;
	}

	private int maxScrollRows() {
		int totalRows = (this.filteredItems.size() + GRID_COLS - 1) / GRID_COLS;
		return Math.max(0, totalRows - GRID_ROWS);
	}

	@Override
	protected void init() {
		allItems.clear();
		for (Identifier id : Registries.ITEM.getIds()) {
			if (!id.getPath().equals("air")) {
				allItems.add(id);
			}
		}
		allItems.sort(Comparator.comparing(Identifier::toString));
		updateFilter();

		int px = panelX();
		int py = panelY();

		TextFieldWidget field = new TextFieldWidget(this.textRenderer,
				px + 9, py + 4, 160, 12,
				Text.translatable("gui.simple-container-selector.config_table.search"));
		field.setDrawsBackground(false);
		field.setMaxLength(64);
		field.setPlaceholder(Text.translatable("gui.simple-container-selector.config_table.search"));
		field.setChangedListener(text -> {
			this.query = text == null ? "" : text;
			this.scrollRows = 0;
			updateFilter();
		});
		this.searchField = field;
		addDrawableChild(field);
		this.setFocused(field);

		IconButton closeButton = new IconButton(px + 175, py + 3,
				GuiTextures.DENY_USE, null,
				Text.translatable("gui.simple-container-selector.config_table.close"),
				this::close);
		addDrawableChild(closeButton);
	}

	@Override
	public void onDisplayed() {
		super.onDisplayed();
		this.scrollRows = clampScroll(this.scrollRows);
		if (this.searchField != null) {
			updateFilter();
		}
	}

	private void updateFilter() {
		String needle = this.query.trim().toLowerCase(Locale.ROOT);
		this.filteredItems.clear();
		for (Identifier id : this.allItems) {
			if (needle.isEmpty() || id.toString().toLowerCase(Locale.ROOT).contains(needle)) {
				this.filteredItems.add(id);
				continue;
			}
			Item item = Registries.ITEM.get(id);
			if (item != null && item.getName().getString().toLowerCase(Locale.ROOT).contains(needle)) {
				this.filteredItems.add(id);
			}
		}
		this.scrollRows = clampScroll(this.scrollRows);
	}

	private int clampScroll(int value) {
		return Math.max(0, Math.min(maxScrollRows(), value));
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		context.drawTexture(GuiTextures.CONFIG_TABLE, panelX(), panelY(), 0, 0,
				GuiTextures.CONFIG_TABLE_WIDTH, GuiTextures.CONFIG_TABLE_HEIGHT);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);

		int px = panelX();
		int py = panelY();
		SelectTag tag = SelectTags.get().getTag(this.tagId);
		if (tag == null) {
			context.drawCenteredTextWithShadow(this.textRenderer,
					Text.translatable("gui.simple-container-selector.config_table.tag_missing"),
					px + GuiTextures.CONFIG_TABLE_WIDTH / 2, py + 60, 0xFFFF5555);
			return;
		}
		this.scrollRows = clampScroll(this.scrollRows);

		@Nullable
		ItemStack hoveredStack = null;
		@Nullable
		Identifier hoveredItemId = null;

		// ---- 9×5 物品网格 ----
		int gridLeft = px + GRID_X;
		int gridTop = py + GRID_Y;
		context.enableScissor(px + 8, py + 17, px + 170, py + 107);
		for (int row = 0; row < GRID_ROWS; row++) {
			for (int col = 0; col < GRID_COLS; col++) {
				int index = (this.scrollRows + row) * GRID_COLS + col;
				if (index >= this.filteredItems.size()) {
					break;
				}
				Identifier itemId = this.filteredItems.get(index);
				Item item = Registries.ITEM.get(itemId);
				if (item == null) {
					continue;
				}
				ItemStack stack = new ItemStack(item);
				int sx = gridLeft + col * CELL;
				int sy = gridTop + row * CELL;
				boolean hovered = mouseX >= sx && mouseX < sx + ITEM_SIZE
						&& mouseY >= sy && mouseY < sy + ITEM_SIZE;
				if (hovered) {
					context.fill(sx, sy, sx + ITEM_SIZE, sy + ITEM_SIZE, 0x66FFFFFF);
				}
				context.drawItem(stack, sx, sy);
				if (tag.matches(itemId)) {
					context.fill(sx, sy, sx + ITEM_SIZE, sy + ITEM_SIZE, 0x5533CC33);
				}
				if (hovered) {
					hoveredStack = stack;
					hoveredItemId = itemId;
				}
			}
		}
		context.disableScissor();

		// ---- 底部快捷栏（hotbar）----
		if (this.client != null && this.client.player != null) {
			int hotbarLeft = px + HOTBAR_X;
			int hotbarTop = py + HOTBAR_Y;
			for (int col = 0; col < 9; col++) {
				ItemStack stack = this.client.player.getInventory().getStack(col);
				int sx = hotbarLeft + col * CELL;
				int sy = hotbarTop;
				boolean hovered = mouseX >= sx && mouseX < sx + ITEM_SIZE
						&& mouseY >= sy && mouseY < sy + ITEM_SIZE;
				if (stack.isEmpty()) {
					continue;
				}
				Identifier itemId = Registries.ITEM.getId(stack.getItem());
				if (hovered) {
					context.fill(sx, sy, sx + ITEM_SIZE, sy + ITEM_SIZE, 0x66FFFFFF);
				}
				context.drawItem(stack, sx, sy);
				if (tag.matches(itemId)) {
					context.fill(sx, sy, sx + ITEM_SIZE, sy + ITEM_SIZE, 0x5533CC33);
				}
				if (hovered) {
					hoveredStack = stack;
					hoveredItemId = itemId;
				}
			}
		}

		drawScrollbar(context, px, py);

		// ---- 工具提示 ----
		boolean handledTooltip = false;
		for (com.ggscale.client.gui.IconButton button : collectIconButtons()) {
			if (button.isHovered() && button.getTooltipText() != null) {
				button.drawTooltip(context, mouseX, mouseY);
				handledTooltip = true;
			}
		}
		if (!handledTooltip && hoveredStack != null && hoveredItemId != null) {
			List<Text> lines = new ArrayList<>();
			lines.add(hoveredStack.getName());
			boolean inTag = tag.matches(hoveredItemId);
			lines.add(Text.translatable(inTag
					? "gui.simple-container-selector.config_table.click_remove"
					: "gui.simple-container-selector.config_table.click_add"));
			context.drawTooltip(this.textRenderer, lines, mouseX, mouseY);
		}
	}

	private List<IconButton> collectIconButtons() {
		List<IconButton> result = new ArrayList<>();
		for (var child : this.children()) {
			if (child instanceof IconButton button) {
				result.add(button);
			}
		}
		return result;
	}

	private void drawScrollbar(DrawContext context, int px, int py) {
		int trackX = px + SCROLL_X;
		int trackY = py + SCROLL_Y;
		int maxScroll = maxScrollRows();
		int totalRows = (this.filteredItems.size() + GRID_COLS - 1) / GRID_COLS;
		int thumbHeight = totalRows <= GRID_ROWS
				? SCROLL_H
				: Math.max(MIN_THUMB_HEIGHT, SCROLL_H * GRID_ROWS / totalRows);
		int thumbY = trackY;
		if (maxScroll > 0) {
			thumbY = trackY + (int) Math.round((SCROLL_H - thumbHeight) * ((double) this.scrollRows / maxScroll));
		}
		context.fill(trackX, thumbY, trackX + SCROLL_W, thumbY + thumbHeight, 0xFFC6C6C6);
		context.fill(trackX, thumbY, trackX + SCROLL_W, thumbY + 1, 0xFFFFFFFF);
		context.fill(trackX, thumbY, trackX + 1, thumbY + thumbHeight, 0xFFFFFFFF);
		context.fill(trackX + SCROLL_W - 1, thumbY + 1, trackX + SCROLL_W, thumbY + thumbHeight, 0xFF555555);
		context.fill(trackX + 1, thumbY + thumbHeight - 1, trackX + SCROLL_W - 1, thumbY + thumbHeight, 0xFF555555);
	}

	// ---------------------------------------------------------------------
	// 交互
	// ---------------------------------------------------------------------

	private void toggleItem(Identifier itemId) {
		SelectTags tags = SelectTags.get();
		SelectTag tag = tags.getTag(this.tagId);
		if (tag == null || itemId == null) {
			return;
		}
		if (tag.matches(itemId)) {
			tags.removeItem(this.tagId, itemId);
		} else {
			tags.addItem(this.tagId, itemId);
		}
	}

	/** 鼠标所在网格槽位对应的物品 ID；不在网格/为空时返回 null。 */
	@Nullable
	private Identifier gridItemAt(double mouseX, double mouseY) {
		int gridLeft = panelX() + GRID_X;
		int gridTop = panelY() + GRID_Y;
		int relX = (int) Math.floor(mouseX - gridLeft);
		int relY = (int) Math.floor(mouseY - gridTop);
		if (relX < 0 || relY < 0 || relX >= GRID_COLS * CELL || relY >= GRID_ROWS * CELL) {
			return null;
		}
		int col = relX / CELL;
		int row = relY / CELL;
		int index = (this.scrollRows + row) * GRID_COLS + col;
		return index >= 0 && index < this.filteredItems.size() ? this.filteredItems.get(index) : null;
	}

	/** 鼠标所在快捷栏槽位（0..8）；不在快捷栏区域返回 -1。 */
	private int hotbarSlotAt(double mouseX, double mouseY) {
		int hotbarLeft = panelX() + HOTBAR_X;
		int hotbarTop = panelY() + HOTBAR_Y;
		int relX = (int) Math.floor(mouseX - hotbarLeft);
		int relY = (int) Math.floor(mouseY - hotbarTop);
		if (relX < 0 || relY < 0 || relX >= 9 * CELL || relY >= CELL) {
			return -1;
		}
		return relX / CELL;
	}

	private boolean isOverScrollbar(double mouseX, double mouseY) {
		int trackX = panelX() + SCROLL_X;
		int trackY = panelY() + SCROLL_Y;
		return mouseX >= trackX && mouseX < trackX + SCROLL_W
				&& mouseY >= trackY && mouseY < trackY + SCROLL_H;
	}

	private void updateScrollFromMouse(double mouseY) {
		int maxScroll = maxScrollRows();
		if (maxScroll <= 0) {
			this.scrollRows = 0;
			return;
		}
		int trackY = panelY() + SCROLL_Y;
		int totalRows = (this.filteredItems.size() + GRID_COLS - 1) / GRID_COLS;
		int thumbHeight = Math.max(MIN_THUMB_HEIGHT, SCROLL_H * GRID_ROWS / Math.max(totalRows, 1));
		double usable = Math.max(1, SCROLL_H - thumbHeight);
		double ratio = (mouseY - trackY - thumbHeight / 2.0) / usable;
		ratio = Math.max(0, Math.min(1, ratio));
		this.scrollRows = (int) Math.round(ratio * maxScroll);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (super.mouseClicked(mouseX, mouseY, button)) {
			return true;
		}
		if (button != 0 && button != 1) {
			return false;
		}
		if (isOverScrollbar(mouseX, mouseY)) {
			this.draggingScrollbar = true;
			updateScrollFromMouse(mouseY);
			return true;
		}
		Identifier gridItem = gridItemAt(mouseX, mouseY);
		if (gridItem != null) {
			toggleItem(gridItem);
			return true;
		}
		int hotbarSlot = hotbarSlotAt(mouseX, mouseY);
		if (hotbarSlot >= 0 && this.client != null && this.client.player != null) {
			ItemStack stack = this.client.player.getInventory().getStack(hotbarSlot);
			if (!stack.isEmpty()) {
				toggleItem(Registries.ITEM.getId(stack.getItem()));
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		int px = panelX();
		int py = panelY();
		if (mouseX >= px && mouseX < px + GuiTextures.CONFIG_TABLE_WIDTH
				&& mouseY >= py && mouseY < py + GuiTextures.CONFIG_TABLE_HEIGHT) {
			this.scrollRows = clampScroll(this.scrollRows - (int) Math.signum(verticalAmount));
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
