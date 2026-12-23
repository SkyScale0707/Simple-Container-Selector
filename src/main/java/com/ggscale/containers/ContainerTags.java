package com.ggscale.containers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;

import com.ggscale.SimpleContainerSelector;
import com.ggscale.selectTags.SelectTag;
import com.ggscale.selectTags.SelectTags;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoubleBlockProperties;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.ChestBoatEntity;
import net.minecraft.entity.vehicle.ChestMinecartEntity;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 容器与 {@link SelectTag} 的绑定关系存储。
 *
 * <p>
 * 容器的标签需要挂在容器对象自身上（服务端权威、随存档持久化）。
 * 在和 deepseek 彻夜长谈中，她不止一次建议我：将 selectTag 和 容器实体的 pos
 * 绑定在一起，但都被我否决了。毕竟，没人喜欢将这么重要的数据标签绑定在一个无法移动的坐标上。万一有人希望使用活塞推动箱子或木桶呢？由此，最终我没有采纳
 * deepseek 的建议，纵使这样会违背我开发这个模组的初衷，即设计一个纯 client 模组，像 一键背包整理Next 那样。
 * <ul>
 * <li>方块容器（箱子/陷阱箱、木桶、潜影盒）：挂在 {@link BlockEntity} 的持久化附件上；</li>
 * <li>实体容器（运输矿车、箱船）：挂在 {@link Entity} 的持久化附件上，实体移动/区块卸载后仍然保留；</li>
 * <li>大箱子：两个半箱统一读写<b>主半箱</b>（原版 {@code FIRST} 那半）上的附件，因此两半始终一致。</li>
 * </ul>
 *
 * <p>
 * 容器里只存标签的稳定 ID（{@link Identifier}），不存物品列表，依据 ID 索引；修改标签名称或物品集合不影响已有容器绑定。
 * 附件通过 {@link AttachmentRegistry} 注册为「持久化 + 同步到客户端」，客户端界面也能直接读到当前容器的标签。
 * </p>
 *
 * <p>
 * 注意：本类只负责读写绑定关系；标签本身的创建/修改/删除由 {@link SelectTags} 管理。
 * </p>
 */
public final class ContainerTags {
	/** 附件 ID：最终为 {@code simple-container-selector:container_tag}。 */
	public static final Identifier ATTACHMENT_ID = SimpleContainerSelector.id("container_tag");

	/** 存储的值是标签 ID（{@link SelectTag#getId()}）。 */
	public static final AttachmentType<Identifier> CONTAINER_TAG = AttachmentRegistry.<Identifier>create(
			ATTACHMENT_ID,
			builder -> builder
					.persistent(Identifier.CODEC)
					.syncWith(Identifier.PACKET_CODEC, AttachmentSyncPredicate.all()));

	/** “按标签分类/存入” 开关的附件 ID。 */
	public static final Identifier TAG_MODE_ATTACHMENT_ID = SimpleContainerSelector.id("tag_mode");

	/** 每个容器一个布尔开关，未设置时视为 false（关闭）。 */
	public static final AttachmentType<Boolean> TAG_MODE = AttachmentRegistry.<Boolean>create(
			TAG_MODE_ATTACHMENT_ID,
			builder -> builder
					.persistent(Codec.BOOL)
					.syncWith(PacketCodecs.BOOL, AttachmentSyncPredicate.all()));

	private ContainerTags() {
	}

	/** 在模组入口调用，确保附件类型已注册。 */
	public static void register() {
		// 引用静态字段即触发附件注册；此方法仅用于显式表达初始化时机。
		@SuppressWarnings("unused")
		AttachmentType<Identifier> ignoredTag = CONTAINER_TAG;
		@SuppressWarnings("unused")
		AttachmentType<Boolean> ignoredMode = TAG_MODE;
	}

	// 支持的容器类型

	/** 当前 {@link BlockEntity} 是否为支持绑定标签的方块容器（含陷阱箱、大箱子）。 */
	public static boolean isSupported(BlockEntity blockEntity) {
		return blockEntity instanceof ChestBlockEntity
				|| blockEntity instanceof BarrelBlockEntity
				|| blockEntity instanceof ShulkerBoxBlockEntity;
	}

	/** 当前 {@link Entity} 是否为支持绑定标签的实体容器（运输矿车、箱船）。 */
	public static boolean isSupported(Entity entity) {
		return entity instanceof ChestMinecartEntity
				|| entity instanceof ChestBoatEntity;
	}

