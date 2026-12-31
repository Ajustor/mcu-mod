package com.mcumod.client.render.portal;

import com.mcumod.core.portal.PortalFrame;
import com.mcumod.phases.phase2.entity.SlingPortal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.phys.Vec3;

/**
 * Whoever goes through a ring to another place of the same world: creatures, things, other players. The game is only told where they are now, and would
 * have them slide over there across the land. They are put where the other ring takes them instead, and go on from there.
 */
public final class PortalPassers {

	/** Shorter moves than this are not worth a look at the rings: nobody would see them slide. */
	private static final double SHORT = 2;
	/** Blocks from the middle of the rings, at most, and ticks of its own speed: where somebody fast was last known to be is a little old. */
	private static final double NEAR = 6, LATE = 3;

	private PortalPassers() {
	}

	/** Before the game has this one go along {@code path}. @return what is left of the way */
	public static PositionPath follow(Entity one, PositionPath path) {
		if (path == null || !(one.level() instanceof ClientLevel level)) return path;
		Vec3 from = one.position(), to = path.endPosition();
		// Whoever sits on it knows by themselves that they go through.
		if (from.distanceTo(to) < SHORT || one.hasIndirectPassenger(Minecraft.getInstance().player)) return path;
		double reach = NEAR + LATE * one.getDeltaMovement().length();
		for (Entity other : level.entitiesForRendering()) {
			if (!(other instanceof SlingPortal ring) || ring.exit().filter(exit -> exit.dimension().equals(level.dimension())).isEmpty()) continue;
			PortalFrame here = ring.frame(), there = ring.exitFrame().orElseThrow();
			if (!here.leads(there, from, to, reach)) continue;
			// Not behind that ring, whose picture would hide them: they are out of it already, or nobody would have said so.
			double behind = Math.min(there.side(here.map(from, there)), there.side(here.map(one.oldPosition(), there)));
			Vec3 nearer = there.normal().scale(Math.max(0, -behind));
			one.getSelfAndPassengers().forEach(each -> put(each, here, there, nearer));
			if (one.isInterpolating()) one.getInterpolation().cancel();
			return PositionPath.of(to);
		}
		return path;
	}

	private static void put(Entity one, PortalFrame here, PortalFrame there, Vec3 nearer) {
		float turn = here.turn(there);
		Vec3 before = here.map(one.oldPosition(), there).add(nearer);
		one.setPos(here.map(one.position(), there).add(nearer));
		one.setYRot(one.getYRot() + turn);
		one.setOldPosAndRot(before, one.yRotO + turn, one.xRotO);
		if (!(one instanceof LivingEntity living)) return;
		living.yBodyRot += turn;
		living.yBodyRotO += turn;
		living.yHeadRot += turn;
		living.yHeadRotO += turn;
		living.lerpHeadTo(living.yHeadRot, 1);
	}
}
