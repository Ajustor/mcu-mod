package com.mcumod.phases.skull;

import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.skull.SkullPathRules.Charge;
import com.mcumod.phases.story.entity.EnergyBolt;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/** The Tesseract runs in them: every blow leaves some of it, until they let it out or the fight is over. */
final class LivingWeapon {

	private LivingWeapon() {
	}

	/** On their own game too. */
	static Charge held(Player player) {
		return HeroPowers.rank(player, SkullPath.LIVING_WEAPON) == 0 ? Charge.NONE : player.getAttachedOrElse(SkullAttachments.CHARGES, Charge.NONE);
	}

	static void struck(ServerPlayer player) {
		if (HeroPowers.rank(player, SkullPath.LIVING_WEAPON) == 0) return;
		Charge before = held(player), after = before.struck(player.level().getGameTime());
		if (after != before) player.setAttached(SkullAttachments.CHARGES, after);
	}

	/** Whatever they strike with. */
	static float charged(DamageSource source, float damage) {
		return source.getEntity() instanceof ServerPlayer player ? damage * SkullPathRules.charged(held(player).count()) : damage;
	}

	/** Full, for whoever knows how: the ray goes through, and costs half. */
	static boolean pierces(Player player) {
		return HeroPowers.rank(player, SkullPath.CONDUIT) > 0 && held(player).isFull();
	}

	static void overflow(ServerPlayer player) {
		Charge held = held(player);
		TesseractArms.overflow(player, player.level(), held.count());
		player.setAttached(SkullAttachments.CHARGES, held.spent(HeroPowers.rank(player, SkullPath.RESERVE)));
	}

	static void tick(ServerPlayer player) {
		if (!player.hasAttached(SkullAttachments.CHARGES)) return;
		int count = held(player).count();
		if (count == 0 || !HeroExperience.isFighting(player)) {
			player.removeAttached(SkullAttachments.CHARGES);
		} else if (player.tickCount % 6 == 0) {
			// The more there is, the more of it is seen.
			player.level().sendParticles(new DustParticleOptions(EnergyBolt.TESSERACT, 0.8f), player.getX(), player.getY() + 1, player.getZ(), count, 0.28, 0.5, 0.28, 0);
		}
	}
}
