package com.ggscale.selectTags;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 分类标签管理器：维护全部 {@link SelectTag}，并提供创建/删除/改名/增删物品的 CRUD 接口。
 *
 * <p>标签数据属于<b>游戏级配置</b>（跨存档/跨服务器共享，不应只存在某个世界存档里），
 * 存储位置为存档之外（后续实现，例如 {@code config/simple-container-selector/select_tags.json}）。
 * 当前 {@link #load()} / {@link #save()} 先留空，仅维持运行期内存数据。</p>
 *
 * <p>标签的 key 是带命名空间的 {@link Identifier}（例如 {@code simple-container-selector:building_blocks}），
 * 容器数据只存这个 ID；物品集合是物品注册名（例如 {@code minecraft:stone}）。</p>
 */
public class SelectTags {
	private static final SelectTags INSTANCE = new SelectTags();

	private final Map<Identifier, SelectTag> tags = new LinkedHashMap<>();

	private SelectTags() {
	}

	/** 取得全局唯一的标签表实例。 */
	public static SelectTags get() {
		return INSTANCE;
	}

	// ---------------------------------------------------------------------
	// 全局配置持久化（存档外）—— 先留空，后续实现
	// ---------------------------------------------------------------------

	/** 从游戏级配置文件加载标签表。TODO：后续实现。 */
	public static void load() {
		// 留空
	}

	/** 标签表变更后写回游戏级配置文件。TODO：后续实现。 */
	private void save() {
		// 留空
	}

	// ---------------------------------------------------------------------
	// CRUD（name 使用 Text，以便直接显示 / 承载样式与本地化，也便于接收 GUI 输入框的文本）
	// ---------------------------------------------------------------------

	/** 创建标签；ID 已存在或名称为空时返回 false。 */
	public boolean create(Identifier id, Text name) {
		if (id == null || name == null || name.getString().isBlank() || tags.containsKey(id)) {
			return false;
		}
		tags.put(id, new SelectTag(id, name));
		save();
		return true;
	}

	/** 删除标签；不存在时返回 false。 */
	public boolean delete(Identifier id) {
		if (id == null || tags.remove(id) == null) {
			return false;
		}
		save();
		return true;
	}

	/** 修改标签显示名称；标签不存在或名称为空时返回 false。 */
	public boolean rename(Identifier id, Text newName) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || newName == null || newName.getString().isBlank()) {
			return false;
		}
		tag.setName(newName);
		save();
		return true;
	}

	/** 向标签添加一个允许存放的物品 ID；标签不存在、物品未注册或已包含时返回 false。 */
	public boolean addItem(Identifier id, Identifier itemId) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || itemId == null || !Registries.ITEM.containsId(itemId)) {
			return false;
		}
		if (!tag.addItem(itemId)) {
			return false;
		}
		save();
		return true;
	}

	/** 从标签移除一个物品 ID；标签不存在或未包含时返回 false。 */
	public boolean removeItem(Identifier id, Identifier itemId) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || itemId == null || !tag.removeItem(itemId)) {
			return false;
		}
		save();
		return true;
	}

	/** 清空标签下的所有物品；标签不存在或本来就为空时返回 false。 */
	public boolean clearItems(Identifier id) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || !tag.clearItems()) {
			return false;
		}
		save();
		return true;
	}

	/** 用给定的物品 ID 集合整体替换标签内容（跳过未注册物品）；标签不存在时返回 false。 */
	public boolean setItems(Identifier id, Collection<Identifier> itemIds) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || itemIds == null) {
			return false;
		}
		tag.clearItems();
		for (Identifier itemId : itemIds) {
			if (itemId != null && Registries.ITEM.containsId(itemId)) {
				tag.addItem(itemId);
			}
		}
		save();
		return true;
	}

	// ---------------------------------------------------------------------
	// 查询
	// ---------------------------------------------------------------------

	public SelectTag getTag(Identifier id) {
		return id == null ? null : tags.get(id);
	}

	public boolean exists(Identifier id) {
		return id != null && tags.containsKey(id);
	}

	public Collection<SelectTag> getTags() {
		return Collections.unmodifiableCollection(tags.values());
	}

	public int size() {
		return tags.size();
	}

	/** 判断物品堆叠是否属于该标签允许存放的物品。 */
	public boolean matches(Identifier id, ItemStack stack) {
		SelectTag tag = id == null ? null : tags.get(id);
		return tag != null && tag.matches(stack);
	}

	/** 判断物品 ID 是否属于该标签允许存放的物品。 */
	public boolean matches(Identifier id, Identifier itemId) {
		SelectTag tag = id == null ? null : tags.get(id);
		return tag != null && tag.matches(itemId);
	}
}
