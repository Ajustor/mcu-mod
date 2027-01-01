package com.mcumod.client.fx;

import com.mcumod.phases.phase2.stone.LatterPanels;
import com.mcumod.core.McuSounds;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.ability.MysticTactics;
import com.mcumod.client.render.SynthezoidRenderer;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.StonePanels;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.synth.SynthAbilities;
import com.mcumod.phases.phase2.ability.SpacePortal;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.core.portal.Tilt;
import com.mcumod.phases.stark.ward.Legion;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustColorTransitionOptions;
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
	private static final int SCEPTER = 0x4FB4FF, MIND = 0xFFD23F;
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
			Vec3 from = ChannelFx.hand(p, 0.6);
			for (int i = 0; i <= HeroPowers.rank(p, AgentTactics.CHAIN) && i < Math.max(1, targets.size()); i++) {
				Vec3 end = targets.isEmpty() ? Combat.lookEnd(p, 9) : middle(targets.get(i));
				zigzag(level, from, end, 0x6FC4FF, 0.09f);
				CastFxHandler.impact(level, end, 0x6FC4FF, 6);
				from = end;
			}
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.8f);
		});
		CastFxHandler.add(AgentTactics.SMOKE, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.FIRE_EXTINGUISH, 1f, 0.6f));
		CastFxHandler.add(AgentTactics.ICER, (level, p) -> {
			LivingEntity target = AgentTactics.aimed(p);
			Vec3 end = target == null ? Combat.lookEnd(p, AgentTactics.ICER_RANGE) : middle(target);
			BeamRenderer.add(ChannelFx.pistol(p, AgentTactics.ICER, 0.7), end, 0x9FE8FF, 0.06f, 4);
			CastFxHandler.impact(level, end, 0x9FE8FF, 5);
			CastFxHandler.sound(level, p, SoundEvents.SNOWBALL_THROW, 1f, 1.6f);
		});
		CastFxHandler.add(AgentTactics.TURRET, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.PISTON_EXTEND, 0.8f, 1.5f));
		CastFxHandler.add(AgentAbilities.GRAPPLE, (level, p) -> {
			BeamRenderer.add(ChannelFx.pistol(p, AgentAbilities.GRAPPLE, 0.6), Combat.lookEnd(p, AgentAbilities.GRAPPLE_RANGE), 0x55606A, 0.05f, 12);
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
		CastFxHandler.add(StoneAbilities.SCEPTER_BOLT, (level, p) -> {
			Vec3 from = ChannelFx.weapon(p, StoneAbilities.SCEPTER_BOLT, 1.1), end = aimed(p, StoneAbilities.BOLT_RANGE);
			BeamRenderer.add(from, end, SCEPTER, 0.14f, 6);
			MysticFx.shock(from, p.getLookAngle(), SCEPTER, 0.1, 0.5, 6);
			MysticFx.shock(end, p.getLookAngle(), SCEPTER, 0.1, 0.9, 8);
			DynamicLights.flash(from, 11, 5);
			DynamicLights.flash(end, 13, 6);
			CastFxHandler.sound(level, p, SoundEvents.BLAZE_SHOOT, 0.7f, 1.7f);
		});
		CastFxHandler.add(SynthAbilities.MIND_BEAM, (level, p) -> synthetic(level, p, SynthezoidRenderer.MIND, p.getEyePosition().add(p.getLookAngle().scale(0.4)).add(0, 0.12, 0), 0.16f));
		CastFxHandler.add(SynthAbilities.BROW_BEAM, (level, p) -> synthetic(level, p, 0xFFF3D8, p.getEyePosition().add(p.getLookAngle().scale(0.4)).add(0, 0.12, 0), 0.07f));
		CastFxHandler.add(SynthAbilities.ULTRON_BEAM, (level, p) -> synthetic(level, p, SynthezoidRenderer.RED, ChannelFx.hand(p, 0.7), 0.2f));
		CastFxHandler.add(SynthAbilities.MAGNETISM, (level, p) -> {
			Vec3 look = p.getLookAngle();
			for (int i = 1; i <= 5; i++) MysticFx.shock(p.getEyePosition().add(look.scale(i * 3)), look, SynthezoidRenderer.RED, 0.4 + i * 0.8, 0.2 + i * 0.3, 8 + i * 2);
			CastFxHandler.sound(level, p, SoundEvents.CONDUIT_ACTIVATE, 1f, 0.7f);
		});
		ChannelFx.add(SynthAbilities.RETURN, (level, p, tick) -> {
			double a = tick * 0.5;
			for (int side = 0; side < 2; side++) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getX() + Math.cos(a + side * Math.PI) * 0.7, p.getY() + tick % 20 * 0.1, p.getZ() + Math.sin(a + side * Math.PI) * 0.7, 0, 0.05, 0);
			}
			if (tick % 8 == 0) CastFxHandler.sound(level, p, SoundEvents.BEACON_AMBIENT, 0.8f, 1f + tick * 0.02f);
		});
		gauntlet();
		CastFxHandler.add(StoneAbilities.SOUL_SIGHT, (level, p) -> {
			InfraredScan.start(p);
			MysticFx.shock(p.position().add(0, 0.1, 0), UP, 0xFF8A1F, 0.5, 9, 18);
			CastFxHandler.sound(level, p, SoundEvents.SOUL_ESCAPE.value(), 1.4f, 0.7f);
			DynamicLights.flash(p.getEyePosition(), 10, 12);
		});
		CastFxHandler.add(StoneAbilities.MIND_SWAY, (level, p) -> {
			Vec3 from = ChannelFx.hand(p, 1.0), end = aimed(p, StoneAbilities.SWAY_RANGE);
			BeamRenderer.add(from, end, MIND, 0.07f, 16);
			for (int i = 0; i < 3; i++) MysticFx.wave(end, p.getLookAngle(), MIND, 1.2 - i * 0.3, 0.1, 12 + i * 5);
			DynamicLights.flash(end, 12, 16);
			CastFxHandler.sound(level, p, SoundEvents.ILLUSIONER_CAST_SPELL, 1f, 0.8f);
		});
		CastFxHandler.add(StoneAbilities.TIME_FREEZE, (level, p) -> MysticFx.wave(p.position().add(0, 0.12, 0), UP, MysticFx.TIME, 0.5, 10, 16));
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
		CastFxHandler.add(Hulkbuster.CAGE, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.9f, 0.7f));
		ChannelFx.add(Hulkbuster.GRIP, (level, p, tick) -> {
			if (tick == 1) CastFxHandler.sound(level, p, SoundEvents.PISTON_CONTRACT, 1.2f, 0.5f);
			if (tick % Hulkbuster.SQUEEZE != 0) return;
			Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(2.8));
			for (int i = 0; i < 8; i++) level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, level.getRandom().nextGaussian() * 0.4, 0.2, level.getRandom().nextGaussian() * 0.4);
			CastFxHandler.sound(level, p, SoundEvents.IRON_GOLEM_HURT, 0.5f, 0.6f);
		});
		CastFxHandler.add(SuitCall.ID, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.7f));
		CastFxHandler.add(Legion.REINFORCEMENTS, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.9f, 1.4f));
		CastFxHandler.add(Legion.IRON_LEGION, (level, p) -> {
			CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 1f, 1.1f);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.5f);
		});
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
		CastFxHandler.add(MysticTactics.IMAGES, (level, p) -> {
			MysticFx.wave(p.position().add(0, 1, 0), UP, MysticFx.AMBER, 0.4, 3, 12);
			CastFxHandler.sound(level, p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1f, 1.3f);
		});
		CastFxHandler.add(MysticTactics.RETURN, (level, p) -> {
			sparks(level, p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(2)).add(0, 1.3, 0), 16);
			CastFxHandler.sound(level, p, SoundEvents.EVOKER_CAST_SPELL, 1f, 1.4f);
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
			if (tick == 1) CastFxHandler.sound(level, p, McuSounds.MANDALA, 1f, 1f);
		});
		// The hand draws the circle: sparks fly off tangentially.
		ChannelFx.add(MysticAbilities.PORTAL, (level, p, tick) -> circle(level, p, tick, false));
		ChannelFx.add(SpacePortal.ID, (level, p, tick) -> circle(level, p, tick, true));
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

	/** The ring of a portal while it is being drawn: sparks thrown off like a grinding wheel's, or blue smoke gathering. */
	private static void circle(ClientLevel level, Player p, int tick, boolean smoke) {
		Vec3 look = Vec3.directionFromRotation(0f, p.getYRot());
		Vec3 side = look.cross(UP).normalize();
		Tilt tilt = Tilt.of(p);
		Vec3 up = tilt == Tilt.UPRIGHT ? UP : look;
		Vec3 center = switch (tilt) {
			case UPRIGHT -> p.position().add(look.scale(2.6)).add(0, SlingPortal.RADIUS, 0);
			case FLOOR -> p.position().add(0, 0.1, 0);
			case CEILING -> p.position().add(0, 2.6, 0);
		};
		RandomSource random = level.getRandom();
		for (int i = 0; i < 26; i++) {
			double a = (tick + random.nextDouble()) * 0.9 + (i % 2) * Math.PI;
			Vec3 out = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
			if (smoke) {
				// Drawn from the middle outwards.
				Vec3 at = center.add(out.scale(SlingPortal.RADIUS * Math.min(1, tick / 18f) * (0.75 + random.nextDouble() * 0.35)));
				level.addParticle(new DustColorTransitionOptions(i % 5 == 0 ? 0xA8DCFF : 0x2E6BFF, 0x0A1440, 1.2f + random.nextFloat()), at.x, at.y, at.z, out.x * 0.04, 0.01, out.z * 0.04);
				continue;
			}
			Vec3 along = side.scale(-Math.sin(a)).add(up.scale(Math.cos(a))).scale(0.06 + random.nextDouble() * 0.1);
			Vec3 at = center.add(out.scale(SlingPortal.RADIUS));
			level.addParticle(i % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.WAX_ON, at.x, at.y, at.z, along.x, along.y, along.z);
		}
		if (tick % 6 == 0) CastFxHandler.sound(level, p, smoke ? SoundEvents.RESPAWN_ANCHOR_CHARGE : SoundEvents.FIRE_AMBIENT, smoke ? 0.4f : 1f, smoke ? 0.6f : 1.5f);
	}

	/** What the Infinity Gauntlet does more. */
	private static void gauntlet() {
		CastFxHandler.add(GauntletAbilities.MIND_STORM, (level, p) -> {
			for (int i = 0; i < 4; i++) MysticFx.shock(p.position().add(0, 0.2 + i * 0.5, 0), UP, MIND, 0.5, GauntletAbilities.STORM_RADIUS - i * 3, 14 + i * 4);
			DynamicLights.flash(p.getEyePosition(), 15, 14);
			CastFxHandler.sound(level, p, SoundEvents.ILLUSIONER_CAST_SPELL, 1.4f, 0.5f);
		});
		CastFxHandler.add(GauntletAbilities.REALITY_SHIFT, (level, p) -> {
			Vec3 look = p.getLookAngle();
			for (int i = 1; i <= 5; i++) MysticFx.wave(p.getEyePosition().add(look.scale(i * 3.5)), look, RED, 0.4, 1 + i * 0.9, 8 + i * 3);
			DynamicLights.flash(p.getEyePosition(), 13, 10);
			CastFxHandler.sound(level, p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4f, 0.5f);
		});
		CastFxHandler.add(GauntletAbilities.TIME_REWIND, (level, p) -> {
			for (int i = 0; i < 5; i++) MysticFx.shock(p.position().add(0, 0.2 + i * 0.4, 0), UP, 0x38E8B0, 3.5 - i * 0.5, 0.3, 10 + i * 3);
			DynamicLights.flash(p.getEyePosition(), 13, 12);
			CastFxHandler.sound(level, p, SoundEvents.BELL_RESONATE, 1.2f, 1.8f);
		});
		CastFxHandler.add(GauntletAbilities.SOUL_TEAR, (level, p) -> {
			Vec3 from = ChannelFx.hand(p, 0.7), end = aimed(p, StoneAbilities.SWAY_RANGE);
			BeamRenderer.add(end, from, 0xFF8A1F, 0.18f, 14);
			MysticFx.shock(end, p.getLookAngle(), 0xFF8A1F, 1.4, 0.2, 12);
			DynamicLights.flash(end, 13, 10);
		});
		CastFxHandler.add(GauntletAbilities.NEXT_STONE, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.3f));
		ChannelFx.add(StonePanels.MIND_RAY, (level, p, tick) -> {
			if (tick <= 0) return;
			Vec3 from = ChannelFx.hand(p, 0.8), end = Combat.lookEnd(p, StonePanels.RAY_RANGE);
			BeamRenderer.add(from, end, MIND, 0.22f, 3);
			BeamRenderer.glow(end, MIND, 0.9f, 3);
			if (tick % 4 != 1) return;
			CastFxHandler.impact(level, end, MIND, 5);
			DynamicLights.flash(end, 13, 6);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.5f);
		});
		ChannelFx.add(StonePanels.LANCE, (level, p, tick) -> {
			Vec3 hand = ChannelFx.hand(p, 0.8);
			float full = Math.clamp(1 + tick / (float) StonePanels.LANCE_CHARGE, 0.1f, 1f);
			BeamRenderer.add(hand.subtract(p.getLookAngle().scale(full)), hand.add(p.getLookAngle().scale(1.6 * full)), PURPLE, 0.1f * full, 3);
			BeamRenderer.glow(hand, PURPLE, 0.7f * full, 3);
			if (tick == 0) CastFxHandler.sound(level, p, SoundEvents.TRIDENT_THROW.value(), 1.3f, 0.6f);
			else if (tick % 6 == 0) CastFxHandler.sound(level, p, SoundEvents.BEACON_AMBIENT, 1f, 1f + full);
		});
		CastFxHandler.add(StonePanels.LEGION, (level, p) -> {
			MysticFx.shock(p.position().add(0, 0.2, 0), UP, MIND, 0.5, 3, 16);
			CastFxHandler.sound(level, p, SoundEvents.ILLUSIONER_CAST_SPELL, 1f, 1.4f);
		});
		CastFxHandler.add(StonePanels.WAVE, (level, p) -> {
			for (int i = 0; i < 3; i++) MysticFx.shock(p.getEyePosition(), UP, MIND, 0.4, StonePanels.WAVE_RADIUS - i * 2, 10 + i * 4);
			DynamicLights.flash(p.getEyePosition(), 15, 10);
			CastFxHandler.sound(level, p, SoundEvents.WARDEN_SONIC_BOOM, 0.8f, 1.6f);
		});
		CastFxHandler.add(StonePanels.IMPACT, (level, p) -> {
			for (int i = 0; i < 3; i++) MysticFx.shock(p.position().add(0, 0.15 + i * 0.4, 0), UP, PURPLE, 0.5, StonePanels.IMPACT_RADIUS - i * 1.5, 9 + i * 3);
			DynamicLights.flash(p.position(), 15, 10);
			CastFxHandler.sound(level, p, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.6f);
		});
		CastFxHandler.add(StonePanels.GIANT, (level, p) -> {
			for (int i = 0; i < 4; i++) MysticFx.shock(p.position().add(0, 0.2 + i, 0), UP, PURPLE, 2.5, 0.4, 10 + i * 3);
			CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 1.3f, 0.5f);
		});
		CastFxHandler.add(StonePanels.PULL, (level, p) -> {
			Vec3 end = aimed(p, 16);
			for (int i = 0; i < 4; i++) MysticFx.shock(end, UP, 0x3A86FF, 7 - i, 0.2, 14 + i * 6);
			DynamicLights.flash(end, 13, 40);
			CastFxHandler.sound(level, p, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2f, 0.5f);
		});
		CastFxHandler.add(StonePanels.EXILE, (level, p) -> {
			Vec3 from = ChannelFx.hand(p, 0.7), end = aimed(p, StoneAbilities.SWAY_RANGE);
			BeamRenderer.add(from, end, 0x3A86FF, 0.12f, 8);
			MysticFx.shock(end, p.getLookAngle(), 0x3A86FF, 1.8, 0.1, 12);
			DynamicLights.flash(end, 13, 10);
		});
		CastFxHandler.add(LatterPanels.SHARDS, (level, p) -> {
			MysticFx.shock(ChannelFx.hand(p, 0.8), p.getLookAngle(), RED, 0.2, 1.2, 8);
			CastFxHandler.sound(level, p, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.3f, 0.7f);
		});
		CastFxHandler.add(LatterPanels.WALL, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.EVOKER_PREPARE_WOLOLO, 1f, 0.6f));
		CastFxHandler.add(LatterPanels.DOUBLES, (level, p) -> {
			MysticFx.wave(p.position().add(0, 0.1, 0), UP, RED, 0.4, 3, 14);
			CastFxHandler.sound(level, p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 0.7f);
		});
		CastFxHandler.add(LatterPanels.SLOW, (level, p) -> {
			Vec3 from = ChannelFx.hand(p, 0.7), end = aimed(p, StoneAbilities.SWAY_RANGE);
			BeamRenderer.add(from, end, MysticFx.TIME, 0.08f, 10);
			MysticFx.shock(end, p.getLookAngle(), MysticFx.TIME, 1.6, 0.3, 16);
			CastFxHandler.sound(level, p, SoundEvents.BELL_RESONATE, 1f, 0.6f);
		});
		CastFxHandler.add(LatterPanels.UNDO, (level, p) -> {
			for (int i = 0; i < 3; i++) MysticFx.shock(p.position().add(0, 0.3 + i * 0.6, 0), UP, MysticFx.TIME, 2 - i * 0.4, 0.3, 10 + i * 3);
			CastFxHandler.sound(level, p, SoundEvents.BELL_RESONATE, 1f, 1.9f);
		});
		CastFxHandler.add(LatterPanels.BOND, (level, p) -> {
			BeamRenderer.add(ChannelFx.hand(p, 0.7), aimed(p, StoneAbilities.SWAY_RANGE), 0xFF8A1F, 0.1f, 12);
			CastFxHandler.sound(level, p, SoundEvents.SOUL_ESCAPE.value(), 1.6f, 0.9f);
		});
		CastFxHandler.add(LatterPanels.HARVEST, (level, p) -> {
			for (int i = 0; i < 3; i++) MysticFx.shock(p.position().add(0, 0.2 + i * 0.5, 0), UP, 0xFF8A1F, 5 - i, 0.3, 14 + i * 4);
			CastFxHandler.sound(level, p, SoundEvents.SOUL_ESCAPE.value(), 2f, 0.5f);
		});
		ChannelFx.add(GauntletAbilities.SNAP, (level, p, tick) -> {
			Vec3 hand = ChannelFx.hand(p, 0.5).add(0, 0.45, 0);
			double near = Math.max(0.15, -tick / (double) GauntletAbilities.SNAP_CHARGE);
			for (InfinityStone stone : InfinityStone.values()) {
				double a = tick * 0.22 + stone.ordinal() * Math.PI / 3;
				BeamRenderer.glow(hand.add(Math.cos(a) * near * 1.6, Math.sin(a * 1.3) * near * 0.6, Math.sin(a) * near * 1.6), stone.color, 0.35f, 4);
			}
			if (tick % 10 == 0) CastFxHandler.sound(level, p, SoundEvents.BEACON_AMBIENT, 1.4f, 1.6f + tick * 0.01f);
			if (tick != 0) return;
			BeamRenderer.glow(hand, 0xFFFFFF, 60f, 24);
			for (InfinityStone stone : InfinityStone.values()) MysticFx.shock(p.position().add(0, 0.3 + stone.ordinal() * 0.3, 0), UP, stone.color, 0.5, 30, 26 + stone.ordinal() * 3);
			DynamicLights.flash(hand, 15, 30);
		});
	}

	private static void synthetic(ClientLevel level, Player p, int color, Vec3 from, float width) {
		Vec3 end = color == SynthezoidRenderer.MIND ? Combat.lookEnd(p, SynthAbilities.RANGE) : aimed(p, SynthAbilities.RANGE);
		BeamRenderer.add(from, end, color, width, 7);
		MysticFx.shock(end, p.getLookAngle(), color, 0.1, 0.9, 8);
		DynamicLights.flash(from, 11, 5);
		DynamicLights.flash(end, 13, 6);
		CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.6f, color == SynthezoidRenderer.MIND ? 1.5f : 1.1f);
	}

	/** Where a straight shot ends: on the first living thing in the way. */
	private static Vec3 aimed(Player p, double range) {
		LivingEntity target = StoneAbilities.aimed(p, range);
		return target == null ? Combat.lookEnd(p, range) : middle(target);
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
