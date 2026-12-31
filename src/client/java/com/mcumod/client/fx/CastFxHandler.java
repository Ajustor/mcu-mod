package com.mcumod.client.fx;

import com.mcumod.core.McuSounds;
import com.mcumod.phases.phase1.ability.SoldierTactics;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.network.CastEventPayload;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.ThorTactics;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Client side of pipeline step 4: plays particles/sounds for cast events received from the server.
 * Every tracking client gets the same event, so player B sees player A's repulsor shots.
 */
public final class CastFxHandler {

	private static final Map<String, BiConsumer<ClientLevel, Player>> EFFECTS = new HashMap<>();

	private CastFxHandler() {
	}

	public static void add(AbilityId ability, BiConsumer<ClientLevel, Player> effect) {
		EFFECTS.put(ability.toString(), effect);
	}

	public static void register() {
		add(IronManAbilities.REPULSOR, CastFxHandler::repulsor);
		add(IronManAbilities.ROCKET_JUMP, (level, p) -> {
			thrusters(level, p, 40);
			ring(level, p, ParticleTypes.CAMPFIRE_COSY_SMOKE, 14, 0.12);
		});
		add(IronManAbilities.MISSILES, (level, p) -> sound(level, p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.2f, 0.7f));
		add(SoldierAbilities.SHIELD_THROW, (level, p) -> sound(level, p, McuSounds.SHIELD_THROW, 1f, 1f));
		add(SoldierAbilities.SLAM, (level, p) -> {
			ring(level, p, ParticleTypes.CLOUD, 40, 0.45);
			sound(level, p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.8f);
		});
		add(SoldierTactics.RALLY, (level, p) -> {
			ring(level, p, ParticleTypes.END_ROD, 40, 0.5);
			BeamRenderer.glow(p.position().add(0, 1.2, 0), 0xFFE08A, 2.2f, 10);
			sound(level, p, SoundEvents.RAID_HORN.value(), 0.5f, 1.4f);
		});
		add(SoldierTactics.HOLD, (level, p) -> sound(level, p, SoundEvents.BEACON_ACTIVATE, 1f, 1.5f));
		add(SoldierTactics.RECALL, (level, p) -> sound(level, p, SoundEvents.TRIDENT_RETURN, 1f, 0.7f));
		add(ThorAbilities.THROW, (level, p) -> sound(level, p, McuSounds.HAMMER_THROW, 1f, 1f));
		add(ThorAbilities.CALL, (level, p) -> sound(level, p, SoundEvents.TRIDENT_RETURN, 0.8f, 0.6f));
		add(ThorAbilities.STRIKE, (level, p) -> {
			DynamicLights.flash(Combat.lookEnd(p, 32), 15, 8);
			for (int i = 0; i < 10; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getRandomX(0.8), p.getEyeY() + 0.6, p.getRandomZ(0.8), 0, 0.3, 0);
		});
		add(ThorAbilities.FLIGHT, (level, p) -> {
			ring(level, p, ParticleTypes.ELECTRIC_SPARK, 24, 0.3);
			sound(level, p, SoundEvents.TRIDENT_RIPTIDE_2.value(), 0.9f, 0.7f);
		});
		add(ThorTactics.STORM_CALL, (level, p) -> {
			ring(level, p, ParticleTypes.ELECTRIC_SPARK, 24, 0.25);
			sound(level, p, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.3f);
		});
		add(ThorAbilities.DIVE, (level, p) -> {
			ring(level, p, ParticleTypes.ELECTRIC_SPARK, 60, 0.7);
			ring(level, p, ParticleTypes.CLOUD, 40, 0.5);
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4 + 0.3;
				BeamRenderer.add(p.position().add(0, 0.2, 0), p.position().add(Math.cos(a) * 5, 0.3 + level.getRandom().nextDouble(), Math.sin(a) * 5), 0xBFD8FF, 0.12f, 6);
			}
			BeamRenderer.glow(p.position().add(0, 0.4, 0), 0xBFD8FF, 2.4f, 8);
			DynamicLights.flash(p.position().add(0, 1, 0), 15, 12);
			sound(level, p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, 0.6f);
		});
		add(HulkAbilities.CLAP, (level, p) -> {
			Vec3 at = ChannelFx.hand(p, 1.2);
			level.addParticle(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 0, 0, 0);
			sound(level, p, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 1.4f);
		});
		add(HulkAbilities.LEAP, (level, p) -> {
			ring(level, p, ParticleTypes.CLOUD, 24, 0.3);
			sound(level, p, SoundEvents.MACE_SMASH_GROUND, 1f, 0.7f);
		});
		add(HulkAbilities.ROCK, (level, p) -> {
			ring(level, p, ParticleTypes.CLOUD, 16, 0.2);
			sound(level, p, SoundEvents.DEEPSLATE_BREAK, 1.6f, 0.6f);
		});
		add(HulkAbilities.ROAR, (level, p) -> {
			Vec3 mouth = p.getEyePosition().add(p.getLookAngle().scale(1.2));
			level.addParticle(ParticleTypes.SONIC_BOOM, mouth.x, mouth.y, mouth.z, 0, 0, 0);
			ring(level, p, ParticleTypes.CLOUD, 50, 0.7);
			sound(level, p, McuSounds.HULK_ROAR, 1.8f, 1f);
		});
		add(HulkAbilities.GAMMA_WAVE, (level, p) -> {
			ring(level, p, ParticleTypes.HAPPY_VILLAGER, 60, 0.6);
			for (int i = 0; i < 16; i++) {
				double a = i * Math.PI / 8;
				BeamRenderer.add(p.position().add(0, 1, 0), p.position().add(Math.cos(a) * 7, 0.4, Math.sin(a) * 7), 0x7CFF4A, 0.1f, 8);
			}
			BeamRenderer.glow(p.position().add(0, 1.2, 0), 0x7CFF4A, 2.6f, 10);
			DynamicLights.flash(p.position().add(0, 1, 0), 15, 12);
			sound(level, p, SoundEvents.BEACON_POWER_SELECT, 1.2f, 0.7f);
		});
		add(HulkAbilities.SMASH, (level, p) -> {
			ring(level, p, ParticleTypes.CAMPFIRE_COSY_SMOKE, 30, 0.35);
			ring(level, p, ParticleTypes.CLOUD, 50, 0.6);
			sound(level, p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, 0.6f);
		});

