package com.mcumod.gametest;

import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.core.portal.PortalFrame;
import com.mcumod.phases.phase2.entity.SlingPortal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Image by image, who of those a scene follows is known to the game, in sight, and drawn: around the player and through the rings. */
public final class Drawn {

	/**
	 * One of those followed, in one view of one image. {@code at} is where it is drawn, or null. {@code inSight} does not ask whether it is drawn:
	 * nothing stands between the eye and its middle, by way of the ring for a view through one. {@code legs} is how far its walk has gone.
	 */
	record Look(int image, long tick, boolean through, Identifier world, String who, Vec3 at, float legs, boolean inSight, String why) {

		boolean shown() {
			return at != null && inSight;
		}
	}

	record Known(long tick, Set<String> who, Set<String> twice) {
	}

	/** By what stays the same on the other side of a portal between two worlds, unlike its number. */
	static final Map<UUID, String> WHO = new ConcurrentHashMap<>();
	private static final Map<Integer, EntityRenderState> HANDED = new HashMap<>();
	private static final List<Look> LOOKS = new ArrayList<>();
	/** For each image: when it was, and everyone the game has, in whichever world. */
	private static final List<Known> KNOWN = new ArrayList<>();
	private static int image;
	private static volatile boolean on;

	private Drawn() {
	}

	static void start() {
		LOOKS.clear();
		KNOWN.clear();
		image = -1;
		on = true;
	}

	static List<Look> stop() {
		on = false;
		return List.copyOf(LOOKS);
	}

	static List<Known> known() {
		return List.copyOf(KNOWN);
	}

	public static void one(Entity entity, EntityRenderState state) {
		// A mod that hides somebody hands over a bare state, with nothing in it of what its kind looks like.
		if (on && WHO.containsKey(entity.getUUID()) && state.getClass() != EntityRenderState.class) HANDED.put(entity.getId(), state);
	}

	/** Once for each view of an image, the player's own first. */
	public static void view(ClientLevel level, Camera camera, Frustum frustum, LevelRenderer renderer) {
		if (!on) return;
		boolean through = LivePortals.isDrawing();
		if (!through) image++;
		else if (image < 0) return;
		long tick = Minecraft.getInstance().level.getGameTime();
		for (Entity entity : level.entitiesForRendering()) {
			String who = WHO.get(entity.getUUID());
			if (who == null) continue;
			EntityRenderState state = HANDED.get(entity.getId());
			Vec3 at = state == null ? null : new Vec3(state.x, state.y, state.z), eye = camera.position();
			String why = at != null ? "" : (renderer.isSectionCompiledAndVisible(entity.blockPosition(), 0) ? "" : "its land is not built, ")
					+ (Minecraft.getInstance().getEntityRenderDispatcher().shouldRender(entity, frustum, eye.x, eye.y, eye.z, 1) ? "" : "it is out of the picture, ") + entity.tickCount + " ticks old at " + entity.position();
			LOOKS.add(new Look(image, tick, through, level.dimension().identifier(), who, at, state instanceof LivingEntityRenderState walks ? walks.walkAnimationPos : 0, inSight(level, camera, frustum, through, entity), why));
		}
		HANDED.clear();
		if (through) return;
		Set<String> known = new HashSet<>(), twice = new HashSet<>();
		for (ClientLevel one : new ClientLevel[]{level, ForeignWorlds.find(Level.NETHER.identifier())}) {
			if (one != null) for (Entity entity : one.entitiesForRendering()) if (WHO.get(entity.getUUID()) instanceof String who && !known.add(who)) twice.add(who);
		}
		KNOWN.add(new Known(tick, known, twice));
	}

	/** Farther than this the game does not draw the smaller ones. */
	private static final double FAR = 48;

	private static boolean inSight(ClientLevel level, Camera camera, Frustum frustum, boolean through, Entity entity) {
		float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 eye = camera.position(), middle = entity.getPosition(partial).add(0, entity.getBbHeight() / 2, 0);
		if (middle.distanceTo(eye) > FAR || !frustum.isVisible(AABB.ofSize(middle, 0.1, 0.1, 0.1))) return false;
		Vec3 from = eye;
		if (through) {
			from = null;
			for (Entity one : level.entitiesForRendering()) {
				if (!(one instanceof SlingPortal ring)) continue;
				PortalFrame frame = ring.frame();
				double behind = frame.side(eye), ahead = frame.side(middle);
				if (behind >= 0 || ahead < -0.45) continue;
				// A little behind the ring is still in the picture: whoever is just coming out is not cut in half.
				Vec3 at = eye.lerp(middle, ahead > 0 ? behind / (behind - ahead) : 1);
				if (at.distanceTo(frame.center()) < frame.radius() * 0.85) from = at;
			}
			if (from == null) return false;
		} else for (Entity one : level.entitiesForRendering()) {
			// Behind what is seen in the ring; whoever is only half through still stands out of it.
			if (one instanceof SlingPortal ring && ring.frame().crossed(eye, middle) && ring.frame().side(middle) < -entity.getBbWidth() / 2) return false;
		}
		return level.clip(new ClipContext(from, middle, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity)).getType() == HitResult.Type.MISS;
	}
}
