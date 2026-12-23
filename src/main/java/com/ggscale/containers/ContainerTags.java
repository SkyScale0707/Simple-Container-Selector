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

import com.ggscale.SimpleContainerSelector;
import com.ggscale.selectTags.SelectTag;
import com.ggscale.selectTags.SelectTags;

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
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 容器与 {@link SelectTag} 的绑定关系存储。
 *
 * <p>
 * 1.20.1 采用纯客户端 JSON 方案：不依赖 1.20.5+ 的 Fabric Data Attachment API，
 * 也不向方块实体/实体 NBT 写入额外数据。方块容器按 {@code dimension + worldpos}、
 * 实体容器按 {@code uuid} 保存到存档目录下的
 * {@code <save>/simple-container-selector/containertags.json} 与
 * {@code <save>/simple-container-selector/containerentitytags.json}。
 * </p>
 *
 * <p>
 * 容器状态不再因为打开容器界面而自动记录：只有用户首次把 {@code tag_mode} 设为
 * {@code true}，或显式给容器绑定标签时，才会创建并持久化状态条目。
 * </p>
 *
 * <p>
 * 受支持的容器：箱子/陷阱箱（含大箱子）、木桶、潜影盒、运输矿车、箱船。
 * 大箱子统一归并到原版 {@code FIRST}（RIGHT）主半箱的坐标，因此两半共享同一份绑定。
 * </p>
 */
public final class ContainerTags {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** 为容器方块实体准备 */
	private static final String CONTAINER_TAGS_FILE_NAME = "containertags.json";
	/** 为容器实体准备 */
	private static final String CONTAINER_ENTITY_TAGS_FILE_NAME = "containerentitytags.json";

	private static final String JSON_CONTAINERS = "containers";
	private static final String JSON_ENTITIES = "entities";
	private static final String JSON_DIMENSION = "dimension";
	private static final String JSON_WORLDPOS = "worldpos";
	private static final String JSON_UUID = "uuid";
	private static final String JSON_ID_THAT_USED = "id_that_used";
	private static final String JSON_TAG_MODE = "tag_mode";

	// 内存中缓存的两份容器状态
	/** 方块容器状态列表 {@code containers} 数组的一项） */
	private static final List<ContainerPositionAndState> POSITION_STATES = new ArrayList<>();
	/** 实体容器状态列表 {@code entities} 数组的一项） */
	private static final List<ContainerEntityAndState> ENTITY_STATES = new ArrayList<>();

	/** 当前存档下的 {@code <save>/simple-container-selector} 目录；未绑定存档时为 null。 */
	@Nullable
	private static Path activeSaveDirectory;
	private static boolean loaded = false;

	/** 纯客户端环境下由客户端入口提供的存档根目录解析器（整合服使用）。 */
	@FunctionalInterface
	public interface SaveRootProvider {
		@Nullable
		Path getSaveRoot();
	}

	@Nullable
	private static volatile SaveRootProvider saveRootProvider;

	private ContainerTags() {
	}

	/** 方块容器的坐标状态条目（对应 containertags.json 中 {@code containers} 数组的一项）。 */
	public record ContainerPositionAndState(String dimension, String worldpos, String idThatUsed, boolean tagMode) {
	}

	/**
	 * 实体容器的状态条目（对应 containerentitytags.json 中 {@code entities} 数组的一项）。
	 * {@code uuid} 是实体存在期间的持久身份；{@code dimension} 仅记录最近所在维度，不参与查找。
	 */
	public record ContainerEntityAndState(String dimension, String uuid, String idThatUsed, boolean tagMode) {
	}

	/** 在模组入口调用：重置内存状态。容器状态文件在进入存档时再按存档目录加载。 */
	public static synchronized void register() {
		POSITION_STATES.clear();
		ENTITY_STATES.clear();
		activeSaveDirectory = null;
		loaded = false;
	}

