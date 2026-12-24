package com.mcumod.client.fx;

import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.ability.SuitCall;
import com.mcumod.phases.phase2.entity.SlingPortal;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What Phase 2 abilities look and sound like. */
public final class Phase2Fx {

	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final int PURPLE = 0xA64DFF;
	private static final int RED = 0xE0243C;

	private Phase2Fx() {
	}

	public static void register() {
		mystic();
		CastFxHandler.add(AgentAbilities.STEALTH, (level, p) -> {
			for (int i = 0; i < 24; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getRandomX(0.7), p.getRandomY(), p.getRandomZ(0.7), 0, 0.02, 0);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.4f, 1.9f);
		});
		CastFxHandler.add(AgentAbilities.BITE, (level, p) -> {
			List<LivingEntity> targets = Combat.inCone(p, 9, 25);
			Vec3 end = targets.isEmpty() ? Combat.lookEnd(p, 9) : middle(targets.getFirst());
			zigzag(level, ChannelFx.hand(p, 0.6), end, 0x6FC4FF, 0.09f);
			CastFxHandler.impact(level, end, 0x6FC4FF, 6);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.8f);
		});
		CastFxHandler.add(AgentAbilities.GRAPPLE, (level, p) -> {
			BeamRenderer.add(ChannelFx.hand(p, 0.6), Combat.lookEnd(p, AgentAbilities.GRAPPLE_RANGE), 0x55606A, 0.05f, 12);
			CastFxHandler.sound(level, p, SoundEvents.CROSSBOW_SHOOT, 1f, 0.8f);
		});
		CastFxHandler.add(StoneAbilities.POWER_BLAST, (level, p) -> {
			Vec3 look = p.getLookAngle();
			Vec3 from = ChannelFx.hand(p, 0.7);
			BeamRenderer.add(from, from.add(look.scale(18)), PURPLE, 0.7f, 8);
			for (int i = 1; i <= 4; i++) MysticFx.wave(from.add(look.scale(i * 4)), look, PURPLE, 0.3, 1 + i * 0.9, 8 + i * 2);
			DynamicLights.flash(from, 14, 8);
			DynamicLights.flash(from.add(look.scale(12)), 14, 8);
			CastFxHandler.sound(level, p, SoundEvents.WARDEN_SONIC_BOOM, 1f, 0.7f);
		});
		CastFxHandler.add(StoneAbilities.REALITY_WARP, (level, p) -> {
			RandomSource random = level.getRandom();
			for (int i = 0; i < 160; i++) {
				double a = random.nextDouble() * Math.PI * 2, r = 1 + random.nextDouble() * 10;
				level.addParticle(new DustParticleOptions(RED, 2f), p.getX() + Math.cos(a) * r, p.getY() + random.nextDouble() * 3,
						p.getZ() + Math.sin(a) * r, 0, 0.1, 0);
			}
			MysticFx.wave(p.position().add(0, 0.1, 0), UP, RED, 0.5, 11, 20);
			CastFxHandler.sound(level, p, SoundEvents.EVOKER_PREPARE_WOLOLO, 1f, 0.5f);
		});
		ChannelFx.add(Hulkbuster.JACKHAMMER, (level, p, tick) -> {
			if (tick % Hulkbuster.RHYTHM != 1) return;
			Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(3.2)).add(0, -0.4, 0);
			RandomSource random = level.getRandom();
			for (int i = 0; i < 14; i++) level.addParticle(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.CRIT, at.x, at.y, at.z, random.nextGaussian() * 0.7, 0.3, random.nextGaussian() * 0.7);
			CastFxHandler.sound(level, p, SoundEvents.PISTON_EXTEND, 1f, 0.6f);
			CastFxHandler.sound(level, p, SoundEvents.ANVIL_LAND, 0.35f, 0.8f);
		});
		CastFxHandler.add(SuitCall.ID, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.7f));
	}

	private static void mystic() {
		CastFxHandler.add(MysticAbilities.BOLT, (level, p) -> {
			Vec3 from = ChannelFx.hand(p, 0.7);
			Vec3 end = Combat.lookEnd(p, MysticAbilities.BOLT_RANGE);
			List<LivingEntity> hit = Combat.alongBeam(p, end, 0.45);
			if (!hit.isEmpty()) end = middle(hit.getFirst());
			BeamRenderer.add(from, end, MysticFx.AMBER, 0.16f, 6);
			MysticFx.wave(from, p.getLookAngle(), MysticFx.AMBER, 0.15, 0.6, 7);
			sparks(level, end, 10);
			DynamicLights.flash(from, 10, 4);
			DynamicLights.flash(end, 12, 5);
			CastFxHandler.sound(level, p, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8f, 1.7f);
		});
		CastFxHandler.add(MysticAbilities.WHIP, (level, p) -> {
			Vec3 from = ChannelFx.hand(p, 0.5);
			Vec3 look = p.getLookAngle();
			Vec3 side = look.cross(UP).normalize();
			Vec3 before = from;
			for (int i = 1; i <= 12; i++) {
				double t = i / 12.0;
				Vec3 next = from.add(look.scale(7 * t)).add(side.scale(Math.sin(t * Math.PI * 2) * 1.1)).add(0, Math.sin(t * Math.PI) * 0.7, 0);
				BeamRenderer.add(before, next, MysticFx.AMBER, 0.11f, 7);
				before = next;
			}
			sparks(level, before, 6);
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
		});
		CastFxHandler.add(MysticAbilities.NOVA, (level, p) -> {
			MysticFx.wave(p.position().add(0, 0.15, 0), UP, MysticFx.AMBER, 0.5, 7.5, 16);
			MysticFx.wave(p.position().add(0, 1.2, 0), UP, 0xFFD98A, 0.5, 5, 12);
			CastFxHandler.ring(level, p, ParticleTypes.FLAME, 40, 0.5);
			DynamicLights.flash(p.position().add(0, 1, 0), 15, 10);
			CastFxHandler.sound(level, p, SoundEvents.GENERIC_EXPLODE.value(), 1f, 1.5f);
		});
		CastFxHandler.add(MysticAbilities.BANDS, (level, p) -> {
			for (LivingEntity e : Combat.inCone(p, 14, 40)) {
				BeamRenderer.add(ChannelFx.hand(p, 0.5), middle(e), RED, 0.12f, 12);
				for (int i = 0; i < 3; i++) {
					Vec3 tilt = new Vec3(Math.cos(i * 2.1) * 0.5, 1, Math.sin(i * 2.1) * 0.5).normalize();
					MysticFx.wave(middle(e), tilt, RED, 2.2, e.getBbWidth() + 0.2, 30);
				}
			}
			CastFxHandler.sound(level, p, SoundEvents.EVOKER_CAST_SPELL, 1f, 0.8f);
		});
		CastFxHandler.add(MysticAbilities.MARK, (level, p) -> MysticFx.wave(p.position().add(0, 0.08, 0), UP, MysticFx.AMBER, 1.6, 0.4, 24));
		CastFxHandler.add(MysticAbilities.TIME_STOP, (level, p) -> {
			MysticFx.wave(middle(p).add(p.getLookAngle().scale(0.8)), p.getLookAngle(), MysticFx.TIME, 0.2, 1.4, 20);
			MysticFx.wave(p.position().add(0, 0.12, 0), UP, MysticFx.TIME, 0.5, 10, 16);
		});

		ChannelFx.add(MysticAbilities.MANDALA, (level, p, tick) -> {
			if (tick == 1) CastFxHandler.sound(level, p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.6f, 1.6f);
		});
		// The hand draws the circle: sparks fly off tangentially.
		ChannelFx.add(MysticAbilities.PORTAL, (level, p, tick) -> {
			Vec3 look = Vec3.directionFromRotation(0f, p.getYRot());
			Vec3 side = look.cross(UP).normalize();
			com.mcumod.core.portal.Tilt tilt = com.mcumod.core.portal.Tilt.of(p);
			Vec3 up = tilt == com.mcumod.core.portal.Tilt.UPRIGHT ? UP : look;
			Vec3 center = switch (tilt) {
				case UPRIGHT -> p.position().add(look.scale(2.6)).add(0, SlingPortal.RADIUS, 0);
				case FLOOR -> p.position().add(0, 0.1, 0);
				case CEILING -> p.position().add(0, 2.6, 0);
			};
			RandomSource random = level.getRandom();
			for (int i = 0; i < 26; i++) {
				double a = (tick + random.nextDouble()) * 0.9 + (i % 2) * Math.PI;
				Vec3 out = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
				Vec3 along = side.scale(-Math.sin(a)).add(up.scale(Math.cos(a))).scale(0.06 + random.nextDouble() * 0.1);
				Vec3 at = center.add(out.scale(SlingPortal.RADIUS));
				level.addParticle(i % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.WAX_ON, at.x, at.y, at.z, along.x, along.y, along.z);
			}
			if (tick % 6 == 0) CastFxHandler.sound(level, p, SoundEvents.FIRE_AMBIENT, 1f, 1.5f);
		});
		ChannelFx.add(MysticAbilities.MIRROR, (level, p, tick) -> {
			if (tick % 5 == 0) {
				double a = tick * 0.7;
				MysticFx.wave(middle(p), new Vec3(Math.cos(a), 0.3, Math.sin(a)).normalize(), 0xBFD3E6, 2.6, 0.6, 14);
				CastFxHandler.sound(level, p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.5f + (tick + 25) * 0.03f);
			}
			for (int i = 0; i < 4; i++) {
				level.addParticle(ParticleTypes.END_ROD, p.getRandomX(2.5), p.getRandomY(), p.getRandomZ(2.5), 0, 0.03, 0);
			}
		});
	}

	private static Vec3 middle(LivingEntity e) {
		return e.getBoundingBox().getCenter();
	}

	private static void sparks(ClientLevel level, Vec3 at, int count) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < count; i++) {
			level.addParticle(ParticleTypes.WAX_ON, at.x, at.y, at.z, random.nextGaussian() * 3, random.nextGaussian() * 3, random.nextGaussian() * 3);
		}
	}

	private static void zigzag(ClientLevel level, Vec3 from, Vec3 to, int rgb, float width) {
		RandomSource random = level.getRandom();
		Vec3 before = from;
		for (int i = 1; i <= 6; i++) {
			Vec3 next = from.lerp(to, i / 6.0);
			if (i < 6) next = next.add(random.nextGaussian() * 0.18, random.nextGaussian() * 0.18, random.nextGaussian() * 0.18);
			BeamRenderer.add(before, next, rgb, width, 6);
			before = next;
		}
	}
}
