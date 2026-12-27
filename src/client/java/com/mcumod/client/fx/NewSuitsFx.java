package com.mcumod.client.fx;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase3.ability.IronSpider;
import com.mcumod.phases.phase3.ability.Mark45Weapons;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.SpiderGadgets;
import com.mcumod.phases.phase3.ability.WaspAbilities;
import com.mcumod.phases.phase3.entity.ScoutDrone;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The Mark 45, the gadgets of Spider-Man, the Iron Spider and the Wasp: what is seen and heard of them. */
final class NewSuitsFx {

	private static final int ARC = 0x5FE6FF, WHITE = 0xFFFFFF, WEB = 0xE8EEF4, SPARK = 0x7FB8FF, GOLD = 0xFFC94F, STINGER = 0xFFD23E;

	/** Where this game's own drones are. */
	private static List<Vec3> eyes = List.of();

	private NewSuitsFx() {
	}

	static void register() {
		mark45();
		gadgets();
		CastFxHandler.add(IronSpider.LEGS, (level, p) -> {
			if (own(p)) thrusts(p); // from outside, the legs themselves are seen
			CastFxHandler.sound(level, p, SoundEvents.TRIDENT_THROW.value(), 0.7f, 1.5f);
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.4f);
		});
		ChannelFx.add(IronSpider.LEGS, (level, p, tick) -> {
			if (!own(p) || tick < 6) return;
			// The two pairs crossed at the edge of the view.
			Vec3 look = p.getLookAngle(), side = look.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(look);
			for (int s = -1; s <= 1; s += 2) {
				Vec3 from = p.getEyePosition().add(look.scale(1.1)).add(side.scale(s * 0.95)).add(up.scale(-0.65));
				BeamRenderer.add(from, from.add(side.scale(-s * 0.8)).add(up.scale(0.45)), GOLD, 0.03f, 2);
			}
		});
		CastFxHandler.add(WaspAbilities.STING, (level, p) -> {
			Vec3 end = end(p, WaspAbilities.STING_RANGE, 0.4), side = side(p).scale(p.getScale());
			float size = Math.max(0.35f, p.getScale());
			for (int s = 0; s < 2; s++) {
				Vec3 from = ChannelFx.hand(p, 0.7).add(side.scale(s * (SuitParts.isLeftHanded(p) ? 0.7 : -0.7)));
				BeamRenderer.add(from, end, STINGER, 0.07f * size, 5);
				BeamRenderer.add(from, end, WHITE, 0.025f * size, 4);
				BeamRenderer.glow(from, STINGER, 0.35f * size, 4);
			}
			CastFxHandler.impact(level, end, STINGER, 8);
			DynamicLights.flash(end, 9, 4);
			CastFxHandler.sound(level, p, SoundEvents.BEE_STING, 0.8f, 1.6f);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.35f, 2f);
		});
		CastFxHandler.add(WaspAbilities.DIVE, (level, p) -> {
			MysticFx.shock(p.position().add(0, p.getBbHeight() / 2, 0), p.getLookAngle(), STINGER, 0.2, 1.6, 8);
			CastFxHandler.sound(level, p, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.8f, 1.7f);
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.9f, 1.7f);
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			Player me = Minecraft.getInstance().player;
			List<Vec3> now = new ArrayList<>();
			for (Entity e : level.entitiesForRendering()) {
				if (!(e instanceof ScoutDrone drone)) continue;
				if (drone.owner() == me) now.add(drone.position());
				if (drone.tickCount % 12 == 0) CastFxHandler.sound(level, drone, SoundEvents.BEE_LOOP, 0.12f, 2f);
			}
			eyes = now;
			for (Player p : level.players()) {
				if (WaspAbilities.suited(p) && BodyAnim.flies(p) && p.tickCount % 7 == 0) CastFxHandler.sound(level, p, SoundEvents.BEE_LOOP, 0.25f, 1.8f);
			}
		});
	}

	/** One of the player's own drones is close enough to see that. */
	static boolean scouted(Entity entity) {
		for (Vec3 eye : eyes) if (entity.position().distanceToSqr(eye) < ScoutDrone.SIGHT * ScoutDrone.SIGHT) return true;
		return false;
	}

	private static boolean own(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.player && mc.options.getCameraType().isFirstPerson();
	}

	private static Vec3 side(Player p) {
		return Vec3.directionFromRotation(0f, p.getYRot() + 90f);
	}

	/** Where something shot straight ahead stops: the first one in the way, or a block. */
	private static Vec3 end(Player p, double range, double wide) {
		Vec3 end = Combat.lookEnd(p, range);
		List<LivingEntity> hit = Combat.alongBeam(p, end, wide);
		return hit.isEmpty() ? end : hit.getFirst().getBoundingBox().getCenter();
	}

	private static void mark45() {
		CastFxHandler.add(Mark45Weapons.DARTS, (level, p) -> {
			for (int s = -1; s <= 1; s += 2) {
				Vec3 at = p.getEyePosition().add(side(p).scale(s * 0.45));
				BeamRenderer.glow(at, 0xFFC46A, 0.7f, 6);
				for (int i = 0; i < 5; i++) level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, level.getRandom().nextGaussian() * 0.04, 0.05, level.getRandom().nextGaussian() * 0.04);
			}
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.9f, 1.5f);
			CastFxHandler.sound(level, p, SoundEvents.CROSSBOW_QUICK_CHARGE_3.value(), 0.7f, 1.7f);
		});
		ChannelFx.add(Mark45Weapons.BEAM, (level, p, tick) -> {
			Vec3 right = ChannelFx.hand(p, 0.75), left = right.add(side(p).scale(SuitParts.isLeftHanded(p) ? 0.7 : -0.7));
			if (tick <= 0) {
				BeamRenderer.glow(right, ARC, 0.35f, 2);
				BeamRenderer.glow(left, ARC, 0.35f, 2);
				if (tick % 6 == 0) CastFxHandler.sound(level, p, SoundEvents.BEACON_ACTIVATE, 0.5f, 1.9f);
				return;
			}
			Vec3 end = end(p, Mark45Weapons.BEAM_RANGE, 0.35);
			float grown = Math.min(1f, tick / 40f);
			for (Vec3 from : new Vec3[]{right, left}) {
				BeamRenderer.add(from, end, ARC, 0.07f + 0.07f * grown, 2);
				BeamRenderer.add(from, end, WHITE, 0.03f + 0.03f * grown, 2);
			}
			BeamRenderer.glow(end, WHITE, 0.4f + 0.7f * grown, 2);
			if (tick % 4 == 1) CastFxHandler.impact(level, end, ARC, 3 + (int) (5 * grown));
			if (tick % 5 == 1) {
				DynamicLights.flash(end, 13, 6);
				CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.5f, 1.3f + 0.6f * grown);
			}
		});
	}

	private static void gadgets() {
		CastFxHandler.add(SpiderGadgets.Gadget.ELECTRIC_WEB.id, (level, p) -> {
			LivingEntity target = Combat.alongBeam(p, Combat.lookEnd(p, SpiderGadgets.SHOCK_RANGE), 0.6).stream().findFirst().orElse(null);
			Vec3 from = ChannelFx.hand(p, 0.6), to = target == null ? Combat.lookEnd(p, SpiderGadgets.SHOCK_RANGE) : target.getBoundingBox().getCenter();
			BeamRenderer.add(from, to, WEB, 0.035f, 10);
			bolt(level, from, to);
			if (target != null) for (LivingEntity e : SpiderGadgets.arcs(p, target)) bolt(level, to, e.getBoundingBox().getCenter());
			BeamRenderer.glow(to, SPARK, 1.1f, 7);
			CastFxHandler.impact(level, to, SPARK, 12);
			DynamicLights.flash(to, 13, 7);
			CastFxHandler.sound(level, p, SoundEvents.FISHING_BOBBER_THROW, 0.8f, 1.7f);
			CastFxHandler.sound(level, p, SoundEvents.TRIDENT_THUNDER.value(), 0.25f, 2f);
			CastFxHandler.sound(level, p, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.6f, 1.8f);
		});
		CastFxHandler.add(SpiderGadgets.Gadget.WEB_GRENADE.id, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.SNOWBALL_THROW, 0.9f, 0.7f));
		CastFxHandler.add(SpiderGadgets.Gadget.SCOUT_DRONE.id, (level, p) -> {
			CastFxHandler.sound(level, p, SoundEvents.CRAFTER_CRAFT, 0.7f, 1.9f);
			CastFxHandler.sound(level, p, SoundEvents.BEE_LOOP, 0.4f, 2f);
		});
		CastFxHandler.add(SpiderGadgets.SWITCH, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.COMPARATOR_CLICK, 0.6f, 1.8f));
	}

	private static void bolt(ClientLevel level, Vec3 from, Vec3 to) {
		RandomSource random = level.getRandom();
		int steps = Math.clamp((int) from.distanceTo(to), 3, 12);
		Vec3 before = from;
		for (int i = 1; i <= steps; i++) {
			Vec3 at = from.lerp(to, i / (double) steps);
			if (i < steps) at = at.add(random.nextGaussian() * 0.16, random.nextGaussian() * 0.16, random.nextGaussian() * 0.16);
			BeamRenderer.add(before, at, SPARK, 0.05f, 6);
			before = at;
		}
	}

	/** One's own legs, seen coming over the shoulders. */
	private static void thrusts(Player p) {
		Vec3 look = p.getLookAngle(), side = look.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(look);
		for (int leg = 0; leg < 4; leg++) {
			Vec3 from = p.getEyePosition().add(look.scale(0.5)).add(side.scale(leg % 2 == 0 ? 0.9 : -0.9)).add(up.scale(leg < 2 ? 0.35 : -0.6));
			Vec3 to = p.getEyePosition().add(look.scale(IronSpider.RANGE - 1)).add(side.scale(leg % 2 == 0 ? 0.25 : -0.25)).add(up.scale(leg < 2 ? 0 : -0.3));
			BeamRenderer.later(leg, from, to, GOLD, 0.05f, 4);
		}
	}
}
