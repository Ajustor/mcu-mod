package com.mcumod.client.render.portal;

import com.mcumod.core.portal.PortalFrame;
import com.mcumod.phases.phase2.entity.SlingPortal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * How far each portal is from being open, as this player sees it. Sparks draw the ring as fast as the land beyond gets
 * ready; only once it is all there does the inside open, from its middle. Nobody goes through before.
 */
public final class PortalOpening {

	/** What there is to show in a portal right now. */
	enum Inside {
		/** Not looked into: seen from behind, or out of sight. */
		UNSEEN,
		/** Too far to be looked into. */
		FAR,
		PREPARING,
		READY
	}

	/** Shortest time to draw the ring, then to open the inside, in ms. */
	private static final float DRAWING = 600, OPENING = 350;
	/** The other side may never come (server too busy): the portal then opens on a painted view. */
	private static final long PATIENCE = 6000;
	private static final Map<Integer, PortalOpening> ALL = new HashMap<>();
	private static final PortalOpening OPEN = new PortalOpening(true), SHUT = new PortalOpening(false);
	private static long last;
	private static long lastTick;

	private float ring;
	private float iris;
	private boolean passable;
	private long preparingSince;

	private PortalOpening(boolean formed) {
		if (!formed) return;
		ring = 1;
		iris = 1;
		passable = true;
	}

	/** Portals seen through another one are not followed: they look open as soon as they are for everyone. */
	static PortalOpening of(SlingPortal portal) {
		return ALL.getOrDefault(portal.getId(), portal.isFormed() ? OPEN : SHUT);
	}

	/** Part of the ring already drawn, 0 to 1. */
	public float ring() {
		return ring;
	}

	/** Radius of the open part, 0 to 1. */
	public float iris() {
		return 1 - (1 - iris) * (1 - iris);
	}

	/** Whether one can go through: from the first time it opened. */
	public static boolean isPassable(SlingPortal portal) {
		return of(portal).passable;
	}

	/** For test scenes. */
	public static float[] progress(SlingPortal portal) {
		return new float[]{of(portal).ring(), of(portal).iris()};
	}

	/** Every frame, once the views are drawn. */
	static void update(ClientLevel level) {
		long now = Util.getMillis();
		float elapsed = Math.min(100, now - last);
		last = now;
		boolean tick = level.getGameTime() != lastTick;
		lastTick = level.getGameTime();
		Set<Integer> there = new HashSet<>();
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof SlingPortal portal)) continue;
			there.add(portal.getId());
			ALL.computeIfAbsent(portal.getId(), id -> new PortalOpening(portal.isFormed())).advance(level, portal, now, elapsed, tick);
		}
		ALL.keySet().retainAll(there);
	}

	private void advance(ClientLevel level, SlingPortal portal, long now, float elapsed, boolean tick) {
		Inside inside = LivePortals.inside(portal);
		float goal = 1;
		if (inside == Inside.PREPARING) {
			if (preparingSince == 0) preparingSince = now;
			if (now - preparingSince > PATIENCE) inside = Inside.READY;
			else goal = 0.1f + 0.9f * LivePortals.progress(portal);
		} else {
			preparingSince = 0;
		}
		ring = Math.max(ring, Math.min(goal, ring + elapsed / DRAWING));
		if (ring < 1) {
			iris = 0;
			if (tick) sparks(level, portal.frame());
			return;
		}
		switch (inside) {
			case READY -> {
				if (iris == 0) {
					Vec3 at = portal.frame().center();
					level.playLocalSound(at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4f, 1.3f, false);
				}
				iris = Math.min(1, iris + elapsed / OPENING);
				passable |= iris > 0.7f;
			}
			case PREPARING, FAR -> iris = 0;
			case UNSEEN -> passable = true;
		}
	}

	/** Where the ring is being drawn, from the top, relative to its centre. */
	static Vec3 head(Vec3 right, Vec3 up, double ring) {
		double angle = angle(ring);
		return right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
	}

	static double angle(double ring) {
		return Math.PI / 2 - ring * Math.PI * 2;
	}

	private void sparks(ClientLevel level, PortalFrame frame) {
		Vec3 right = frame.right(), up = frame.up();
		Vec3 out = head(right, up, ring);
		Vec3 along = out.subtract(head(right, up, ring + 0.02)).normalize();
		Vec3 at = frame.center().add(out.scale(frame.radius()));
		RandomSource random = level.getRandom();
		for (int i = 0; i < 6; i++) {
			Vec3 speed = along.scale(0.05 + random.nextDouble() * 0.12).add(out.scale(random.nextDouble() * 0.06));
			level.addParticle(i % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.WAX_ON, at.x, at.y, at.z, speed.x, speed.y, speed.z);
		}
	}
}
