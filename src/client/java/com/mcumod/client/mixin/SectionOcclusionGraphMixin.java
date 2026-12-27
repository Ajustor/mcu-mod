package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.client.render.energy.DomeVeil;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What stands under a dome that hides it hides nothing itself: the land behind is seen through it. Works on other threads. */
@Mixin(SectionOcclusionGraph.class)
public class SectionOcclusionGraphMixin {

	@ModifyExpressionValue(method = "runUpdates", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/chunk/SectionMesh;facesCanSeeEachother(Lnet/minecraft/core/Direction;Lnet/minecraft/core/Direction;)Z"))
	private boolean mcu$throughTheDome(boolean open, @Local(ordinal = 0) SectionRenderDispatcher.RenderSection section) {
		return open || DomeVeil.seesThrough(section.getSectionNode());
	}
}
