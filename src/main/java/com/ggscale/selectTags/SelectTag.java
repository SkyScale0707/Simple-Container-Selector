package com.ggscale.selectTags;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * @Class SelectTag : 选择标签的数据模型
 *
 *        <ul>
 *        <li>{@link #id}：稳定的内部标识（带命名空间的
 *        {@link Identifier}），是容器识别标签的索引。改名/改物品不影响已有引用。</li>
 *        <li>{@link #name}：可直接在游戏中显示的标签名称，使用 {@link Text}
 *        而非{@code String}，可承载本地化键、颜色等样式，并可在游戏中直接输入创建/更改。</li>
 *        <li>{@link #items}：该标签下允许存放的物品 ID 集合（物品注册名，如
 *        {@code minecraft:stone}）。</li>
 *        </ul>
 *
 *        <p>
 *        本类只是数据模型；创建/删除/改名/增删物品由 {@link SelectTags} 统一管理与存储。
 *        </p>
 */
public final class SelectTag {
	private final Identifier id;
	private Text name;
	private final Set<Identifier> items = new LinkedHashSet<>();

	public SelectTag(Identifier id, Text name) {
		this.id = id;
		this.name = name;
	}

	public Identifier getId() {
		return id;
	}

	/** 可直接用于界面/聊天显示标签名称。 */
	public Text getName() {
		return name;
	}

	/** 仅由 {@link SelectTags} 调用（会同时触发保存）。 */
	void setName(Text name) {
		this.name = name;
	}

	public Set<Identifier> getItems() {
		return Collections.unmodifiableSet(items);
	}

	/** 仅由 {@link SelectTags} 调用（会同时触发保存）。 */
	boolean addItem(Identifier itemId) {
		return items.add(itemId);
	}

	/** 仅由 {@link SelectTags} 调用（会同时触发保存）。 */
	boolean removeItem(Identifier itemId) {
		return items.remove(itemId);
	}

	/** 仅由 {@link SelectTags} 调用（会同时触发保存）。 */
	boolean clearItems() {
		if (items.isEmpty()) {
			return false;
		}
		items.clear();
		return true;
	}

	/** 判断物品堆叠是否属于该标签允许存放的物品。 */
	public boolean matches(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		return matches(Registries.ITEM.getId(stack.getItem()));
	}

	/** 判断物品 ID 是否属于该标签允许存放的物品。 */
	public boolean matches(Identifier itemId) {
		return itemId != null && items.contains(itemId);
	}
}