		ClientPlayNetworking.registerGlobalReceiver(CastEventPayload.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level == null || !(level.getEntity(payload.casterId()) instanceof Player caster)) return;
			BiConsumer<ClientLevel, Player> effect = EFFECTS.get(payload.abilityId());
			BodyAnim.cast(caster, payload.abilityId());
			if (effect != null) effect.accept(level, caster);
		});
	}

	public static void sound(ClientLevel level, Entity at, SoundEvent sound, float volume, float pitch) {
		level.playLocalSound(at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
	}

	/** Particles racing outwards along the ground. */
	public static void ring(ClientLevel level, Entity around, ParticleOptions particle, int count, double speed) {
		for (int i = 0; i < count; i++) {
			double a = i * Math.PI * 2 / count;
			level.addParticle(particle, around.getX() + Math.cos(a) * 0.5, around.getY() + 0.15, around.getZ() + Math.sin(a) * 0.5,
					Math.cos(a) * speed, 0.03, Math.sin(a) * speed);
		}
	}

	/** Where a beam ends: light on the surroundings, sparks, a wisp of smoke. */
	public static void impact(ClientLevel level, Vec3 at, int rgb, int sparks) {
		var random = level.getRandom();
		BeamRenderer.glow(at, rgb, 0.6f, 5);
		for (int i = 0; i < sparks; i++) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, random.nextGaussian() * 0.25, random.nextDouble() * 0.3, random.nextGaussian() * 0.25);
		}
		for (int i = 0; i < 3; i++) level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, random.nextGaussian() * 0.02, 0.05, random.nextGaussian() * 0.02);
		DynamicLights.flash(at, 12, 5);
	}

	static void thrusters(ClientLevel level, Entity caster, int count) {
		for (int i = 0; i < count; i++) {
			double a = i * Math.PI * 2 / 12;
			level.addParticle(ParticleTypes.FLAME, caster.getX() + Math.cos(a) * 0.3, caster.getY(), caster.getZ() + Math.sin(a) * 0.3,
					0, -0.15 - 0.01 * i, 0);
		}
		sound(level, caster, SoundEvents.FIRECHARGE_USE, 0.6f, 1.4f);
	}

	private static void repulsor(ClientLevel level, Player caster) {
		Vec3 palm = OwnWeapons.hand(caster, ChannelFx.hand(caster, 0.8));
		Vec3 end = Combat.lookEnd(caster, IronManAbilities.REPULSOR_RANGE);
		var hit = Combat.alongBeam(caster, end, 0.3);
		if (!hit.isEmpty()) end = hit.getFirst().getBoundingBox().getCenter();
		end = ComboFx.stops(caster, end);
		BeamRenderer.add(palm, end, 0x5FE6FF, 0.14f, 5);
		BeamRenderer.glow(palm, 0x5FE6FF, 0.35f, 5);
		DynamicLights.flash(palm, 12, 4);
		impact(level, end, 0x5FE6FF, 12);
		sound(level, caster, McuSounds.REPULSOR, 1f, 1f);
	}
}
