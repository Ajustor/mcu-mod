package com.mcumod.phases.octopus;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.loki.LokiModule;
import com.mcumod.phases.octopus.ArmTasks.Job;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One claw closes on somebody and holds them off the ground in front of its wearer, who throws them where they look; or on something that lies
 * there, and brings it back. Never a boss nor what is as strong as one, never a friend, never a block.
 */
public final class ClawGrab {

	static final double REACH = 7;
	/** Blocks between the eyes and whoever is held; and how low they hang. */
	private static final double AWAY = 2.7, LOW = 0.6;
	/** How fast they are brought there, and how fast at most. */
	private static final double PULL = 0.45, FASTEST = 1.3;
	/** Ticks a player is held; ticks for an object to come; and for somebody who does not come, behind a wall or gone. */
	private static final int PLAYER = 30, ITEM = 40, LOST = 20;
	private static final double THROW = 1.7, UP = 0.22;
	/** What they still do to anybody: they hang from a claw. */
	private static final float WEAK = 0.4f;
	/** One thrown at something, what it takes and what those take who stand there. */
	private static final float CRASH = 6f, STRUCK = 5f;
	private static final int FLIES = 50, SAFE = 3;
	private static final Identifier HANGS = McuMod.id("claw_held");

	/** Somebody on their way through the air. */
	private record Thrown(ServerPlayer by, LivingEntity who, ServerLevel level, long since, List<Entity> met) {
	}

	private static final List<Thrown> THROWN = new ArrayList<>();

