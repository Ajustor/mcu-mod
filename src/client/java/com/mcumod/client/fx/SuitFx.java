package com.mcumod.client.fx;

import com.mcumod.client.anim.OwnSight.Mount;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.core.McuSounds;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.combat.Combat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.ability.Phase2SuitWeapons;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What the equipment of each suit looks and sounds like. */
public final class SuitFx {

	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final int TRACER = 0xFFD070, LASER = 0xFF3030, REPULSOR = 0x5FE6FF;

	private SuitFx() {
	}

	public static void register() {
		CastFxHandler.add(SuitWeapons.SCRAP_ROCKET, SuitFx::launch);
		CastFxHandler.add(SuitWeapons.WRIST_MISSILE, SuitFx::launch);
		CastFxHandler.add(Phase2SuitWeapons.BUNKER_BUSTER, SuitFx::launch);
		CastFxHandler.add(SuitWeapons.GRENADES, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.DISPENSER_LAUNCH, 1f, 0.6f));
		ChannelFx.add(SuitWeapons.SHOULDER_GUNS, (level, p, tick) -> {
			if (tick % 2 != 1) return;
			DynamicLights.flash(p.getEyePosition(), tick % 4 == 1 ? 11 : 6, 2);
			tracers(level, p, Combat.inCone(p, SuitWeapons.GUN_RANGE, SuitWeapons.GUN_ANGLE), SuitWeapons.GUN_TARGETS, 0.035f, 2);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.5f, 1.9f);
		});
		CastFxHandler.add(Phase2SuitWeapons.SHOULDER_MUNITIONS, (level, p) -> {
			List<LivingEntity> targets = Combat.inCone(p, Phase2SuitWeapons.MUNITION_RANGE, Phase2SuitWeapons.MUNITION_ANGLE);
			tracers(level, p, targets, Phase2SuitWeapons.MUNITION_TARGETS, 0.07f, 8);
			DynamicLights.flash(p.getEyePosition(), 14, 6);
			targets.stream().limit(4).forEach(e -> CastFxHandler.impact(level, e.getBoundingBox().getCenter(), TRACER, 5));
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_BLAST, 1.2f, 1.2f);
		});
		CastFxHandler.add(SuitWeapons.FLARES, (level, p) -> {
			RandomSource random = level.getRandom();
			Vec3 back = Vec3.directionFromRotation(0f, p.getYRot()).scale(-0.3);
			for (int i = 0; i < 60; i++) {
				double side = i % 2 == 0 ? 0.35 : -0.35;
				Vec3 out = back.cross(UP).normalize().scale(side * (1 + random.nextDouble()));
				level.addParticle(i % 4 == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.FIREWORK, p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ(),
						(out.x + back.x) * (0.5 + random.nextDouble()), 0.1 + random.nextDouble() * 0.3, (out.z + back.z) * (0.5 + random.nextDouble()));
			}
			DynamicLights.flash(p.position().add(0, 1, 0), 13, 24);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.2f);
		});
		CastFxHandler.add(SuitWeapons.OPEN_HELMET, (level, p) -> {
			SuitDefinition suit = p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MarkSuitPieceItem helmet ? helmet.suit() : null;
			if (suit != null && suit.crude()) CastFxHandler.sound(level, p, SoundEvents.IRON_DOOR_OPEN, 0.8f, 0.6f); // a hinge that nobody oiled
			else if (suit != null && suit.isPowered()) CastFxHandler.sound(level, p, McuSounds.HELMET, 1f, 1f);
			else CastFxHandler.sound(level, p, SoundEvents.IRON_TRAPDOOR_OPEN, 0.7f, 1.7f); // no motor in a costume
		});
		CastFxHandler.add(SuitWeapons.WRIST_LASERS, (level, p) -> lasers(level, p, 13, 0.1f, 12));
		CastFxHandler.add(SuitWeapons.HAND_LASERS, (level, p) -> lasers(level, p, 7, 0.06f, 8));
		CastFxHandler.add(SuitWeapons.SIDE_THRUSTERS, (level, p) -> {
			for (int i = 0; i < 14; i++) level.addParticle(ParticleTypes.FLAME, p.getRandomX(0.6), p.getRandomY(), p.getRandomZ(0.6), 0, 0, 0);
			DynamicLights.flash(p.position().add(0, 1, 0), 11, 5);
			CastFxHandler.sound(level, p, SoundEvents.FIRECHARGE_USE, 0.8f, 1.8f);
		});
		CastFxHandler.add(SuitWeapons.FLANK_REPULSORS, (level, p) -> {
			Vec3 middle = p.position().add(0, p.getBbHeight() * 0.6, 0);
			for (int i = 0; i < 12; i++) {
				double a = i * Math.PI / 6;
				Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
				BeamRenderer.add(middle.add(out.scale(0.4)), middle.add(out.scale(SuitWeapons.FLANK_RANGE)), REPULSOR, 0.1f, 6);
			}
			CastFxHandler.ring(level, p, ParticleTypes.ELECTRIC_SPARK, 40, 0.7);
			DynamicLights.flash(middle, 15, 7);
			CastFxHandler.sound(level, p, McuSounds.REPULSOR, 1.1f, 0.85f);
		});
		CastFxHandler.add(Phase2SuitWeapons.INFRARED, (level, p) -> {
			InfraredScan.start(p);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.6f, 2f);
		});
		CastFxHandler.add(Phase2SuitWeapons.SPARE_MODULE, (level, p) -> {
			Vec3 at = p.position().add(0, p.getBbHeight() * 0.7, 0);
			BeamRenderer.add(at.add(0, 40, 0), at, TRACER, 0.5f, 10);
			DynamicLights.flash(at, 15, 10);
			for (int i = 0; i < 30; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getRandomX(0.8), p.getRandomY(), p.getRandomZ(0.8), 0, 0.1, 0);
			CastFxHandler.sound(level, p, SoundEvents.ANVIL_USE, 0.8f, 0.8f);
		});
		CastFxHandler.add(Phase2SuitWeapons.SLEEPING_GAS, (level, p) -> {
			RandomSource random = level.getRandom();
			Vec3 c = Phase2SuitWeapons.gasCentre(p);
			for (int i = 0; i < 110; i++) {
				double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * Phase2SuitWeapons.GAS_RADIUS;
				level.addParticle(i % 3 == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.CLOUD, c.x + Math.cos(a) * r,
						c.y - 0.8 + random.nextDouble() * 1.6, c.z + Math.sin(a) * r, 0, 0.01, 0);
			}
			CastFxHandler.sound(level, p, SoundEvents.FIRE_EXTINGUISH, 0.9f, 0.6f);
		});
	}

	private static void launch(ClientLevel level, Player p) {
		Vec3 hand = OwnWeapons.hand(p, ChannelFx.hand(p, 0.8));
		for (int i = 0; i < 8; i++) level.addParticle(ParticleTypes.SMOKE, hand.x, hand.y, hand.z, level.getRandom().nextGaussian() * 0.05, 0.03, level.getRandom().nextGaussian() * 0.05);
		DynamicLights.flash(hand, 12, 4);
		CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.3f, 0.5f);
	}

	/** From both shoulders to every target; straight ahead without one. */
	private static void tracers(ClientLevel level, Player p, List<LivingEntity> targets, int max, float width, int life) {
		Vec3 look = p.getLookAngle();
		Vec3 right = look.cross(UP).normalize().scale(0.4 * p.getScale());
		Vec3 neck = p.getEyePosition().add(0, -0.15 * p.getScale(), 0);
		int n = Math.max(1, Math.min(max, targets.size()));
		for (int i = 0; i < n; i++) {
			Vec3 end = targets.isEmpty() ? Combat.lookEnd(p, 20) : targets.get(i).getBoundingBox().getCenter();
			BeamRenderer.add(OwnWeapons.from(p, Mount.RIGHT_SHOULDER, neck.add(right)), end, TRACER, width, life);
			BeamRenderer.add(OwnWeapons.from(p, Mount.LEFT_SHOULDER, neck.subtract(right)), end, TRACER, width, life);
			level.addParticle(ParticleTypes.CRIT, end.x, end.y, end.z, 0, 0.1, 0);
		}
	}

	private static void lasers(ClientLevel level, Player p, int rays, float width, int life) {
		Vec3 from = ChannelFx.hand(p, 0.7), seen = OwnWeapons.hand(p, from); // what they cut is the same for everybody
		for (int i = 0; i < rays; i++) {
			double turn = Math.toRadians(SuitWeapons.LASER_ANGLE) * (2.0 * i / (rays - 1) - 1);
			// From left to right, like the arm; each ray stops on what it cuts.
			Vec3 end = from.add(p.getLookAngle().yRot((float) -turn).scale(SuitWeapons.LASER_RANGE));
			var hit = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			int delay = i * 7 / rays;
			BeamRenderer.later(delay, seen, hit.getLocation(), LASER, width, life - 3);
			if (hit.getType() == HitResult.Type.MISS) continue;
			Vec3 at = hit.getLocation();
			for (int k = 0; k < 3; k++) level.addParticle(k == 0 ? ParticleTypes.LAVA : ParticleTypes.SMOKE, at.x, at.y, at.z, 0, 0.04, 0);
		}
		for (LivingEntity e : Combat.inCone(p, SuitWeapons.LASER_RANGE, SuitWeapons.LASER_ANGLE)) CastFxHandler.impact(level, e.getBoundingBox().getCenter(), LASER, 10);
		DynamicLights.flash(from.add(p.getLookAngle().scale(2)), 14, 10);
		CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 1f, 2f);
	}
}
