package com.ggscale.selectTags;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.world.PersistentState;

/**
 * 分类标签管理器（服务端权威，随世界存档持久化）。
 *
 * <p>数据保存在主世界存档的 {@code data/simple-container-selector_tags.dat}，
 * 提供创建/删除/改名/增删物品的 CRUD 接口，并可在游戏内通过 {@code /selecttags} 命令操作。
 * 标签的 key 是带命名空间的 {@link Identifier}（例如 {@code simple-container-selector:building_blocks}），
 * 容器 NBT/附件里只存这个 ID；物品集合是物品注册名（例如 {@code minecraft:stone}）。</p>
 */
public class SelectTags extends PersistentState {
	/** 存档文件名（PersistentStateManager 会自动放到 data/ 目录下）。 */
	public static final String STATE_ID = "simple-container-selector_tags";

	private static final String NBT_TAGS = "tags";
	private static final String NBT_ID = "id";
	private static final String NBT_NAME = "name";
	private static final String NBT_ITEMS = "items";

	// 自建数据结构没有对应的原版数据修复器，借用任意已有的 SAVED_DATA 类型即可；
	// 写出时会带上当前 DataVersion，同版本读回不会做任何转换。
	private static final DataFixTypes DATA_FIX_TYPE = DataFixTypes.SAVED_DATA_MAP_DATA;

	private final Map<Identifier, SelectTag> tags = new LinkedHashMap<>();

	public SelectTags() {
	}

	public static PersistentState.Type<SelectTags> getPersistentStateType() {
		return new PersistentState.Type<>(SelectTags::new, SelectTags::fromNbt, DATA_FIX_TYPE);
	}

	/** 取得当前存档的全局标签表（不存在时自动创建空表）。 */
	public static SelectTags get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager()
				.getOrCreate(getPersistentStateType(), STATE_ID);
	}

	// ---------------------------------------------------------------------
	// CRUD
	// ---------------------------------------------------------------------

	/** 创建标签；ID 已存在或名称为空时返回 false。 */
	public boolean create(Identifier id, String name) {
		if (id == null || name == null || name.isBlank() || tags.containsKey(id)) {
			return false;
		}
		tags.put(id, new SelectTag(id, name.trim()));
		markDirty();
		return true;
	}

	/** 删除标签；不存在时返回 false。 */
	public boolean delete(Identifier id) {
		if (id == null || tags.remove(id) == null) {
			return false;
		}
		markDirty();
		return true;
	}

	/** 修改标签显示名称；标签不存在或名称为空时返回 false。 */
	public boolean rename(Identifier id, String newName) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || newName == null || newName.isBlank()) {
			return false;
		}
		tag.setName(newName.trim());
		markDirty();
		return true;
	}

	/** 向标签添加一个允许存放的物品 ID；标签不存在或已包含时返回 false。 */
	public boolean addItem(Identifier id, Identifier itemId) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || itemId == null || !Registries.ITEM.containsId(itemId)) {
			return false;
		}
		if (!tag.addItem(itemId)) {
			return false;
		}
		markDirty();
		return true;
	}

	/** 从标签移除一个物品 ID；标签不存在或未包含时返回 false。 */
	public boolean removeItem(Identifier id, Identifier itemId) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || itemId == null || !tag.removeItem(itemId)) {
			return false;
		}
		markDirty();
		return true;
	}

	/** 清空标签下的所有物品；标签不存在或本来就为空时返回 false。 */
	public boolean clearItems(Identifier id) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || !tag.clearItems()) {
			return false;
		}
		markDirty();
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
		markDirty();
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
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		return matches(id, Registries.ITEM.getId(stack.getItem()));
	}

	/** 判断物品 ID 是否属于该标签允许存放的物品。 */
	public boolean matches(Identifier id, Identifier itemId) {
		SelectTag tag = id == null ? null : tags.get(id);
		return tag != null && itemId != null && tag.getItems().contains(itemId);
	}

	// ---------------------------------------------------------------------
	// 持久化（NBT）
	// ---------------------------------------------------------------------

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
		NbtList list = new NbtList();
		for (SelectTag tag : tags.values()) {
			NbtCompound entry = new NbtCompound();
			entry.putString(NBT_ID, tag.getId().toString());
			entry.putString(NBT_NAME, tag.getName());
			NbtList items = new NbtList();
			for (Identifier itemId : tag.getItems()) {
				items.add(NbtString.of(itemId.toString()));
			}
			entry.put(NBT_ITEMS, items);
			list.add(entry);
		}
		nbt.put(NBT_TAGS, list);
		return nbt;
	}

	public static SelectTags fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
		SelectTags state = new SelectTags();
		NbtList list = nbt.getList(NBT_TAGS, NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < list.size(); i++) {
			NbtCompound entry = list.getCompound(i);
			Identifier id = Identifier.tryParse(entry.getString(NBT_ID));
			if (id == null || state.tags.containsKey(id)) {
				continue;
			}
			String name = entry.getString(NBT_NAME);
			if (name.isBlank()) {
				name = id.toString();
			}
			SelectTag tag = new SelectTag(id, name);
			NbtList items = entry.getList(NBT_ITEMS, NbtElement.STRING_TYPE);
			for (int j = 0; j < items.size(); j++) {
				Identifier itemId = Identifier.tryParse(items.getString(j));
				// 物品可能来自已卸载的模组：读档时照常保留，匹配时不会命中任何当前物品
				if (itemId != null) {
					tag.addItem(itemId);
				}
			}
			state.tags.put(id, tag);
		}
		return state;
	}
}