	private ClawGrab() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> THROWN.removeIf(ClawGrab::flies));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> THROWN.clear());
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !isSqueezed(source.getEntity()));
	}

	/** Whether somebody may be seized at all. Not whoever a contract sets free: they are led, not carried. */
	private static boolean canHold(ServerPlayer player, LivingEntity target) {
		return !isTooStrong(target) && !(target instanceof Captive) && Combat.canHit(player, target) && !Combat.isFriend(player, target) && !target.isPassenger() && !isHeld(target);
	}

	static boolean isTooStrong(LivingEntity target) {
		return Combat.isMassive(target) || target instanceof StoryBoss || target.getBbWidth() > 3;
	}

	/** In any claw. */
	public static boolean isHeld(Entity who) {
		for (Rig rig : OctopusPowers.all()) if (rig.held == who) return true;
		return false;
	}

	/** Whoever hangs from a claw does little to anybody. */
	static float tamed(DamageSource source, float damage) {
		return source.getEntity() != null && isHeld(source.getEntity()) ? damage * WEAK : damage;
	}

	/** And nothing at all while it squeezes. */
	private static boolean isSqueezed(Entity who) {
		if (who != null) for (Rig rig : OctopusPowers.all()) if (rig.held == who && rig.squeezed > rig.now()) return true;
		return false;
	}

	private static boolean seize(Rig rig, LivingEntity target) {
		int arm = take(rig, ArmsCost.GRAB);
		if (arm == ArmTasks.NONE) return false;
		LokiModule.unveil(rig.player);
		OctopusArms.reach(rig.player, arm, target);
		rig.claw = arm;
		rig.held = target;
		rig.lead.forget();
		rig.pulls = rig.now() + ArmMotion.flight(target.distanceTo(rig.player));
		rig.lets = target instanceof Player ? rig.pulls + PLAYER : ArmTasks.ALWAYS;
		rig.far = 0;
		OctopusPowers.sound(rig.player, SoundEvents.PISTON_EXTEND, 0.5f, 1.4f);
		return true;
	}

	private static boolean pick(Rig rig, ItemEntity item) {
		int arm = take(rig, ArmsCost.FETCH);
		if (arm == ArmTasks.NONE) return false;
		OctopusArms.reach(rig.player, arm, item);
		rig.claw = arm;
		rig.item = item;
		rig.pulls = rig.now() + ArmMotion.flight(item.distanceTo(rig.player));
		rig.lets = rig.pulls + ITEM;
		OctopusPowers.sound(rig.player, SoundEvents.PISTON_EXTEND, 0.35f, 1.6f);
		return true;
	}

	private static int take(Rig rig, float cost) {
		int arm = rig.tasks.take(Job.GRAB, rig.now(), ArmTasks.ALWAYS, ArmTasks.fromAbove(-1));
		if (arm == ArmTasks.NONE) Octopus.say(rig.player, "busy");
		else if (!OctopusPowers.buy(rig, cost)) {
			rig.release(arm);
			return ArmTasks.NONE;
		}
		return arm;
	}

	/** Opens, whatever it held. */
	static void letGo(Rig rig) {
		if (rig.claw != ArmTasks.NONE) rig.release(rig.claw);
		if (rig.held != null) {
			hang(rig.held, false);
			OctopusPowers.sound(rig.player, SoundEvents.PISTON_CONTRACT, 0.5f, 1.5f);
		}
		rig.claw = ArmTasks.NONE;
		rig.held = null;
		rig.item = null;
		rig.squeezed = 0;
		rig.swung = -1;
	}

	static void tick(Rig rig, long now) {
		if (rig.claw == ArmTasks.NONE) return;
		if (rig.item != null) {
			bring(rig, now);
			return;
		}
		LivingEntity held = rig.held;
		boolean there = held != null && held.isAlive() && held.level() == rig.level && Combat.canHit(rig.player, held) && now < rig.lets;
		if (!there) {
			letGo(rig);
			return;
		}
		if (now < rig.pulls) return;
		if (now == rig.pulls) {
			held.stopRiding();
			hang(held, true);
			OctopusPowers.sound(rig.player, SoundEvents.CHAIN_PLACE, 1f, 0.6f);
		}
		OctopusPowers.drain(rig, ArmsCost.HOLD);
		Vec3 place = SteelGrip.place(rig, now), way = place.subtract(held.position());
		rig.far = way.length() > 3.5 ? rig.far + 1 : 0;
		if (rig.far > LOST || held.distanceTo(rig.player) > REACH * 2) {
			letGo(rig);
			return;
		}
		double share = rig.swung >= 0 ? 0.8 : PULL, fastest = rig.swung >= 0 ? Double.MAX_VALUE : FASTEST;
		Vec3 pull = way.scale(share);
		if (held instanceof Player) pull = rig.lead.pull(held.position(), place, share, fastest);
		else if (pull.length() > fastest) pull = pull.normalize().scale(fastest);
		push(held, pull);
		held.resetFallDistance();
	}

	/** The claw bears the weight of a player: they would sink in their own game each time what they are told comes a tick late. */
	private static void hang(LivingEntity held, boolean on) {
		if (held instanceof Player) HeroStats.set(held, Attributes.GRAVITY, HANGS, on, -1, Operation.ADD_MULTIPLIED_TOTAL);
	}

	/** Where whoever is held hangs, for that look. */
	static Vec3 place(ServerPlayer player, LivingEntity held, Vec3 look) {
		double away = AWAY + held.getBbWidth() / 2, free = Combat.lookEnd(player, away + held.getBbWidth()).distanceTo(player.getEyePosition()) - held.getBbWidth() / 2;
		Vec3 at = player.getEyePosition().add(look.scale(Math.max(1.2, Math.min(away, free)))).add(0, -LOW * held.getBbHeight(), 0);
		return new Vec3(at.x, Math.max(at.y, player.getY() + 0.45), at.z); // off the ground
	}

	static void push(Entity target, Vec3 motion) {
		target.setDeltaMovement(motion);
		target.syncVelocity = true; // players own their movement
	}

	private static void bring(Rig rig, long now) {
		ItemEntity item = rig.item;
		if (item.isRemoved() || item.level() != rig.level || now >= rig.lets) {
			letGo(rig);
			return;
		}
		if (now >= rig.pulls) pull(rig.player, item);
	}

	static void pull(ServerPlayer player, ItemEntity item) {
		item.setNoPickUpDelay();
		Vec3 way = player.position().add(0, 0.6, 0).subtract(item.position());
		push(item, way.length() < 0.6 ? way : way.normalize().scale(0.55));
	}

	static void hurl(Rig rig) {
		LivingEntity held = rig.held;
		letGo(rig);
		push(held, rig.player.getLookAngle().scale(THROW).add(0, UP, 0));
		THROWN.add(new Thrown(rig.player, held, rig.level, rig.now(), new ArrayList<>()));
		OctopusPowers.sound(rig.player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.6f);
		OctopusPowers.sound(rig.player, SoundEvents.PISTON_EXTEND, 0.7f, 1.1f);
	}

	/** One tick of a flight; true once it is over. */
	private static boolean flies(Thrown one) {
		LivingEntity who = one.who();
		long age = one.level().getGameTime() - one.since();
		if (age > FLIES || !who.isAlive() || who.level() != one.level() || one.by().isRemoved()) return true;
		for (LivingEntity other : Combat.around(one.by(), who.getBoundingBox().inflate(0.35))) {
			if (other == who || one.met().contains(other)) continue;
			one.met().add(other);
			struck(one, other, STRUCK);
			if (!Combat.isMassive(other)) Combat.knock(other, who.getDeltaMovement(), 0.7, 0.25);
		}
		boolean stopped = age > SAFE && (who.horizontalCollision || who.onGround() || who.isInWater()) || !one.met().isEmpty();
		if (!stopped) return false;
		if (Combat.canHit(one.by(), who) && !who.isInWater()) struck(one, who, CRASH);
		one.level().sendParticles(ParticleTypes.POOF, who.getX(), who.getY() + 0.3, who.getZ(), 10, 0.4, 0.2, 0.4, 0.05);
		one.level().playSound(null, who.blockPosition(), SoundEvents.MACE_SMASH_GROUND, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.2f);
		return true;
	}

	private static void struck(Thrown one, LivingEntity target, float damage) {
		TeamCombos.later(one.by(), Octopus.GRAB, () -> Combat.burn(target, one.level(), one.by().damageSources().playerAttack(one.by()), Octopus.damage(one.by(), target, damage)));
	}

	static final class Grab extends Octopus.Power {
		Grab() {
			super(Octopus.GRAB, 12);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Rig rig = OctopusPowers.of(player);
			if (rig == null) return false;
			if (rig.held != null) {
				if (rig.now() < rig.pulls || !OctopusPowers.buy(rig, ArmsCost.THROW)) return false;
				hurl(rig);
				return true;
			}
			if (rig.claw != ArmTasks.NONE) letGo(rig);
			LivingEntity target = player.isShiftKeyDown() ? null : ClawStrikes.aimed(player, REACH);
			if (target != null && !isTooStrong(target) && !canHold(player, target)) target = null;
			ItemEntity item = target == null ? lies(player) : null;
			if (target == null && item == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			if (!rig.isOut(id(), ctx)) return false;
			if (item != null) return pick(rig, item);
			return isTooStrong(target) ? ClawStrikes.strike(rig, target) : seize(rig, target);
		}
	}

	/** The object one looks at. */
	private static ItemEntity lies(ServerPlayer player) {
		Vec3 eye = player.getEyePosition(), end = Combat.lookEnd(player, REACH);
		return player.level().getEntitiesOfClass(ItemEntity.class, new AABB(eye, end).inflate(1), item -> item.getBoundingBox().inflate(0.45).clip(eye, end).isPresent())
				.stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
	}
}
