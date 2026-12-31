package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.LevelExtractorAccessor;
import com.mcumod.client.mixin.LevelRendererAccessor;
import com.mcumod.client.mixin.RenderTypeInvoker;
import com.mcumod.core.portal.PortalFrame;
import com.mcumod.core.portal.PortalSight;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.FilterMode;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.impl.client.rendering.LevelRendererExtensions;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ChunkLoadingRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * A second, complete rendering of the level from the far end of a portal: terrain, entities, particles, weather and
 * sky, into a picture the size of the screen. It owns a level renderer, hence its own compiled terrain.
 */
final class WorldView implements AutoCloseable {

	/** How far around the exit the land must be built before it is shown, in chunks: one less than what the server sends. */
	private static final int AROUND = PortalSight.RADIUS - 1;
	private static final int HEIGHT = 3;
	/** How long to wait for it, in ms. */
	private static final long PATIENCE = 5000;

	private static int count;

	private final Minecraft minecraft = Minecraft.getInstance();
	private ClientLevel level;
	private final LevelRenderState state = new LevelRenderState();
	private final TextureTarget target;
	private final LevelRenderer renderer;
	private final LevelExtractor extractor;
	private final PortalCamera camera = new PortalCamera();
	private final GlobalSettingsUniform globals = new GlobalSettingsUniform();
	private final ProjectionMatrixBuffer projection = new ProjectionMatrixBuffer("mcu portal");
	private final FogRenderer fog = new FogRenderer();
	private final Identifier textureId;
	private final RenderType surface;
	/** Chunks that came and went since this view was last drawn. */
	private final ChunkLoadingRenderState chunks = new ChunkLoadingRenderState();
	private Lightmap light;
	private LightmapRenderState lightState;
	private LightmapRenderStateExtractor lightExtractor;
	private long litTick = Long.MIN_VALUE;
	private int drawn;
	/** Enough of the land around the exit is built for the picture to be worth showing. */
	private boolean settled;
	private long waitingSince;
	private float progress;

	int portalId;
	int idleFrames;

