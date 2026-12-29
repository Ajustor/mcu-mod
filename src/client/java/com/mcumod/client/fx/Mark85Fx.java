package com.mcumod.client.fx;

import com.mcumod.client.anim.OwnSight.Mount;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The energy of the Mark 85: what is seen and heard of it, besides the shield and the bolts ({@code core/energy}) and the blade. */
final class Mark85Fx {

	private static final int ARC = Mark85Weapons.COLOUR, WHITE = 0xFFFFFF, STRUCK = 0xBFD8FF;

	private Mark85Fx() {
	}

	static void register() {
		CastFxHandler.add(Mark85Weapons.BOLTS, (level, p) -> {
			for (int side = -1; side <= 1; side += 2) BeamRenderer.glow(OwnWeapons.palm(p, side), ARC, 0.55f, 4);
			DynamicLights.flash(OwnWeapons.palm(p, 1), 10, 3);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.6f, 1.9f);
		});
		ChannelFx.add(Mark85Weapons.BOLTS, (level, p, tick) -> {
			if (tick < 6) return;
			// The next one gathers between the hands.
			float grown = Math.min(1f, tick / (float) Mark85Weapons.CHARGED);
			Vec3 at = middle(p);
			BeamRenderer.glow(at, ARC, 0.25f + 0.55f * grown, 2);
			BeamRenderer.glow(at, WHITE, 0.1f + 0.22f * grown, 2);
			if (tick % 2 == 0) for (int side = -1; side <= 1; side += 2) arc(level, OwnWeapons.palm(p, side), at, ARC, 0.03f, 0.05, 2);
			if (tick == Mark85Weapons.CHARGED) CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.7f, 2f);
			else if (grown < 1f && tick % 6 == 0) CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.4f, 1.2f + 0.8f * grown);
		});
		CastFxHandler.add(Mark85Weapons.BURST, (level, p) -> {
			Vec3 at = middle(p);
			BeamRenderer.glow(at, ARC, 1.5f, 6);
			MysticFx.shock(at, p.getLookAngle(), ARC, 0.1, 0.9, 7);
			DynamicLights.flash(at, 14, 6);
			CastFxHandler.sound(level, p, SoundEvents.WARDEN_SONIC_BOOM, 0.35f, 2f);
		});
		CastFxHandler.add(Mark85Weapons.BLADE, (level, p) -> {
			Vec3 look = p.getLookAngle(), side = right(p), centre = p.getEyePosition().add(look.scale(1.7)).add(0, -0.35, 0), before = null;
			for (int k = 0; k <= 9; k++) {
				double t = k / 9.0 * 2 - 1;
				Vec3 at = centre.add(side.scale(-t * 1.8)).add(0, -t * 0.4, 0).add(look.scale(0.9 * (1 - t * t)));
				if (before != null) {
					BeamRenderer.add(before, at, ARC, 0.13f, 5);
					BeamRenderer.add(before, at, WHITE, 0.04f, 4);
				}
				before = at;
			}
			DynamicLights.flash(centre, 11, 4);
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.7f);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.5f, 2f);
		});
		ChannelFx.add(Mark85Weapons.COLLECTOR, Mark85Fx::collector);
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player p : level.players()) if (Mark85Weapons.isOvercharged(p) && !p.isSpectator() && !p.isInvisible()) crackle(level, p);
		});
	}

	private static Vec3 right(Player p) {
		return Vec3.directionFromRotation(0f, p.getYRot() + 90f);
	}

	private static Vec3 middle(Player p) {
		return OwnWeapons.from(p, Mount.BETWEEN, p.getEyePosition().add(p.getLookAngle().scale(0.85)).add(0, -0.3, 0));
	}

	private static boolean own(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.player && mc.options.getCameraType().isFirstPerson();
	}

	private static void collector(ClientLevel level, Player p, int tick) {
		RandomSource random = level.getRandom();
		boolean struck = Mark85Weapons.isOvercharged(p);
		if (tick <= 0) {
			float grown = 1f + tick / (float) Mark85Weapons.GATHERS;
			// The air gives what it has to the four tips.
			Vec3 back = p.position().add(0, p.getBbHeight() * 0.8, 0).add(Vec3.directionFromRotation(0f, p.yBodyRot).scale(-0.4)), across = Vec3.directionFromRotation(0f, p.yBodyRot + 90f);
			for (int i = 0; i < 4; i++) {
				if (random.nextFloat() > 0.25f + 0.4f * grown) continue;
				int side = i % 2 == 0 ? 1 : -1;
				Vec3 tip = back.add(across.scale(side * (i < 2 ? 0.36 : 0.74))).add(0, i < 2 ? 0.55 : 0.12, 0);
				Vec3 from = tip.add(across.scale(side * (0.8 + random.nextDouble() * 1.6))).add(random.nextGaussian() * 0.6, 0.4 + random.nextDouble() * 1.6, random.nextGaussian() * 0.6);
				arc(level, from, tip, struck ? STRUCK : ARC, struck ? 0.07f : 0.045f, 0.14, 3);
			}
			// Seen from outside the arms are held low and open. No glow on the chest: it would hide the light of the reactor.
			for (int side = -1; side <= 1; side += 2) {
				Vec3 hand = own(p) ? OwnWeapons.palm(p, side) : p.position().add(0, p.getBbHeight() * 0.5, 0).add(across.scale(side * 0.68)).add(Vec3.directionFromRotation(0f, p.yBodyRot).scale(0.12));
				BeamRenderer.glow(hand, ARC, 0.15f + 0.35f * grown, 2);
			}
			if (tick % 7 == 0) {
				CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.7f, 1.1f + 0.9f * grown);
				DynamicLights.flash(p.getEyePosition(), 9 + (int) (5 * grown), 8);
			}
			return;
		}
		Vec3 end = Combat.lookEnd(p, struck ? Mark85Weapons.STRUCK_RANGE : Mark85Weapons.BEAM_RANGE), look = p.getLookAngle();
		// Palms and chest, one beam a little further on; and before one's own eyes, far and thin enough not to hide what it burns.
		boolean own = OwnWeapons.own(p);
		Vec3 joined = p.getEyePosition().add(look.scale(Math.min(own ? 7 : 2.4, p.getEyePosition().distanceTo(end)))).add(0, -0.25, 0);
		float wide = (struck ? 0.95f : 0.5f) * (0.85f + 0.3f * random.nextFloat()) * (own ? 0.45f : 1f);
		for (int side = -1; side <= 1; side += 2) {
			Vec3 palm = OwnWeapons.palm(p, side);
			BeamRenderer.add(palm, joined, ARC, wide * 0.45f, 2);
			BeamRenderer.add(palm, joined, WHITE, wide * 0.16f, 2);
			BeamRenderer.glow(palm, ARC, 0.6f, 2);
		}
		BeamRenderer.add(OwnWeapons.from(p, Mount.CHEST, chest(p)), joined, ARC, wide * 0.6f, 2);
		BeamRenderer.add(joined, end, ARC, wide, 2);
		BeamRenderer.add(joined, end, WHITE, wide * 0.4f, 2);
		BeamRenderer.glow(end, WHITE, wide * 2.2f, 2);
		for (int i = 0; i < (struck ? 3 : 1); i++) arc(level, joined, end, struck ? STRUCK : ARC, 0.07f, struck ? 0.55 : 0.3, 3);
		if (tick % 3 == 1) CastFxHandler.impact(level, end, ARC, struck ? 14 : 7);
		if (tick % 5 == 1) {
			DynamicLights.flash(end, 15, 6);
			DynamicLights.flash(joined, 15, 6);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 1f, struck ? 1.4f : 1.8f);
		}
		if (tick == 1) {
			MysticFx.shock(joined, look, ARC, 0.2, struck ? 2.2 : 1.3, 8);
			CastFxHandler.sound(level, p, struck ? SoundEvents.LIGHTNING_BOLT_THUNDER : SoundEvents.WARDEN_SONIC_BOOM, struck ? 0.8f : 0.6f, struck ? 1.4f : 1.5f);
		}
	}

	private static Vec3 chest(Player p) {
		return p.position().add(0, p.getBbHeight() * 0.7, 0).add(Vec3.directionFromRotation(0f, p.yBodyRot).scale(0.35));
	}

	/** Lightning still runs over the plates; before one's own eyes, only over the hands. */
	private static void crackle(ClientLevel level, Player p) {
		RandomSource random = level.getRandom();
		if (random.nextInt(3) != 0) return;
		if (own(p)) {
			Vec3 palm = OwnWeapons.palm(p, random.nextBoolean() ? 1 : -1);
			arc(level, palm, palm.add(random.nextGaussian() * 0.12, 0.1 + random.nextDouble() * 0.12, random.nextGaussian() * 0.12), STRUCK, 0.012f, 0.03, 3);
			return;
		}
		double a = random.nextDouble() * Math.PI * 2, b = a + 0.7 + random.nextDouble(), r = p.getBbWidth() * 0.62, y = 0.3 + random.nextDouble() * 1.2, up = y + random.nextGaussian() * 0.35;
		arc(level, p.position().add(Math.cos(a) * r, y, Math.sin(a) * r), p.position().add(Math.cos(b) * r, up, Math.sin(b) * r), STRUCK, 0.035f, 0.07, 4);
		if (random.nextInt(4) == 0) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.2, p.getZ(), random.nextGaussian() * 0.3, random.nextGaussian() * 0.3, random.nextGaussian() * 0.3);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.15f, 2f);
		}
	}

	/** @param loose how far it strays, in blocks */
	private static void arc(ClientLevel level, Vec3 from, Vec3 to, int rgb, float width, double loose, int life) {
		RandomSource random = level.getRandom();
		int steps = Math.clamp((int) (from.distanceTo(to) * 2.5), 3, 16);
		Vec3 before = from;
		for (int i = 1; i <= steps; i++) {
			Vec3 at = from.lerp(to, i / (double) steps);
			if (i < steps) at = at.add(random.nextGaussian() * loose, random.nextGaussian() * loose, random.nextGaussian() * loose);
			BeamRenderer.add(before, at, rgb, width, life);
			before = at;
		}
	}
}
