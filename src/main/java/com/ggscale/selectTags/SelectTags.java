package com.ggscale.selectTags;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.ggscale.SimpleContainerSelector;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.Identifier;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import org.jetbrains.annotations.Nullable;

/**
 * 分类标签管理器：维护全部 {@link SelectTag}，并提供创建/删除/改名/增删物品的 CRUD 接口。
 *
 * <p>标签数据属于<b>游戏级配置</b>（跨存档/跨服务器共享，不存放在世界存档中），
 * 固定保存在 {@code <config>/simple-container-selector/selectortags.json}
 * （开发环境即 {@code run/config/simple-container-selector/selectortags.json}）。</p>
 *
 * <p>JSON 结构：</p>
 * <pre>{@code
 * {
 * "tags": [
 * {
 * "id": "simple-container-selector:building_blocks",
 * "name": "建筑方块",
 * "items": ["minecraft:stone", "minecraft:oak_planks"]
 * }
 * ]
 * }
 * }</pre>
 * <p>{@code name} 是 Minecraft 文本组件 JSON（普通字符串即字面文本，带样式时为对象），
 * 解析/序列化使用 {@link TextCodecs#CODEC}。任何 CRUD 修改都会立即写回文件。</p>
 *
 * <p>标签的 key 是带命名空间的 {@link Identifier}（例如 {@code
 * simple-container-selector:building_blocks}），
 * 容器数据只存这个 ID；物品集合是物品注册名（例如 {@code minecraft:stone}）。</p>
 */
public class SelectTags {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private static final String FILE_NAME = "selectortags.json";
	private static final String JSON_TAGS = "tags";
	private static final String JSON_ID = "id";
	private static final String JSON_NAME = "name";
	private static final String JSON_ITEMS = "items";

	private static final SelectTags INSTANCE = new SelectTags();

	private final Map<Identifier, SelectTag> tags = new LinkedHashMap<>();

	private SelectTags() {
	}

	/** 取得全局唯一的标签表实例。 */
	public static SelectTags get() {
		return INSTANCE;
	}

	// ---------------------------------------------------------------------
	// 全局配置持久化（存档外 JSON 文件）
	// ---------------------------------------------------------------------

	/** 配置文件路径：{@code <config>/simple-container-selector/selectortags.json}。 */
	public static Path configPath() {
		return FabricLoader.getInstance().getConfigDir()
				.resolve(SimpleContainerSelector.MOD_ID)
				.resolve(FILE_NAME);
	}

	/**
	 * 从游戏级配置文件加载标签表（模组初始化时调用）。
	 * 文件不存在视为空表；JSON 损坏时记录错误并保持空表，不抛出异常。
	 */
	public static void load() {
		Path path = configPath();
		if (!Files.exists(path)) {
			INSTANCE.tags.clear();
			return;
		}
		try {
			String content = Files.readString(path, StandardCharsets.UTF_8);
			if (content.isBlank()) {
				INSTANCE.tags.clear();
				return;
			}
			JsonElement rootElement = JsonParser.parseString(content);
			if (!rootElement.isJsonObject()) {
				SimpleContainerSelector.LOGGER.error("无法加载分类标签配置 {}：根节点必须是 JSON 对象", path);
				return;
			}
			JsonObject root = rootElement.getAsJsonObject();
			JsonElement tagsElement = root.get(JSON_TAGS);
			if (tagsElement == null || tagsElement.isJsonNull()) {
				INSTANCE.tags.clear();
				return;
			}
			if (!tagsElement.isJsonArray()) {
				SimpleContainerSelector.LOGGER.error("无法加载分类标签配置 {}：\"{}\" 必须是数组", path, JSON_TAGS);
				return;
			}

			Map<Identifier, SelectTag> loaded = new LinkedHashMap<>();
			for (JsonElement entryElement : tagsElement.getAsJsonArray()) {
				if (!entryElement.isJsonObject()) {
					continue;
				}
				JsonObject entry = entryElement.getAsJsonObject();
				String rawId = getString(entry, JSON_ID);
				Identifier id = rawId == null ? null : Identifier.tryParse(rawId);
				if (id == null || loaded.containsKey(id)) {
					SimpleContainerSelector.LOGGER.warn("跳过非法或重复的分类标签 ID：{}", rawId);
					continue;
				}

				Text name = parseName(entry.get(JSON_NAME), id);
				SelectTag tag = new SelectTag(id, name);

				JsonElement itemsElement = entry.get(JSON_ITEMS);
				if (itemsElement != null && itemsElement.isJsonArray()) {
					for (JsonElement itemElement : itemsElement.getAsJsonArray()) {
						if (!itemElement.isJsonPrimitive()) {
							continue;
						}
						Identifier itemId = Identifier.tryParse(itemElement.getAsString());
						// 物品可能来自未安装的模组：保留原 ID，匹配时自然不命中任何当前物品
						if (itemId != null) {
							tag.addItem(itemId);
						}
					}
				}
				loaded.put(id, tag);
			}

			INSTANCE.tags.clear();
			INSTANCE.tags.putAll(loaded);
		} catch (Exception e) {
			SimpleContainerSelector.LOGGER.error("加载分类标签配置失败：{}", path, e);
		}
	}

