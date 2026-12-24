package com.mcumod.client.fx;

import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** What Phase 3 abilities look and sound like. */
public final class Phase3Fx {

	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final int VIOLET = 0xA66BFF;

	private Phase3Fx() {
	}

	public static void register() {
		WebFx.register();
		PymFx.register();
		CastFxHandler.add(PantherAbilities.CLAWS, (level, p) -> {
			Vec3 look = p.getLookAngle();
			Vec3 side = Vec3.directionFromRotation(0f, p.getYRot()).cross(UP).normalize();
			Vec3 centre = p.getEyePosition().add(look.scale(1.9)).add(0, -0.35, 0);
			for (int i = -1; i <= 1; i++) { // three marks, slightly curved
				Vec3 before = null;
				for (int k = 0; k <= 6; k++) {
					double t = k / 6.0 * 2 - 1;
					Vec3 at = centre.add(side.scale(t * 0.95 + i * 0.12)).add(0, -t * 0.75 + i * 0.22, 0).add(look.scale(0.35 * (1 - t * t)));
					if (before != null) BeamRenderer.add(before, at, 0xD9D2F2, 0.045f, 5);
					before = at;
				}
			}
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.5f);
			CastFxHandler.sound(level, p, SoundEvents.TRIDENT_HIT, 0.4f, 1.8f);
		});
		CastFxHandler.add(PantherAbilities.BURST, (level, p) -> {
			// Still what it was before: the server only tells the new charge at its next round.
			float charge = Math.max(0.2f, p.getAttachedOrElse(McuAttachments.KINETIC_GLOW, 0) / 10f);
			Vec3 feet = p.position();
			double reach = 3.5 + 3 * charge;
			MysticFx.shock(feet.add(0, 0.12, 0), UP, VIOLET, 0.4, reach, 12);
			MysticFx.shock(feet.add(0, 1.1, 0), UP, 0xD9BFFF, 0.3, reach * 0.7, 9);
			RandomSource random = level.getRandom();
			for (int i = 0; i < 40 + 90 * charge; i++) {
				double a = random.nextDouble() * Math.PI * 2, r = 0.6 + random.nextDouble() * reach;
				level.addParticle(new DustParticleOptions(VIOLET, 1.4f), feet.x + Math.cos(a) * r, feet.y + 0.1 + random.nextDouble() * 1.4, feet.z + Math.sin(a) * r, 0, 0.05, 0);
			}
			CastFxHandler.ring(level, p, ParticleTypes.CLOUD, 36, 0.3 + 0.4 * charge);
			DynamicLights.flash(feet.add(0, 1, 0), 15, 9);
			CastFxHandler.sound(level, p, SoundEvents.WARDEN_SONIC_BOOM, 0.5f + 0.5f * charge, 1.4f);
			CastFxHandler.sound(level, p, SoundEvents.MACE_SMASH_GROUND, 0.8f, 0.9f);
		});
		CastFxHandler.add(PantherAbilities.POUNCE, (level, p) -> {
			CastFxHandler.ring(level, p, ParticleTypes.CLOUD, 14, 0.14);
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.9f, 0.7f);
		});
		CastFxHandler.add(PantherAbilities.SIGHT, (level, p) -> {
			InfraredScan.start(p);
			CastFxHandler.sound(level, p, SoundEvents.OCELOT_AMBIENT, 1f, 0.6f);
		});
	}
}
