package com.mcumod.client.render.energy;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.LevelRendererAccessor;
import com.mcumod.client.mixin.RenderPipelinesInvoker;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.core.energy.DomeGap;
import com.mcumod.core.energy.DomeGaps;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyFade;
import com.mcumod.core.energy.EnergySphere;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

/**
 * Draws the domes (shader {@code core/energy_dome}): a net of light from inside, nothing at all from outside but the waves where they are struck or walked
 * through. A sphere is not a thing with triangles here: each pixel reckons where it meets it. And what one sees in place of what they hide: a
 * savanna over the city ({@link DomeMirage}), the land behind over any other ({@link DomeClearing}).
 */
public final class DomeView {

	private static final BindGroupLayout DOME = BindGroupLayout.builder().withUniform("EnergyDome", UniformType.UNIFORM_BUFFER).build();
	private static final RenderPipeline NEAR = pipeline("near"), FAR = pipeline("far");
	private static final int INDICES = 36, WAVES = 8, SIZE = 16 * (3 + 2 * WAVES);
	/** Seconds a wave lasts; from how far one guesses the surface; how far a dome is drawn at all. */
	private static final double LASTS = 3.2, GUESSED = 30, SEEN = 420, NEARER = 60;

	private record Wave(Vec3 at, double start, float strength) {
	}

	/** What the graphics card is told about one dome, for this frame. */
	private static final class Shown {
		private final GpuBuffer uniforms = RenderSystem.getDevice().createBuffer(() -> "MCU dome", 136, (long) SIZE);
		private DomeMirage mirage;
		private DomeClearing clearing;
		private GpuBufferSlice transform;
		private boolean outside, veiled;
	}

	private static final Map<BlockPos, Shown> SHOWN = new HashMap<>();
	private static final List<Wave> WAVING = new ArrayList<>();
	/** How far beyond the surface each creature near it was a tick ago. */
	private static final Map<Entity, Double> WALKING = new WeakHashMap<>();
	private static final List<Shown> TO_DRAW = new ArrayList<>();
	private static GpuBuffer cube;
	private static ClientLevel of;
	/** Where the pieces of terrain are seen from, for this frame. */
	private static GpuBufferSlice terrain;

	private DomeView() {
	}

	private static RenderPipeline pipeline(String side) {
		return RenderPipeline.builder()
				.withLocation(McuMod.id("pipeline/energy_dome_" + side))
				.withVertexShader(McuMod.id("core/sky_hole"))
				.withFragmentShader(McuMod.id("core/energy_dome"))
				.withShaderDefine(side.toUpperCase(java.util.Locale.ROOT))
				.withBindGroupLayout(BindGroupLayouts.PROJECTION)
				.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withBindGroupLayout(BindGroupLayouts.FOG)
				.withBindGroupLayout(DOME)
				.withVertexBinding(0, DefaultVertexFormat.POSITION)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
				.withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
				.withCull(true) // only the far walls of the box: there is one of them for every pixel, inside or outside
				.build();
	}

