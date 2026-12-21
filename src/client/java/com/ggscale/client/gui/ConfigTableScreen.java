package com.ggscale.client.gui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.ggscale.containers.ContainerTarget;
import com.ggscale.selectTags.SelectTag;
import com.ggscale.selectTags.SelectTags;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 合体标签配置界面（使用新 {@code config_table.png}，512×256 画布中有效区 308×166）。
 *
 * <p>布局（相对合成图左上角）：</p>
 * <ul>
 *   <li>左栏 (0,0) 111×166：现有标签 name 列表（滚动条内区 x9..14/y18..157，列表视口 88×140，行高 14）；</li>
 *   <li>绿加号按钮 (114,6) 14×14；红减号按钮 (130,6) 14×14（均烘焙在纹理里）；</li>
 *   <li>右栏 (113,27) 195×136：
 *     <ul>
 *       <li>顶部命名框（面板内 8..169, 4..15）→ 编辑当前标签 name；</li>
 *       <li>主显示区 9×5（面板内起点 8,17；16×16 图标区）：显示当前标签包含的物品；</li>
 *       <li>底部 hotbar（面板内 8,111）：玩家物品栏；</li>
 *       <li>右滚动条轨道（面板内 x174..187, y17..128）：主显示区滚动。</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <p>加/减号行为取决于当前指示区域（activeArea）：</p>
 * <ul>
 *   <li>指示在左栏（点击了左栏标签/草稿行）：加号 = 以命名框文本新建标签（ID 由
 *       {@link SelectTags#setIdWhileInGame(String)} 生成）；减号 = 删除选中的标签；</li>
 *   <li>指示在右侧（点击了主显示区或 hotbar 物品）：加号 = 将选中物品加入当前标签（或草稿）；
 *       减号 = 将选中物品移出当前标签（或草稿）。</li>
 * </ul>
 *
 * <p>由容器界面的 {@code add_tags} 打开（正常编辑模式），或由 {@code set_the_current_as_tag}
 * 打开（草稿模式：预填当前容器内已有物品种类，输入名称后点加号创建新标签）。</p>
 */
public class ConfigTableScreen extends Screen {
	// ---- 左栏（标签列表，与旧 tags_display 同布局）----
	private static final int LEFT_LIST_X = 16;
	private static final int LEFT_LIST_Y = 18;
	private static final int LEFT_LIST_W = 88;
	private static final int LEFT_LIST_H = 140;
	private static final int LEFT_SCROLL_X = 9;
	private static final int LEFT_SCROLL_Y = 18;
	private static final int LEFT_SCROLL_W = 6;
	private static final int LEFT_SCROLL_H = 140;
	private static final int ROW_HEIGHT = 14;
	private static final int LEFT_MIN_THUMB = 16;

	// ---- 纹理中烘焙的按钮：加号、减号、CRLF（保存并应用/返回）----
	private static final int PLUS_X = 114;
	private static final int PLUS_Y = 6;
	private static final int MINUS_X = 130;
	private static final int MINUS_Y = 6;
	private static final int CRLF_X = 146;
	private static final int CRLF_Y = 6;
	private static final int BAKED_BUTTON_SIZE = 14;

	// ---- 右栏（原 config_table 布局）----
	private static final int RIGHT_X = 113;
	private static final int RIGHT_Y = 27;
	private static final int NAME_FIELD_X = 9;
	private static final int NAME_FIELD_Y = 4;
	private static final int NAME_FIELD_W = 160;
	private static final int NAME_FIELD_H = 12;
	private static final int GRID_COLS = 9;
	private static final int GRID_ROWS = 5;
	private static final int CELL = 18;
	private static final int ITEM_SIZE = 16;
	private static final int GRID_X = RIGHT_X + 9;
	private static final int GRID_Y = RIGHT_Y + 18;
	private static final int HOTBAR_X = RIGHT_X + 9;
	private static final int HOTBAR_Y = RIGHT_Y + 112;
	private static final int RIGHT_SCROLL_X = RIGHT_X + 175;
	private static final int RIGHT_SCROLL_Y = RIGHT_Y + 18;
	private static final int RIGHT_SCROLL_W = 12;
	private static final int RIGHT_SCROLL_H = 110;
	private static final int RIGHT_MIN_THUMB = 14;

	private enum Area {
		LEFT, RIGHT
	}

	private final Screen parent;
	private final ContainerTarget target;
	private final LinkedHashSet<Identifier> draftItems = new LinkedHashSet<>();
	@Nullable
	private final String draftName;

	private boolean draftMode;
	@Nullable
	private Identifier selectedTagId;
	@Nullable
	private Identifier selectedItemId;
	private Area activeArea = Area.LEFT;

	@Nullable
	private TextFieldWidget nameField;
	private boolean loadingName = false;

	private double leftScroll = 0;
	private int rightScrollRows = 0;
	private boolean draggingLeftScrollbar = false;
	private boolean draggingRightScrollbar = false;

	/** 正常模式：从容器界面的 add_tags 打开，编辑/选择已有标签。 */
	public ConfigTableScreen(Screen parent, ContainerTarget target) {
		this(parent, target, null, null);
	}

	/**
	 * @param draftItemIds 非 null 时进入草稿模式：预填这些物品作为待创建新标签的内容
	 *                     （由 set_the_current_as_tag 从当前容器导出）
	 */
	public ConfigTableScreen(Screen parent, ContainerTarget target, @Nullable Collection<Identifier> draftItemIds) {
		this(parent, target, draftItemIds, null);
	}

	/**
	 * @param draftItemIds 非 null 时进入草稿模式（见上）
	 * @param draftName 草稿模式的初始命名文本（由点击 set_the_current_as_tag 时从依附告示牌第二行读取）
	 */
	public ConfigTableScreen(Screen parent, ContainerTarget target,
			@Nullable Collection<Identifier> draftItemIds, @Nullable String draftName) {
		super(Text.translatable("gui.simple-container-selector.config_table.title"));
		this.parent = parent;
		this.target = target;
		this.draftName = draftName;
		if (draftItemIds != null) {
			this.draftMode = true;
			this.draftItems.addAll(draftItemIds);
			this.selectedTagId = null;
		} else {
			this.draftMode = false;
			Identifier current = target.getTagId();
			if (current != null && SelectTags.get().exists(current)) {
				this.selectedTagId = current;
			} else {
				for (SelectTag tag : SelectTags.get().getTags()) {
					this.selectedTagId = tag.getId();
					break;
				}
			}
		}
	}

	private int panelX() {
		return (this.width - GuiTextures.CONFIG_TABLE_WIDTH) / 2;
	}

	private int panelY() {
		return (this.height - GuiTextures.CONFIG_TABLE_HEIGHT) / 2;
	}

	@Override
	protected void init() {
		int px = panelX();
		int py = panelY();

		TextFieldWidget field = new TextFieldWidget(this.textRenderer,
				px + RIGHT_X + NAME_FIELD_X, py + RIGHT_Y + NAME_FIELD_Y,
				NAME_FIELD_W, NAME_FIELD_H,
				Text.translatable("gui.simple-container-selector.config_table.name_placeholder"));
		field.setDrawsBackground(false);
		field.setMaxLength(32);
		field.setPlaceholder(Text.translatable("gui.simple-container-selector.config_table.name_placeholder"));
		field.setChangedListener(this::onNameChanged);
		this.nameField = field;
		addDrawableChild(field);
		loadNameFieldFromSelection();
		this.setFocused(field);
	}

	@Override
	public void onDisplayed() {
		super.onDisplayed();
		if (this.selectedTagId != null && !SelectTags.get().exists(this.selectedTagId)) {
			this.selectedTagId = null;
		}
		this.leftScroll = clampLeftScroll(this.leftScroll);
		this.rightScrollRows = clampRightScroll(this.rightScrollRows);
	}

	// ---------------------------------------------------------------------
	// 数据辅助
	// ---------------------------------------------------------------------

	private List<SelectTag> getTags() {
		return new ArrayList<>(SelectTags.get().getTags());
	}

	@Nullable
	private SelectTag currentTag() {
		return this.selectedTagId == null ? null : SelectTags.get().getTag(this.selectedTagId);
	}

	/** 右栏主显示区应展示的物品列表（草稿 或 当前选中标签的物品）。 */
	private List<Identifier> getDisplayItems() {
		if (this.draftMode) {
			return new ArrayList<>(this.draftItems);
		}
		SelectTag tag = currentTag();
		return tag == null ? List.of() : new ArrayList<>(tag.getItems());
	}

	/** 当前标签/草稿是否包含某物品。 */
	private boolean isMember(Identifier itemId) {
		if (itemId == null) {
			return false;
		}
		if (this.draftMode) {
			return this.draftItems.contains(itemId);
		}
		SelectTag tag = currentTag();
		return tag != null && tag.matches(itemId);
	}

	private int leftRowCount() {
		return getTags().size() + (this.draftMode ? 1 : 0);
	}

	private int maxLeftScroll() {
		return Math.max(0, leftRowCount() * ROW_HEIGHT - LEFT_LIST_H);
	}

	private double clampLeftScroll(double value) {
		return Math.max(0, Math.min(maxLeftScroll(), value));
	}

	private int rightMaxScrollRows() {
		int count = getDisplayItems().size();
		int totalRows = (count + GRID_COLS - 1) / GRID_COLS;
		return Math.max(0, totalRows - GRID_ROWS);
	}

	private int clampRightScroll(int value) {
		return Math.max(0, Math.min(rightMaxScrollRows(), value));
	}

	// ---------------------------------------------------------------------
	// 命名框
	// ---------------------------------------------------------------------

	private void loadNameFieldFromSelection() {
		if (this.nameField == null) {
			return;
		}
		this.loadingName = true;
		try {
			if (this.draftMode) {
				this.nameField.setText(this.draftName == null ? "" : this.draftName);
			} else if (this.selectedTagId == null) {
				this.nameField.setText("");
			} else {
				SelectTag tag = currentTag();
				this.nameField.setText(tag == null ? "" : tag.getName().getString());
			}
		} finally {
			this.loadingName = false;
		}
	}

	private void onNameChanged(String text) {
		if (this.loadingName || this.draftMode || this.selectedTagId == null) {
			return;
		}
		String trimmed = text == null ? "" : text.trim();
		if (trimmed.isEmpty()) {
			return;
		}
		SelectTag tag = currentTag();
		if (tag != null && !trimmed.equals(tag.getName().getString())) {
			SelectTags.get().rename(this.selectedTagId, Text.literal(trimmed));
		}
	}

	// ---------------------------------------------------------------------
	// 渲染
	// ---------------------------------------------------------------------

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		context.drawTexture(RenderLayer::getGuiTextured, GuiTextures.CONFIG_TABLE, panelX(), panelY(),
				GuiTextures.CONFIG_TABLE_SHEET_U, GuiTextures.CONFIG_TABLE_SHEET_V,
				GuiTextures.CONFIG_TABLE_WIDTH, GuiTextures.CONFIG_TABLE_HEIGHT,
				GuiTextures.CONFIG_TABLE_WIDTH, GuiTextures.CONFIG_TABLE_HEIGHT,
				GuiTextures.CONFIG_TABLE_TEXTURE_WIDTH, GuiTextures.CONFIG_TABLE_TEXTURE_HEIGHT);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);

		int px = panelX();
		int py = panelY();
		this.leftScroll = clampLeftScroll(this.leftScroll);
		this.rightScrollRows = clampRightScroll(this.rightScrollRows);

		renderLeftList(context, px, py, mouseX, mouseY);
		drawLeftScrollbar(context, px, py);

		renderRightDisplay(context, px, py, mouseX, mouseY);
		renderHotbar(context, px, py, mouseX, mouseY);
		drawRightScrollbar(context, px, py);

		renderBakedButtonHover(context, px, py, mouseX, mouseY);
		renderTooltips(context, px, py, mouseX, mouseY);
	}

	private void renderLeftList(DrawContext context, int px, int py, int mouseX, int mouseY) {
		int listX = px + LEFT_LIST_X;
		int listY = py + LEFT_LIST_Y;
		List<SelectTag> tags = getTags();
		int draftOffset = this.draftMode ? 1 : 0;
		int rowCount = tags.size() + draftOffset;

		if (rowCount == 0) {
			context.drawCenteredTextWithShadow(this.textRenderer,
					Text.translatable("gui.simple-container-selector.config_table.no_tags"),
					listX + LEFT_LIST_W / 2, listY + LEFT_LIST_H / 2 - 4, 0xFFFFFFFF);
			return;
		}

		Identifier currentTagId = this.target.getTagId();
		context.enableScissor(listX, listY, listX + LEFT_LIST_W, listY + LEFT_LIST_H);
		for (int row = 0; row < rowCount; row++) {
			int rowY = listY + row * ROW_HEIGHT - (int) this.leftScroll;
			if (rowY + ROW_HEIGHT <= listY || rowY >= listY + LEFT_LIST_H) {
				continue;
			}
			boolean hovered = mouseX >= listX && mouseX < listX + LEFT_LIST_W
					&& mouseY >= rowY && mouseY < rowY + ROW_HEIGHT
					&& mouseY >= listY && mouseY < listY + LEFT_LIST_H;

			if (draftOffset == 1 && row == 0) {
				// 草稿行（待创建的新标签）
				boolean active = this.activeArea == Area.LEFT;
				if (active) {
					context.fill(listX, rowY, listX + LEFT_LIST_W, rowY + ROW_HEIGHT, 0x6688A0FF);
				} else if (hovered) {
					context.fill(listX, rowY, listX + LEFT_LIST_W, rowY + ROW_HEIGHT, 0x55FFFFFF);
				}
				String raw = this.nameField == null ? "" : this.nameField.getText().trim();
				Text label = raw.isEmpty()
						? Text.translatable("gui.simple-container-selector.config_table.draft_tag")
						: Text.literal(raw);
				context.drawTextWithShadow(this.textRenderer, label, listX + 3, rowY + 3, 0xFFFFF060);
				continue;
			}

			SelectTag tag = tags.get(row - draftOffset);
			boolean selected = tag.getId().equals(this.selectedTagId);
			boolean isCurrent = tag.getId().equals(currentTagId);
			if (selected) {
				context.fill(listX, rowY, listX + LEFT_LIST_W, rowY + ROW_HEIGHT,
						this.activeArea == Area.LEFT ? 0x6688A0FF : 0x4466AAFF);
			} else if (isCurrent) {
				context.fill(listX, rowY, listX + LEFT_LIST_W, rowY + ROW_HEIGHT, 0x5544CC55);
			} else if (hovered) {
				context.fill(listX, rowY, listX + LEFT_LIST_W, rowY + ROW_HEIGHT, 0x55FFFFFF);
			}
			int color = selected ? 0xFFFFF060 : 0xFFFFFFFF;
			context.drawTextWithShadow(this.textRenderer, tag.getName(), listX + 3, rowY + 3, color);
		}
		context.disableScissor();
	}

	private void renderRightDisplay(DrawContext context, int px, int py, int mouseX, int mouseY) {
		List<Identifier> items = getDisplayItems();
		int gridLeft = px + GRID_X;
		int gridTop = py + GRID_Y;

		if (items.isEmpty()) {
			Text hint;
			if (!this.draftMode && this.selectedTagId == null) {
				hint = Text.translatable("gui.simple-container-selector.config_table.select_or_create_tag");
			} else {
				hint = Text.translatable("gui.simple-container-selector.config_table.empty_tag_hint");
			}
			context.drawCenteredTextWithShadow(this.textRenderer, hint,
					px + RIGHT_X + 89, py + RIGHT_Y + 58, 0xFF404040);
			return;
		}

		context.enableScissor(px + RIGHT_X + 8, py + RIGHT_Y + 17,
				px + RIGHT_X + 170, py + RIGHT_Y + 107);
		for (int row = 0; row < GRID_ROWS; row++) {
			for (int col = 0; col < GRID_COLS; col++) {
				int index = (this.rightScrollRows + row) * GRID_COLS + col;
				if (index >= items.size()) {
					break;
				}
				Identifier itemId = items.get(index);
				Item item = Registries.ITEM.get(itemId);
				if (item == null) {
					continue;
				}
				int sx = gridLeft + col * CELL;
				int sy = gridTop + row * CELL;
				boolean hovered = mouseX >= sx && mouseX < sx + ITEM_SIZE
						&& mouseY >= sy && mouseY < sy + ITEM_SIZE;
				boolean selected = this.activeArea == Area.RIGHT && itemId.equals(this.selectedItemId);
				drawItemSlot(context, new ItemStack(item), sx, sy, hovered, selected, true);
			}
		}
		context.disableScissor();
	}

	private void renderHotbar(DrawContext context, int px, int py, int mouseX, int mouseY) {
		if (this.client == null || this.client.player == null) {
			return;
		}
		int hotbarLeft = px + HOTBAR_X;
		int hotbarTop = py + HOTBAR_Y;
		for (int col = 0; col < 9; col++) {
			ItemStack stack = this.client.player.getInventory().getStack(col);
			if (stack.isEmpty()) {
				continue;
			}
			Identifier itemId = Registries.ITEM.getId(stack.getItem());
			int sx = hotbarLeft + col * CELL;
			int sy = hotbarTop;
			boolean hovered = mouseX >= sx && mouseX < sx + ITEM_SIZE
					&& mouseY >= sy && mouseY < sy + ITEM_SIZE;
			boolean selected = this.activeArea == Area.RIGHT && itemId != null && itemId.equals(this.selectedItemId);
			drawItemSlot(context, stack, sx, sy, hovered, selected, isMember(itemId));
		}
	}

	/** 绘制单个槽位：悬停/选中/已加入标记 + 物品图标。 */
	private void drawItemSlot(DrawContext context, ItemStack stack, int sx, int sy,
			boolean hovered, boolean selected, boolean member) {
		if (hovered) {
			context.fill(sx, sy, sx + ITEM_SIZE, sy + ITEM_SIZE, 0x66FFFFFF);
		}
		context.drawItem(stack, sx, sy);
		if (member) {
			context.fill(sx, sy, sx + ITEM_SIZE, sy + ITEM_SIZE, 0x5533CC33);
		}
		if (selected) {
			context.drawBorder(sx - 1, sy - 1, ITEM_SIZE + 2, ITEM_SIZE + 2, 0xFFFFD700);
		}
	}

	private void renderBakedButtonHover(DrawContext context, int px, int py, int mouseX, int mouseY) {
		if (isOverPlus(mouseX, mouseY)) {
			context.fill(px + PLUS_X, py + PLUS_Y,
					px + PLUS_X + BAKED_BUTTON_SIZE, py + PLUS_Y + BAKED_BUTTON_SIZE, 0x55FFFFFF);
		}
		if (isOverMinus(mouseX, mouseY)) {
			context.fill(px + MINUS_X, py + MINUS_Y,
					px + MINUS_X + BAKED_BUTTON_SIZE, py + MINUS_Y + BAKED_BUTTON_SIZE, 0x55FFFFFF);
		}
		if (isOverCrlf(mouseX, mouseY)) {
			context.fill(px + CRLF_X, py + CRLF_Y,
					px + CRLF_X + BAKED_BUTTON_SIZE, py + CRLF_Y + BAKED_BUTTON_SIZE, 0x55FFFFFF);
		}
	}

	private void drawLeftScrollbar(DrawContext context, int px, int py) {
		int trackX = px + LEFT_SCROLL_X;
		int trackY = py + LEFT_SCROLL_Y;
		int contentHeight = leftRowCount() * ROW_HEIGHT;
		int maxScroll = Math.max(0, contentHeight - LEFT_LIST_H);
		int thumbHeight = contentHeight <= LEFT_LIST_H
				? LEFT_SCROLL_H
				: Math.max(LEFT_MIN_THUMB, LEFT_SCROLL_H * LEFT_LIST_H / contentHeight);
		int thumbY = trackY;
		if (maxScroll > 0) {
			thumbY = trackY + (int) Math.round((LEFT_SCROLL_H - thumbHeight) * (this.leftScroll / maxScroll));
		}
		drawBevelThumb(context, trackX, thumbY, LEFT_SCROLL_W, thumbHeight);
	}

	private void drawRightScrollbar(DrawContext context, int px, int py) {
		int trackX = px + RIGHT_SCROLL_X;
		int trackY = py + RIGHT_SCROLL_Y;
		int totalRows = (getDisplayItems().size() + GRID_COLS - 1) / GRID_COLS;
		int maxScroll = rightMaxScrollRows();
		int thumbHeight = totalRows <= GRID_ROWS
				? RIGHT_SCROLL_H
				: Math.max(RIGHT_MIN_THUMB, RIGHT_SCROLL_H * GRID_ROWS / totalRows);
		int thumbY = trackY;
		if (maxScroll > 0) {
			thumbY = trackY + (int) Math.round((RIGHT_SCROLL_H - thumbHeight) * ((double) this.rightScrollRows / maxScroll));
		}
		drawBevelThumb(context, trackX, thumbY, RIGHT_SCROLL_W, thumbHeight);
	}

	private void drawBevelThumb(DrawContext context, int x, int y, int w, int h) {
		context.fill(x, y, x + w, y + h, 0xFFC6C6C6);
		context.fill(x, y, x + w, y + 1, 0xFFFFFFFF);
		context.fill(x, y, x + 1, y + h, 0xFFFFFFFF);
		context.fill(x + w - 1, y + 1, x + w, y + h, 0xFF555555);
		context.fill(x + 1, y + h - 1, x + w - 1, y + h, 0xFF555555);
	}

	private void renderTooltips(DrawContext context, int px, int py, int mouseX, int mouseY) {
		// 加/减号提示
		if (isOverPlus(mouseX, mouseY)) {
			Text tip = this.activeArea == Area.LEFT
					? (this.draftMode
							? Text.translatable("gui.simple-container-selector.config_table.plus.create_draft")
							: Text.translatable("gui.simple-container-selector.config_table.plus.create_tag"))
					: Text.translatable("gui.simple-container-selector.config_table.plus.add_item");
			context.drawTooltip(this.textRenderer, tip, mouseX, mouseY);
			return;
		}
		if (isOverMinus(mouseX, mouseY)) {
			Text tip = this.activeArea == Area.LEFT
					? Text.translatable("gui.simple-container-selector.config_table.minus.delete_tag")
					: Text.translatable("gui.simple-container-selector.config_table.minus.remove_item");
			context.drawTooltip(this.textRenderer, tip, mouseX, mouseY);
			return;
		}
		if (isOverCrlf(mouseX, mouseY)) {
			context.drawTooltip(this.textRenderer,
					Text.translatable("gui.simple-container-selector.config_table.crlf.tooltip"),
					mouseX, mouseY);
			return;
		}
		// 右栏物品提示
		Identifier displayItem = displayItemAt(mouseX, mouseY);
		if (displayItem != null) {
			Item item = Registries.ITEM.get(displayItem);
			if (item != null) {
				List<Text> lines = new ArrayList<>();
				lines.add(new ItemStack(item).getName());
				lines.add(Text.translatable("gui.simple-container-selector.config_table.tip.select_existing"));
				context.drawTooltip(this.textRenderer, lines, mouseX, mouseY);
				return;
			}
		}
		int hotbarSlot = hotbarSlotAt(mouseX, mouseY);
		if (hotbarSlot >= 0 && this.client != null && this.client.player != null) {
			ItemStack stack = this.client.player.getInventory().getStack(hotbarSlot);
			if (!stack.isEmpty()) {
				Identifier itemId = Registries.ITEM.getId(stack.getItem());
				List<Text> lines = new ArrayList<>();
				lines.add(stack.getName());
				lines.add(Text.translatable(isMember(itemId)
						? "gui.simple-container-selector.config_table.tip.select_existing"
						: "gui.simple-container-selector.config_table.tip.select_hotbar"));
				context.drawTooltip(this.textRenderer, lines, mouseX, mouseY);
				return;
			}
		}
		// 左栏行提示
		int row = leftRowAt(mouseX, mouseY);
		if (row >= 0) {
			if (this.draftMode && row == 0) {
				context.drawTooltip(this.textRenderer,
						Text.translatable("gui.simple-container-selector.config_table.tip.draft_row"),
						mouseX, mouseY);
				return;
			}
			List<SelectTag> tags = getTags();
			int tagIndex = row - (this.draftMode ? 1 : 0);
			if (tagIndex >= 0 && tagIndex < tags.size()) {
				SelectTag tag = tags.get(tagIndex);
				context.drawTooltip(this.textRenderer, List.of(
						tag.getName(),
						Text.translatable("gui.simple-container-selector.config_table.row_items", tag.getItems().size()),
						Text.translatable("gui.simple-container-selector.config_table.row_hint")),
						mouseX, mouseY);
			}
		}
	}

	// ---------------------------------------------------------------------
	// 命中检测
	// ---------------------------------------------------------------------

	private boolean isOverPlus(double mouseX, double mouseY) {
		int x = panelX() + PLUS_X;
		int y = panelY() + PLUS_Y;
		return mouseX >= x && mouseX < x + BAKED_BUTTON_SIZE && mouseY >= y && mouseY < y + BAKED_BUTTON_SIZE;
	}

	private boolean isOverMinus(double mouseX, double mouseY) {
		int x = panelX() + MINUS_X;
		int y = panelY() + MINUS_Y;
		return mouseX >= x && mouseX < x + BAKED_BUTTON_SIZE && mouseY >= y && mouseY < y + BAKED_BUTTON_SIZE;
	}

	private boolean isOverCrlf(double mouseX, double mouseY) {
		int x = panelX() + CRLF_X;
		int y = panelY() + CRLF_Y;
		return mouseX >= x && mouseX < x + BAKED_BUTTON_SIZE && mouseY >= y && mouseY < y + BAKED_BUTTON_SIZE;
	}

	/** 左栏列表行（含草稿行）命中；不在视口返回 -1。 */
	private int leftRowAt(double mouseX, double mouseY) {
		int listX = panelX() + LEFT_LIST_X;
		int listY = panelY() + LEFT_LIST_Y;
		if (mouseX < listX || mouseX >= listX + LEFT_LIST_W || mouseY < listY || mouseY >= listY + LEFT_LIST_H) {
			return -1;
		}
		int row = (int) ((mouseY - listY + this.leftScroll) / ROW_HEIGHT);
		return row >= 0 && row < leftRowCount() ? row : -1;
	}

	private boolean isOverLeftScrollbar(double mouseX, double mouseY) {
		int x = panelX() + LEFT_SCROLL_X;
		int y = panelY() + LEFT_SCROLL_Y;
		return mouseX >= x && mouseX < x + LEFT_SCROLL_W && mouseY >= y && mouseY < y + LEFT_SCROLL_H;
	}

	private boolean isOverRightScrollbar(double mouseX, double mouseY) {
		int x = panelX() + RIGHT_SCROLL_X;
		int y = panelY() + RIGHT_SCROLL_Y;
		return mouseX >= x && mouseX < x + RIGHT_SCROLL_W && mouseY >= y && mouseY < y + RIGHT_SCROLL_H;
	}

	/** 右栏主显示区中鼠标所在槽位的物品 ID；无/越界返回 null。 */
	@Nullable
	private Identifier displayItemAt(double mouseX, double mouseY) {
		int gridLeft = panelX() + GRID_X;
		int gridTop = panelY() + GRID_Y;
		int relX = (int) Math.floor(mouseX - gridLeft);
		int relY = (int) Math.floor(mouseY - gridTop);
		if (relX < 0 || relY < 0 || relX >= GRID_COLS * CELL || relY >= GRID_ROWS * CELL) {
			return null;
		}
		int col = relX / CELL;
		int row = relY / CELL;
		int index = (this.rightScrollRows + row) * GRID_COLS + col;
		List<Identifier> items = getDisplayItems();
		return index >= 0 && index < items.size() ? items.get(index) : null;
	}

	/** 底部 hotbar 槽位下标 0..8；不在区域返回 -1。 */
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

	// ---------------------------------------------------------------------
	// 滚动条拖动
	// ---------------------------------------------------------------------

	private void updateLeftScrollFromMouse(double mouseY) {
		int maxScroll = maxLeftScroll();
		if (maxScroll <= 0) {
			this.leftScroll = 0;
			return;
		}
		int trackY = panelY() + LEFT_SCROLL_Y;
		int contentHeight = leftRowCount() * ROW_HEIGHT;
		int thumbHeight = Math.max(LEFT_MIN_THUMB, LEFT_SCROLL_H * LEFT_LIST_H / Math.max(contentHeight, 1));
		double usable = Math.max(1, LEFT_SCROLL_H - thumbHeight);
		double ratio = (mouseY - trackY - thumbHeight / 2.0) / usable;
		ratio = Math.max(0, Math.min(1, ratio));
		this.leftScroll = ratio * maxScroll;
	}

	private void updateRightScrollFromMouse(double mouseY) {
		int maxScroll = rightMaxScrollRows();
		if (maxScroll <= 0) {
			this.rightScrollRows = 0;
			return;
		}
		int trackY = panelY() + RIGHT_SCROLL_Y;
		int totalRows = (getDisplayItems().size() + GRID_COLS - 1) / GRID_COLS;
		int thumbHeight = Math.max(RIGHT_MIN_THUMB, RIGHT_SCROLL_H * GRID_ROWS / Math.max(totalRows, 1));
		double usable = Math.max(1, RIGHT_SCROLL_H - thumbHeight);
		double ratio = (mouseY - trackY - thumbHeight / 2.0) / usable;
		ratio = Math.max(0, Math.min(1, ratio));
		this.rightScrollRows = (int) Math.round(ratio * maxScroll);
	}

	// ---------------------------------------------------------------------
	// 操作逻辑
	// ---------------------------------------------------------------------

	private void showMessage(String key, Object... args) {
		if (this.client != null && this.client.player != null) {
			this.client.player.sendMessage(Text.translatable(key, args), true);
		}
	}

	/** 以命名框文本新建标签（草稿模式下同时写入草稿物品）；成功返回新标签 ID，失败返回 null。 */
	@Nullable
	private Identifier createNewTagFromName() {
		String name = this.nameField == null ? "" : this.nameField.getText().trim();
		if (name.isEmpty()) {
			showMessage("message.simple-container-selector.name_required");
			return null;
		}
		SelectTags tags = SelectTags.get();
		Identifier newId = SelectTags.setIdWhileInGame(name);
		if (!tags.create(newId, Text.literal(name))) {
			showMessage("message.simple-container-selector.create_failed");
			return null;
		}
		if (this.draftMode) {
			if (!this.draftItems.isEmpty()) {
				tags.setItems(newId, new ArrayList<>(this.draftItems));
			}
			this.draftMode = false;
			this.draftItems.clear();
		}
		this.selectedTagId = newId;
		this.selectedItemId = null;
		this.activeArea = Area.LEFT;
		this.rightScrollRows = 0;
		showMessage("message.simple-container-selector.tag_created", Text.literal(name));
		return newId;
	}

	/**
	 * CRLF 按钮：保存当前配置好的标签、将标签分配给当前容器并自动写回配置，然后返回容器界面。
	 *
	 * <ul>
	 *   <li>草稿模式：要求命名框非空，先创建新标签（含草稿物品）再应用；</li>
	 *   <li>未选中已有标签：若命名框非空则新建标签后应用，否则提示先选择/新建；</li>
	 *   <li>正常模式：确保命名框文本作为最终名称写回，然后应用选中标签。</li>
	 * </ul>
	 */
	private void confirmAndApply() {
		String name = this.nameField == null ? "" : this.nameField.getText().trim();
		Identifier tagToApply;
		if (this.draftMode) {
			if (name.isEmpty()) {
				showMessage("message.simple-container-selector.name_required");
				return;
			}
			tagToApply = createNewTagFromName();
			if (tagToApply == null) {
				return;
			}
		} else if (this.selectedTagId == null || !SelectTags.get().exists(this.selectedTagId)) {
			if (name.isEmpty()) {
				showMessage("message.simple-container-selector.select_tag_first");
				return;
			}
			tagToApply = createNewTagFromName();
			if (tagToApply == null) {
				return;
			}
		} else {
			if (!name.isEmpty()) {
				SelectTag tag = SelectTags.get().getTag(this.selectedTagId);
				if (tag != null && !name.equals(tag.getName().getString())) {
					SelectTags.get().rename(this.selectedTagId, Text.literal(name));
				}
			}
			tagToApply = this.selectedTagId;
		}

		// 显式落盘：保存全部标签配置
		SelectTags.get().saveNow();
		// 为当前容器实体分配该标签（附件持久化+同步）
		if (this.target.setTagId(tagToApply)) {
			SelectTag applied = SelectTags.get().getTag(tagToApply);
			if (applied != null) {
				showMessage("message.simple-container-selector.tag_applied", applied.getName());
			}
		}
		// 回到容器 GUI 界面
		close();
	}

	/** 删除左栏选中的标签（草稿不可删除）。 */
	private void deleteSelectedTag() {
		if (this.draftMode) {
			showMessage("message.simple-container-selector.draft_not_deletable");
			return;
		}
		if (this.selectedTagId == null) {
			showMessage("message.simple-container-selector.no_tag_selected");
			return;
		}
		Identifier deleting = this.selectedTagId;
		SelectTag tag = SelectTags.get().getTag(deleting);
		Text deletedName = tag == null ? Text.literal(deleting.toString()) : tag.getName();
		if (!SelectTags.get().delete(deleting)) {
			return;
		}
		Identifier current = this.target.getTagId();
		if (deleting.equals(current)) {
			this.target.clearTag();
		}
		this.selectedTagId = null;
		this.selectedItemId = null;
		for (SelectTag remaining : SelectTags.get().getTags()) {
			this.selectedTagId = remaining.getId();
			break;
		}
		this.rightScrollRows = 0;
		loadNameFieldFromSelection();
		showMessage("message.simple-container-selector.tag_deleted", deletedName);
	}

	/** 右栏指示下：把选中的物品加入当前标签/草稿。 */
	private void addSelectedItem() {
		if (this.selectedItemId == null) {
			showMessage("message.simple-container-selector.select_item_first");
			return;
		}
		if (this.draftMode) {
			if (this.draftItems.add(this.selectedItemId)) {
				showMessage("message.simple-container-selector.item_added");
			} else {
				showMessage("message.simple-container-selector.item_already_in_tag");
			}
			return;
		}
		if (this.selectedTagId == null || !SelectTags.get().exists(this.selectedTagId)) {
			showMessage("message.simple-container-selector.select_tag_first");
			return;
		}
		if (SelectTags.get().addItem(this.selectedTagId, this.selectedItemId)) {
			showMessage("message.simple-container-selector.item_added");
		} else {
			showMessage("message.simple-container-selector.item_already_in_tag");
		}
	}

	/** 右栏指示下：把选中的物品从当前标签/草稿移除。 */
	private void removeSelectedItem() {
		if (this.selectedItemId == null) {
			showMessage("message.simple-container-selector.select_item_first");
			return;
		}
		if (this.draftMode) {
			if (this.draftItems.remove(this.selectedItemId)) {
				showMessage("message.simple-container-selector.item_removed");
			} else {
				showMessage("message.simple-container-selector.item_not_in_tag");
			}
			return;
		}
		if (this.selectedTagId == null || !SelectTags.get().exists(this.selectedTagId)) {
			showMessage("message.simple-container-selector.select_tag_first");
			return;
		}
		if (SelectTags.get().removeItem(this.selectedTagId, this.selectedItemId)) {
			showMessage("message.simple-container-selector.item_removed");
		} else {
			showMessage("message.simple-container-selector.item_not_in_tag");
		}
	}

	/** 点击左栏标签：仅选中该标签用于编辑/查看（绑定当前容器需点击 CRLF 确认），退出草稿模式。 */
	private void selectTagFromList(Identifier tagId) {
		this.draftMode = false;
		this.draftItems.clear();
		this.selectedTagId = tagId;
		this.selectedItemId = null;
		this.activeArea = Area.LEFT;
		this.rightScrollRows = 0;
		loadNameFieldFromSelection();
	}

	private void selectItem(Identifier itemId) {
		this.selectedItemId = itemId;
		this.activeArea = Area.RIGHT;
	}

	// ---------------------------------------------------------------------
	// 鼠标事件
	// ---------------------------------------------------------------------

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (super.mouseClicked(mouseX, mouseY, button)) {
			return true;
		}
		if (button != 0) {
			return false;
		}
		if (isOverPlus(mouseX, mouseY)) {
			if (this.activeArea == Area.LEFT) {
				createNewTagFromName();
			} else {
				addSelectedItem();
			}
			return true;
		}
		if (isOverMinus(mouseX, mouseY)) {
			if (this.activeArea == Area.LEFT) {
				deleteSelectedTag();
			} else {
				removeSelectedItem();
			}
			return true;
		}
		if (isOverCrlf(mouseX, mouseY)) {
			confirmAndApply();
			return true;
		}
		if (isOverLeftScrollbar(mouseX, mouseY)) {
			this.draggingLeftScrollbar = true;
			updateLeftScrollFromMouse(mouseY);
			return true;
		}
		int row = leftRowAt(mouseX, mouseY);
		if (row >= 0) {
			if (this.draftMode && row == 0) {
				this.activeArea = Area.LEFT;
				return true;
			}
			List<SelectTag> tags = getTags();
			int tagIndex = row - (this.draftMode ? 1 : 0);
			if (tagIndex >= 0 && tagIndex < tags.size()) {
				selectTagFromList(tags.get(tagIndex).getId());
				return true;
			}
			return true;
		}
		if (isOverRightScrollbar(mouseX, mouseY)) {
			this.draggingRightScrollbar = true;
			updateRightScrollFromMouse(mouseY);
			return true;
		}
		Identifier displayItem = displayItemAt(mouseX, mouseY);
		if (displayItem != null) {
			selectItem(displayItem);
			return true;
		}
		int hotbarSlot = hotbarSlotAt(mouseX, mouseY);
		if (hotbarSlot >= 0 && this.client != null && this.client.player != null) {
			ItemStack stack = this.client.player.getInventory().getStack(hotbarSlot);
			if (!stack.isEmpty()) {
				Identifier itemId = Registries.ITEM.getId(stack.getItem());
				if (itemId != null) {
					selectItem(itemId);
					return true;
				}
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		int px = panelX();
		int py = panelY();
		int listX = px + LEFT_LIST_X;
		int listY = py + LEFT_LIST_Y;
		if (mouseX >= listX && mouseX < listX + LEFT_LIST_W
				&& mouseY >= listY && mouseY < listY + LEFT_LIST_H) {
			this.leftScroll = clampLeftScroll(this.leftScroll - verticalAmount * ROW_HEIGHT);
			return true;
		}
		int gridX = px + GRID_X;
		int gridY = py + GRID_Y;
		boolean overDisplay = mouseX >= gridX && mouseX < gridX + GRID_COLS * CELL
				&& mouseY >= gridY && mouseY < gridY + GRID_ROWS * CELL;
		boolean overHotbar = hotbarSlotAt(mouseX, mouseY) >= 0;
		if (overDisplay || overHotbar) {
			this.rightScrollRows = clampRightScroll(this.rightScrollRows - (int) Math.signum(verticalAmount));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (this.draggingLeftScrollbar) {
			updateLeftScrollFromMouse(mouseY);
			return true;
		}
		if (this.draggingRightScrollbar) {
			updateRightScrollFromMouse(mouseY);
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (this.draggingLeftScrollbar || this.draggingRightScrollbar) {
			this.draggingLeftScrollbar = false;
			this.draggingRightScrollbar = false;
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
