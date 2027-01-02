package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.morag.Morag;
import com.mcumod.phases.phase3.nidavellir.Nidavellir;
import com.mcumod.phases.phase3.titan.Titan;
import com.mcumod.phases.phase3.svartalfheim.Svartalfheim;
import com.mcumod.phases.phase3.vormir.Vormir;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The skies of the other worlds: six faces on one picture, three by two, painted by tools/gen_asgard_world.py. The world's
 * dimension type must have {@code "skybox": "end"}.
 */
public final class PlanetSky {

	/** Added to the state of a sky about to be drawn. */
	public interface Holder {
		/** Texture, or null for the game's own sky. */
		Identifier mcu$sky();

		void mcu$setSky(Identifier sky);

		/** In space and in Nidavellir: where it is seen from, counted from the middle of the Earth; null elsewhere. */
		Vec3 mcu$space();

		void mcu$setSpace(Vec3 from);
	}

	private static final Map<ResourceKey<Level>, Identifier> SKIES = Map.of(Asgard.KEY, McuMod.id("textures/environment/asgard_sky.png"),
			Nidavellir.KEY, McuMod.id("textures/environment/nidavellir_sky.png"), Vormir.KEY, McuMod.id("textures/environment/vormir_sky.png"),
			Svartalfheim.KEY, McuMod.id("textures/environment/svartalfheim_sky.png"),
			Titan.KEY, McuMod.id("textures/environment/titan_sky.png"), Morag.KEY, McuMod.id("textures/environment/morag_sky.png"), DarkDimension.KEY, McuMod.id("textures/environment/dark_dimension_sky.png"));
	private static final int FACES = 6, INDICES = FACES * 6;
	private static final float FAR = 100;
	private static GpuBuffer cube;

	private PlanetSky() {
	}

	public static Identifier of(Level level) {
		return of(level.dimension());
	}

	public static Identifier of(ResourceKey<Level> level) {
		return SKIES.get(Universes.base(level));
	}

	/** Loads what is needed: nothing can be sent to the graphics card once the pass has begun. */
	public static void prepare(Identifier sky) {
		if (cube == null) cube = build();
		Minecraft.getInstance().getTextureManager().getTexture(sky);
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(INDICES);
	}

	/** Like {@code SkyRenderer.renderEndSky}, with another cube. */
	public static void render(RenderPass pass, Identifier sky) {
		render(pass, sky, 1, 1);
	}

	/** @param light of the picture; @param alpha less than 1 to lay it over another */
	public static void render(RenderPass pass, Identifier sky, float light, float alpha) {
		AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(sky);
		RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		GpuBuffer indices = quads.getBuffer(INDICES);
		pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.END_SKY));
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), new Vector4f(light, light, light, alpha), new Vector3f(), new Matrix4f()));
		pass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
		pass.setVertexBuffer(0, cube.slice());
		pass.setIndexBuffer(indices, quads.type());
		pass.drawIndexed(INDICES, 1, 0, 0, 0);
	}

	private static GpuBuffer build() {
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(FACES * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			for (int face = 0; face < FACES; face++) {
				// Down, then the four sides, then up; the generator turns the same way.
				Matrix4f turn = switch (face) {
					case 1 -> new Matrix4f().rotationX((float) Math.PI / 2);
					case 2 -> new Matrix4f().rotationX((float) -Math.PI / 2);
					case 3 -> new Matrix4f().rotationX((float) Math.PI);
					case 4 -> new Matrix4f().rotationZ((float) Math.PI / 2);
					case 5 -> new Matrix4f().rotationZ((float) -Math.PI / 2);
					default -> new Matrix4f();
				};
				float u = face % 3 / 3f, v = face / 3 / 2f;
				builder.addVertex(turn, -FAR, -FAR, -FAR).setUv(u, v).setColor(-1);
				builder.addVertex(turn, -FAR, -FAR, FAR).setUv(u, v + 0.5f).setColor(-1);
				builder.addVertex(turn, FAR, -FAR, FAR).setUv(u + 1 / 3f, v + 0.5f).setColor(-1);
				builder.addVertex(turn, FAR, -FAR, -FAR).setUv(u + 1 / 3f, v).setColor(-1);
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "MCU planet sky", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
			}
		}
	}
}
