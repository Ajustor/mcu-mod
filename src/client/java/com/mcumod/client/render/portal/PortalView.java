package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalFrame;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3fc;

/**
 * What one sees through a sling portal, painted into a small texture by casting rays from the other end.
 * <p>
 * Deliberately not a second render of the level: it works with any graphics backend and shader pack, and costs a
 * bounded number of rays per tick. The price is a painting-like image (one colour per block face, no entities), and
 * nothing when the destination is in another dimension or too far to be loaded: the portal then shows its swirl.
 */
public final class PortalView {

	private static final int SIZE = 56;
	/** One pixel out of this many is refreshed each tick. */
	private static final int INTERLACE = 4;
	private static final double RANGE = 72;
	private static final double MAX_CAMERA_DISTANCE = 32;
	private static final Map<Integer, PortalView> VIEWS = new HashMap<>();

	private final DynamicTexture texture;
	private final Identifier id;
	private int phase;
	/** Pixels painted since the view opened: shown only once complete. */
	private int passes;

	private PortalView(int entityId) {
		texture = new DynamicTexture("mcu portal view", SIZE, SIZE, true);
		id = McuMod.id("portal_view/" + entityId);
		Minecraft.getInstance().getTextureManager().register(id, texture);
	}

	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (!ForeignWorlds.isActing()) tick(level);
		});
	}

	/** Texture to draw, or empty when there is nothing to see. */
	public static Optional<Identifier> of(SlingPortal portal) {
		PortalView view = VIEWS.get(portal.getId());
		return view == null || view.passes < INTERLACE ? Optional.empty() : Optional.of(view.id);
	}

	private static void tick(ClientLevel level) {
		Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
		for (Iterator<Map.Entry<Integer, PortalView>> it = VIEWS.entrySet().iterator(); it.hasNext(); ) {
			var entry = it.next();
			if (!(level.getEntity(entry.getKey()) instanceof SlingPortal portal) || !visible(level, portal, camera)) {
				Minecraft.getInstance().getTextureManager().release(entry.getValue().id);
				it.remove();
			}
		}
		for (Entity entity : level.entitiesForRendering()) {
			if (entity instanceof SlingPortal portal && visible(level, portal, camera)) {
				VIEWS.computeIfAbsent(portal.getId(), PortalView::new).paint(level, portal, camera);
			}
		}
	}

	private static boolean visible(ClientLevel level, SlingPortal portal, Vec3 camera) {
		PortalFrame frame = portal.frame();
		if (frame.side(camera) <= 0 || camera.distanceTo(frame.center()) > MAX_CAMERA_DISTANCE) return false;
		GlobalPos exit = portal.exit().orElse(null);
		return exit != null && exit.dimension().equals(level.dimension()) && level.hasChunkAt(exit.pos());
	}

	private void paint(ClientLevel level, SlingPortal portal, Vec3 camera) {
		PortalFrame here = portal.frame();
		PortalFrame there = portal.exitFrame().orElseThrow();
		Vec3 right = here.normal().cross(new Vec3(0, 1, 0)).normalize();
		NativeImage pixels = texture.getPixels();
		float day = level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_LIGHT_FACTOR);
		Vector3fc zenith = level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_COLOR);
		int sky = (int) (zenith.x() * 255) << 16 | (int) (zenith.y() * 255) << 8 | (int) (zenith.z() * 255);
		for (int y = 0; y < SIZE; y++) {
			for (int x = (y * 2 + phase) % INTERLACE; x < SIZE; x += INTERLACE) {
				double u = (x + 0.5) / SIZE * 2 - 1, v = 1 - (y + 0.5) / SIZE * 2;
				if (u * u + v * v > 1.05) continue;
				Vec3 point = here.center().add(right.scale(u * here.radius())).add(0, v * here.radius(), 0);
				Vec3 direction = here.rotate(point.subtract(camera).normalize(), there);
				pixels.setPixel(x, y, look(level, here.map(point, there), direction, day, sky));
			}
		}
		phase = (phase + 1) % INTERLACE;
		if (passes < INTERLACE) passes++;
		texture.upload();
	}

	private static int look(ClientLevel level, Vec3 from, Vec3 direction, float day, int zenith) {
		int sky = mix(scale(0xC0D8FF, day), zenith, (float) Math.clamp(direction.y * 1.6, 0, 1));
		BlockHitResult hit = level.clip(new ClipContext(from, from.add(direction.scale(RANGE)), ClipContext.Block.OUTLINE,
				ClipContext.Fluid.ANY, CollisionContext.empty()));
		if (hit.getType() == HitResult.Type.MISS) return 0xFF000000 | sky;
		BlockPos pos = hit.getBlockPos();
		Direction face = hit.getDirection();
		int colour = level.getBlockState(pos).getMapColor(level, pos).col;
		BlockPos outside = pos.relative(face);
		float light = Math.max(level.getBrightness(LightLayer.BLOCK, outside), level.getBrightness(LightLayer.SKY, outside) * day) / 15f;
		float shade = switch (face.getAxis()) {
			case Y -> face == Direction.UP ? 1f : 0.5f;
			case Z -> 0.8f;
			default -> 0.62f;
		};
		// A little grain, fixed to the block surface, reads as texture.
		Vec3 at = hit.getLocation().scale(4);
		int hash = (int) Math.floor(at.x + 0.01) * 73428767 ^ (int) Math.floor(at.y + 0.01) * 912931 ^ (int) Math.floor(at.z + 0.01) * 42317861;
		float grain = 0.92f + ((hash >>> 7) & 15) / 100f;
		int lit = scale(colour, shade * grain * (0.12f + 0.88f * light));
		float haze = (float) Math.min(1, hit.getLocation().distanceTo(from) / RANGE);
		return 0xFF000000 | mix(lit, sky, haze * haze);
	}

	private static int scale(int rgb, float k) {
		int r = Math.min(255, (int) ((rgb >> 16 & 255) * k)), g = Math.min(255, (int) ((rgb >> 8 & 255) * k)), b = Math.min(255, (int) ((rgb & 255) * k));
		return r << 16 | g << 8 | b;
	}

	private static int mix(int a, int b, float t) {
		int out = 0;
		for (int shift = 0; shift <= 16; shift += 8) {
			int from = a >> shift & 255, to = b >> shift & 255;
			out |= (int) (from + (to - from) * t) << shift;
		}
		return out;
	}
}
