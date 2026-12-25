package com.mcumod.client.anim;

import com.mcumod.core.suit.WalkInSequence;
import com.mcumod.core.suit.WalkInSequence.Phase;
import com.mcumod.phases.phase2.entity.SuitSentry;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Stepping back into an open suit, or out of it. One's own game does the walking, the server only checks. */
public final class SuitStep {

	/** For a suit of human size. */
	private static final double AHEAD = 1.3, EYES = 1.62;

	/** When each player was last seen getting in or out. */
	private static final Map<Player, Long> SEEN = new WeakHashMap<>();
	private static SuitSentry current;
	private static Vec3 from, to;

	private SuitStep() {
	}

	public static void register() {
		ClientTickEvents.START_LEVEL_TICK.register(SuitStep::look);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player != null && mc.level != null && current != null) walk(mc.player);
		});
	}

	/** In a suit whose plates are moving, or a moment ago. */
	public static boolean isStepping(Player player) {
		Long seen = SEEN.get(player);
		return seen != null && player.level().getGameTime() - seen < 5;
	}

	private static void look(ClientLevel level) {
		if (com.mcumod.client.render.portal.ForeignWorlds.isActing()) return;
		SuitSentry mine = null;
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof SuitSentry suit) || !suit.isBusy() || !(level.getEntity(suit.riderId()) instanceof Player rider)) continue;
			SEEN.put(rider, level.getGameTime());
			if (rider instanceof LocalPlayer) mine = suit;
		}
		if (mine != current) {
			current = mine;
			from = null;
		}
	}

	private static void walk(LocalPlayer player) {
		if (current.isRemoved() || !current.isBusy()) return;
		Phase phase = current.phase();
		if (from == null) {
			from = player.position();
			to = phase.isEntering() ? from : out(player);
		}
		float inside = WalkInSequence.inside(phase, current.clock());
		// In the Hulkbuster one is up in its chest, eyes at the height of its own.
		Vec3 suit = current.position().add(0, EYES * (current.getScale() - 1), 0), place = to.lerp(suit, inside);
		double speed = place.distanceTo(new Vec3(player.xo, player.yo, player.zo));
		player.setPos(place);
		player.setDeltaMovement(Vec3.ZERO);
		if (speed > 0.01) player.walkAnimation.update((float) Math.min(1.0, speed * 4), 0.4f, 1f);
		if (!phase.isEntering() || current.clock() <= WalkInSequence.PLATES) return;
		// Back to the suit, then in.
		float turn = current.clock() >= WalkInSequence.PLATES + WalkInSequence.STEP ? 1f : 0.35f;
		player.setYRot(player.getYRot() + turn * Mth.wrapDegrees(current.getYRot() - player.getYRot()));
		player.setXRot(Mth.lerp(turn, player.getXRot(), 0f));
		player.yBodyRot = player.getYRot();
	}

	/** Just in front of the suit, or where one is when there is a wall. */
	private static Vec3 out(LocalPlayer player) {
		Vec3 step = Vec3.directionFromRotation(0f, current.getYRot()).scale(AHEAD * current.getScale());
		Vec3 out = current.position().add(step);
		return player.level().noCollision(player, player.getBoundingBox().move(out.subtract(player.position()))) ? out : current.position();
	}
}