	WorldView(ClientLevel level, int width, int height) {
		this.level = level;
		target = new TextureTarget("mcu portal view", width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
		renderer = new LevelRenderer(minecraft.getEntityRenderDispatcher(), minecraft.getBlockEntityRenderDispatcher(),
				minecraft.getModelManager(), minecraft.getTextureManager(), minecraft.getAtlasManager(),
				minecraft.getShaderManager(), minecraft.gameRenderer, width, height);
		((LevelRendererAccessor) renderer).mcu$setLevelRenderState(state);
		extractor = new LevelExtractor(minecraft, state, renderer);
		try (VoxyBridge.Pause quiet = VoxyBridge.pause(); SodiumBridge.Loan ignored = SodiumBridge.lend(renderer, fog)) {
			extractor.setLevel(level);
		}
		textureId = McuMod.id("portal_world/" + count++);
		minecraft.getTextureManager().register(textureId, new Picture());
		surface = RenderTypeInvoker.mcu$create("mcu_portal_view", RenderSetup.builder(LivePortals.PIPELINE)
				.withTexture("Sampler0", textureId).createRenderSetup());
		seedChunks();
	}

	private final class Picture extends AbstractTexture {
		Picture() {
			sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
			follow();
		}

		void follow() {
			texture = target.getColorTexture();
			textureView = target.getColorTextureView();
		}

		@Override
		public void close() {
			// The render target owns the texture.
		}
	}

	/** True if its terrain is what the main view would need from there right now. */
	boolean ready() {
		return drawn > 2 && idleFrames == 0;
	}

	/** The player steps through: this view's terrain becomes the main one, and the other way round. */
	void trade() {
		LevelRendererAccessor mine = (LevelRendererAccessor) renderer, main = (LevelRendererAccessor) minecraft.levelRenderer;
		var area = main.mcu$viewArea();
		main.mcu$setViewArea(mine.mcu$viewArea());
		mine.mcu$setViewArea(area);
		var dispatcher = main.mcu$dispatcher();
		main.mcu$setDispatcher(mine.mcu$dispatcher());
		mine.mcu$setDispatcher(dispatcher);
		var graph = main.mcu$graph();
		main.mcu$setGraph(mine.mcu$graph());
		mine.mcu$setGraph(graph);
		var visible = main.mcu$visible();
		main.mcu$setVisible(mine.mcu$visible());
		mine.mcu$setVisible(visible);
		var nearby = main.mcu$nearby();
		main.mcu$setNearby(mine.mcu$nearby());
		mine.mcu$setNearby(nearby);
		LevelExtractorAccessor myExtractor = (LevelExtractorAccessor) extractor, mainExtractor = (LevelExtractorAccessor) minecraft.levelExtractor;
		var tracker = mainExtractor.mcu$tracker();
		mainExtractor.mcu$setTracker(myExtractor.mcu$tracker());
		myExtractor.mcu$setTracker(tracker);
		SodiumBridge.trade(renderer);
		for (LevelRendererAccessor side : new LevelRendererAccessor[]{mine, main}) side.mcu$setLastSort(null);
		for (LevelExtractorAccessor side : new LevelExtractorAccessor[]{myExtractor, mainExtractor}) side.mcu$setLastPitch(Double.NaN);
	}

	/** Its terrain is now that of another level ({@link #trade}). */
	void follow(ClientLevel other) {
		level = other;
		((LevelExtractorAccessor) extractor).mcu$setLevel(other);
	}

	/** What to paint the opening with, or null until the other side is ready to be seen. */
	RenderType surface() {
		return drawn > 2 && settled ? surface : null;
	}

	/** Part of the land beyond that is built, 0 to 1. */
	float progress() {
		return settled ? 1 : progress;
	}

	/** About to show another place, or to look another way: hide the picture until that land is there. */
	void startOver() {
		settled = false;
		progress = 0;
		waitingSince = 0;
	}

	private void settle(PortalFrame there) {
		if (settled || drawn <= 2) return;
		long now = Util.getMillis();
		if (waitingSince == 0) waitingSince = now;
		progress = built(there);
		settled = progress >= 1 || now - waitingSince > PATIENCE;
		if (settled) McuMod.LOGGER.info("Portal ready after {} ms, {} % built", now - waitingSince, Math.round(progress * 100));
	}

	/**
	 * Looks at what should be there, not at what the renderer has found so far: it finds the land bit by bit. Do not
	 * ask for land to be on its list of visible sections either: some at the edge of the view never get there.
	 */
	private float built(PortalFrame there) {
		SectionPos exit = SectionPos.of(there.center());
		int all = 0, done = 0;
		for (int x = -AROUND; x <= AROUND; x++) {
			for (int z = -AROUND; z <= AROUND; z++) {
				if (x * x + z * z > AROUND * AROUND) continue;
				LevelChunk chunk = level.getChunkSource().getChunk(exit.x() + x, exit.z() + z, false);
				for (int y = -HEIGHT; y <= HEIGHT; y++) {
					int index = level.getSectionIndexFromSectionY(exit.y() + y);
					if (index < 0 || index >= level.getSectionsCount() || chunk != null && chunk.getSection(index).hasOnlyAir()) continue;
					SectionPos pos = exit.offset(x, y, z);
					AABB box = AABB.encapsulatingFullBlocks(pos.origin(), pos.origin().offset(15, 15, 15));
					if (there.side(box.getCenter()) < -8 || !camera.getCullFrustum().isVisible(box)) continue;
					if (SodiumBridge.isPresent()) {
						SectionPos from = SectionPos.of(camera.position());
						int reach = minecraft.options.getEffectiveRenderDistance() - 1;
						if (Math.abs(pos.x() - from.x()) > reach || Math.abs(pos.z() - from.z()) > reach) continue;
						all++;
						if (chunk != null && SodiumBridge.isBuilt(renderer, pos)) done++;
						continue;
					}
					var section = renderer.viewArea().getRenderSectionAt(pos.origin());
					if (section == null) continue; // beyond the render distance
					all++;
					if (chunk != null && section.getSectionMesh() != CompiledSectionMesh.UNCOMPILED) done++;
				}
			}
		}
		return all == 0 ? 1 : (float) done / all;
	}

	RenderTarget target() {
		return target;
	}

	void sectionChanged(int x, int y, int z) {
		if (SodiumBridge.isPresent()) SodiumBridge.changed(renderer, x, y, z);
		else extractor.setSectionDirty(x, y, z);
	}

	LevelExtractor extractor() {
		return extractor;
	}

	ClientLevel level() {
		return level;
	}

	/** The main view has been hearing about chunks since the level started; this one starts from what is there. */
	private void seedChunks() {
		chunks.reset();
		((LoadedChunks) level.getChunkSource()).mcu$forEachChunk(chunk -> {
			int x = chunk.getPos().x(), z = chunk.getPos().z();
			chunks.addedLoadedChunks.add(ChunkPos.pack(x, z));
			LevelChunkSection[] sections = chunk.getSections();
			for (int i = 0; i < sections.length; i++) {
				if (sections[i].hasOnlyAir()) chunks.addedEmptySections.add(SectionPos.asLong(x, level.getSectionYFromSectionIndex(i), z));
			}
		});
	}

	/** Called every frame, drawn or not, with what the main view just learnt. */
	void hear(ChunkLoadingRenderState news) {
		merge(chunks.addedLoadedChunks, chunks.removedLoadedChunks, news.addedLoadedChunks, news.removedLoadedChunks);
		merge(chunks.addedEmptySections, chunks.removedEmptySections, news.addedEmptySections, news.removedEmptySections);
	}

	private static void merge(LongOpenHashSet added, LongOpenHashSet removed, LongOpenHashSet newlyAdded, LongOpenHashSet newlyRemoved) {
		added.removeAll(newlyRemoved);
		removed.addAll(newlyRemoved);
		added.addAll(newlyAdded);
		removed.removeAll(newlyAdded);
	}

	void draw(GraphicsResourceAllocator pool, CameraRenderState eye, LevelRenderState main, OptionsRenderState options,
			PortalFrame here, PortalFrame there, Matrix4fc lens) {
		ForeignWorlds.World world = ForeignWorlds.of(level);
		if (world == null) {
			render(pool, eye, main, options, here, there, lens);
			return;
		}
		CardinalLighting.Type shades = minecraft.level.dimensionType().cardinalLightType();
		ForeignWorlds.in(world, () -> {
			try {
				minecraft.gameRenderer.lighting().updateLevel(level.dimensionType().cardinalLightType());
				render(pool, eye, main, options, here, there, lens);
			} finally {
				LivePortals.lightWith(null);
				minecraft.gameRenderer.lighting().updateLevel(shades);
			}
		});
	}

	/** Every dimension colours its light in its own way, in a texture the game has only one of. */
	private void lightUp(float partial) {
		if (light == null) {
			light = new Lightmap();
			lightState = new LightmapRenderState();
			lightExtractor = new LightmapRenderStateExtractor(minecraft.gameRenderer, minecraft);
		}
		if (level.getGameTime() != litTick) {
			litTick = level.getGameTime();
			lightExtractor.tick();
		}
		LivePortals.lookWith(camera);
		try {
			lightExtractor.extract(lightState, partial);
		} finally {
			LivePortals.lookWith(null);
		}
		light.render(lightState);
		LivePortals.lightWith(light.getTextureView());
	}

	private void render(GraphicsResourceAllocator pool, CameraRenderState eye, LevelRenderState main, OptionsRenderState options,
			PortalFrame here, PortalFrame there, Matrix4fc lens) {
		int width = minecraft.gameRenderer.mainRenderTarget().width, height = minecraft.gameRenderer.mainRenderTarget().height;
		if (target.width != width || target.height != height) {
			target.resize(width, height);
			renderer.resize(width, height);
			((Picture) minecraft.getTextureManager().getTexture(textureId)).follow();
		}
		Camera mainCamera = minecraft.gameRenderer.mainCamera();
		float partial = main.worldPartialTicks;
		camera.place(level, minecraft.player, mainCamera, here, there, (float) width / height, eye.depthFar);
		boolean foreign = ForeignWorlds.isActing();
		if (foreign) lightUp(partial);
		look(options, there);

		GpuBuffer mainGlobals = RenderSystem.getGlobalSettingsUniform();
		// Not the game's own backup: it holds only one, and mods that draw shadows or a sky (Immersive VFX) use it while this view is drawn. The
		// player's view would then go on with this one's lens, whose depths are its own: creatures and grass seen through the walls.
		GpuBufferSlice mainLens = RenderSystem.getProjectionMatrixBuffer();
		ProjectionType mainType = RenderSystem.getProjectionType();
		LivePortals.begin(target);
		try (VoxyBridge.Pause quiet = VoxyBridge.pause(); CullingBridge.Pause everybody = CullingBridge.pause(); SodiumBridge.Loan terrain = SodiumBridge.lend(renderer, fog)) {
			LivePortals.lookWith(camera);
			try {
				tellOtherMods();
				extractor.extract(minecraft.getDeltaTracker(), camera, partial);
			} finally {
				LivePortals.lookWith(null);
			}
			if (foreign) state.particlesRenderState.reset(); // they belong to the player's surroundings
			state.playerCompiledSectionCallback = null;
			if (!PortalReach.isThrough(portalId)) state.blockOutlineRenderState = null;
			state.shouldShowEntityOutlines = false;
			ChunkLoadingRenderState loading = state.chunkLoadingRenderState;
			loading.addedLoadedChunks = new LongOpenHashSet(chunks.addedLoadedChunks);
			loading.removedLoadedChunks = new LongOpenHashSet(chunks.removedLoadedChunks);
			loading.addedEmptySections = new LongOpenHashSet(chunks.addedEmptySections);
			loading.removedEmptySections = new LongOpenHashSet(chunks.removedEmptySections);
			chunks.reset();

			globals.update(width, height, options.glintStrength, state.gameTime, partial, options.menuBackgroundBlurriness,
					state.cameraRenderState.pos, options.textureFiltering == TextureFilteringMethod.RGSS);
			fog.updateBuffer(state.cameraRenderState.fogData);
			Matrix4f clipped = PortalLens.clip(lens, exitPlane(there), RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());
			terrain.lens(clipped);
			RenderSystem.setProjectionMatrix(projection.getBuffer(clipped), ProjectionType.PERSPECTIVE);
			boolean outline = PortalReach.isThrough(portalId) && !minecraft.gui.hud.isHidden();
			renderer.render(pool, outline, state.cameraRenderState, fog.getBuffer(FogRenderer.FogMode.WORLD),
					state.cameraRenderState.fogData.color, true, false);
			renderer.endFrame();
			fog.endFrame();
			drawn++;
			settle(there);
		} finally {
			LivePortals.end();
			RenderSystem.setProjectionMatrix(mainLens, mainType);
			RenderSystem.setGlobalSettingsUniform(mainGlobals);
			restoreShared(main, mainCamera, partial);
		}
	}

	/** Fabric tells other mods what is being drawn, but only gets ready for the game's own view: they would be handed nothing. */
	private void tellOtherMods() {
		try {
			if ((Object) extractor instanceof LevelRendererExtensions fabric) fabric.fabric_prepareLevelExtractionContext(minecraft.getDeltaTracker());
		} catch (LinkageError e) {
			// Not part of Fabric's public API: another version may do without it.
		}
	}

	private void look(OptionsRenderState options, PortalFrame there) {
		CameraRenderState mine = state.cameraRenderState;
		minecraft.gameRenderer.mainCamera().extractRenderState(mine, minecraft.getDeltaTracker());
		mine.pos = camera.position();
		mine.blockPos = camera.blockPosition().immutable();
		mine.xRot = camera.xRot();
		mine.yRot = camera.yRot();
		mine.orientation.set(camera.rotation());
		camera.getViewRotationMatrix(mine.viewRotationMatrix);
		mine.cullFrustum.set(camera.getCullFrustum());
		mine.isFirstPerson = false;
		mine.isFrustumCaptured = false;
		// The eye stands behind the exit, often inside a wall: seen from there, everything would be hidden.
		mine.smartCull = false;
		mine.fogType = camera.getFluidInCamera();
		mine.fogData = fog.setupFog(camera, loadedAround(there, options.renderDistance), minecraft.getDeltaTracker(), 0f, level);
	}

	/** How far the land goes on around the exit, in chunks: fog hides where it stops. */
	private int loadedAround(PortalFrame there, int renderDistance) {
		SectionPos player = SectionPos.of(minecraft.player.position()), exit = SectionPos.of(there.center());
		if (ForeignWorlds.isActing()) return Math.min(renderDistance, PortalSight.RADIUS);
		int away = Math.max(Math.abs(player.x() - exit.x()), Math.abs(player.z() - exit.z()));
		return Math.min(renderDistance, Math.max(PortalSight.RADIUS, renderDistance - away));
	}

	/**
	 * The plane stands a little behind the exit, as far as the eye allows: whoever is just coming out would otherwise
	 * be cut in half.
	 */
	private Vector4f exitPlane(PortalFrame there) {
		Vec3 normal = there.normal();
		Vector3f seen = state.cameraRenderState.viewRotationMatrix.transformDirection(normal.toVector3f());
		double behind = -there.side(camera.position());
		return new Vector4f(seen, (float) (Math.clamp(behind - 0.06, 0, 0.45) - behind));
	}

	/** Dispatchers and particle lists exist once for all views: hand them back as the main view left them. */
	private void restoreShared(LevelRenderState main, Camera mainCamera, float partial) {
		minecraft.getEntityRenderDispatcher().prepare(mainCamera, minecraft.crosshairPickEntity);
		minecraft.getBlockEntityRenderDispatcher().prepare(mainCamera.position());
		state.particlesRenderState.reset();
		main.particlesRenderState.reset();
		minecraft.particleEngine.extract(main.particlesRenderState,
				new net.minecraft.client.renderer.culling.Frustum(mainCamera.getCullFrustum()).offset(-3f), mainCamera, partial);
	}

	@Override
	public void close() {
		renderer.resetLevelRenderData();
		SodiumBridge.release(renderer);
		renderer.close();
		minecraft.getTextureManager().release(textureId);
		ViewGrass.release(target);
		target.destroyBuffers();
		globals.close();
		projection.close();
		fog.close();
		if (light != null) light.close();
	}
}
