package com.mcumod.phases.combo;

import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Bound by the whip or the bands of a sorcerer, then under the fists of the Hulk: they take all of the blow, wherever they stand, and stay there. */
public final class Vice implements ComboEffect {

	/** What they take in all, as a share of the blow at its middle; and at least that share on top of what they took. */
	private static final float IN_ALL = 1.5f, AT_LEAST = 0.5f;
	private static final int PINNED = 60;

	private final TeamCombo combo = new Relay("vice", Step.of(Way.HIT, MysticAbilities.WHIP.toString(), MysticAbilities.BANDS.toString()), Step.of(Way.HIT, HulkAbilities.SMASH.toString()), Link.SAME_TARGET);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return HulkAbilities.isHulk(ally);
	}

	private static List<LivingEntity> caught(Moment moment) {
		return moment.targets().stream().filter(e -> Blows.canHit(moment.first(), moment.second(), e)).toList();
	}

	@Override
	public boolean fits(Moment moment) {
		return !caught(moment).isEmpty();
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		List<LivingEntity> caught = caught(moment);
		float full = HulkAbilities.smash(moment.second());
		for (LivingEntity e : caught) {
			Blows.strike(moment.second(), e, Math.max(full * IN_ALL - moment.dealt().getOrDefault(e, 0f), full * AT_LEAST));
			if (Blows.isFirm(e)) continue;
			// The blow has just thrown them away.
			e.setDeltaMovement(Vec3.ZERO);
			e.syncVelocity = true;
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, e instanceof Player ? PINNED / 2 : PINNED, 9, false, false));
		}
		return caught;
	}
}
