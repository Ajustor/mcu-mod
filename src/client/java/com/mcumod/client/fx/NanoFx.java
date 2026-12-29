package com.mcumod.client.fx;

import com.mcumod.client.anim.OwnSight.Mount;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.core.McuSounds;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase3.ability.NanoSuit;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What the nanites of the Mark 50 look and sound like. */
public final class NanoFx {

	private static final int REPULSOR = 0x5FE6FF;
	private static final DustParticleOptions RED = new DustParticleOptions(0xB3202A, 0.6f), GOLD = new DustParticleOptions(0xE0B24A, 0.6f), LIT = new DustParticleOptions(0x9FF3FF, 0.5f);

	private NanoFx() {
	}

	public static void register() {
		CastFxHandler.add(NanoSuit.Weapon.BLADE.id, (level, p) -> {
			Vec3 look = p.getLookAngle(), side = Vec3.directionFromRotation(0f, p.getYRot() + 90f);
			Vec3 centre = p.getEyePosition().add(look.scale(2.1)).add(0, -0.35, 0);
			Vec3 before = null;
			for (int k = 0; k <= 9; k++) {
				double t = k / 9.0 * 2 - 1;
				Vec3 at = centre.add(side.scale(-t * 1.7)).add(0, -t * 0.45, 0).add(look.scale(0.8 * (1 - t * t)));
				if (before != null) BeamRenderer.add(before, at, REPULSOR, 0.07f, 5);
				before = at;
			}
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.3f);
		});
		CastFxHandler.add(NanoSuit.Weapon.CANNON.id, (level, p) -> {
			Vec3 from = OwnWeapons.hand(p, ChannelFx.hand(p, 1.3)), end = Combat.lookEnd(p, NanoSuit.CANNON_RANGE);
			BeamRenderer.add(from, end, REPULSOR, 0.34f, 9);
			BeamRenderer.add(from, end, 0xFFFFFF, 0.14f, 7);
			BeamRenderer.glow(from, REPULSOR, 1.1f, 6);
			CastFxHandler.impact(level, end, REPULSOR, 24);
			DynamicLights.flash(from, 15, 7);
			DynamicLights.flash(end, 14, 7);
			CastFxHandler.sound(level, p, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.7f);
		});
		CastFxHandler.add(NanoSuit.Weapon.HAMMER.id, (level, p) -> {
			Vec3 at = NanoSuit.hammerFalls(p).add(0, 0.15, 0);
			RandomSource random = level.getRandom();
			for (int i = 0; i < 28; i++) {
				double a = i * Math.PI / 14;
				BeamRenderer.later(3, at.add(Math.cos(a) * 0.6, 0, Math.sin(a) * 0.6), at.add(Math.cos(a) * NanoSuit.HAMMER_RADIUS, 0, Math.sin(a) * NanoSuit.HAMMER_RADIUS), REPULSOR, 0.05f, 6);
				level.addParticle(ParticleTypes.CLOUD, at.x + random.nextGaussian(), at.y, at.z + random.nextGaussian(), Math.cos(a) * 0.3, 0.06, Math.sin(a) * 0.3);
			}
			DynamicLights.flash(at.add(0, 1, 0), 14, 8);
			CastFxHandler.sound(level, p, SoundEvents.ANVIL_LAND, 0.7f, 0.7f);
		});
		CastFxHandler.add(NanoSuit.Weapon.SHIELD.id, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, 1.6f));
		CastFxHandler.add(NanoSuit.Weapon.CLAMPS.id, (level, p) -> {
			Vec3 from = OwnWeapons.hand(p, ChannelFx.hand(p, 1.2)), end = Combat.lookEnd(p, NanoSuit.CLAMP_RANGE);
			var held = Combat.alongBeam(p, end, 0.7);
			if (!held.isEmpty()) end = held.getFirst().position().add(0, 0.2, 0);
			BeamRenderer.add(from, end, 0xE0B24A, 0.08f, 6);
			CastFxHandler.impact(level, end, 0xE0B24A, 14);
			CastFxHandler.sound(level, p, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.2f, 0.6f);
			CastFxHandler.sound(level, p, SoundEvents.PISTON_EXTEND, 0.8f, 1.6f);
		});
		CastFxHandler.add(NanoSuit.Weapon.SENTRIES.id, (level, p) -> {
			var targets = Combat.inCone(p, NanoSuit.SENTRY_RANGE, NanoSuit.SENTRY_ANGLE);
			Vec3 side = Vec3.directionFromRotation(0f, p.yBodyRot + 90f).scale(p.getScale());
			for (int i = 0; i < NanoSuit.SENTRIES; i++) {
				Vec3 from = p.position().add(0, p.getBbHeight() * (i < 2 ? 1 : 0.72), 0).add(side.scale((i % 2 == 0 ? 1 : -1) * (i < 2 ? 0.7 : 0.85)));
				Vec3 end = targets.isEmpty() ? Combat.lookEnd(p, NanoSuit.SENTRY_RANGE) : targets.get(i % targets.size()).getBoundingBox().getCenter();
				int delay = NanoSuit.SENTRY_AIM + i * NanoSuit.SENTRY_RHYTHM;
				BeamRenderer.later(delay, OwnWeapons.from(p, Mount.sentry(i), from), end, REPULSOR, 0.12f, 6);
			}
			DynamicLights.flash(p.getEyePosition(), 12, 18);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.7f, 2f);
			CastFxHandler.sound(level, p, McuSounds.REPULSOR, 0.9f, 1.1f);
		});
		CastFxHandler.add(NanoSuit.BOOST, (level, p) -> {
			Vec3 back = p.getLookAngle().scale(-0.5), at = p.position().add(0, p.getBbHeight() * 0.6, 0).add(back);
			for (int i = 0; i < 26; i++) level.addParticle(i % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.FLAME, at.x, at.y, at.z,
					back.x * 0.8 + level.getRandom().nextGaussian() * 0.08, back.y * 0.8 + level.getRandom().nextGaussian() * 0.08, back.z * 0.8 + level.getRandom().nextGaussian() * 0.08);
			DynamicLights.flash(at, 14, 8);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.9f, 0.6f);
		});
		CastFxHandler.add(NanoSuit.SWITCH, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.8f, 1.9f));
		CastFxHandler.add(NanoSuit.REPAIR, (level, p) -> {
			for (int i = 0; i < 70; i++) grain(level, p, level.getRandom().nextDouble());
			DynamicLights.flash(p.position().add(0, 1.2, 0), 13, 14);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.7f);
		});
	}

	/** Grains running along the edge of what is covered. */
	public static void flow(ClientLevel level, Player player, float covered) {
		for (int i = 0; i < 9; i++) grain(level, player, covered);
		if (level.getGameTime() % 4 == 0) DynamicLights.flash(player.position().add(0, player.getBbHeight() * 0.7, 0), 10, 5);
	}

	/** One part on its own: they run from the reactor along the body to where it is. */
	public static void stream(ClientLevel level, Player player, SuitPart part) {
		RandomSource random = level.getRandom();
		Vec3 from = SuitPart.TORSO.place(player).add(Vec3.directionFromRotation(0f, player.yBodyRot).scale(0.25)), to = part.place(player);
		for (int i = 0; i < 6; i++) {
			Vec3 at = from.lerp(to, Math.min(1, random.nextDouble() * 1.25));
			DustParticleOptions dust = random.nextInt(3) == 0 ? LIT : random.nextInt(4) == 0 ? GOLD : RED;
			level.addParticle(dust, at.x + random.nextGaussian() * 0.09, at.y + random.nextGaussian() * 0.07, at.z + random.nextGaussian() * 0.09, 0, 0, 0);
		}
	}

	/** A few of them are seen on their way to a part that is wanted more than the others. */
	public static void gather(ClientLevel level, Player player, SuitPart part) {
		RandomSource random = level.getRandom();
		Vec3 from = SuitPart.TORSO.place(player), at = from.lerp(part.place(player), random.nextDouble());
		level.addParticle(random.nextInt(3) == 0 ? LIT : RED, at.x + random.nextGaussian() * 0.12, at.y + random.nextGaussian() * 0.08, at.z + random.nextGaussian() * 0.12, 0, 0, 0);
	}

	private static void grain(ClientLevel level, Player player, double covered) {
		RandomSource random = level.getRandom();
		double chest = player.getBbHeight() * 0.7;
		// The reactor is nearer to the head than to the feet: the edge reaches both at the same time.
		double y = random.nextInt(4) == 0 ? chest + covered * player.getBbHeight() * 0.3 : chest * (1 - covered);
		double a = random.nextDouble() * Math.PI * 2, r = player.getBbWidth() * (0.45 + 0.15 * random.nextDouble());
		DustParticleOptions dust = random.nextInt(3) == 0 ? LIT : random.nextInt(4) == 0 ? GOLD : RED;
		level.addParticle(dust, player.getX() + Math.cos(a) * r, player.getY() + y + random.nextGaussian() * 0.06, player.getZ() + Math.sin(a) * r, 0, 0, 0);
	}
}
