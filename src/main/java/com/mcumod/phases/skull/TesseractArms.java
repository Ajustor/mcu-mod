package com.mcumod.phases.skull;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.skull.SkullAttachments.Marks;
import com.mcumod.phases.skull.SkullAttachments.Ray;
import com.mcumod.phases.skull.SkullAttachments.Salvo;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.item.StoryItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What the pistol of the Red Skull does in the hands of one like him: his volley, his circles, his ray and his charge. No block is harmed. */
public final class TesseractArms {

	/** How far below what one looks at the ground may be, and how high a burst reaches. */
	private static final double DEEP = 6, TALL = 2.4;

	private TesseractArms() {
	}

	/** Whoever has it in one hand or the other. */
	static boolean isArmed(Player player) {
		return player.isHolding(StoryItems.SKULL_PISTOL);
	}

	/** Where it shoots from, on the side of the hand that has it. */
	public static Vec3 muzzle(Player player) {
		boolean main = SoldierAbilities.handHolding(player, StoryItems.SKULL_PISTOL) != InteractionHand.OFF_HAND;
		double side = main == (player.getMainArm() == HumanoidArm.RIGHT) ? 0.42 : -0.42, yaw = Math.toRadians(player.getYRot());
		return player.getEyePosition().add(player.getLookAngle()).add(-Math.cos(yaw) * side, -0.2, -Math.sin(yaw) * side);
	}

	/** Energy, not steel: once more than the usual half second allows, and half as much on a player. */
	private static void strike(ServerPlayer player, ServerLevel level, LivingEntity victim, float damage) {
		Combat.burn(victim, level, player.damageSources().playerAttack(player), SkullPathRules.against(damage, victim instanceof Player));
	}

	// ------------------------------------------------------------------------------------------------ volley

	static void volley(ServerPlayer player, ServerLevel level) {
		player.setAttached(SkullAttachments.SALVO, new Salvo(SkullPathRules.bolts(HeroPowers.rank(player, SkullPath.STEADY)), level.getGameTime()));
		salvo(player, level);
	}

	/** Each bolt goes where one looks as it leaves. */
	private static void salvo(ServerPlayer player, ServerLevel level) {
		Salvo salvo = player.getAttached(SkullAttachments.SALVO);
		if (salvo == null || level.getGameTime() < salvo.next()) return;
		if (salvo.left() <= 1 || !isArmed(player)) player.removeAttached(SkullAttachments.SALVO);
		else player.setAttached(SkullAttachments.SALVO, new Salvo(salvo.left() - 1, level.getGameTime() + SkullPathRules.APART));
		if (!isArmed(player)) return;
		float astray = SkullPathRules.spread(HeroPowers.rank(player, SkullPath.STEADY));
		// Never from the other side of a door.
		boolean clear = level.clip(new ClipContext(player.getEyePosition(), muzzle(player), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
		Vec3 from = clear ? muzzle(player) : player.getEyePosition(), way = Vec3.directionFromRotation(player.getXRot() + astray * (player.getRandom().nextFloat() * 2 - 1), player.getYRot() + astray * (player.getRandom().nextFloat() * 2 - 1));
		EnergyBolt.fire(level, player, from, player.getEyePosition().add(way.scale(aimed(player))), SkullPathRules.SPEED, HeroPowers.damage(player, SkullPath.PATH, SkullPathRules.BOLT), 0, EnergyBolt.TESSERACT)
				.volley(SkullPathRules.PLAYERS);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 0.7f, 1.35f);
	}

	/** How far what one looks at is: the pistol is beside the eyes, and has to point at the same thing. */
	private static double aimed(ServerPlayer player) {
		LivingEntity first = lookedAt(player, SkullPathRules.BEAM_RANGE, 0.4, e -> true);
		Vec3 at = first == null ? Combat.lookEnd(player, SkullPathRules.BEAM_RANGE) : first.getBoundingBox().getCenter();
		return Math.max(1.5, at.distanceTo(player.getEyePosition()));
	}

	/** The nearest one on that line, or null. Only a look: nothing goes that way yet, and no dome suffers from it. */
	static LivingEntity lookedAt(ServerPlayer player, double range, double width, Predicate<LivingEntity> which) {
		Vec3 eye = player.getEyePosition(), end = Combat.lookEnd(player, range);
		return Combat.around(player, new AABB(eye, end).inflate(width + 1)).stream().filter(which).filter(e -> {
			AABB box = e.getBoundingBox().inflate(width);
			return box.contains(eye) || box.clip(eye, end).isPresent();
		}).min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
	}

	// ------------------------------------------------------------------------------------------------ marks

	/** One under what is looked at, two beside it, none behind a wall. */
	static void mark(ServerPlayer player, ServerLevel level) {
		Vec3 aim = ground(level, Combat.lookEnd(player, SkullPathRules.MARKS_RANGE).subtract(player.getLookAngle().scale(0.3)));
		List<Vec3> marks = new ArrayList<>(List.of(aim));
		for (int side = -1; side <= 1; side += 2) {
			Vec3 way = Vec3.directionFromRotation(0, player.getYRot() + side * 62).scale(SkullPathRules.MARKS_APART), from = aim.add(0, 1, 0);
			HitResult wall = level.clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (wall.getType() == HitResult.Type.MISS) marks.add(ground(level, from.add(way)));
		}
		player.setAttached(SkullAttachments.MARKS, new Marks(List.copyOf(marks), level.getGameTime() + SkullPathRules.SIGN, HeroPowers.damage(player, SkullPath.PATH, SkullPathRules.BURST)));
		for (Vec3 mark : marks) SkullFx.show(level, SkullFx.Kind.MARK, null, mark, SkullPathRules.MARK);
		level.playSound(null, aim.x, aim.y, aim.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1f, 1.2f);
	}

	/** Under that place, unless it hangs over nothing. */
	private static Vec3 ground(ServerLevel level, Vec3 from) {
		for (double y = from.y; y > from.y - DEEP; y -= 1) {
			BlockPos pos = BlockPos.containing(from.x, y - 0.01, from.z);
			var shape = level.getBlockState(pos).getCollisionShape(level, pos);
			if (!shape.isEmpty()) return new Vec3(from.x, pos.getY() + shape.max(Direction.Axis.Y), from.z);
		}
		return from;
	}

	private static void burst(ServerPlayer player, ServerLevel level) {
		Marks marks = player.getAttached(SkullAttachments.MARKS);
		if (marks == null || level.getGameTime() < marks.when()) return;
		player.removeAttached(SkullAttachments.MARKS);
		Set<LivingEntity> hit = new LinkedHashSet<>();
		for (Vec3 at : marks.at()) {
			SkullFx.show(level, SkullFx.Kind.BURST, null, at, SkullPathRules.MARK);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7f, 1.5f);
			for (LivingEntity e : Combat.around(player, new AABB(at, at).inflate(SkullPathRules.MARK, TALL, SkullPathRules.MARK))) {
				if (Math.hypot(e.getX() - at.x, e.getZ() - at.z) <= SkullPathRules.MARK + e.getBbWidth() / 2) hit.add(e);
			}
		}
		// Once each, however many circles overlap.
		for (LivingEntity e : hit) {
			strike(player, level, e, marks.damage());
			Combat.knock(e, e.position().subtract(marks.at().getFirst()), 0.3, 0.35);
		}
	}