	// BlockEntity（此处标明为 ChestEntity 方块容器）

	/** 读取方块容器绑定的标签 ID；未绑定或容器类型不支持时返回 null。 */
	@Nullable
	public static Identifier getTag(BlockEntity blockEntity) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return null;
		}
		return resolveBlockTarget(blockEntity).getAttached(CONTAINER_TAG);
	}

	/** 读取方块容器绑定的 {@link SelectTag} 对象；未绑定或标签已被删除时返回 null。 */
	@Nullable
	public static SelectTag getSelectTag(BlockEntity blockEntity) {
		Identifier tagId = getTag(blockEntity);
		return tagId == null ? null : SelectTags.get().getTag(tagId);
	}

	/**
	 * 为方块容器设置标签；{@code tagId} 为 null 时清除绑定。
	 *
	 * @return 容器类型不支持，或 {@code tagId} 在 {@link SelectTags} 中不存在时返回 false
	 */
	public static boolean setTag(BlockEntity blockEntity, @Nullable Identifier tagId) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		if (tagId != null && !SelectTags.get().exists(tagId)) {
			return false;
		}
		resolveBlockTarget(blockEntity).setAttached(CONTAINER_TAG, tagId);
		return true;
	}

	/** 清除方块容器的标签绑定；容器类型不支持时返回 false。 */
	public static boolean clearTag(BlockEntity blockEntity) {
		return setTag(blockEntity, null);
	}

	/** 方块容器是否已绑定标签（不校验标签是否仍存在）。 */
	public static boolean hasTag(BlockEntity blockEntity) {
		return getTag(blockEntity) != null;
	}

	/** 方块容器是否启用 ”按标签分类/存入“ 模式；未设置视为 false。 */
	public static boolean isTagModeEnabled(BlockEntity blockEntity) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		return Boolean.TRUE.equals(resolveBlockTarget(blockEntity).getAttached(TAG_MODE));
	}

	/** 设置方块容器的 “按标签分类/存入” 开关；不支持的容器返回 false。 */
	public static boolean setTagModeEnabled(BlockEntity blockEntity, boolean enabled) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		resolveBlockTarget(blockEntity).setAttached(TAG_MODE, enabled);
		return true;
	}

	// Entity（此处为实体容器）

	/** 读取实体容器绑定的标签 ID；未绑定或容器类型不支持时返回 null。 */
	@Nullable
	public static Identifier getTag(Entity entity) {
		if (entity == null || !isSupported(entity)) {
			return null;
		}
		return entity.getAttached(CONTAINER_TAG);
	}

	/** 读取实体容器绑定的 {@link SelectTag} 对象；未绑定或标签已被删除时返回 null。 */
	@Nullable
	public static SelectTag getSelectTag(Entity entity) {
		Identifier tagId = getTag(entity);
		return tagId == null ? null : SelectTags.get().getTag(tagId);
	}

	/**
	 * 为实体容器设置标签；{@code tagId} 为 null 时清除绑定。
	 *
	 * @return 容器类型不支持，或 {@code tagId} 在 {@link SelectTags} 中不存在时返回 false
	 */
	public static boolean setTag(Entity entity, @Nullable Identifier tagId) {
		if (entity == null || !isSupported(entity)) {
			return false;
		}
		if (tagId != null && !SelectTags.get().exists(tagId)) {
			return false;
		}
		entity.setAttached(CONTAINER_TAG, tagId);
		return true;
	}

	/** 清除实体容器的标签绑定；容器类型不支持时返回 false。 */
	public static boolean clearTag(Entity entity) {
		return setTag(entity, null);
	}

	/** 实体容器是否已绑定标签（不校验标签是否仍存在）。 */
	public static boolean hasTag(Entity entity) {
		return getTag(entity) != null;
	}

	/** 实体容器是否启用 “按标签分类/存入” 模式；未设置视为 false。 */
	public static boolean isTagModeEnabled(Entity entity) {
		if (entity == null || !isSupported(entity)) {
			return false;
		}
		return Boolean.TRUE.equals(entity.getAttached(TAG_MODE));
	}

	/** 设置实体容器的 “按标签分类/存入” 开关；不支持的容器返回 false。 */
	public static boolean setTagModeEnabled(Entity entity, boolean enabled) {
		if (entity == null || !isSupported(entity)) {
			return false;
		}
		entity.setAttached(TAG_MODE, enabled);
		return true;
	}

	// DoubleChest（大箱子）

	/** 把方块容器解析为实际承载附件的对象：大箱子统一到主半箱，其余容器返回自身。 */
	private static BlockEntity resolveBlockTarget(BlockEntity blockEntity) {
		if (blockEntity instanceof ChestBlockEntity chest) {
			return getMainChest(chest);
		}
		return blockEntity;
	}

	/**
	 * 取得大箱子中稳定的对象（原版 {@code DoubleBlockProperties.Type.FIRST}，即 RIGHT 那半）。
	 * 单箱、世界为空或配对失败时返回自身。
	 */
	private static ChestBlockEntity getMainChest(ChestBlockEntity chest) {
		World world = chest.getWorld();
		if (world == null) {
			return chest;
		}
		BlockPos pos = chest.getPos();
		BlockState state = world.getBlockState(pos);
		if (!(state.getBlock() instanceof ChestBlock chestBlock)) {
			return chest;
		}
		if (state.get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE) {
			return chest;
		}
		// ignoreBlocked = true：即使某一半被方块/猫挡住，也仍视为同一个大箱子
		return chestBlock.getBlockEntitySource(state, world, pos, true).apply(
				new DoubleBlockProperties.PropertyRetriever<ChestBlockEntity, ChestBlockEntity>() {
					@Override
					public ChestBlockEntity getFromBoth(ChestBlockEntity first, ChestBlockEntity second) {
						return first;
					}

					@Override
					public ChestBlockEntity getFrom(ChestBlockEntity single) {
						return single;
					}

					@Override
					public ChestBlockEntity getFallback() {
						return chest;
					}
				});
	}

	// 坐标状态存储 ------ 暂时无用
	/*
	 * 直到亲自用活塞测试推动箱子后，我才意识到，容器的坐标通常其实是不会更改的，这说明纯使用坐标存储我们的tag的方案是完全可行且稳定的。
	 * 但是，考虑到代码的健壮性，我决定在目前保留原先设计的同时，将坐标状态存储的功能也保留在代码中，作为日后更新的方向和技术存储。
	 * 
	 */

	/** 用于输出格式化 JSON 的 Gson 实例。 */
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** 坐标状态配置文件名 --- containertags.json */
	private static final String CONTAINER_TAGS_FILE_NAME = "containertags.json";
	/** JSON 根对象中容器状态数组的键名。 */
	private static final String JSON_CONTAINERS = "containers";
	/** 单个条目中维度字段的键名。 */
	private static final String JSON_DIMENSION = "dimension";
	/** 单个条目中坐标字段的键名。 */
	private static final String JSON_WORLDPOS = "worldpos";
	/** 单个条目中使用的标签 ID 字段的键名。 */
	private static final String JSON_ID_THAT_USED = "id_that_used";
	/** 单个条目中标签模式开关字段的键名。 */
	private static final String JSON_TAG_MODE = "tag_mode";

	/**
	 * 方块容器的坐标状态条目（对应 containertags.json 中 {@code containers} 数组的一项）。
	 *
	 * @param dimension  维度 ID，如 {@code minecraft:overworld}
	 * @param worldpos   方块坐标，格式 {@code "x,y,z"}
	 * @param idThatUsed 该容器绑定的标签 ID；无标签时为空字符串
	 * @param tagMode    「按标签分类/存入」开关状态
	 */
	public record ContainerPositionAndState(String dimension, String worldpos, String idThatUsed, boolean tagMode) {
	}

	/**
	 * 计算容器坐标状态配置文件的路径。
	 *
	 * @return <code>&lt;config&gt;/simple-container-selector/containertags.json</code>
	 */
	public static Path containerTagsConfigPath() {
		return FabricLoader.getInstance().getConfigDir()
				.resolve(SimpleContainerSelector.MOD_ID)
				.resolve(CONTAINER_TAGS_FILE_NAME);
	}

	/**
	 * 把指定方块容器所在坐标的状态写入 containertags.json。
	 *
	 * <p>
	 * 以 <code>dimension + worldpos</code> 为主键：已存在同坐标条目时保持原内容不变并返回
	 * <code>true</code>；
	 * 不存在时新增一条初始条目（<code>id_that_used = ""</code>、<code>tag_mode = false</code>）。
	 * </p>
	 *
	 * @param world 容器所在世界（用于取维度 ID 与方块实体）
	 * @param pos   容器坐标
	 * @return 写入成功（或条目已存在）时返回 <code>true</code>；参数为空、方块实体不存在或不是受支持容器、
	 *         以及文件写入失败时返回 <code>false</code>
	 */
	public static boolean containerBlockPositionSet(World world, BlockPos pos) {
		if (world == null || pos == null) {
			return false;
		}
		BlockEntity blockEntity = world.getBlockEntity(pos);
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		String dimension = world.getRegistryKey().getValue().toString();
		String worldpos = formatWorldPos(pos);
		List<ContainerPositionAndState> states = loadContainerPositionStates();
		for (ContainerPositionAndState state : states) {
			if (state.dimension().equals(dimension) && state.worldpos().equals(worldpos)) {
				return true;
			}
		}
		states.add(new ContainerPositionAndState(dimension, worldpos, "", false));
		return saveContainerPositionStates(states);
	}

	/**
	 * 读取 containertags.json 中已记录的全部方块容器坐标状态。
	 *
	 * @return 只读状态列表快照；文件不存在、为空或无有效条目时返回空列表
	 */
	public static List<ContainerPositionAndState> containerBlockPositionGet() {
		return Collections.unmodifiableList(loadContainerPositionStates());
	}

	/**
	 * 删除被摧毁容器在 containertags.json 中对应的键值条目（应对容器被摧毁时的清理入口）。
	 *
	 * <p>
	 * 以 <code>dimension + worldpos</code> 为主键定位并移除条目。与
	 * {@link #containerBlockPositionSet(World, BlockPos)}
	 * 不同，本方法<b>不要求</b>该位置此刻仍存在方块实体
	 * （容器被破坏后调用时方块实体往往已被移除）。
	 * </p>
	 *
	 * @param world 被摧毁容器所在的世界（用于取维度 ID）
	 * @param pos   被摧毁容器的坐标
	 * @return 条目已删除并写回文件时返回 <code>true</code>；该坐标本就没有记录时也视为成功返回
	 *         <code>true</code>（幂等）；参数为空或文件写入失败时返回 <code>false</code>
	 */
	public static boolean deleteContainerTags(World world, BlockPos pos) {
		if (world == null || pos == null) {
			return false;
		}
		String dimension = world.getRegistryKey().getValue().toString();
		String worldpos = formatWorldPos(pos);
		List<ContainerPositionAndState> states = loadContainerPositionStates();
		boolean removed = states.removeIf(state -> state.dimension().equals(dimension)
				&& state.worldpos().equals(worldpos));
		if (!removed) {
			return true;
		}
		return saveContainerPositionStates(states);
	}

	/** 把方块坐标格式化为 {@code "x,y,z"}。 */
	private static String formatWorldPos(BlockPos pos) {
		return pos.getX() + "," + pos.getY() + "," + pos.getZ();
	}

	/** 从 containertags.json 读取全部容器坐标状态；读取或解析失败时返回空列表并记录日志。 */
	private static List<ContainerPositionAndState> loadContainerPositionStates() {
		List<ContainerPositionAndState> states = new ArrayList<>();
		Path path = containerTagsConfigPath();
		if (!Files.exists(path)) {
			return states;
		}
		try {
			String raw = Files.readString(path, StandardCharsets.UTF_8);
			if (raw.isBlank()) {
				return states;
			}
			JsonElement rootElement = JsonParser.parseString(raw);
			if (!rootElement.isJsonObject()) {
				return states;
			}
			JsonElement containersElement = rootElement.getAsJsonObject().get(JSON_CONTAINERS);
			if (containersElement == null || !containersElement.isJsonArray()) {
				return states;
			}
			for (JsonElement element : containersElement.getAsJsonArray()) {
				if (!element.isJsonObject()) {
					continue;
				}
				JsonObject object = element.getAsJsonObject();
				String dimension = getJsonString(object, JSON_DIMENSION);
				String worldpos = getJsonString(object, JSON_WORLDPOS);
				if (dimension == null || worldpos == null || dimension.isBlank() || worldpos.isBlank()) {
					continue;
				}
				String idThatUsed = getJsonString(object, JSON_ID_THAT_USED);
				if (idThatUsed == null) {
					idThatUsed = "";
				}
				boolean tagMode = false;
				JsonElement modeElement = object.get(JSON_TAG_MODE);
				if (modeElement != null && modeElement.isJsonPrimitive()
						&& modeElement.getAsJsonPrimitive().isBoolean()) {
					tagMode = modeElement.getAsBoolean();
				}
				states.add(new ContainerPositionAndState(dimension, worldpos, idThatUsed, tagMode));
			}
		} catch (Exception e) {
			SimpleContainerSelector.LOGGER.error("读取容器坐标状态配置失败：{}", path, e);
		}
		return states;
	}

	/** 把容器坐标状态列表写回 containertags.json；失败时记录日志并返回 false。 */
	private static boolean saveContainerPositionStates(List<ContainerPositionAndState> states) {
		Path path = containerTagsConfigPath();
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			JsonObject root = new JsonObject();
			JsonArray containersArray = new JsonArray();
			for (ContainerPositionAndState state : states) {
				JsonObject entry = new JsonObject();
				entry.addProperty(JSON_DIMENSION, state.dimension());
				entry.addProperty(JSON_WORLDPOS, state.worldpos());
				entry.addProperty(JSON_ID_THAT_USED, state.idThatUsed());
				entry.addProperty(JSON_TAG_MODE, state.tagMode());
				containersArray.add(entry);
			}
			root.add(JSON_CONTAINERS, containersArray);
			Files.writeString(path, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
			return true;
		} catch (IOException e) {
			SimpleContainerSelector.LOGGER.error("保存容器坐标状态配置失败：{}", path, e);
			return false;
		}
	}

	// 实体状态存储 ----- 暂时无用

	/** 实体状态配置文件名 --- containerentitytags.json */
	private static final String CONTAINER_ENTITY_TAGS_FILE_NAME = "containerentitytags.json";
	/** JSON 根对象中实体状态数组的键名。 */
	private static final String JSON_ENTITIES = "entities";
	/** 单个条目中实体 UUID 字段的键名。 */
	private static final String JSON_UUID = "uuid";

	/**
	 * 实体容器的状态条目（对应 containerentitytags.json 中 {@code entities} 数组的一项）。
	 *
	 * @param dimension  维度 ID，如 {@code minecraft:overworld}
	 * @param uuid       实体 UUID 字符串，如 {@code "0f8c...-..."}
	 * @param idThatUsed 该容器绑定的标签 ID；无标签时为空字符串
	 * @param tagMode    「按标签分类/存入」开关状态
	 */
	public record ContainerEntityAndState(String dimension, String uuid, String idThatUsed, boolean tagMode) {
	}

	/**
	 * 计算实体状态配置文件的路径。
	 *
	 * @return <code>&lt;config&gt;/simple-container-selector/containerentitytags.json</code>
	 */
	public static Path containerEntityTagsConfigPath() {
		return FabricLoader.getInstance().getConfigDir()
				.resolve(SimpleContainerSelector.MOD_ID)
				.resolve(CONTAINER_ENTITY_TAGS_FILE_NAME);
	}

	/**
	 * 把指定实体容器所在实体的状态写入 containerentitytags.json。
	 *
	 * <p>
	 * 以 <code>dimension + uuid</code> 为主键：已存在同 UUID 条目时保持原内容不变并返回
	 * <code>true</code>；不存在时新增一条初始条目（<code>id_that_used = ""</code>、
	 * <code>tag_mode = false</code>）。
	 * </p>
	 *
	 * @param world  实体所在世界（用于取维度 ID）
	 * @param entity 实体容器（运输矿车、箱船）
	 * @return 写入成功（或条目已存在）时返回 <code>true</code>；参数为空、实体不受支持或已被移除、
	 *         以及文件写入失败时返回 <code>false</code>
	 */
	public static boolean containerEntityUuidSet(World world, Entity entity) {
		if (world == null || entity == null || entity.isRemoved() || !isSupported(entity)) {
			return false;
		}
		String dimension = world.getRegistryKey().getValue().toString();
		String uuid = entity.getUuidAsString();
		List<ContainerEntityAndState> states = loadContainerEntityStates();
		for (ContainerEntityAndState state : states) {
			if (state.dimension().equals(dimension) && state.uuid().equals(uuid)) {
				return true;
			}
		}
		states.add(new ContainerEntityAndState(dimension, uuid, "", false));
		return saveContainerEntityStates(states);
	}

	/**
	 * 读取 containerentitytags.json 中已记录的全部实体容器状态。
	 *
	 * @return 只读状态列表快照；文件不存在、为空或无有效条目时返回空列表
	 */
	public static List<ContainerEntityAndState> containerEntityUuidGet() {
		return Collections.unmodifiableList(loadContainerEntityStates());
	}

	/**
	 * 删除被摧毁/移除的实体容器在 containerentitytags.json 中对应的键值条目。
	 *
	 * <p>
	 * 以 <code>dimension + uuid</code> 为主键定位并移除条目。与
	 * {@link #containerEntityUuidSet(World, Entity)} 不同，本方法<b>不要求</b>该实体此刻仍存在
	 * （实体被破坏/移除后调用时往往已经不在世界中）。
	 * </p>
	 *
	 * @param world 实体容器所在的世界（用于取维度 ID）
	 * @param uuid  被移除实体的 UUID
	 * @return 条目已删除并写回文件时返回 <code>true</code>；该 UUID 本就没有记录时也视为成功返回
	 *         <code>true</code>（幂等）；参数为空或文件写入失败时返回 <code>false</code>
	 */
	public static boolean deleteContainerEntityTags(World world, UUID uuid) {
		if (world == null || uuid == null) {
			return false;
		}
		String dimension = world.getRegistryKey().getValue().toString();
		String uuidString = uuid.toString();
		List<ContainerEntityAndState> states = loadContainerEntityStates();
		boolean removed = states.removeIf(state -> state.dimension().equals(dimension)
				&& state.uuid().equals(uuidString));
		if (!removed) {
			return true;
		}
		return saveContainerEntityStates(states);
	}

	/** 从 containerentitytags.json 读取全部实体容器状态；读取或解析失败时返回空列表并记录日志。 */
	private static List<ContainerEntityAndState> loadContainerEntityStates() {
		List<ContainerEntityAndState> states = new ArrayList<>();
		Path path = containerEntityTagsConfigPath();
		if (!Files.exists(path)) {
			return states;
		}
		try {
			String raw = Files.readString(path, StandardCharsets.UTF_8);
			if (raw.isBlank()) {
				return states;
			}
			JsonElement rootElement = JsonParser.parseString(raw);
			if (!rootElement.isJsonObject()) {
				return states;
			}
			JsonElement entitiesElement = rootElement.getAsJsonObject().get(JSON_ENTITIES);
			if (entitiesElement == null || !entitiesElement.isJsonArray()) {
				return states;
			}
			for (JsonElement element : entitiesElement.getAsJsonArray()) {
				if (!element.isJsonObject()) {
					continue;
				}
				JsonObject object = element.getAsJsonObject();
				String dimension = getJsonString(object, JSON_DIMENSION);
				String uuid = getJsonString(object, JSON_UUID);
				if (dimension == null || uuid == null || dimension.isBlank() || uuid.isBlank()) {
					continue;
				}
				String idThatUsed = getJsonString(object, JSON_ID_THAT_USED);
				if (idThatUsed == null) {
					idThatUsed = "";
				}
				boolean tagMode = false;
				JsonElement modeElement = object.get(JSON_TAG_MODE);
				if (modeElement != null && modeElement.isJsonPrimitive()
						&& modeElement.getAsJsonPrimitive().isBoolean()) {
					tagMode = modeElement.getAsBoolean();
				}
				states.add(new ContainerEntityAndState(dimension, uuid, idThatUsed, tagMode));
			}
		} catch (Exception e) {
			SimpleContainerSelector.LOGGER.error("读取实体容器状态配置失败：{}", path, e);
		}
		return states;
	}

	/** 把实体容器状态列表写回 containerentitytags.json；失败时记录日志并返回 false。 */
	private static boolean saveContainerEntityStates(List<ContainerEntityAndState> states) {
		Path path = containerEntityTagsConfigPath();
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			JsonObject root = new JsonObject();
			JsonArray entitiesArray = new JsonArray();
			for (ContainerEntityAndState state : states) {
				JsonObject entry = new JsonObject();
				entry.addProperty(JSON_DIMENSION, state.dimension());
				entry.addProperty(JSON_UUID, state.uuid());
				entry.addProperty(JSON_ID_THAT_USED, state.idThatUsed());
				entry.addProperty(JSON_TAG_MODE, state.tagMode());
				entitiesArray.add(entry);
			}
			root.add(JSON_ENTITIES, entitiesArray);
			Files.writeString(path, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
			return true;
		} catch (IOException e) {
			SimpleContainerSelector.LOGGER.error("保存实体容器状态配置失败：{}", path, e);
			return false;
		}
	}

	/** 从 JSON 对象中读取字符串字段；字段不存在、为 null 或不是原始类型时返回 null。 */
	@Nullable
	private static String getJsonString(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive()) {
			return null;
		}
		return element.getAsString();
	}
}