	/**
	 * 注册纯客户端存档根目录解析器。整合服环境下由客户端入口提供
	 * {@code MinecraftClient.getServer().getSavePath(WorldSavePath.ROOT)}。
	 */
	public static void setSaveRootProvider(@Nullable SaveRootProvider provider) {
		saveRootProvider = provider;
	}

	/**
	 * 绑定当前存档目录并加载其中的容器状态文件。
	 *
	 * @param saveRoot 存档根目录（通常是 {@code <gameDir>/saves/<world>}）
	 * @return 是否成功绑定到存档目录
	 */
	public static synchronized boolean bindSaveDirectory(@Nullable Path saveRoot) {
		if (saveRoot == null) {
			if (activeSaveDirectory != null) {
				saveContainerPositionStates();
				saveContainerEntityStates();
				POSITION_STATES.clear();
				ENTITY_STATES.clear();
				activeSaveDirectory = null;
				loaded = true;
			}
			return false;
		}

		Path newDirectory = saveRoot.resolve(SimpleContainerSelector.MOD_ID).normalize();
		if (newDirectory.equals(activeSaveDirectory)) {
			if (!loaded) {
				loadContainerStateFiles();
			}
			return true;
		}

		if (activeSaveDirectory != null) {
			saveContainerPositionStates();
			saveContainerEntityStates();
		}
		POSITION_STATES.clear();
		ENTITY_STATES.clear();
		activeSaveDirectory = newDirectory;
		loadContainerStateFiles();
		return true;
	}

	@Nullable
	private static Path resolveSaveRoot(@Nullable World world) {
		if (world != null) {
			MinecraftServer server = world.getServer();
			if (server != null) {
				return server.getSavePath(WorldSavePath.ROOT);
			}
		}
		SaveRootProvider provider = saveRootProvider;
		return provider == null ? null : provider.getSaveRoot();
	}

	private static synchronized boolean ensureSaveDirectoryForWorld(@Nullable World world) {
		return bindSaveDirectory(resolveSaveRoot(world));
	}

	private static synchronized void refreshSaveDirectoryFromProvider() {
		SaveRootProvider provider = saveRootProvider;
		if (provider != null) {
			bindSaveDirectory(provider.getSaveRoot());
		}
	}

	// 文件路径

	@Nullable
	public static synchronized Path containerTagsConfigPath() {
		return activeSaveDirectory == null ? null : activeSaveDirectory.resolve(CONTAINER_TAGS_FILE_NAME);
	}

	@Nullable
	public static synchronized Path containerEntityTagsConfigPath() {
		return activeSaveDirectory == null ? null : activeSaveDirectory.resolve(CONTAINER_ENTITY_TAGS_FILE_NAME);
	}

	/** 当前方块实体是否为支持绑定标签的方块容器（含陷阱箱、大箱子）。 */
	public static boolean isSupported(BlockEntity blockEntity) {
		return blockEntity instanceof ChestBlockEntity
				|| blockEntity instanceof BarrelBlockEntity
				|| blockEntity instanceof ShulkerBoxBlockEntity;
	}

	/** 当前实体是否为支持绑定标签的实体容器（运输矿车、箱船）。 */
	public static boolean isSupported(Entity entity) {
		return entity instanceof ChestMinecartEntity
				|| entity instanceof ChestBoatEntity;
	}