	// ------------------------------------------------------------------------------------------------ ray

	/** It follows the eyes, but not as fast as they move, and stops at the first wall; at the first body too, unless there is enough in it. */
	static void ray(ServerPlayer player, ServerLevel level, int tick) {
		Vec3 look = player.getLookAngle();
		Ray before = player.getAttached(SkullAttachments.RAY);
		Vec3 way = look;
		if (before != null && tick > 1) {
			double[] turned = SkullPathRules.turn(new double[]{before.way().x, before.way().y, before.way().z}, new double[]{look.x, look.y, look.z}, SkullPathRules.BEAM_TURN);
			way = new Vec3(turned[0], turned[1], turned[2]);
		}
		Vec3 eye = player.getEyePosition(), end = Combat.rayEnd(player, way, SkullPathRules.BEAM_RANGE);
		List<LivingEntity> met = Combat.alongBeam(player, end, SkullPathRules.BEAM_WIDTH);
		if (!met.isEmpty() && !LivingWeapon.pierces(player)) {
			met = List.of(met.getFirst());
			end = eye.add(way.scale(Math.clamp(met.getFirst().getBoundingBox().getCenter().subtract(eye).dot(way), 0.5, end.distanceTo(eye))));
		}
		player.setAttached(SkullAttachments.RAY, new Ray(way, (float) end.distanceTo(eye)));
		if (tick % SkullPathRules.BEAM_EVERY != 1) return;
		float damage = HeroPowers.damage(player, SkullPath.PATH, SkullPathRules.BEAM);
		for (LivingEntity e : met) strike(player, level, e, damage);
		level.playSound(null, player.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.2f, 1.9f);
	}

	// ------------------------------------------------------------------------------------------------ charge

	/** Whoever is in the way of the charge: a blow of energy, that armour does not stop. */
	public static void surge(ServerPlayer player, ServerLevel level, LivingEntity victim) {
		float damage = HeroPowers.damage(player, SkullPath.PATH, isArmed(player) ? SkullPathRules.SURGE : SkullPathRules.SURGE_UNARMED);
		victim.hurtServer(level, player.damageSources().indirectMagic(player, player), SkullPathRules.against(damage, victim instanceof Player));
		SkullFx.show(level, SkullFx.Kind.SURGE, victim, victim.getBoundingBox().getCenter(), victim.getBbHeight());
		level.playSound(null, victim.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1f, 0.7f);
	}

	// ------------------------------------------------------------------------------------------------

	static void overflow(ServerPlayer player, ServerLevel level, int held) {
		Vec3 at = player.position().add(0, player.getBbHeight() / 2, 0);
		double reach = SkullPathRules.overflow(held);
		float damage = HeroPowers.damage(player, SkullPath.PATH, SkullPathRules.overflowDamage(held));
		for (LivingEntity e : Combat.inRadius(player, at, reach)) {
			if (!player.hasLineOfSight(e)) continue;
			strike(player, level, e, damage);
			Combat.knock(e, e.position().subtract(player.position()), 0.5 + 0.12 * held, 0.35);
		}
		SkullFx.show(level, SkullFx.Kind.OVERFLOW, player, player.position(), reach);
		level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.8f, 1.5f);
	}

	static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) return;
		if (player.hasAttached(SkullAttachments.SALVO)) TeamCombos.still(player, SkullPath.VOLLEY, () -> salvo(player, level));
		if (player.hasAttached(SkullAttachments.MARKS)) TeamCombos.later(player, SkullPath.MARKS, () -> burst(player, level));
	}

	/** Nothing of what was begun goes on. */
	static void forget(ServerPlayer player) {
		player.removeAttached(SkullAttachments.SALVO);
		player.removeAttached(SkullAttachments.MARKS);
		player.removeAttached(SkullAttachments.RAY);
	}
}
