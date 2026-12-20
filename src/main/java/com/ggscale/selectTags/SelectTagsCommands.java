package com.ggscale.selectTags;

import java.util.Comparator;
import java.util.stream.Collectors;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;

import com.ggscale.SimpleContainerSelector;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.command.argument.ItemStackArgumentType;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 游戏内管理分类标签的命令：{@code /selecttags ...}
 *
 * <pre>
 * /selecttags -help                                 列出所有子命令的使用方法
 * /selecttags list                                  列出所有标签
 * /selecttags show &lt;id&gt;                             查看标签详情
 * /selecttags create &lt;id&gt; &lt;name...&gt;                 创建标签
 * /selecttags delete &lt;id&gt;                           删除标签
 * /selecttags rename &lt;id&gt; &lt;name...&gt;                 修改标签名称
 * /selecttags additem &lt;id&gt; &lt;item&gt;                   向标签添加允许存放的物品
 * /selecttags removeitem &lt;id&gt; &lt;item&gt;                从标签移除物品
 * /selecttags clearitems &lt;id&gt;                       清空标签下的物品
 * </pre>
 *
 * 其中 {@code <id>} 省略命名空间时自动补全为 {@code simple-container-selector:<id>}。
 * 本命令为普通游戏内命令，非作弊/非 OP 也可使用：权限等级为 0，所有玩家均可执行。
 */
public final class SelectTagsCommands {
	/** 显然，这个命令就是为生存打造的，所以其等级必须为0. */
	private static final int REQUIRED_PERMISSION_LEVEL = 0;