	public static void register() {
		DomeVeil.register();
		RenderPipelinesInvoker.mcu$register(NEAR);
		RenderPipelinesInvoker.mcu$register(FAR);
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> prepare(context.levelState()));
		LevelRenderEvents.END_MAIN.register(context -> draw());
		ClientTickEvents.END_LEVEL_TICK.register(DomeView::tick);
	}

	/** A wave starts there. */
	public static void ripple(Vec3 at, float strength) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level != null) WAVING.add(new Wave(at, level.getGameTime(), strength));
	}

	/** Whoever walks through, or brushes against it, makes it ripple: each game sees that by itself. */
	private static void tick(ClientLevel level) {
		if (of != level) {
			of = level;
			SHOWN.values().forEach(DomeView::forget);
			SHOWN.clear();
			WAVING.clear();
			WALKING.clear();
		}
		long now = level.getGameTime();
		WAVING.removeIf(wave -> now - wave.start > LASTS * 20 || now < wave.start);
		List<EnergyDome> domes = EnergyDomes.all(level);
		SHOWN.entrySet().removeIf(entry -> {
			if (domes.stream().anyMatch(dome -> dome.source().equals(entry.getKey()))) return false;
			forget(entry.getValue());
			return true;
		});
		if (domes.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		for (EnergyDome dome : domes) {
			if (!dome.up(now) || mc.player == null || Math.abs(dome.sphere().beyond(mc.player.position())) > 70) continue;
			EnergySphere sphere = dome.sphere();
			for (Entity entity : level.entitiesForRendering()) {
				if (!(entity instanceof LivingEntity)) continue;
				Vec3 body = entity.position().add(0, entity.getBbHeight() * 0.55, 0);
				double beyond = sphere.beyond(body);
				if (Math.abs(beyond) > 6) {
					WALKING.remove(entity);
					continue;
				}
				Double before = WALKING.put(entity, beyond);
				if (before == null) continue;
				if (before > 0 != beyond > 0) ripple(sphere.surface(body, 0), 0.9f);
				else if (Math.abs(beyond) < 0.8 && Math.abs(before - beyond) > 0.02 && (now + entity.getId()) % 7 == 0) ripple(sphere.surface(body, 0), 0.3f);
			}
		}
	}

	private static void forget(Shown shown) {
		shown.uniforms.close();
		if (shown.mirage != null) shown.mirage.close();
		if (shown.clearing != null) shown.clearing.close();
	}

	/** A piece of terrain changed, blocks or light. */
	public static void changed(LevelExtractor source, int x, int y, int z) {
		if (SHOWN.isEmpty() || source != Minecraft.getInstance().levelExtractor) return;
		for (Shown shown : SHOWN.values()) if (shown.clearing != null) shown.clearing.changed(x, y, z);
	}

	/** Other textures, or other settings. */
	public static void everythingChanged() {
		for (Shown shown : SHOWN.values()) if (shown.clearing != null) shown.clearing.startOver();
	}

	private static void prepare(LevelRenderState state) {
		TO_DRAW.clear();
		terrain = null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || LivePortals.isDrawing()) return;
		List<EnergyDome> domes = EnergyDomes.all(mc.level);
		if (domes.isEmpty()) return;
		if (cube == null) cube = build();
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(INDICES);
		Vec3 eye = state.cameraRenderState.pos;
		Matrix4f view = new Matrix4f(state.cameraRenderState.viewRotationMatrix);
		double now = mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		for (EnergyDome dome : domes) {
			if (dome.sphere().beyond(eye) > SEEN) continue;
			Shown shown = SHOWN.computeIfAbsent(dome.source(), source -> new Shown());
			shown.outside = !dome.sphere().holds(eye);
			shown.veiled = DomeVeil.veils(dome, eye, now);
			if (dome.whole()) clear(shown, dome, mc.level, eye, now, state);
			else if (dome.core() > 0) {
				if (shown.mirage != null && !shown.mirage.shows(dome)) {
					shown.mirage.close();
					shown.mirage = null;
				}
				if (shown.mirage == null) shown.mirage = new DomeMirage(dome);
				shown.mirage.prepare(mc.level, eye, view, mc.level.getGameTime());
			}
			tell(shown, dome, eye, view, now);
			TO_DRAW.add(shown);
		}
	}

	/** Ready before it is needed: while the dome closes, or while one is inside. */
	private static void clear(Shown shown, EnergyDome dome, ClientLevel level, Vec3 eye, double now, LevelRenderState state) {
		ClearLand.Land land = dome.up((long) now) || dome.veils(now) ? ClearLand.of(level, dome.source()) : null;
		if (shown.clearing != null && (land == null || !shown.clearing.shows(land))) {
			shown.clearing.close();
			shown.clearing = null;
		}
		if (land == null) return;
		if (shown.clearing == null) shown.clearing = new DomeClearing(land);
		shown.clearing.prepare(level, eye, shown.veiled ? state.cameraRenderState.cullFrustum : null);
		var atlas = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTexture();
		terrain = RenderSystem.getDynamicUniforms().writeTerrainTransform(state.cameraRenderState.viewRotationMatrix, atlas.getWidth(0), atlas.getHeight(0));
	}

	/** The pieces of terrain that are drawn again without what a dome hides, with what the game draws its own with. */
	private static void cleared(RenderPass pass, ChunkSectionLayer... layers) {
		if (terrain == null || TO_DRAW.stream().noneMatch(shown -> shown.veiled && shown.clearing != null)) return;
		Minecraft mc = Minecraft.getInstance();
		for (ChunkSectionLayer layer : layers) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(layer.pipeline(false)));
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("TerrainUniform", terrain);
			pass.setUniform("Sampler0", mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(), ((LevelRendererAccessor) mc.levelRenderer).mcu$terrainSampler());
			pass.setUniform("Sampler2", mc.gameRenderer.levelLightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			for (Shown shown : TO_DRAW) if (shown.veiled && shown.clearing != null) shown.clearing.draw(pass, layer);
		}
	}

	private static void tell(Shown shown, EnergyDome dome, Vec3 eye, Matrix4f view, double now) {
		boolean up = dome.up((long) now);
		double turned = dome.turned(now);
		Vec3 centre = dome.centre().subtract(eye);
		float half = dome.radius() * 1.01f;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			Std140Builder out = Std140Builder.onStack(stack, SIZE);
			out.putVec4(dome.radius(), (float) (dome.ground() - eye.y), EnergyFade.edge(up, turned), EnergyFade.flare(up, turned));
			out.putVec4((dome.colour() >> 16 & 255) / 255f, (dome.colour() >> 8 & 255) / 255f, (dome.colour() & 255) / 255f, (float) (now % 72000) / 20f);
			out.putVec4(up ? dome.reserve().left(dome.rules(), (long) now) : 1f, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1 : 0, shown.outside ? 0 : 1, (float) GUESSED);
			// In what is left over behind the first wave: which way a section of it is open, how wide, how high.
			DomeGap gap = Minecraft.getInstance().level == null ? null : DomeGaps.in(Minecraft.getInstance().level, dome);
			float open = gap == null ? 0 : gap.open(now), turn = gap == null ? 0 : gap.turn(), wide = gap == null ? 0 : gap.half() * open, high = gap == null ? 0 : gap.high() * open;
			int count = 0;
			for (int i = WAVING.size() - 1; i >= 0 && count < WAVES; i--) {
				Wave wave = WAVING.get(i);
				if (Math.abs(dome.sphere().beyond(wave.at)) > 2) continue;
				Vec3 way = dome.sphere().outwards(wave.at);
				out.putVec4((float) way.x, (float) way.y, (float) way.z, (float) Math.max(0, now - wave.start) / 20f);
				if (count == 0) out.putVec4(wave.strength, turn, wide, high);
				else out.putVec4(wave.strength, 0, 0, 0);
				count++;
			}
			for (; count < WAVES; count++) {
				out.putVec4(0, 1, 0, 0);
				if (count == 0) out.putVec4(0, turn, wide, high);
				else out.putVec4(0, 0, 0, 0);
			}
			RenderSystem.getDevice().createCommandEncoder().writeToBuffer(shown.uniforms.slice(), out.get());
		}
		double far = new Vec3(Math.abs(centre.x) + half, Math.abs(centre.y) + half, Math.abs(centre.z) + half).length();
		Matrix4f box = new Matrix4f().setColumn(1, new Vector4f((float) centre.x, (float) centre.y, (float) centre.z, (float) Math.min(1, NEARER / far)))
				.setColumn(2, new Vector4f(half, half, half, 0));
		shown.transform = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(1), new Vector3f((float) centre.x, (float) centre.y, (float) centre.z), box);
	}

	/** The savanna, or the cleared land, within the pass of the ground and right after it. */
	public static void mirages(RenderPass pass) {
		if (LivePortals.isDrawing()) return;
		cleared(pass, ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT);
		for (Shown shown : TO_DRAW) if (shown.veiled && shown.mirage != null) shown.mirage.draw(pass);
	}

	/** Its water, once all that is solid is there. */
	public static void waters(RenderPass pass) {
		if (!LivePortals.isDrawing()) cleared(pass, ChunkSectionLayer.TRANSLUCENT);
	}

	private static void draw() {
		if (TO_DRAW.isEmpty() || LivePortals.isDrawing()) return;
		RenderTarget screen = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "MCU dome", screen.getColorTextureView(), Optional.empty(),
				screen.getDepthTextureView(), OptionalDouble.empty())) {
			for (Shown shown : TO_DRAW) {
				draw(pass, FAR, shown);
				if (shown.outside) draw(pass, NEAR, shown);
			}
		}
	}

	private static void draw(RenderPass pass, RenderPipeline pipeline, Shown shown) {
		RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", shown.transform);
		pass.setUniform("EnergyDome", shown.uniforms.slice());
		pass.setVertexBuffer(0, cube.slice());
		pass.setIndexBuffer(quads.getBuffer(INDICES), quads.type());
		pass.drawIndexed(INDICES, 1, 0, 0, 0);
	}

	/** Its faces are seen from inside. */
	private static GpuBuffer build() {
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION);
			for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) for (int corner = 0; corner < 4; corner++) {
				int turn = side < 0 ? corner : 3 - corner;
				float a = turn == 0 || turn == 3 ? -1 : 1, b = turn < 2 ? -1 : 1;
				if (axis == 0) builder.addVertex(side, a, b);
				else if (axis == 1) builder.addVertex(b, side, a);
				else builder.addVertex(a, b, side);
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "MCU dome", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
			}
		}
	}
}
