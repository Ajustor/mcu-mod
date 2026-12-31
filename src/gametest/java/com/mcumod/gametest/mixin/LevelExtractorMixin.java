package com.mcumod.gametest.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.gametest.Drawn;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Who is really handed over to be drawn, in the player's own view and in each one through a portal: noted by {@link Drawn}. */
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {

	@Shadow
	private ClientLevel level;

	@Shadow
	@Final
	private LevelRenderer levelRenderer;

	@WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
	private EntityRenderState mcu$one(LevelExtractor self, Entity entity, float partial, Operation<EntityRenderState> original) {
		EntityRenderState state = original.call(self, entity, partial);
		Drawn.one(entity, state);
		return state;
	}

	@Inject(method = "extractVisibleEntities", at = @At("TAIL"))
	private void mcu$all(Camera camera, Frustum frustum, DeltaTracker delta, LevelRenderState state, CallbackInfo ci) {
		Drawn.view(level, camera, frustum, levelRenderer);
	}
}
