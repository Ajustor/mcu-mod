package com.mcumod.phases.combo;

import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Jumping at the shield a friend holds up: they throw one up, the way one looks. */
public final class Springboard implements ComboEffect {

	private static final String JUMP = "jump";
	/** Going past is no jump at it: that close, moving to it that fast, looking at it that straight. */
	private static final double REACH = 2.3, SPEED = 0.08, STRAIGHT = Math.cos(Math.toRadians(50));
	private static final double UP = 1.55, HIGHER = 0.45, FORWARD = 1.1;
	private static final double SHOWN_AT = 8;

	private final TeamCombo combo = new Relay("springboard", Step.of(Way.STANDS, TeamCombos.GUARD), Step.of(Way.JUMPS, JUMP), Link.TO_FIRST);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	@Override
	public Shown shown() {
		return Shown.SHIELD;
	}

	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return ally.distanceToSqr(first) < SHOWN_AT * SHOWN_AT;
	}

	/** Somebody jumps, by the key. */
	public static void jumped(ServerPlayer player) {
		for (ServerPlayer bearer : player.level().players()) {
			if (bearer != player && isAt(player, bearer) && TeamCombos.onShield(player, Way.JUMPS, JUMP, bearer, null)) return;
		}
	}

	private static boolean isAt(ServerPlayer player, ServerPlayer bearer) {
		Vec3 way = bearer.position().subtract(player.position());
		if (Math.abs(way.y) > 1.5 || way.horizontalDistance() > REACH || !Shields.faces(bearer, player.position())) return false;
		Vec3 to = way.horizontal().normalize(), look = player.getLookAngle().horizontal();
		return player.getKnownMovement().horizontal().dot(to) >= SPEED && look.lengthSqr() > 1.0e-4 && look.normalize().dot(to) >= STRAIGHT;
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		ServerPlayer player = moment.second();
		Vec3 look = player.getLookAngle();
		player.setDeltaMovement(look.x * FORWARD, UP + HIGHER * Math.max(0, look.y), look.z * FORWARD);
		player.syncVelocity = true; // also tells the player himself, who owns his own movement
		FallGuard.untilLanding(player);
		FallGuard.protect(player, 40); // they may touch the ground once more before their game hears of it
		return List.of();
	}
}
