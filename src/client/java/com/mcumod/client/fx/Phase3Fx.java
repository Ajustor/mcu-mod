package com.mcumod.client.fx;

import com.mcumod.phases.phase3.ability.Phase3SuitWeapons;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.PantherTactics;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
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
		NewSuitsFx.register();
		Mark85Fx.register();
		CastFxHandler.add(Phase3SuitWeapons.ANALYSIS, (level, p) -> {
			var enemy = Phase3SuitWeapons.aimed(p, Phase3SuitWeapons.ANALYSIS_RANGE);
			if (enemy != null) {
				// A grid of light sweeps over them.
				var box = enemy.getBoundingBox().inflate(0.15);
				for (int i = 0; i <= 4; i++) {
					double y = box.minY + (box.maxY - box.minY) * i / 4;
					Vec3 a = new Vec3(box.minX, y, box.minZ), b = new Vec3(box.maxX, y, box.minZ), c = new Vec3(box.maxX, y, box.maxZ), d = new Vec3(box.minX, y, box.maxZ);
					BeamRenderer.later(i * 2, a, b, 0x5FE6FF, 0.03f, 8);
					BeamRenderer.later(i * 2, b, c, 0x5FE6FF, 0.03f, 8);
					BeamRenderer.later(i * 2, c, d, 0x5FE6FF, 0.03f, 8);
					BeamRenderer.later(i * 2, d, a, 0x5FE6FF, 0.03f, 8);
				}
			}
			CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.6f, 1.8f);
		});
		ChannelFx.add(Phase3SuitWeapons.RESCUE, (level, p, tick) -> {
			var enemy = Phase3SuitWeapons.aimed(p, Phase3SuitWeapons.RESCUE_RANGE);
			if (enemy == null) return;
			var box = enemy.getBoundingBox();
			for (int i = 0; i < 4; i++) { // four small jets under what they carry
				double x = i % 2 == 0 ? box.minX : box.maxX, z = i < 2 ? box.minZ : box.maxZ;
				level.addParticle(ParticleTypes.SMALL_FLAME, x, box.minY, z, 0, -0.12, 0);
				if (tick % 3 == 0) level.addParticle(ParticleTypes.SMOKE, x, box.minY - 0.2, z, 0, -0.05, 0);
			}
			if (tick % 5 == 1) CastFxHandler.sound(level, enemy, SoundEvents.FIRECHARGE_USE, 0.4f, 1.8f);
		});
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
			if (p.onGround()) CastFxHandler.ring(level, p, ParticleTypes.CLOUD, 14, 0.14);
			else MysticFx.shock(p.position(), p.getLookAngle(), VIOLET, 0.3, 1.5, 9); // it pushes on nothing but what the suit lets out
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.9f, 0.7f);
		});
		CastFxHandler.add(PantherTactics.ROYAL_GUARD, (level, p) -> {
			MysticFx.shock(p.position().add(0, 0.12, 0), UP, VIOLET, 0.3, 2.6, 12);
			BeamRenderer.glow(p.position().add(0, 1.3, 0), 0xD9BFFF, 1.6f, 10);
			CastFxHandler.sound(level, p, SoundEvents.RAID_HORN.value(), 0.35f, 1.7f);
		});
		CastFxHandler.add(PantherTactics.HUNT, (level, p) -> {
			// Three marks close on the prey.
			LivingEntity prey = PantherTactics.aimed(p);
			if (prey != null) {
				Vec3 side = prey.position().subtract(p.position()).multiply(1, 0, 1).cross(UP).normalize();
				Vec3 middle = prey.getBoundingBox().getCenter().subtract(p.getLookAngle().scale(prey.getBbWidth() * 0.6));
				double half = prey.getBbHeight() * 0.45;
				for (int i = -1; i <= 1; i++) {
					Vec3 at = middle.add(side.scale(i * prey.getBbWidth() * 0.28));
					BeamRenderer.later((i + 1) * 2, at.add(side.scale(half * 0.35)).add(0, half, 0), at.subtract(side.scale(half * 0.35)).add(0, -half, 0), VIOLET, 0.05f, 14);
				}
			}
			CastFxHandler.sound(level, p, SoundEvents.OCELOT_AMBIENT, 1f, 0.45f);
		});
		CastFxHandler.add(PantherAbilities.SIGHT, (level, p) -> {
			InfraredScan.start(p);
			CastFxHandler.sound(level, p, SoundEvents.OCELOT_AMBIENT, 1f, 0.6f);
		});
	}
}
