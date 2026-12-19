package com.ggscale.containers;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;

import com.ggscale.SimpleContainerSelector;
import com.ggscale.selectTags.SelectTag;
import com.ggscale.selectTags.SelectTags;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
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
 * 容器的标签不是按坐标保存，而是挂在容器对象自身上（服务端权威、随存档持久化）：
 * <ul>
 * <li>方块容器（箱子/陷阱箱、木桶、潜影盒）：挂在 {@link BlockEntity} 的持久化附件上；</li>
 * <li>实体容器（运输矿车、箱船）：挂在 {@link Entity} 的持久化附件上，实体移动/区块卸载后仍然保留；</li>
 * <li>双箱：两个半箱统一读写<b>主半箱</b>（原版 {@code FIRST} 那半）上的附件，因此两半始终一致。</li>
 * </ul>
 *
 * <p>
 * 容器里只存标签的稳定 ID（{@link Identifier}），不存物品列表；修改标签名称或物品集合不影响已有容器绑定。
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

	/** 「按标签分类/存入」开关的附件 ID。 */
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

	// ---------------------------------------------------------------------
	// 支持的容器类型
	// ---------------------------------------------------------------------

	/** 当前 {@link BlockEntity} 是否为支持绑定标签的方块容器（含陷阱箱、双箱）。 */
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

	// ---------------------------------------------------------------------
	// BlockEntity（方块容器）
	// ---------------------------------------------------------------------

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

	/** 方块容器是否启用「按标签分类/存入」模式；未设置视为 false。 */
	public static boolean isTagModeEnabled(BlockEntity blockEntity) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		return Boolean.TRUE.equals(resolveBlockTarget(blockEntity).getAttached(TAG_MODE));
	}

	/** 设置方块容器的「按标签分类/存入」开关；不支持的容器返回 false。 */
	public static boolean setTagModeEnabled(BlockEntity blockEntity, boolean enabled) {
		if (blockEntity == null || !isSupported(blockEntity)) {
			return false;
		}
		resolveBlockTarget(blockEntity).setAttached(TAG_MODE, enabled);
		return true;
	}

	// ---------------------------------------------------------------------
	// Entity（实体容器）
	// ---------------------------------------------------------------------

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

	/** 实体容器是否启用「按标签分类/存入」模式；未设置视为 false。 */
	public static boolean isTagModeEnabled(Entity entity) {
		if (entity == null || !isSupported(entity)) {
			return false;
		}
		return Boolean.TRUE.equals(entity.getAttached(TAG_MODE));
	}

	/** 设置实体容器的「按标签分类/存入」开关；不支持的容器返回 false。 */
	public static boolean setTagModeEnabled(Entity entity, boolean enabled) {
		if (entity == null || !isSupported(entity)) {
			return false;
		}
		entity.setAttached(TAG_MODE, enabled);
		return true;
	}

	// ---------------------------------------------------------------------
	// DoubleChest（大箱子）
	// ---------------------------------------------------------------------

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
}
