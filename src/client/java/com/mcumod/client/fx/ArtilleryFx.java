package com.mcumod.client.fx;

import com.mcumod.client.anim.OwnSight.Mount;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.McuSounds;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What the artillery of a suit looks and sounds like: the marks on those it is locked on, the volley, every weapon at once, and the steam after it. */
public final class ArtilleryFx {

	private static final int ARC = 0x5FE6FF, WHITE = 0xFFFFFF, MARK = 0xFF5A1E, HOT = 0xFFA040;
	/** Ticks a mark takes to close on its target, and those the suit lets off steam. */
	private static final int CLOSES = 6, STEAMS = 50;

	/** Since when one's own targets are marked. */
	private static final Map<Integer, Long> MARKED = new HashMap<>();
	private static final Map<Player, Long> STEAMING = new HashMap<>();

	private ArtilleryFx() {
	}

	public static void register() {
		ChannelFx.add(Artillery.BARRAGE, ArtilleryFx::aim);
		ChannelFx.add(Artillery.SALVO, ArtilleryFx::salvo);
		CastFxHandler.add(Artillery.BARRAGE, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.PISTON_EXTEND, 0.6f, 1.7f));
		CastFxHandler.add(Artillery.VOLLEY, (level, p) -> {
			for (int side = -1; side <= 1; side += 2) puff(level, p, side, 14);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.4f, 0.6f);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.8f, 0.7f);
		});
		CastFxHandler.add(Artillery.SALVO, (level, p) -> {
			STEAMING.remove(p);
			CastFxHandler.sound(level, p, SoundEvents.PISTON_EXTEND, 0.9f, 1.3f);
		});
		CastFxHandler.add(Artillery.VENT, (level, p) -> {
			STEAMING.put(p, level.getGameTime());
			CastFxHandler.sound(level, p, SoundEvents.FIRE_EXTINGUISH, 1f, 0.7f);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_DEACTIVATE, 0.9f, 1.5f);
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			mark(level);
			STEAMING.entrySet().removeIf(e -> e.getKey().isRemoved() || e.getKey().level() != level || level.getGameTime() - e.getValue() > STEAMS);
			STEAMING.forEach((p, since) -> steam(level, p, (int) (level.getGameTime() - since)));
		});
	}

	private static Vec3 right(Player p) {
		return Vec3.directionFromRotation(0f, p.getYRot() + 90f);
	}

	private static Vec3 chest(Player p) {
		return p.position().add(0, p.getBbHeight() * 0.72, 0).add(p.getLookAngle().scale(0.35));
	}

	private static boolean own(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	// ---- the barrage

	/** One's own targets, each with a sound of its own as it is marked. */
	private static void mark(ClientLevel level) {
		LocalPlayer self = Minecraft.getInstance().player;
		List<Integer> ids = self == null || !isAiming(self) ? List.of() : self.getAttachedOrElse(McuAttachments.LOCKED_ON, List.of());
		MARKED.keySet().retainAll(ids);
		for (int id : ids) {
			if (MARKED.putIfAbsent(id, level.getGameTime()) == null) CastFxHandler.sound(level, self, SoundEvents.NOTE_BLOCK_BIT.value(), 0.6f, 1.1f + 0.13f * MARKED.size());
		}
	}

	private static boolean isAiming(Player p) {
		return p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(Artillery.BARRAGE.toString());
	}

	/** Four corners that close on each target, and turn a little with it: nobody else sees them. */
	static void draw(ClientLevel level, float partial, BeamRenderer.Pen pen) {
		if (MARKED.isEmpty()) return;
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		MARKED.forEach((id, since) -> {
			if (!(level.getEntity(id) instanceof LivingEntity target) || !target.isAlive()) return;
			Vec3 at = target.getPosition(partial).add(0, target.getBbHeight() * 0.5, 0), way = at.subtract(eye).normalize();
			float open = 1f - Math.clamp((level.getGameTime() - since + partial) / CLOSES, 0f, 1f);
			double wide = Math.max(target.getBbWidth(), target.getBbHeight() * 0.62) * 0.62 * (1 + 1.6 * open * open), far = at.distanceTo(eye);
			float thick = (float) Math.max(0.06, far * 0.0085);
			Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(way).normalize();
			// Before the body, so that it is not drawn inside it.
			Vec3 middle = at.subtract(way.scale(target.getBbWidth() * 0.75));
			for (int corner = 0; corner < 4; corner++) {
				double x = corner % 2 == 0 ? 1 : -1, y = corner < 2 ? 1 : -1;
				Vec3 tip = middle.add(side.scale(x * wide)).add(up.scale(y * wide));
				pen.beam(tip, tip.subtract(side.scale(x * wide * 0.55)), MARK, thick);
				pen.beam(tip, tip.subtract(up.scale(y * wide * 0.55)), MARK, thick);
			}
		});
	}

	/** The launchers come out of the shoulders, and a thread of light runs from them to whatever comes next. */
	private static void aim(ClientLevel level, Player p, int tick) {
		RandomSource random = level.getRandom();
		for (int side = -1; side <= 1; side += 2) {
			Vec3 at = shoulder(p, side);
			BeamRenderer.glow(at, MARK, 0.18f + 0.04f * (tick % 5), 2);
			if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, 0, 0.03, 0);
		}
	}

	private static Vec3 shoulder(Player p, int side) {
		return OwnWeapons.from(p, Mount.shoulder(side), p.getEyePosition().add(right(p).scale(0.42 * side * p.getScale())).add(0, 0.02, 0));
	}

	private static void puff(ClientLevel level, Player p, int side, int count) {
		RandomSource random = level.getRandom();
		Vec3 at = shoulder(p, side), back = p.getLookAngle().scale(own(p) ? 0 : -0.12); // not into one's own eyes
		for (int i = 0; i < count; i++) {
			level.addParticle(i % 3 == 0 ? ParticleTypes.FLAME : ParticleTypes.SMOKE, at.x, at.y, at.z,
					back.x + random.nextGaussian() * 0.04, back.y + 0.03 + random.nextGaussian() * 0.03, back.z + random.nextGaussian() * 0.04);
		}
		BeamRenderer.glow(at, HOT, 0.45f, 4);
		DynamicLights.flash(at, 13, 4);
	}

	// ---- every weapon at once

	private static void salvo(ClientLevel level, Player p, int tick) {
		if (tick <= 0) {
			gather(level, p, 1f + tick / (float) Artillery.GATHERS, tick);
			return;
		}
		List<LivingEntity> targets = Artillery.lockedOn(p);
		if (tick % Artillery.SHOT_EVERY == 1 && Artillery.hasRepulsors(p)) shot(level, p, targets, tick);
		if (tick % Artillery.MISSILES_EVERY == Artillery.MISSILES_EVERY / 2 && IronManAbilities.suitOffers(p, IronManAbilities.MISSILES)) {
			for (int side = -1; side <= 1; side += 2) puff(level, p, side, 6);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f, 0.9f);
		}
		if (IronManAbilities.suitOffers(p, IronManAbilities.UNIBEAM)) {
			ChannelFx.hum(p, tick % ChannelFx.UNIBEAM_LASTS == 1);
			Vec3 end = Artillery.salvoEnd(p, targets), from = chest(p);
			// From one's own eyes it would hide what one fires at.
			BeamRenderer.add(OwnWeapons.from(p, Mount.CHEST, from), end, ARC, own(p) ? 0.16f : 0.3f, 2);
			ChannelFx.pierced(level, p.getEyePosition(), end, tick);
			if (!targets.isEmpty() && tick % 4 == 1) CastFxHandler.impact(level, targets.getFirst().getBoundingBox().getCenter(), ARC, 4);
		}
	}

	private static void shot(ClientLevel level, Player p, List<LivingEntity> targets, int tick) {
		int side = Artillery.palm(p, tick);
		LivingEntity target = Artillery.aimed(targets, tick);
		Vec3 palm = OwnWeapons.palm(p, side), end = target != null ? target.getBoundingBox().getCenter() : com.mcumod.core.combat.Combat.lookEnd(p, IronManAbilities.REPULSOR_RANGE);
		BeamRenderer.add(palm, end, ARC, 0.14f, 5);
		BeamRenderer.glow(palm, ARC, 0.4f, 4);
		CastFxHandler.impact(level, end, ARC, 8);
		DynamicLights.flash(palm, 13, 4);
		CastFxHandler.sound(level, p, McuSounds.REPULSOR, 0.7f, 1f + 0.06f * side);
		// The arm one sees of oneself is thrown back by it; the others see the gesture that goes on.
		if (side > 0) BodyAnim.cast(p, IronManAbilities.REPULSOR.toString());
		OwnWeapons.shot(p, side);
	}

	/** @param grown 0 to 1 */
	private static void gather(ClientLevel level, Player p, float grown, int tick) {
		RandomSource random = level.getRandom();
		Vec3 heart = OwnWeapons.from(p, Mount.BETWEEN, chest(p));
		for (int i = 0; i < 3 + 5 * grown; i++) {
			Vec3 off = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(1.1 + grown);
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, heart.x + off.x, heart.y + off.y, heart.z + off.z, -off.x * 0.14, -off.y * 0.14, -off.z * 0.14);
		}
		BeamRenderer.glow(heart, ARC, 0.2f + (own(p) ? 0.15f : 0.7f) * grown, 2);
		for (int side = -1; side <= 1; side += 2) {
			BeamRenderer.glow(own(p) ? OwnWeapons.palm(p, side) : p.position().add(0, p.getBbHeight() * 0.52, 0).add(right(p).scale(side * 0.5)), ARC, own(p) ? 0.1f + 0.16f * grown : 0.15f + 0.35f * grown, 2);
			BeamRenderer.glow(shoulder(p, side), HOT, 0.1f + 0.25f * grown, 2);
		}
		if (tick % 5 == 0) CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.8f, 0.9f + 1.1f * grown);
		if (tick == 0) {
			MysticFx.shock(heart, p.getLookAngle(), ARC, 0.2, 1.8, 8);
			CastFxHandler.ring(level, p, ParticleTypes.CLOUD, 28, 0.35);
			CastFxHandler.sound(level, p, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.7f);
			DynamicLights.flash(heart, 15, 8);
		}
	}

	/** Out of the shoulders, the back and the hands, less and less. */
	private static void steam(ClientLevel level, Player p, int age) {
		RandomSource random = level.getRandom();
		float left = 1f - age / (float) STEAMS;
		Vec3 right = right(p), ahead = Vec3.directionFromRotation(0f, p.getYRot());
		for (int side = -1; side <= 1; side += 2) {
			// What one sees of it oneself comes up on both sides, not into one's eyes.
			Vec3 at = own(p) ? p.getEyePosition().add(ahead.scale(0.9)).add(right.scale(0.75 * side)).add(0, -0.7, 0) : shoulder(p, side);
			// Puffs, not clouds: those would sink to one's feet.
			for (int i = 0; i < Mth.ceil(4 * left); i++) {
				Vec3 out = right.scale(side * (0.06 + 0.12 * random.nextDouble())).add(ahead.scale(own(p) ? 0.02 : -0.08));
				level.addParticle(i % 2 == 0 ? ParticleTypes.POOF : ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z, out.x, 0.1 + 0.12 * random.nextDouble(), out.z);
			}
		}
		if (!own(p)) {
			Vec3 back = p.position().add(0, p.getBbHeight() * 0.65, 0).add(ahead.scale(-0.35));
			if (random.nextFloat() < left) level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, back.x, back.y, back.z, -ahead.x * 0.05, 0.05, -ahead.z * 0.05);
			BeamRenderer.glow(chest(p), HOT, 0.35f * left, 2);
		}
		if (age % 12 == 5) CastFxHandler.sound(level, p, SoundEvents.FIRE_EXTINGUISH, 0.45f * left, 1f + 0.5f * left);
	}
}