	private SelectTagsCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				CommandManager.literal("selecttags")
						.then(CommandManager.literal("-help")
								.executes(SelectTagsCommands::help))
						.then(CommandManager.literal("list")
								.executes(SelectTagsCommands::list))
						.then(CommandManager.literal("show")
								.then(CommandManager.argument("id", StringArgumentType.word())
										.executes(SelectTagsCommands::show)))
						.then(CommandManager.literal("create")
								.requires(SelectTagsCommands::hasPermission)
								.then(CommandManager.argument("id", StringArgumentType.word())
										.then(CommandManager.argument("name", StringArgumentType.greedyString())
												.executes(SelectTagsCommands::create))))
						.then(CommandManager.literal("delete")
								.requires(SelectTagsCommands::hasPermission)
								.then(CommandManager.argument("id", StringArgumentType.word())
										.executes(SelectTagsCommands::delete)))
						.then(CommandManager.literal("rename")
								.requires(SelectTagsCommands::hasPermission)
								.then(CommandManager.argument("id", StringArgumentType.word())
										.then(CommandManager.argument("name", StringArgumentType.greedyString())
												.executes(SelectTagsCommands::rename))))
						.then(CommandManager.literal("additem")
								.requires(SelectTagsCommands::hasPermission)
								.then(CommandManager.argument("id", StringArgumentType.word())
										.then(CommandManager
												.argument("item", ItemStackArgumentType.itemStack(registryAccess))
												.executes(SelectTagsCommands::addItem))))
						.then(CommandManager.literal("removeitem")
								.requires(SelectTagsCommands::hasPermission)
								.then(CommandManager.argument("id", StringArgumentType.word())
										.then(CommandManager
												.argument("item", ItemStackArgumentType.itemStack(registryAccess))
												.executes(SelectTagsCommands::removeItem))))
						.then(CommandManager.literal("clearitems")
								.requires(SelectTagsCommands::hasPermission)
								.then(CommandManager.argument("id", StringArgumentType.word())
										.executes(SelectTagsCommands::clearItems)))));
	}

	private static boolean hasPermission(ServerCommandSource source) {
		return source.hasPermissionLevel(REQUIRED_PERMISSION_LEVEL);
	}

	/** 解析标签 ID：不含 ':' 时默认归属本模组命名空间。非法格式返回 null。 */
	private static Identifier parseTagId(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String trimmed = raw.trim();
		if (!trimmed.contains(":")) {
			trimmed = SimpleContainerSelector.MOD_ID + ":" + trimmed;
		}
		return Identifier.tryParse(trimmed);
	}

	/** /selecttags -help：列出所有子命令的使用方法。 */
	private static int help(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		String message = String.join("\n",
				"§6===== /selecttags 指令帮助 =====",
				"§e/selecttags -help §7- 显示本帮助",
				"§e/selecttags list §7- 列出所有标签",
				"§e/selecttags show <id> §7- 查看标签详情",
				"§e/selecttags create <id> <name...> §7- 创建标签",
				"§e/selecttags delete <id> §7- 删除标签",
				"§e/selecttags rename <id> <name...> §7- 修改标签名称",
				"§e/selecttags additem <id> <item> §7- 向标签添加允许存放的物品",
				"§e/selecttags removeitem <id> <item> §7- 从标签移除物品",
				"§e/selecttags clearitems <id> §7- 清空标签下的物品",
				"§7说明：<id> 省略命名空间时自动补全为 " + SimpleContainerSelector.MOD_ID + ":<id>；",
				"§7      <item> 支持物品 ID 与 Tab 补全；所有玩家均可使用本指令。");
		source.sendFeedback(() -> Text.literal(message), false);
		return 1;
	}

	private static int list(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		SelectTags tags = SelectTags.get();
		if (tags.size() == 0) {
			source.sendFeedback(() -> Text.literal("当前没有任何分类标签，使用 /selecttags create <id> <名称> 创建。"), false);
			return 0;
		}
		MutableText message = Text.literal("分类标签（共 " + tags.size() + " 个）：");
		tags.getTags().stream()
				.sorted(Comparator.comparing(tag -> tag.getId().toString()))
				.forEach(tag -> message
						.append(Text.literal("\n- " + tag.getId() + " | "))
						.append(tag.getName())
						.append(Text.literal(" | " + tag.getItems().size() + " 个物品")));
		source.sendFeedback(() -> message, false);
		return tags.size();
	}

	private static int show(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		Identifier id = parseTagId(StringArgumentType.getString(context, "id"));
		if (id == null) {
			source.sendError(Text.literal("非法的标签 ID，请使用小写字母、数字、_ - . /（可带命名空间）。"));
			return 0;
		}
		SelectTags tags = SelectTags.get();
		SelectTag tag = tags.getTag(id);
		if (tag == null) {
			source.sendError(Text.literal("标签不存在：" + id));
			return 0;
		}
		String items = tag.getItems().isEmpty()
				? "（无物品）"
				: tag.getItems().stream()
						.sorted(Comparator.comparing(Identifier::toString))
						.map(Identifier::toString)
						.collect(Collectors.joining(", "));
		String tail = "\n物品（" + tag.getItems().size() + "）：" + items;
		MutableText message = Text.literal("标签 " + tag.getId() + "\n名称：")
				.append(tag.getName())
				.append(Text.literal(tail));
		source.sendFeedback(() -> message, false);
		return 1;
	}

	private static int create(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		Identifier id = parseTagId(StringArgumentType.getString(context, "id"));
		if (id == null) {
			source.sendError(Text.literal("非法的标签 ID，请使用小写字母、数字、_ - . /（可带命名空间）。"));
			return 0;
		}
		String name = StringArgumentType.getString(context, "name").trim();
		if (name.isEmpty()) {
			source.sendError(Text.literal("标签名称不能为空。"));
			return 0;
		}
		SelectTags tags = SelectTags.get();
		Text displayName = Text.literal(name);
		if (!tags.create(id, displayName)) {
			source.sendError(Text.literal("标签已存在：" + id));
			return 0;
		}
		source.sendFeedback(() -> Text.literal("已创建标签 " + id + "（名称：").append(displayName).append(Text.literal("）。")),
				false);
		return 1;
	}

	private static int delete(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		Identifier id = parseTagId(StringArgumentType.getString(context, "id"));
		if (id == null) {
			source.sendError(Text.literal("非法的标签 ID。"));
			return 0;
		}
		SelectTags tags = SelectTags.get();
		if (!tags.delete(id)) {
			source.sendError(Text.literal("标签不存在：" + id));
			return 0;
		}
		source.sendFeedback(() -> Text.literal("已删除标签 " + id + "。"), false);
		return 1;
	}

	private static int rename(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		Identifier id = parseTagId(StringArgumentType.getString(context, "id"));
		if (id == null) {
			source.sendError(Text.literal("非法的标签 ID。"));
			return 0;
		}
		String name = StringArgumentType.getString(context, "name").trim();
		if (name.isEmpty()) {
			source.sendError(Text.literal("标签名称不能为空。"));
			return 0;
		}
		SelectTags tags = SelectTags.get();
		Text displayName = Text.literal(name);
		if (!tags.rename(id, displayName)) {
			source.sendError(Text.literal("标签不存在：" + id));
			return 0;
		}
		source.sendFeedback(() -> Text.literal("已将标签 " + id + " 重命名为 ").append(displayName).append(Text.literal("。")),
				false);
		return 1;
	}

	private static int addItem(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		Identifier id = parseTagId(StringArgumentType.getString(context, "id"));
		if (id == null) {
			source.sendError(Text.literal("非法的标签 ID。"));
			return 0;
		}
		Item item = ItemStackArgumentType.getItemStackArgument(context, "item").getItem();
		if (item == Items.AIR) {
			source.sendError(Text.literal("不能添加空气。"));
			return 0;
		}
		Identifier itemId = Registries.ITEM.getId(item);
		if (itemId == null) {
			source.sendError(Text.literal("未知物品。"));
			return 0;
		}
		SelectTags tags = SelectTags.get();
		if (tags.getTag(id) == null) {
			source.sendError(Text.literal("标签不存在：" + id));
			return 0;
		}
		if (!tags.addItem(id, itemId)) {
			source.sendError(Text.literal("标签 " + id + " 中已包含物品 " + itemId + "。"));
			return 0;
		}
		source.sendFeedback(() -> Text.literal("已向标签 " + id + " 添加物品 " + itemId + "。"), false);
		return 1;
	}

	private static int removeItem(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		Identifier id = parseTagId(StringArgumentType.getString(context, "id"));
		if (id == null) {
			source.sendError(Text.literal("非法的标签 ID。"));
			return 0;
		}
		Item item = ItemStackArgumentType.getItemStackArgument(context, "item").getItem();
		Identifier itemId = Registries.ITEM.getId(item);
		SelectTags tags = SelectTags.get();
		if (tags.getTag(id) == null) {
			source.sendError(Text.literal("标签不存在：" + id));
			return 0;
		}
		if (itemId == null || !tags.removeItem(id, itemId)) {
			source.sendError(Text.literal("标签 " + id + " 中不包含该物品。"));
			return 0;
		}
		source.sendFeedback(() -> Text.literal("已从标签 " + id + " 移除物品 " + itemId + "。"), false);
		return 1;
	}

	private static int clearItems(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		Identifier id = parseTagId(StringArgumentType.getString(context, "id"));
		if (id == null) {
			source.sendError(Text.literal("非法的标签 ID。"));
			return 0;
		}
		SelectTags tags = SelectTags.get();
		if (tags.getTag(id) == null) {
			source.sendError(Text.literal("标签不存在：" + id));
			return 0;
		}
		if (!tags.clearItems(id)) {
			source.sendFeedback(() -> Text.literal("标签 " + id + " 本来就没有物品。"), false);
			return 0;
		}
		source.sendFeedback(() -> Text.literal("已清空标签 " + id + " 的物品。"), false);
		return 1;
	}
}
