package com.ggscale.selectTags;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.util.Identifier;

/**
 * 一个自定义分类标签：稳定的内部 ID + 可修改的显示名称 + 允许存放的物品 ID 集合。
 * 通过 {@link SelectTags} 统一创建/修改/持久化。
 */
public final class SelectTag {
	private final Identifier id;
	private String name;
	private final Set<Identifier> items = new LinkedHashSet<>();

	SelectTag(Identifier id, String name) {
		this.id = id;
		this.name = name;
	}

	public Identifier getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	/** 仅由 {@link SelectTags} 调用（会同时 markDirty）。 */
	void setName(String name) {
		this.name = name;
	}

	public Set<Identifier> getItems() {
		return Collections.unmodifiableSet(items);
	}

	/** 仅由 {@link SelectTags} 调用（会同时 markDirty）。 */
	boolean addItem(Identifier itemId) {
		return items.add(itemId);
	}

	/** 仅由 {@link SelectTags} 调用（会同时 markDirty）。 */
	boolean removeItem(Identifier itemId) {
		return items.remove(itemId);
	}

	boolean clearItems() {
		if (items.isEmpty()) {
			return false;
		}
		items.clear();
		return true;
	}
}