	/**
	 * 把方块容器坐标归一化为稳定的主半箱坐标。
	 * 大箱子统一使用原版 {@code FIRST}（RIGHT）半箱；单箱、木桶、潜影盒返回原坐标。
	 */
	public static BlockPos resolveBlockPosition(@Nullable World world, @Nullable BlockPos pos) {
		if (world == null || pos == null) {
			return pos;
		}
		BlockEntity blockEntity = world.getBlockEntity(pos);
		if (!(blockEntity instanceof ChestBlockEntity chest)) {
			return pos;
		}
		BlockState state = world.getBlockState(pos);
		if (!(state.getBlock() instanceof ChestBlock chestBlock)) {
			return pos;
		}
		if (state.get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE) {
			return pos;
		}
		return chestBlock.getBlockEntitySource(state, world, pos, true).apply(
				new DoubleBlockProperties.PropertyRetriever<ChestBlockEntity, BlockPos>() {
					@Override
					public BlockPos getFromBoth(ChestBlockEntity first, ChestBlockEntity second) {
						return first.getPos();
					}

					@Override
					public BlockPos getFrom(ChestBlockEntity single) {
						return single.getPos();
					}

					@Override
					public BlockPos getFallback() {
						return chest.getPos();
					}
				});
	}

	// ---------------------------------------------------------------------
	// BlockEntity / Entity 兼容入口（内部全部转为纯客户端坐标 / UUID 存储）
	// ---------------------------------------------------------------------

