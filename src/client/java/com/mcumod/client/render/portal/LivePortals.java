package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.FeatureRenderDispatcherAccessor;
import com.mcumod.client.mixin.PreparedFrameAccessor;
import com.mcumod.client.mixin.RenderPipelinesInvoker;
import com.mcumod.core.portal.PortalFrame;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

/**
 * Portals one really sees through. Each frame, before the level itself, the nearest portals in sight get the world
 * drawn from their other end ({@link WorldView}); their opening then shows that picture.
 */
public final class LivePortals {

	/** Every view is a whole rendering of the level: more than this would not be reasonable. */
	private static final int MAX_VIEWS = 2;
	private static final double MAX_DISTANCE = 48;
	private static final int IDLE_FRAMES = 400;

	static final RenderPipeline PIPELINE = RenderPipelinesInvoker.mcu$register(RenderPipeline.builder()
			.withLocation(McuMod.id("pipeline/portal_view"))
			.withVertexShader(McuMod.id("core/portal_view"))
			.withFragmentShader(McuMod.id("core/portal_view"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexBinding(0, DefaultVertexFormat.POSITION)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.withCull(false)
			.build());

	private static final List<WorldView> VIEWS = new ArrayList<>();
	/** Where the level is being drawn when it is not on the screen. */
	private static RenderTarget target;
	private static Camera eye;
	private static GpuTextureView light;
	/** Another mod may trip over a view: it is tried again, unless it keeps happening in this world. */
	private static final int MAX_FAILURES = 4;
	private static final long RETRY_MS = 3000;
	private static int failures;
	private static long retryAt;
	private static long lastCost;
	private static CameraRenderState lastEye;
	private static boolean startOver;

	private LivePortals() {
	}

	/** Loads the pipeline early enough to be compiled with the game's own. */
	public static void register() {
		McuMod.LOGGER.debug("Portal pipeline {}", PIPELINE.getLocation());
		// Views hold threads of their own with Sodium: left there, they would keep the game from closing.
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (minecraft.level != null) return;
			failures = 0;
			if (hasViews()) clear();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> clear());
	}

	/** True while the level is being drawn for a portal, not for the screen. */
	public static boolean isDrawing() {
		return target != null;
	}

	public static RenderTarget target() {
		return target;
	}

	/** Whose surroundings decide of the light, when it is not the player's own camera. */
	public static Camera eye() {
		return eye;
	}

	static void lookWith(Camera camera) {
		eye = camera;
	}

	/** Light colours of another dimension while it is being drawn. */
	public static GpuTextureView light() {
		return light;
	}

	static void lightWith(GpuTextureView colours) {
		light = colours;
	}

	static void begin(RenderTarget picture) {
		target = picture;
	}

	static void end() {
		target = null;
	}

	/** Picture for this portal's opening, or null when it has none (too far, other dimension, seen in another portal). */
	static RenderType surface(int portalId) {
		if (isDrawing()) return null;
		for (WorldView view : VIEWS) if (view.portalId == portalId && view.idleFrames == 0) return view.surface();
		return null;
	}

	public static boolean isLive(SlingPortal portal) {
		return surface(portal.getId()) != null;
	}

	/** Part of the other side that is ready to be shown, 0 to 1. */
	static float progress(SlingPortal portal) {
		for (WorldView view : VIEWS) if (view.portalId == portal.getId() && view.idleFrames == 0) return view.progress();
		return 0;
	}

	static PortalOpening.Inside inside(SlingPortal portal) {
		if (failures >= MAX_FAILURES) return PortalOpening.Inside.READY;
		if (resting()) return PortalOpening.Inside.PREPARING;
		for (WorldView view : VIEWS) {
			if (view.portalId == portal.getId() && view.idleFrames == 0) {
				return view.surface() != null ? PortalOpening.Inside.READY : PortalOpening.Inside.PREPARING;
			}
		}
		PortalFrame frame = portal.frame();
		if (lastEye == null || frame.side(lastEye.pos) <= 0) return PortalOpening.Inside.UNSEEN;
		if (lastEye.pos.distanceTo(frame.center()) > MAX_DISTANCE) return PortalOpening.Inside.FAR;
		if (!lastEye.cullFrustum.isVisible(portal.getBoundingBox().inflate(1.5))) return PortalOpening.Inside.UNSEEN;
		ClientLevel beyond = beyond(portal);
		// Too many portals at once: the farthest ones make do with a painted view.
		return beyond != null && beyond.hasChunkAt(portal.exit().orElseThrow().pos()) ? PortalOpening.Inside.READY : PortalOpening.Inside.PREPARING;
	}

	/** Processor time the views took in the last frame, in nanoseconds (test scenes). */
	public static long lastCost() {
		return lastCost;
	}

	public static void draw(GraphicsResourceAllocator pool, CameraRenderState eye, Matrix4f lens) {
		drawViews(pool, eye, lens);
		lastEye = eye;
		ClientLevel level = Minecraft.getInstance().level;
		if (level != null) PortalOpening.update(level);
	}

	private static void drawViews(GraphicsResourceAllocator pool, CameraRenderState eye, Matrix4f lens) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (failures >= MAX_FAILURES || resting() || level == null || minecraft.player == null) {
			CullingBridge.lookAt(List.of());
			return;
		}
		GameRenderState main = minecraft.gameRenderer.gameRenderState();
		if (startOver) clear();
		VIEWS.removeIf(view -> {
			if (view.level() == level || ForeignWorlds.of(view.level()) != null) return false;
			view.close();
			return true;
		});
		long start = System.nanoTime();
		ForeignWorlds.frame();
		for (WorldView view : VIEWS) {
			view.hear(view.level() == level ? main.levelRenderState.chunkLoadingRenderState : ForeignWorlds.of(view.level()).news());
		}
		List<SlingPortal> seen = inSight(level, eye);
		CullingBridge.lookAt(seen.stream().filter(portal -> beyond(portal) == level).map(portal -> portal.exitFrame().orElseThrow().center()).toList());
		for (WorldView view : VIEWS) view.idleFrames++;
		try {
			for (SlingPortal portal : seen) {
				WorldView view = viewFor(portal, seen, beyond(portal), minecraft);
				view.idleFrames = 0;
				view.draw(pool, eye, main.levelRenderState, main.optionsRenderState, portal.frame(), portal.exitFrame().orElseThrow(), lens);
			}
		} catch (RuntimeException | LinkageError e) {
			// Portals keep working with their painted view; better than a crash in someone's world.
			failures++;
			retryAt = System.currentTimeMillis() + RETRY_MS;
			McuMod.LOGGER.error("A view through a portal failed ({} of {})", failures, MAX_FAILURES, e);
			if (failures == MAX_FAILURES) minecraft.player.sendSystemMessage(Component.translatable("message.mcu.portal_view_failed"));
			giveBack(minecraft);
			clear();
		}
		VIEWS.removeIf(view -> {
			if (view.idleFrames < IDLE_FRAMES) return false;
			view.close();
			return true;
		});
		lastCost = System.nanoTime() - start;
	}

