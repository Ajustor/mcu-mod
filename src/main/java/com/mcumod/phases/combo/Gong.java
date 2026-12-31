package com.mcumod.phases.combo;

import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Mjolnir, or Stormbreaker, thrown at the shield a friend holds up: the vibranium gives the blow back all around. */
public final class Gong implements ComboEffect {

	public static final double RADIUS = 7;
	private static final float DAMAGE = 12;
	private static final double RANGE = 32;

	private final TeamCombo combo = new Relay("gong", Step.of(Way.STANDS, TeamCombos.GUARD), Step.of(Way.HIT, ThorAbilities.THROW.toString()), Link.TO_FIRST);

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
		return ThorAbilities.wields(ally) && ally.distanceToSqr(first) < RANGE * RANGE;
	}

	/** Asked by the hammer before it hurts whoever it touched. @return whether it rang, and only has to go home */
	public static boolean rings(ReturningWeapon hammer, Entity touched) {
		if (!(hammer.getOwner() instanceof ServerPlayer thor) || !(touched instanceof ServerPlayer bearer)) return false;
		if (!Shields.faces(bearer, bearer.position().subtract(hammer.getDeltaMovement()))) return false;
		if (!TeamCombos.onShield(thor, Way.HIT, ThorAbilities.THROW.toString(), bearer, hammer)) return false;
		hammer.spare(bearer);
		return true;
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		ServerPlayer thor = moment.second();
		Vec3 at = Shields.front(moment.first());
		List<LivingEntity> foes = Blows.foes(thor, moment.first(), at, RADIUS);
		for (LivingEntity e : foes) {
			double near = 1 - 0.6 * Math.min(1, Blows.distance(e, at) / RADIUS);
			Blows.strike(thor, e, (float) (HeroPowers.damage(thor, ThorAbilities.PATH, DAMAGE) * near));
			Blows.push(e, e.position().subtract(at), 1.4 * near, 0.2 + 0.3 * near);
		}
		return foes;
	}
}
