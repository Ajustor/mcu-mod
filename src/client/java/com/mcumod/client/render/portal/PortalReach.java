package com.mcumod.client.render.portal;

import com.mcumod.core.portal.PortalFrame;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Pointing at blocks through a portal of the same dimension, to mine or use them. The server agrees through
 * {@link com.mcumod.phases.phase2.entity.SlingPortal#reaches}. Creatures over there are out of reach.
 */
public final class PortalReach {

	private static final int NONE = Integer.MIN_VALUE;
	/** The portal the pointed block is seen through. */
	private static int portal = NONE;

	private PortalReach() {
	}

	/** Whether the outline of the pointed block belongs in the view through that portal. */
	static boolean isThrough(int portalId) {
		return portal == portalId;
	}

	public static HitResult through(LocalPlayer player, Entity eye, float partial, HitResult near) {
		portal = NONE;
		double range = player.blockInteractionRange();
		Vec3 from = eye.getEyePosition(partial), look = eye.getViewVector(partial);
		PortalCrossing.Passage passage = PortalCrossing.between(player.level(), from, from.add(look.scale(range)));
		if (passage == null) return near;
		PortalFrame here = passage.here(), there = passage.there();
		double away = here.side(from) / -look.dot(here.normal());
		if (near != null && near.getType() != HitResult.Type.MISS && near.getLocation().distanceTo(from) < away) return near;
		portal = passage.portal().getId();
		Vec3 out = here.map(from.add(look.scale(away)), there), end = out.add(here.rotate(look, there).scale(range - away));
		return player.level().clip(new ClipContext(out, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
	}
}
