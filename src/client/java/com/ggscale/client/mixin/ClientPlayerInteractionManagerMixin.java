package com.ggscale.client.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.ggscale.client.gui.ClientContainerBridge;
import com.ggscale.containers.ContainerTags;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

/**
 * 记录客户端在容器上的真实交互，并在客户端破坏方块后清理对应 JSON 条目。
 * 1.20.1 的 Fabric API 没有 1.21.x 的 {@code ClientPlayerBlockBreakEvents}，因此这里直接挂在
 * {@link ClientPlayerInteractionManager#breakBlock(BlockPos)}。
 */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
	@Shadow
	@Final
	private MinecraftClient client;

	@Unique
	@Nullable
	private BlockPos scs$resolvedBreakPos;

	@Inject(method = "breakBlock", at = @At("HEAD"))
	private void scs$captureBreakPosition(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		scs$resolvedBreakPos = client.world == null ? null
				: ContainerTags.resolveBlockPosition(client.world, pos);
	}

	@Inject(method = "breakBlock", at = @At("RETURN"))
	private void scs$deleteBrokenContainerState(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (client.world != null && Boolean.TRUE.equals(cir.getReturnValue())) {
			if (scs$resolvedBreakPos != null) {
				ContainerTags.deleteContainerTags(client.world, scs$resolvedBreakPos);
			}
			ContainerTags.deleteContainerTags(client.world, pos);
		}
		scs$resolvedBreakPos = null;
	}

	@Inject(method = "interactBlock", at = @At("RETURN"))
	private void scs$recordBlockInteraction(ClientPlayerEntity player, Hand hand, BlockHitResult hitResult,
			CallbackInfoReturnable<ActionResult> cir) {
		ActionResult result = cir.getReturnValue();
		if (result != null && result.isAccepted() && !player.isSpectator()) {
			ClientContainerBridge.recordBlockInteraction(client.world, hitResult.getBlockPos());
		}
	}

	@Inject(method = "interactEntity", at = @At("RETURN"))
	private void scs$recordEntityInteraction(PlayerEntity player, Entity entity, Hand hand,
			CallbackInfoReturnable<ActionResult> cir) {
		ActionResult result = cir.getReturnValue();
		if (result != null && result.isAccepted() && !player.isSpectator()) {
			ClientContainerBridge.recordEntityInteraction(client.world, entity);
		}
	}
}