package com.ggscale.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.ggscale.containers.ContainerTags;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/**
 * 实体容器状态以实体存在为生命周期：
 * 只有实体真正被移除（KILLED / DISCARDED 等 shouldDestroy 原因）时清理对应 UUID 状态。
 *
 * <p>区块卸载使用 {@code setRemoved(UNLOADED_TO_CHUNK)}，不会调用 {@code remove}；
 * 维度切换也使用非销毁的 RemovalReason。因此这里不会因为实体暂时离开当前世界、
 * 离开玩家追踪范围或发生位置变化而删除数据。</p>
 */
@Mixin(Entity.class)
public abstract class EntityRemovalMixin {
	@Inject(method = "remove", at = @At("HEAD"))
	private void scs$removeContainerStateOnDestroy(Entity.RemovalReason reason, CallbackInfo ci) {
		Entity entity = (Entity) (Object) this;
		World world = entity.getWorld();
		if (world == null || world.isClient || reason == null || !reason.shouldDestroy()) {
			return;
		}
		if (ContainerTags.isSupported(entity)) {
			ContainerTags.deleteContainerEntityTags(world, entity.getUuid());
		}
	}
}