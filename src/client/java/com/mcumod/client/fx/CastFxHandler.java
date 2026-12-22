package com.mcumod.client.fx;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.network.CastEventPayload;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ColorParticleOption;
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
		add(IronManAbilities.HOVER, (level, p) -> thrusters(level, p, 12));
		add(IronManAbilities.ROCKET_JUMP, (level, p) -> {
			thrusters(level, p, 40);
			ring(level, p, ParticleTypes.CAMPFIRE_COSY_SMOKE, 14, 0.12);
		});
		add(IronManAbilities.MISSILES, (level, p) -> sound(level, p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.2f, 0.7f));
		add(SoldierAbilities.SHIELD_THROW, (level, p) -> sound(level, p, SoundEvents.TRIDENT_THROW.value(), 1f, 0.8f));
		add(SoldierAbilities.SLAM, (level, p) -> {
			ring(level, p, ParticleTypes.CLOUD, 40, 0.45);
			sound(level, p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.8f);
		});
		add(ThorAbilities.THROW, (level, p) -> sound(level, p, SoundEvents.TRIDENT_THROW.value(), 1f, 0.55f));
		add(ThorAbilities.STRIKE, (level, p) -> sound(level, p, SoundEvents.TRIDENT_THUNDER.value(), 0.8f, 1.2f));
		add(ThorAbilities.FLIGHT, (level, p) -> {
			ring(level, p, ParticleTypes.ELECTRIC_SPARK, 24, 0.3);
			sound(level, p, SoundEvents.TRIDENT_RIPTIDE_2.value(), 0.9f, 0.7f);
		});
		add(HulkAbilities.TRANSFORM, (level, p) -> {
			for (int i = 0; i < 40; i++) {
				level.addParticle(ParticleTypes.HAPPY_VILLAGER, p.getRandomX(1.2), p.getRandomY(), p.getRandomZ(1.2), 0, 0.1, 0);
			}
			ring(level, p, ParticleTypes.CLOUD, 20, 0.25);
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
		add(HulkAbilities.SMASH, (level, p) -> {
			ring(level, p, ParticleTypes.CAMPFIRE_COSY_SMOKE, 30, 0.35);
			ring(level, p, ParticleTypes.CLOUD, 50, 0.6);
			sound(level, p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, 0.6f);
		});

		ClientPlayNetworking.registerGlobalReceiver(CastEventPayload.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level == null || !(level.getEntity(payload.casterId()) instanceof Player caster)) return;
			BiConsumer<ClientLevel, Player> effect = EFFECTS.get(payload.abilityId());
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

	private static void thrusters(ClientLevel level, Entity caster, int count) {
		for (int i = 0; i < count; i++) {
			double a = i * Math.PI * 2 / 12;
			level.addParticle(ParticleTypes.FLAME, caster.getX() + Math.cos(a) * 0.3, caster.getY(), caster.getZ() + Math.sin(a) * 0.3,
					0, -0.15 - 0.01 * i, 0);
		}
		sound(level, caster, SoundEvents.FIRECHARGE_USE, 0.6f, 1.4f);
	}

	private static void repulsor(ClientLevel level, Player caster) {
		Vec3 palm = ChannelFx.hand(caster, 0.8);
		Vec3 end = Combat.lookEnd(caster, IronManAbilities.REPULSOR_RANGE);
		var hit = Combat.alongBeam(caster, end, 0.3);
		if (!hit.isEmpty()) end = hit.getFirst().getBoundingBox().getCenter();
		BeamRenderer.add(palm, end, 0x5FE6FF, 0.14f, 5);
		level.addParticle(ColorParticleOption.create(ParticleTypes.FLASH, 0xFF5FE6FF), palm.x, palm.y, palm.z, 0, 0, 0);
		for (int i = 0; i < 8; i++) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, level.getRandom().nextGaussian() * 0.2,
					level.getRandom().nextGaussian() * 0.2, level.getRandom().nextGaussian() * 0.2);
		}
		sound(level, caster, SoundEvents.BREEZE_SHOOT, 0.8f, 1.6f);
	}
}
