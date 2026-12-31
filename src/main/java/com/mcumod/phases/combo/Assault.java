package com.mcumod.phases.combo;

import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.combo.Volley;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** Any two players, whatever they can do: three blows of theirs on the same one in two seconds, and the last one staggers. */
public final class Assault implements ComboEffect {

	private static final int BLOWS = 3, WITHIN = 40;
	private static final float MORE = 0.15f;
	private static final int STAGGERS = 25;

	private final TeamCombo combo = new Volley("assault", BLOWS, WITHIN);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return true;
	}

	private static List<LivingEntity> struck(Moment moment) {
		return moment.targets().stream().filter(e -> Blows.canHit(moment.first(), moment.second(), e)).toList();
	}

	@Override
	public boolean fits(Moment moment) {
		return !struck(moment).isEmpty();
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		List<LivingEntity> struck = struck(moment);
		for (LivingEntity e : struck) {
			Blows.strike(moment.second(), e, MORE * moment.dealt().getOrDefault(e, 0f));
			if (Blows.isFirm(e)) continue;
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STAGGERS, 3, false, false));
			Blows.push(e, e.position().subtract(moment.second().position()), 0.35, 0.12);
		}
		return struck;
	}
}
