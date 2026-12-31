package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.loki.FaceView;
import com.mcumod.core.dimension.Ghosts;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Somebody who has borrowed a look is drawn as that creature. Not their own hands: those are asked for elsewhere. */
@Mixin(LevelExtractor.class)
public abstract class LokiFaceMixin {

	@WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
	private EntityRenderState mcu$borrowed(LevelExtractor self, Entity entity, float partial, Operation<EntityRenderState> original) {
		Entity shown = FaceView.of(entity, partial);
		if (shown == entity) return original.call(self, entity, partial);
		try {
			EntityRenderState state = original.call(self, shown, partial);
			if (Ghosts.isGhost(entity)) state.setData(McuRenderData.GHOST, true); // seen from the mirror, no more there than the others
			return state;
		} catch (RuntimeException e) { // the game would stop there
			FaceView.failed(entity, e);
			return original.call(self, entity, partial);
		}
	}
}