	/** 标签表变更后立即写回游戏级配置文件。 */
	private void save() {
		Path path = configPath();
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			JsonObject root = new JsonObject();
			JsonArray tagsArray = new JsonArray();
			for (SelectTag tag : tags.values()) {
				JsonObject entry = new JsonObject();
				entry.addProperty(JSON_ID, tag.getId().toString());
				entry.add(JSON_NAME, encodeName(tag.getName()));
				JsonArray itemsArray = new JsonArray();
				for (Identifier itemId : tag.getItems()) {
					itemsArray.add(itemId.toString());
				}
				entry.add(JSON_ITEMS, itemsArray);
				tagsArray.add(entry);
			}
			root.add(JSON_TAGS, tagsArray);
			Files.writeString(path, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
		} catch (IOException e) {
			SimpleContainerSelector.LOGGER.error("保存分类标签配置失败：{}", path, e);
		}
	}

	@Nullable
	private static String getString(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive()) {
			return null;
		}
		return element.getAsString();
	}

	/** 把文本组件编码为 JSON（普通字面文本存为字符串，带样式时为组件对象）。 */
	private static JsonElement encodeName(Text name) {
		DataResult<JsonElement> result = TextCodecs.CODEC.encodeStart(JsonOps.INSTANCE, name);
		return result.result().orElseGet(() -> new com.google.gson.JsonPrimitive(name.getString()));
	}

	/** 从 JSON 解析文本组件；失败或为空时回退为标签 ID 的字面文本。 */
	private static Text parseName(@Nullable JsonElement element, Identifier id) {
		if (element != null && !element.isJsonNull()) {
			DataResult<Text> result = TextCodecs.CODEC.parse(JsonOps.INSTANCE, element);
			Text parsed = result.result().orElse(null);
			if (parsed != null && !parsed.getString().isBlank()) {
				return parsed;
			}
			if (element.isJsonPrimitive()) {
				String raw = element.getAsString();
				if (!raw.isBlank()) {
					return Text.literal(raw);
				}
			}
		}
		return Text.literal(id.toString());
	}

	// ---------------------------------------------------------------------
	// CRUD（name 使用 Text，以便直接显示 / 承载样式与本地化，也便于接收 GUI 输入框的文本）
	// ---------------------------------------------------------------------

	/**
	 * 游戏内通过界面新建标签时生成 ID（界面只能编辑 name，不能手动指定 id）：
	 * {@code id = simple-container-selector:<name.hashCode()><random()>}。
	 * <p>
	 * 这个计算方式可真 TM 的天才，是本模组中，唯一由我编写的算法 awa 。
	 * <p>
	 * <p>
	 * 会把拼接结果规范化为合法的 Identifier 路径（仅保留小写字母/数字/_-./，负号保留），
	 * 并保证返回的 ID 当前未被占用。
	 * </p>
	 */
	public static Identifier setIdWhileInGame(String name) {
		String base = name == null ? "" : name;
		for (int attempt = 0; attempt < 1000; attempt++) {
			String raw = base.hashCode() + String.valueOf(Math.random());
			StringBuilder path = new StringBuilder(raw.length());
			for (int i = 0; i < raw.length(); i++) {
				char c = Character.toLowerCase(raw.charAt(i));
				if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
						|| c == '_' || c == '-' || c == '.' || c == '/') {
					path.append(c);
				}
			}
			String pathString = path.toString();
			if (pathString.isEmpty()) {
				continue;
			}
			Identifier candidate = Identifier.tryParse(SimpleContainerSelector.MOD_ID + ":" + pathString);
			if (candidate != null && !INSTANCE.exists(candidate)) {
				return candidate;
			}
		}
		// 兜底（理论上不会到达）
		return Identifier.of(SimpleContainerSelector.MOD_ID, "tag_" + System.nanoTime());
	}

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
