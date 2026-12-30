package com.mcumod.phases.combo;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Thor's lightning, then the clap of a Hulk nearby: the wave takes it from one enemy to the next. */
public final class Thunder implements ComboEffect {

	private static final double NEAR = 12, SHOWN_AT = 24;
	/** Of the clap itself. */
	private static final double CLAP_REACH = 10, CLAP_ANGLE = 40;
	private static final double JUMP = 7;
	private static final int MOST = 8;
	private static final float DAMAGE = 9, FADES = 0.9f;

	private final TeamCombo combo = new Relay("thunder", Step.of(Way.LANDS, TeamCombos.LIGHTNING), Step.of(Way.CAST, HulkAbilities.CLAP.toString()), Link.NEAR, NEAR, Relay.WINDOW);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	@Override
	public Shown shown() {
		return Shown.GROUND;
	}

	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return HulkAbilities.isHulk(ally) && ally.distanceToSqr(deed.x(), deed.y(), deed.z()) < SHOWN_AT * SHOWN_AT;
	}

	private static List<LivingEntity> clapped(Moment moment) {
		return Combat.inCone(moment.second(), CLAP_REACH, CLAP_ANGLE).stream().filter(e -> Blows.isFoe(moment.first(), moment.second(), e)).toList();
	}

	/** A clap at nobody leaves the lightning where it is. */
	@Override
	public boolean fits(Moment moment) {
		return !clapped(moment).isEmpty();
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		ServerPlayer thor = moment.first(), hulk = moment.second();
		List<LivingEntity> chain = new ArrayList<>();
		LivingEntity next = clapped(moment).getFirst();
		while (next != null && chain.size() < MOST) {
			LivingEntity from = next;
			chain.add(from);
			next = Blows.foes(thor, hulk, from.getBoundingBox().getCenter(), JUMP).stream().filter(e -> !chain.contains(e) && from.hasLineOfSight(e)).findFirst().orElse(null);
		}
		float damage = HeroPowers.damage(thor, ThorAbilities.PATH, DAMAGE);
		for (LivingEntity e : chain) {
			Blows.strike(thor, e, damage);
			damage *= FADES;
		}
		return chain;
	}
}
