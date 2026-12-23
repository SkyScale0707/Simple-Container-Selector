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
import com.ggscale.containers.ContainerTags;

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
 * @class SelectTags : 选择标签的全局管理器（单例），负责标签的 CRUD、查询与 JSON 持久化。
 * 
 *
 * @details 该文档由 Claude Code 编写，用于说明 <code>SelectTags</code> 的设计与使用。
 *          <p>
 *          <code>SelectTags</code> 以一个有序的 <code>LinkedHashMap</code> 维护全部
 *          {@link SelectTag}。标签数据属于<b>游戏级配置</b>（跨存档/跨服务器共享，不写入世界存档），
 *          固定保存在
 *          <code>&lt;config&gt;/simple-container-selector/selectortags.json</code>
 *          （开发环境即
 *          <code>run/config/simple-container-selector/selectortags.json</code>）。
 *          任何成功的 CRUD 修改都会立即写回该文件。
 *          </p>
 *
 *          <p>
 *          JSON 结构示例：
 *          </p>
 * 
 *          <pre>
 * {
 *   "tags": [
 *     {
 *       "id": "simple-container-selector:building_blocks",
 *       "name": "建筑方块",
 *       "items": ["minecraft:stone", "minecraft:oak_planks"]
 *     }
 *   ]
 * }
 *          </pre>
 *
 *          <p>
 *          <code>id</code> 为带命名空间的 <code>Identifier</code>（稳定主键，容器只存它）；
 *          <code>name</code> 为 Minecraft 文本组件（普通字符串即字面文本，带样式时为对象），
 *          由 <code>TextCodecs.CODEC</code> 编解码；<code>items</code> 为物品注册名列表。
 *          </p>
 *
 * @note 单例类：私有构造器，通过 {@link #get()} 获取唯一实例。
 * @warning 当前实现主要面向单机整合环境；多人专用服的网络同步与服务端校验尚未实现。
 * @see SelectTag
 * @see SelectTagsCommands
 */
public class SelectTags {
	/** 用于输出格式化 JSON 的 Gson 实例。 */
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** 配置文件名。 */
	private static final String FILE_NAME = "selectortags.json";
	/** JSON 根对象中标签数组的键名。 */
	private static final String JSON_TAGS = "tags";
	/** 单个标签对象中 ID 字段的键名。 */
	private static final String JSON_ID = "id";
	/** 单个标签对象中名称字段的键名。 */
	private static final String JSON_NAME = "name";
	/** 单个标签对象中物品列表字段的键名。 */
	private static final String JSON_ITEMS = "items";

	/** 全局唯一实例。 */
	private static final SelectTags INSTANCE = new SelectTags();

	/** 标签表：保持插入顺序（对应配置中的出现顺序）。 */
	private final Map<Identifier, SelectTag> tags = new LinkedHashMap<>();

	private SelectTags() {
	}

	/**
	 * @brief 取得全局唯一的标签表实例 INSTANCE。
	 * @return 全局单例 <code>SelectTags</code>。
	 */
	public static SelectTags get() {
		return INSTANCE;
	}

	// 全局配置持久化

	/**
	 * @brief 计算标签配置文件的路径。
	 * @return <code>&lt;config&gt;/simple-container-selector/selectortags.json</code>；
	 *         其中 <code>&lt;config&gt;</code> 来自 Fabric Loader 的配置目录。
	 */
	public static Path configPath() {
		return FabricLoader.getInstance().getConfigDir()
				.resolve(SimpleContainerSelector.MOD_ID)
				.resolve(FILE_NAME);
	}

	/**
	 * @brief 从游戏级配置文件加载标签表（模组初始化时调用）。
	 *
	 * @details
	 *          <ul>
	 *          <li>文件不存在、为空或 <code>tags</code> 字段缺失：清空当前内存表；</li>
	 *          <li>根节点不是 JSON 对象、<code>tags</code> 不是数组：记录错误日志并保留/放弃本次加载；</li>
	 *          <li>逐条解析时跳过非对象条目、非法或重复的 <code>id</code>、非法物品 ID；</li>
	 *          <li>名称为空或解析失败时回退为标签 ID 的字面文本；</li>
	 *          <li>物品 ID 不校验注册表：来自未安装模组的 ID 会原样保留，匹配时自然不命中；</li>
	 *          <li>解析成功后在最后一次性替换内存表，避免半途失败留下脏数据。</li>
	 *          </ul>
	 *
	 * @note 不抛出异常；任何 I/O 或 JSON 解析错误只记录日志。
	 * @see #save()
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
						// Robustness 设计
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

	/**
	 * @brief 标签表变更后立即写回游戏级配置文件。
	 *
	 * @details
	 *          自动创建父目录，以 UTF-8 写出格式化 JSON。写出失败只记录错误日志，不影响游戏运行。
	 *
	 * @see #load()
	 * @see #configPath()
	 */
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
			// 随 selectortags.json 写入：同步把两份容器状态文件（只写不读）落盘
			ContainerTags.saveContainerStateFiles();
		} catch (IOException e) {
			SimpleContainerSelector.LOGGER.error("保存分类标签配置失败：{}", path, e);
		}
	}

	/**
	 * @brief 立即将当前标签表写回配置文件（显式保存）。
	 *
	 * @details 用于 GUI 点击「保存并应用（CRLF）」等需要明确落盘的时机；
	 *          与每次 CRUD 自动调用的内部保存等价。
	 */
	public void saveNow() {
		save();
	}

	/**
	 * @brief 从 JSON 对象中读取字符串字段。
	 * @param object 源 JSON 对象。
	 * @param key    字段名。
	 * @return 字段的字符串值；字段不存在、为 null 或不是原始类型时返回 <code>null</code>。
	 */
	@Nullable
	private static String getString(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive()) {
			return null;
		}
		return element.getAsString();
	}

	/**
	 * @brief 把文本组件编码为 JSON。
	 * @param name 要编码的文本组件。
	 * @return 普通字面文本通常编码为 JSON 字符串；带样式/可翻译组件编码为组件对象；
	 *         若编码失败则回退为 <code>name.getString()</code> 的 JSON 字符串。
	 */
	private static JsonElement encodeName(Text name) {
		DataResult<JsonElement> result = TextCodecs.CODEC.encodeStart(JsonOps.INSTANCE, name);
		return result.result().orElseGet(() -> new com.google.gson.JsonPrimitive(name.getString()));
	}

	/**
	 * @brief 从 JSON 解析文本组件。
	 * @param element <code>name</code> 字段的 JSON 值，可为 <code>null</code>。
	 * @param id      所属标签 ID，用于解析失败时生成回退文本。
	 * @return 解析得到的文本组件；元素为空、解析失败或文本为空白时回退为标签 ID 的字面文本。
	 */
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

	// CRUD 实现

	/**
	 * @brief 游戏内通过界面新建标签时生成 ID。
	 *
	 * @details
	 *          界面只能编辑 <code>name</code>，不能手动指定 <code>id</code>：又或者说，name 是 Text
	 *          变量，而 id 是 Identifier 变量，name 可以为中文或其他非 ASCII 字符，而 id 只能为合法的
	 *          Identifier
	 *          路径（小写字母、数字、<code>_</code>、<code>-</code>、<code>.</code>、<code>/</code>），所以需要一个算法来从
	 *          name 生成一个合法且唯一的 id。
	 * 
	 *          <pre>
	 * id 生成方法：
	 * id = simple-container-selector:&lt;name.hashCode()&gt;&lt;random()&gt;
	 *          </pre>
	 * 
	 *          会把拼接结果规范化为合法的 <code>Identifier</code> 路径（仅保留小写字母、数字、
	 *          <code>_</code>、<code>-</code>、<code>.</code>、<code>/</code>，负号保留），
	 *          并循环重试直到返回的 ID 当前未被占用。
	 *
	 * @param name 标签显示名称；为 <code>null</code> 时按空字符串处理。
	 * @return 一个合法且当前未被占用的 <code>Identifier</code>（命名空间固定为
	 *         <code>simple-container-selector</code>）。
	 *
	 * @note 这个计算方式可真 TM 的天才，是本模组中，唯一由我编写的算法 awa 。
	 * @see #create(Identifier, Text)
	 */
	public static Identifier setIdWhileInGame(String name) {
		String basename = name == null ? "" : name;
		for (int attempt = 0; attempt < 1000; attempt++) {
			// 核心出装
			String raw = basename.hashCode() + String.valueOf(Math.random());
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
		// 当 1000 次 attempt 均无法生成合法且未占用的 ID 时，返回一个带纳秒时间戳的 ID，保证唯一性
		// 一般游戏中绝对不会出现这种情况，除非random()连续1000次生成了非法字符，或者hashCode()碰巧生成了一个空字符串；更一般的可能是：人为修改了配置文件，导致ID冲突。
		return Identifier.of(SimpleContainerSelector.MOD_ID, "tag_" + System.nanoTime());
	}

	/**
	 * @brief 创建并注册一个新标签。
	 * @param id   标签稳定 ID；不能为 <code>null</code>，且不能与已有标签重复。
	 * @param name 标签显示名称；不能为 <code>null</code> 或纯空白。
	 * @return 创建成功并已写回配置时返回 <code>true</code>；
	 *         <code>id</code>/<code>name</code> 非法或 ID 已存在时返回 <code>false</code>。
	 *
	 * @see #delete(Identifier)
	 * @see #setIdWhileInGame(String)
	 */
	public boolean create(Identifier id, Text name) {
		if (id == null || name == null || name.getString().isBlank() || tags.containsKey(id)) {
			return false;
		}
		tags.put(id, new SelectTag(id, name));
		save();
		return true;
	}

	/**
	 * @brief 删除指定标签。
	 * @param id 要删除的标签 ID。
	 * @return 找到并删除（随后写回配置）时返回 <code>true</code>；标签不存在时返回 <code>false</code>。
	 * @note 仅从标签表移除，不会自动清理其他容器附件中对该 ID 的引用。
	 */
	public boolean delete(Identifier id) {
		if (id == null || tags.remove(id) == null) {
			return false;
		}
		save();
		return true;
	}

	/**
	 * @brief 修改标签显示名称。
	 * @param id      目标标签 ID。
	 * @param newName 新名称；不能为 <code>null</code> 或纯空白。
	 * @return 修改成功并已写回配置时返回 <code>true</code>；标签不存在或名称为空时返回 <code>false</code>。
	 * @note 标签的 <code>id</code> 不变，已有容器绑定不受影响。
	 */
	public boolean rename(Identifier id, Text newName) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || newName == null || newName.getString().isBlank()) {
			return false;
		}
		tag.setName(newName);
		save();
		return true;
	}

	/**
	 * @brief 向标签添加一个允许存放的物品 ID。
	 * @param id     目标标签 ID。
	 * @param itemId 物品注册名（如 <code>minecraft:stone</code>）。
	 * @return 成功加入并已写回配置时返回 <code>true</code>；
	 *         标签不存在、物品未在 <code>Registries.ITEM</code> 注册或已包含该物品时返回
	 *         <code>false</code>。
	 */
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

	/**
	 * @brief 从标签中移除一个物品 ID。
	 * @param id     目标标签 ID。
	 * @param itemId 要移除的物品注册名。
	 * @return 找到并移除（随后写回配置）时返回 <code>true</code>；
	 *         标签不存在、物品 ID 为空或标签未包含该物品时返回 <code>false</code>。
	 */
	public boolean removeItem(Identifier id, Identifier itemId) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || itemId == null || !tag.removeItem(itemId)) {
			return false;
		}
		save();
		return true;
	}

	/**
	 * @brief 清空标签下的所有物品。
	 * @param id 目标标签 ID。
	 * @return 清空成功并已写回配置时返回 <code>true</code>；
	 *         标签不存在或本来就没有物品时返回 <code>false</code>。
	 */
	public boolean clearItems(Identifier id) {
		SelectTag tag = id == null ? null : tags.get(id);
		if (tag == null || !tag.clearItems()) {
			return false;
		}
		save();
		return true;
	}

	/**
	 * @brief 用给定的物品 ID 集合整体替换标签内容。
	 * @param id      目标标签 ID。
	 * @param itemIds 新的物品 ID 集合；<code>null</code> 元素与未在
	 *                <code>Registries.ITEM</code> 注册的物品会被跳过。
	 * @return 替换成功并已写回配置时返回 <code>true</code>；标签不存在或集合为 <code>null</code> 时返回
	 *         <code>false</code>。
	 * @note 即使集合为空或全部被跳过，也会成功清空原内容并返回 <code>true</code>。
	 */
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

	// 查询

	/**
	 * @brief 按 ID 查找标签。
	 * @param id 标签 ID，可为 <code>null</code>。
	 * @return 对应的 {@link SelectTag}；<code>id</code> 为 <code>null</code> 或不存在时返回
	 *         <code>null</code>。
	 */
	@Nullable
	public SelectTag getTag(Identifier id) {
		return id == null ? null : tags.get(id);
	}

	/**
	 * @brief 判断指定 ID 的标签是否存在。
	 * @param id 标签 ID，可为 <code>null</code>。
	 * @return 存在时返回 <code>true</code>；<code>id</code> 为 <code>null</code> 或不存在时返回
	 *         <code>false</code>。
	 */
	public boolean exists(Identifier id) {
		return id != null && tags.containsKey(id);
	}

	/**
	 * @brief 取得当前所有标签的只读视图。
	 * @return 按插入顺序排列的不可修改集合；其内容随标签表变化而实时变化。
	 */
	public Collection<SelectTag> getTags() {
		return Collections.unmodifiableCollection(tags.values());
	}

	/**
	 * @brief 取得当前标签数量。
	 * @return 标签表中的标签总数。
	 */
	public int size() {
		return tags.size();
	}

	/**
	 * @brief 判断物品堆叠是否属于指定标签允许存放的物品。
	 * @param id    标签 ID。
	 * @param stack 待判断的物品堆叠。
	 * @return 标签存在且该物品 ID 在标签的物品集合中时返回 <code>true</code>；否则返回 <code>false</code>。
	 */
	public boolean matches(Identifier id, ItemStack stack) {
		SelectTag tag = id == null ? null : tags.get(id);
		return tag != null && tag.matches(stack);
	}

	/**
	 * @brief 判断物品 ID 是否属于指定标签允许存放的物品。
	 * @param id     标签 ID。
	 * @param itemId 物品注册名。
	 * @return 标签存在且包含该物品 ID 时返回 <code>true</code>；否则返回 <code>false</code>。
	 */
	public boolean matches(Identifier id, Identifier itemId) {
		SelectTag tag = id == null ? null : tags.get(id);
		return tag != null && tag.matches(itemId);
	}
}
