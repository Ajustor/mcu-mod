package com.mcumod.client.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Registered pipelines are compiled with the game's own, on every resource reload. */
@Mixin(RenderPipelines.class)
public interface RenderPipelinesInvoker {

	@Invoker("register")
	static RenderPipeline mcu$register(RenderPipeline pipeline) {
		throw new AssertionError();
	}
}
