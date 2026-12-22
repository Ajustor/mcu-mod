package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.GlobalPos;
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
	private static boolean failed;
	private static long lastCost;
	private static boolean startOver;

	private LivePortals() {
	}

	/** Loads the pipeline early enough to be compiled with the game's own. */
	public static void register() {
		McuMod.LOGGER.debug("Portal pipeline {}", PIPELINE.getLocation());
	}

	/** True while the level is being drawn for a portal, not for the screen. */
	public static boolean isDrawing() {
		return target != null;
	}

	public static RenderTarget target() {
		return target;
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

	/** Processor time the views took in the last frame, in nanoseconds (test scenes). */
	public static long lastCost() {
		return lastCost;
	}

	public static void draw(GraphicsResourceAllocator pool, CameraRenderState eye, Matrix4f lens) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (failed || level == null || minecraft.player == null) return;
		GameRenderState main = minecraft.gameRenderer.gameRenderState();
		if (startOver || VIEWS.stream().anyMatch(v -> v.level() != level)) clear();
		long start = System.nanoTime();
		VIEWS.forEach(v -> v.hear(main.levelRenderState.chunkLoadingRenderState));
		List<SlingPortal> seen = inSight(level, eye);
		for (WorldView view : VIEWS) view.idleFrames++;
		try {
			for (SlingPortal portal : seen) {
				WorldView view = viewFor(portal, seen, level, minecraft);
				view.idleFrames = 0;
				view.draw(pool, eye, main.levelRenderState, main.optionsRenderState, portal.frame(), portal.exitFrame().orElseThrow(), lens);
			}
		} catch (RuntimeException e) {
			// Portals keep working with their painted view; better than a crash in someone's world.
			McuMod.LOGGER.error("Views through portals are off until the game restarts", e);
			failed = true;
			clear();
		}
		VIEWS.removeIf(view -> {
			if (view.idleFrames < IDLE_FRAMES) return false;
			view.close();
			return true;
		});
		lastCost = System.nanoTime() - start;
	}

	private static List<SlingPortal> inSight(ClientLevel level, CameraRenderState eye) {
		List<SlingPortal> seen = new ArrayList<>();
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof SlingPortal portal)) continue;
			PortalFrame frame = portal.frame();
			GlobalPos exit = portal.exit().orElse(null);
			if (exit == null || !exit.dimension().equals(level.dimension()) || !level.hasChunkAt(exit.pos())) continue;
			if (frame.side(eye.pos) <= 0 || eye.pos.distanceTo(frame.center()) > MAX_DISTANCE) continue;
			if (!eye.cullFrustum.isVisible(portal.getBoundingBox().inflate(1.5))) continue;
			seen.add(portal);
		}
		seen.sort(Comparator.comparingDouble(p -> p.frame().center().distanceToSqr(eye.pos)));
		return seen.size() > MAX_VIEWS ? seen.subList(0, MAX_VIEWS) : seen;
	}

	/** Keeps each portal on its own view, whose terrain is already compiled. */
	private static WorldView viewFor(SlingPortal portal, List<SlingPortal> seen, ClientLevel level, Minecraft minecraft) {
		for (WorldView view : VIEWS) if (view.portalId == portal.getId()) return view;
		for (WorldView view : VIEWS) {
			if (seen.stream().anyMatch(p -> p.getId() == view.portalId)) continue;
			view.portalId = portal.getId();
			return view;
		}
		RenderTarget screen = minecraft.gameRenderer.mainRenderTarget();
		WorldView view = new WorldView(level, screen.width, screen.height);
		view.portalId = portal.getId();
		VIEWS.add(view);
		McuMod.LOGGER.info("Portal view opened ({}, {} in use)", RenderSystem.getDevice().getDeviceInfo().backendName(), VIEWS.size());
		return view;
	}

	/** The player goes in by one end: what was seen through it is now around them, and they left the rest behind. */
	static void crossed(SlingPortal in, SlingPortal out) {
		for (WorldView view : VIEWS) {
			if (view.portalId != in.getId() || !view.ready()) continue;
			for (WorldView other : VIEWS) if (out != null && other != view && other.portalId == out.getId()) other.portalId = Integer.MIN_VALUE;
			view.trade();
			view.portalId = out == null ? Integer.MIN_VALUE : out.getId();
			return;
		}
	}

	public static void sectionChanged(LevelExtractor source, int x, int y, int z) {
		if (source != Minecraft.getInstance().levelExtractor) return;
		for (WorldView view : VIEWS) view.extractor().setSectionDirty(x, y, z);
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