	private static boolean resting() {
		return failures > 0 && System.currentTimeMillis() < retryAt;
	}

	/** What a view was drawing when it failed is shared with the main one, which would not start its own frame. */
	private static void giveBack(Minecraft minecraft) {
		FeatureRenderDispatcherAccessor features = (FeatureRenderDispatcherAccessor) minecraft.gameRenderer.featureRenderDispatcher();
		if (((PreparedFrameAccessor) features.mcu$preparedFrame()).mcu$context() != null) features.mcu$preparedFrame().close();
	}

	/** The level this portal opens onto, or null if the server does not show it. */
	private static ClientLevel beyond(SlingPortal portal) {
		return portal.exit().map(exit -> ForeignWorlds.find(exit.dimension().identifier())).orElse(null);
	}

	private static List<SlingPortal> inSight(ClientLevel level, CameraRenderState eye) {
		List<SlingPortal> seen = new ArrayList<>();
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof SlingPortal portal)) continue;
			PortalFrame frame = portal.frame();
			GlobalPos exit = portal.exit().orElse(null);
			ClientLevel beyond = beyond(portal);
			if (exit == null || beyond == null || !beyond.hasChunkAt(exit.pos())) continue;
			if (frame.side(eye.pos) <= 0 || eye.pos.distanceTo(frame.center()) > MAX_DISTANCE) continue;
			if (!eye.cullFrustum.isVisible(portal.getBoundingBox().inflate(1.5))) continue;
			seen.add(portal);
		}
		seen.sort(Comparator.comparingDouble(p -> p.frame().center().distanceToSqr(eye.pos)));
		return seen.size() > MAX_VIEWS ? seen.subList(0, MAX_VIEWS) : seen;
	}

	/** Keeps each portal on its own view, whose terrain is already compiled. */
	private static WorldView viewFor(SlingPortal portal, List<SlingPortal> seen, ClientLevel level, Minecraft minecraft) {
		for (WorldView view : VIEWS) if (view.portalId == portal.getId() && view.level() == level) return view;
		for (WorldView view : VIEWS) {
			if (view.level() != level || seen.stream().anyMatch(p -> p.getId() == view.portalId)) continue;
			if (view.portalId != Integer.MIN_VALUE) view.startOver();
			view.portalId = portal.getId();
			return view;
		}
		RenderTarget screen = minecraft.gameRenderer.mainRenderTarget();
		WorldView view = new WorldView(level, screen.width, screen.height);
		view.portalId = portal.getId();
		VIEWS.add(view);
		while (VIEWS.size() > MAX_VIEWS + 1) {
			WorldView oldest = VIEWS.stream().max(Comparator.comparingInt(v -> v.idleFrames)).orElseThrow();
			VIEWS.remove(oldest);
			oldest.close();
		}
		McuMod.LOGGER.info("Portal view opened ({}, {} in use)", RenderSystem.getDevice().getDeviceInfo().backendName(), VIEWS.size());
		return view;
	}

	/** The player goes in by one end: what was seen through it is now around them, and they left the rest behind. */
	static void crossed(SlingPortal in, SlingPortal out) {
		for (WorldView view : VIEWS) {
			if (view.portalId != in.getId() || !view.ready()) continue;
			for (WorldView other : VIEWS) if (out != null && other != view && other.portalId == out.getId()) other.portalId = Integer.MIN_VALUE;
			view.trade();
			view.startOver();
			view.portalId = out == null ? Integer.MIN_VALUE : out.getId();
			return;
		}
	}

	/**
	 * The player's level becomes {@code now}, which was seen through a portal. The view that showed it hands over its
	 * terrain and goes on with the level left behind, ready for whoever looks back. False if no view had any.
	 */
	static boolean changedLevel(ClientLevel before, ClientLevel now) {
		for (WorldView view : VIEWS) {
			if (view.level() != now || !view.ready()) continue;
			view.trade();
			view.follow(before);
			view.startOver();
			view.portalId = Integer.MIN_VALUE;
			return true;
		}
		return false;
	}

	public static boolean hasViews() {
		return !VIEWS.isEmpty();
	}

	/** An extractor that only stands for a dimension seen through a portal. */
	public static boolean isElsewhere(LevelExtractor source) {
		return source != Minecraft.getInstance().levelExtractor && VIEWS.stream().noneMatch(view -> view.extractor() == source);
	}

	public static void sectionChanged(LevelExtractor source, int x, int y, int z) {
		ClientLevel main = Minecraft.getInstance().level;
		for (WorldView view : VIEWS) {
			// Views have extractors of their own, which are never a level's: this does not go round in circles.
			if (view.level().levelExtractor != source || source == Minecraft.getInstance().levelExtractor && view.level() != main) continue;
			view.sectionChanged(x, y, z);
		}
	}

	/** Render distance, graphics or resources changed, or another level was entered. */
	public static void everythingChanged(LevelExtractor source) {
		if (source == Minecraft.getInstance().levelExtractor) startOver = true;
	}

	private static void clear() {
		startOver = false;
		VIEWS.forEach(WorldView::close);
		VIEWS.clear();
	}
}
