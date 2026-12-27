package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcumod.client.render.SpaceView;
import com.mcumod.client.render.energy.DomeVeil;
import com.mcumod.client.render.energy.DomeView;
import com.mcumod.client.render.invasion.SkyHoleView;
import com.mojang.renderpearl.api.commands.RenderPass;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Seen from very high the ground gives way to the planet ({@link SpaceView}); a hole in the sky is as solid as the ground ({@link SkyHoleView}), and so is
 * what one sees in place of what a dome hides ({@link DomeVeil}).
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

	@Shadow
	@Final
	private LevelRenderState levelRenderState;

	@Inject(method = "executeSolid", at = @At(value = "INVOKE", shift = At.Shift.BEFORE,
			target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeSolid(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void mcu$groundBehind(ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, CallbackInfo ci) {
		SpaceView.groundBehind(pass, levelRenderState.cameraRenderState);
		SkyHoleView.seenThrough(pass, levelRenderState);
		DomeView.mirages(pass);
	}

	@Inject(method = "executeSolid", at = @At("TAIL"))
	private void mcu$watersUnderDomes(ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, CallbackInfo ci) {
		DomeView.waters(pass);
	}

	@ModifyExpressionValue(method = "extractSectionDrawGroups", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;visibleSections:Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
	private ObjectArrayList<SectionRenderDispatcher.RenderSection> mcu$veiled(ObjectArrayList<SectionRenderDispatcher.RenderSection> sections) {
		if (!DomeVeil.refresh()) return sections;
		ObjectArrayList<SectionRenderDispatcher.RenderSection> seen = new ObjectArrayList<>(sections.size());
		for (SectionRenderDispatcher.RenderSection section : sections) {
			BlockPos at = section.getRenderOrigin();
			if (!DomeVeil.hidesSection(at.getX() >> 4, at.getY() >> 4, at.getZ() >> 4)) seen.add(section);
		}
		return seen;
	}
}
