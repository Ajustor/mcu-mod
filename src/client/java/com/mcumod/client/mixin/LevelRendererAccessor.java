package com.mcumod.client.mixin;

import com.mojang.renderpearl.api.textures.GpuSampler;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Lets a second level renderer (view through a portal) draw its own list of things, and trade its compiled terrain
 * with the main one when the player steps through.
 */
@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {

	@Mutable
	@Final
	@Accessor("levelRenderState")
	void mcu$setLevelRenderState(LevelRenderState state);

	@Accessor("viewArea")
	ViewArea mcu$viewArea();

	@Accessor("viewArea")
	void mcu$setViewArea(ViewArea area);

	@Accessor("sectionRenderDispatcher")
	SectionRenderDispatcher mcu$dispatcher();

	@Accessor("sectionRenderDispatcher")
	void mcu$setDispatcher(SectionRenderDispatcher dispatcher);

	@Accessor("sectionOcclusionGraph")
	SectionOcclusionGraph mcu$graph();

	@Mutable
	@Final
	@Accessor("sectionOcclusionGraph")
	void mcu$setGraph(SectionOcclusionGraph graph);

	@Accessor("visibleSections")
	ObjectArrayList<SectionRenderDispatcher.RenderSection> mcu$visible();

	@Mutable
	@Final
	@Accessor("visibleSections")
	void mcu$setVisible(ObjectArrayList<SectionRenderDispatcher.RenderSection> sections);

	@Accessor("nearbyVisibleSections")
	ObjectArrayList<SectionRenderDispatcher.RenderSection> mcu$nearby();

	@Mutable
	@Final
	@Accessor("nearbyVisibleSections")
	void mcu$setNearby(ObjectArrayList<SectionRenderDispatcher.RenderSection> sections);

	@Accessor("chunkLayerSampler")
	GpuSampler mcu$terrainSampler();

	@Accessor("lastTranslucentSortBlockPos")
	void mcu$setLastSort(BlockPos pos);
}