	@Nullable
	public static Identifier getTag(@Nullable BlockEntity blockEntity) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return null;
		}
		return getTag(blockEntity.getWorld(), blockEntity.getPos());
	}

	@Nullable
	public static SelectTag getSelectTag(@Nullable BlockEntity blockEntity) {
		Identifier tagId = getTag(blockEntity);
		return tagId == null ? null : SelectTags.get().getTag(tagId);
	}

	public static boolean setTag(@Nullable BlockEntity blockEntity, @Nullable Identifier tagId) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		return setTag(blockEntity.getWorld(), blockEntity.getPos(), tagId);
	}

	public static boolean clearTag(@Nullable BlockEntity blockEntity) {
		return setTag(blockEntity, null);
	}

	public static boolean hasTag(@Nullable BlockEntity blockEntity) {
		return getTag(blockEntity) != null;
	}

	public static boolean isTagModeEnabled(@Nullable BlockEntity blockEntity) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		return isTagModeEnabled(blockEntity.getWorld(), blockEntity.getPos());
	}

	public static boolean setTagModeEnabled(@Nullable BlockEntity blockEntity, boolean enabled) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		return setTagModeEnabled(blockEntity.getWorld(), blockEntity.getPos(), enabled);
	}

	@Nullable
	public static Identifier getTag(@Nullable Entity entity) {
		if (entity == null || entity.isRemoved() || !entity.isAlive() || !isSupported(entity)) {
			return null;
		}
		return getTag(entity.getWorld(), entity.getUuid());
	}

	@Nullable
	public static SelectTag getSelectTag(@Nullable Entity entity) {
		Identifier tagId = getTag(entity);
		return tagId == null ? null : SelectTags.get().getTag(tagId);
	}

	public static boolean setTag(@Nullable Entity entity, @Nullable Identifier tagId) {
		if (entity == null || entity.isRemoved() || !entity.isAlive() || !isSupported(entity)) {
			return false;
		}
		return setTag(entity.getWorld(), entity.getUuid(), tagId);
	}

	public static boolean clearTag(@Nullable Entity entity) {
		return setTag(entity, null);
	}

	public static boolean hasTag(@Nullable Entity entity) {
		return getTag(entity) != null;
	}

	public static boolean isTagModeEnabled(@Nullable Entity entity) {
		if (entity == null || entity.isRemoved() || !entity.isAlive() || !isSupported(entity)) {
			return false;
		}
		return isTagModeEnabled(entity.getWorld(), entity.getUuid());
	}

	public static boolean setTagModeEnabled(@Nullable Entity entity, boolean enabled) {
		if (entity == null || entity.isRemoved() || !entity.isAlive() || !isSupported(entity)) {
			return false;
		}
		return setTagModeEnabled(entity.getWorld(), entity.getUuid(), enabled);
	}

	// ---------------------------------------------------------------------
	// 方块容器：dimension + worldpos
	// ---------------------------------------------------------------------

	/** 读取指定方块容器坐标绑定的标签 ID。 */
	@Nullable
	public static synchronized Identifier getTag(@Nullable World world, @Nullable BlockPos pos) {
		if (world == null || pos == null || !ensureSaveDirectoryForWorld(world)) {
			return null;
		}
		BlockPos targetPos = resolveBlockPosition(world, pos);
		if (targetPos == null) {
			return null;
		}
		ContainerPositionAndState state = findPositionState(world, targetPos);
		return state == null ? null : parseIdentifier(state.idThatUsed());
	}

	public static synchronized boolean setTag(@Nullable World world, @Nullable BlockPos pos,
			@Nullable Identifier tagId) {
		if (world == null || pos == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		BlockPos targetPos = resolveBlockPosition(world, pos);
		BlockEntity blockEntity = targetPos == null ? null : world.getBlockEntity(targetPos);
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		if (tagId != null && !SelectTags.get().exists(tagId)) {
			return false;
		}
		String dimension = dimensionId(world);
		String worldpos = formatWorldPos(targetPos);
		String serializedTag = tagId == null ? "" : tagId.toString();
		ContainerPositionAndState existing = findPositionState(dimension, worldpos);
		if (existing == null && tagId == null) {
			return true;
		}
		ContainerPositionAndState updated = new ContainerPositionAndState(
				dimension, worldpos, serializedTag, existing != null && existing.tagMode());
		if (existing == null) {
			POSITION_STATES.add(updated);
		} else {
			POSITION_STATES.set(POSITION_STATES.indexOf(existing), updated);
		}
		return saveContainerPositionStates();
	}

	public static synchronized boolean isTagModeEnabled(@Nullable World world, @Nullable BlockPos pos) {
		if (world == null || pos == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		BlockPos targetPos = resolveBlockPosition(world, pos);
		ContainerPositionAndState state = targetPos == null ? null : findPositionState(world, targetPos);
		return state != null && state.tagMode();
	}

	public static synchronized boolean setTagModeEnabled(@Nullable World world, @Nullable BlockPos pos,
			boolean enabled) {
		if (world == null || pos == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		BlockPos targetPos = resolveBlockPosition(world, pos);
		BlockEntity blockEntity = targetPos == null ? null : world.getBlockEntity(targetPos);
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		String dimension = dimensionId(world);
		String worldpos = formatWorldPos(targetPos);
		ContainerPositionAndState existing = findPositionState(dimension, worldpos);
		if (existing == null && !enabled) {
			return true;
		}
		ContainerPositionAndState updated = new ContainerPositionAndState(
				dimension, worldpos, existing == null ? "" : existing.idThatUsed(), enabled);
		if (existing == null) {
			POSITION_STATES.add(updated);
		} else {
			POSITION_STATES.set(POSITION_STATES.indexOf(existing), updated);
		}
		return saveContainerPositionStates();
	}

	// ---------------------------------------------------------------------
	// 实体容器：UUID（实体存在期间的持久身份）
	// ---------------------------------------------------------------------

	@Nullable
	public static synchronized Identifier getTag(@Nullable World world, @Nullable UUID uuid) {
		if (world == null || uuid == null || !ensureSaveDirectoryForWorld(world)) {
			return null;
		}
		ContainerEntityAndState state = findEntityState(uuid.toString());
		return state == null ? null : parseIdentifier(state.idThatUsed());
	}

	public static synchronized boolean setTag(@Nullable World world, @Nullable UUID uuid, @Nullable Identifier tagId) {
		if (world == null || uuid == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		if (tagId != null && !SelectTags.get().exists(tagId)) {
			return false;
		}
		String dimension = dimensionId(world);
		String uuidString = uuid.toString();
		ContainerEntityAndState existing = findEntityState(uuidString);
		if (existing == null && tagId == null) {
			return true;
		}
		ContainerEntityAndState updated = new ContainerEntityAndState(
				dimension, uuidString, tagId == null ? "" : tagId.toString(),
				existing != null && existing.tagMode());
		if (existing == null) {
			ENTITY_STATES.add(updated);
		} else {
			ENTITY_STATES.set(ENTITY_STATES.indexOf(existing), updated);
		}
		return saveContainerEntityStates();
	}

	public static synchronized boolean isTagModeEnabled(@Nullable World world, @Nullable UUID uuid) {
		if (world == null || uuid == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		ContainerEntityAndState state = findEntityState(uuid.toString());
		return state != null && state.tagMode();
	}

	public static synchronized boolean setTagModeEnabled(@Nullable World world, @Nullable UUID uuid, boolean enabled) {
		if (world == null || uuid == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		String dimension = dimensionId(world);
		String uuidString = uuid.toString();
		ContainerEntityAndState existing = findEntityState(uuidString);
		if (existing == null && !enabled) {
			return true;
		}
		ContainerEntityAndState updated = new ContainerEntityAndState(
				dimension, uuidString, existing == null ? "" : existing.idThatUsed(), enabled);
		if (existing == null) {
			ENTITY_STATES.add(updated);
		} else {
			ENTITY_STATES.set(ENTITY_STATES.indexOf(existing), updated);
		}
		return saveContainerEntityStates();
	}

	// ---------------------------------------------------------------------
	// 运行时记录 / 清理 / 读写 API
	// ---------------------------------------------------------------------

	/**
	 * 兼容入口：确认方块容器已有状态，不自动创建空条目。
	 * 新条目只会在用户首次设置 {@code tag_mode = true} 或显式绑定标签时创建。
	 */
	public static synchronized boolean containerBlockPositionSet(@Nullable World world, @Nullable BlockPos pos) {
		if (world == null || pos == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		BlockPos targetPos = resolveBlockPosition(world, pos);
		BlockEntity blockEntity = targetPos == null ? null : world.getBlockEntity(targetPos);
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		return findPositionState(world, targetPos) != null;
	}

	/** 读取 containertags.json 中已记录的全部方块容器坐标状态。 */
	public static synchronized List<ContainerPositionAndState> containerBlockPositionGet() {
		ensureLoaded();
		return Collections.unmodifiableList(new ArrayList<>(POSITION_STATES));
	}

	/** 删除被摧毁方块容器在 containertags.json 中对应的条目（幂等）。 */
	public static synchronized boolean deleteContainerTags(@Nullable World world, @Nullable BlockPos pos) {
		if (world == null || pos == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		String dimension = dimensionId(world);
		String raw = formatWorldPos(pos);
		BlockPos resolved = resolveBlockPosition(world, pos);
		String normalized = resolved == null ? null : formatWorldPos(resolved);
		boolean removed = POSITION_STATES.removeIf(state -> state.dimension().equals(dimension)
				&& (state.worldpos().equals(raw) || state.worldpos().equals(normalized)));
		if (!removed) {
			return true;
		}
		return saveContainerPositionStates();
	}

	/**
	 * 兼容入口：确认实体容器已有状态，不自动创建空条目。
	 * 新条目只会在用户首次设置 {@code tag_mode = true} 或显式绑定标签时创建。
	 */
	public static synchronized boolean containerEntityUuidSet(@Nullable World world, @Nullable Entity entity) {
		if (world == null || entity == null || entity.isRemoved() || !entity.isAlive()
				|| !isSupported(entity) || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		return findEntityState(entity.getUuidAsString()) != null;
	}

	/** 读取 containerentitytags.json 中已记录的全部实体容器状态。 */
	public static synchronized List<ContainerEntityAndState> containerEntityUuidGet() {
		ensureLoaded();
		return Collections.unmodifiableList(new ArrayList<>(ENTITY_STATES));
	}

	/** 删除已不再存在的实体容器在 containerentitytags.json 中对应的条目（幂等）。 */
	public static synchronized boolean deleteContainerEntityTags(@Nullable World world, @Nullable UUID uuid) {
		if (world == null || uuid == null || !ensureSaveDirectoryForWorld(world)) {
			return false;
		}
		String uuidString = uuid.toString();
		boolean removed = ENTITY_STATES.removeIf(state -> state.uuid().equals(uuidString));
		if (!removed) {
			return true;
		}
		return saveContainerEntityStates();
	}

	/** 把内存中的两份容器状态一并写入当前存档目录，由 {@link SelectTags#saveNow()} 等写入流程调用。 */
	public static synchronized void saveContainerStateFiles() {
		refreshSaveDirectoryFromProvider();
		if (activeSaveDirectory == null) {
			return;
		}
		saveContainerPositionStates();
		saveContainerEntityStates();
	}

	// ---------------------------------------------------------------------
	// 加载 / 保存
	// ---------------------------------------------------------------------

	/** 从当前已绑定存档目录加载两份容器状态文件。 */
	public static synchronized void loadContainerStateFiles() {
		POSITION_STATES.clear();
		ENTITY_STATES.clear();
		if (activeSaveDirectory == null) {
			loaded = true;
			return;
		}
		loadContainerPositionStates();
		loadContainerEntityStates();
		loaded = true;
	}

	private static synchronized void ensureLoaded() {
		refreshSaveDirectoryFromProvider();
		if (!loaded && activeSaveDirectory != null) {
			loadContainerStateFiles();
		}
	}

	private static void loadContainerPositionStates() {
		Path path = containerTagsConfigPath();
		if (path == null || !Files.exists(path)) {
			return;
		}
		try {
			String content = Files.readString(path, StandardCharsets.UTF_8);
			if (content.isBlank()) {
				return;
			}
			JsonElement rootElement = JsonParser.parseString(content);
			if (!rootElement.isJsonObject()) {
				SimpleContainerSelector.LOGGER.warn("忽略格式错误的容器状态配置 {}：根节点必须是 JSON 对象", path);
				return;
			}
			JsonElement containersElement = rootElement.getAsJsonObject().get(JSON_CONTAINERS);
			if (containersElement == null || !containersElement.isJsonArray()) {
				return;
			}
			for (JsonElement element : containersElement.getAsJsonArray()) {
				if (!element.isJsonObject()) {
					continue;
				}
				JsonObject entry = element.getAsJsonObject();
				String dimension = getString(entry, JSON_DIMENSION);
				String worldpos = getString(entry, JSON_WORLDPOS);
				if (dimension == null || dimension.isBlank() || worldpos == null || worldpos.isBlank()) {
					continue;
				}
				String idThatUsed = getString(entry, JSON_ID_THAT_USED);
				boolean tagMode = getBoolean(entry, JSON_TAG_MODE);
				if (findPositionState(dimension, worldpos) == null) {
					POSITION_STATES.add(new ContainerPositionAndState(
							dimension, worldpos, idThatUsed == null ? "" : idThatUsed, tagMode));
				}
			}
		} catch (Exception e) {
			SimpleContainerSelector.LOGGER.error("加载容器坐标状态配置失败：{}", path, e);
		}
	}

	private static void loadContainerEntityStates() {
		Path path = containerEntityTagsConfigPath();
		if (path == null || !Files.exists(path)) {
			return;
		}
		try {
			String content = Files.readString(path, StandardCharsets.UTF_8);
			if (content.isBlank()) {
				return;
			}
			JsonElement rootElement = JsonParser.parseString(content);
			if (!rootElement.isJsonObject()) {
				SimpleContainerSelector.LOGGER.warn("忽略格式错误的实体容器状态配置 {}：根节点必须是 JSON 对象", path);
				return;
			}
			JsonElement entitiesElement = rootElement.getAsJsonObject().get(JSON_ENTITIES);
			if (entitiesElement == null || !entitiesElement.isJsonArray()) {
				return;
			}
			for (JsonElement element : entitiesElement.getAsJsonArray()) {
				if (!element.isJsonObject()) {
					continue;
				}
				JsonObject entry = element.getAsJsonObject();
				String dimension = getString(entry, JSON_DIMENSION);
				String uuid = getString(entry, JSON_UUID);
				if (dimension == null || dimension.isBlank() || uuid == null || uuid.isBlank()) {
					continue;
				}
				String idThatUsed = getString(entry, JSON_ID_THAT_USED);
				boolean tagMode = getBoolean(entry, JSON_TAG_MODE);
				String normalizedId = idThatUsed == null ? "" : idThatUsed;
				int existingIndex = findEntityStateIndex(uuid);
				if (existingIndex < 0) {
					ENTITY_STATES.add(new ContainerEntityAndState(dimension, uuid, normalizedId, tagMode));
				} else {
					// 兼容旧版按 dimension + uuid 写入时可能产生的重复条目：
					// UUID 是实体身份，合并为一个条目；优先保留非空标签，tag_mode 取 OR。
					ContainerEntityAndState existing = ENTITY_STATES.get(existingIndex);
					String mergedId = normalizedId.isEmpty() ? existing.idThatUsed() : normalizedId;
					boolean mergedMode = existing.tagMode() || tagMode;
					ENTITY_STATES.set(existingIndex,
							new ContainerEntityAndState(dimension, uuid, mergedId, mergedMode));
				}
			}
		} catch (Exception e) {
			SimpleContainerSelector.LOGGER.error("加载实体容器状态配置失败：{}", path, e);
		}
	}

	private static boolean saveContainerPositionStates() {
		Path path = containerTagsConfigPath();
		if (path == null) {
			return false;
		}
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			JsonObject root = new JsonObject();
			JsonArray containersArray = new JsonArray();
			for (ContainerPositionAndState state : POSITION_STATES) {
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

	private static boolean saveContainerEntityStates() {
		Path path = containerEntityTagsConfigPath();
		if (path == null) {
			return false;
		}
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			JsonObject root = new JsonObject();
			JsonArray entitiesArray = new JsonArray();
			for (ContainerEntityAndState state : ENTITY_STATES) {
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

	// ---------------------------------------------------------------------
	// 内部辅助
	// ---------------------------------------------------------------------

	private static String dimensionId(World world) {
		return world.getRegistryKey().getValue().toString();
	}

	private static String formatWorldPos(BlockPos pos) {
		return pos.getX() + "," + pos.getY() + "," + pos.getZ();
	}

	@Nullable
	private static ContainerPositionAndState findPositionState(World world, BlockPos pos) {
		return findPositionState(dimensionId(world), formatWorldPos(pos));
	}

	@Nullable
	private static ContainerPositionAndState findPositionState(String dimension, String worldpos) {
		for (ContainerPositionAndState state : POSITION_STATES) {
			if (state.dimension().equals(dimension) && state.worldpos().equals(worldpos)) {
				return state;
			}
		}
		return null;
	}

	@Nullable
	private static ContainerEntityAndState findEntityState(String uuid) {
		int index = findEntityStateIndex(uuid);
		return index < 0 ? null : ENTITY_STATES.get(index);
	}

	private static int findEntityStateIndex(String uuid) {
		for (int i = ENTITY_STATES.size() - 1; i >= 0; i--) {
			if (ENTITY_STATES.get(i).uuid().equals(uuid)) {
				return i;
			}
		}
		return -1;
	}

	@Nullable
	private static Identifier parseIdentifier(@Nullable String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		return Identifier.tryParse(raw);
	}

	@Nullable
	private static String getString(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive()) {
			return null;
		}
		return element.getAsString();
	}

	private static boolean getBoolean(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
			return false;
		}
		return element.getAsBoolean();
	}
}