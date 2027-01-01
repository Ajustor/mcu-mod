package com.mcumod.phases.symbiote;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.world.Garrison;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Somebody who lives on a player, whatever hero they are: comes out when they fight, eats what they kill, talks, and cannot stand fire or bells. */
public final class Symbiote {

	private static final double HEARS = 12, GRABS = 6;

	/** What is forgotten when they leave. */
	private static final class Mood {
		long blow, stunned, tolled, ate;
		int tolls, quiet;
		boolean asked;
	}

	private static final Map<UUID, Mood> MOODS = new HashMap<>();

	private Symbiote() {
	}

	public static boolean lives(Player player) {
		return player.hasAttached(SymbioteAttachments.BOND);
	}

	public static boolean covers(LivingEntity one) {
		return one.getAttachedOrElse(SymbioteAttachments.COVERS, false);
	}

	/** How full it is, -1 without one. */
	public static float food(Player player) {
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		return bond == null ? -1 : bond.food();
	}

	/** For the scenes and the commands. */
	public static void setFood(ServerPlayer player, float food, int greedy) {
		if (lives(player)) player.setAttached(SymbioteAttachments.BOND, new SymbioteBond(food, greedy));
		show(player);
	}

	private static Mood mood(Player player) {
		return MOODS.computeIfAbsent(player.getUUID(), id -> new Mood());
	}

	static void forget(UUID player) {
		MOODS.remove(player);
	}

	static void clear() {
		MOODS.clear();
	}

	// ------------------------------------------------------------------------------------------------ coming and going

	/** @return whether it found room: one body, one symbiote */
	public static boolean join(ServerPlayer player) {
		if (lives(player)) return false;
		player.setAttached(SymbioteAttachments.BOND, SymbioteBond.fresh());
		forget(player.getUUID());
		mood(player).blow = player.level().getGameTime(); // it is seen over them at once
		show(player);
		say(player, "joins");
		honour(player, "symbiote");
		return true;
	}

	static void honour(ServerPlayer player, String what) {
		var advancement = player.level().getServer().getAdvancements().get(McuMod.id(what));
		if (advancement != null) for (String left : player.getAdvancements().getOrStartProgress(advancement).getRemainingCriteria()) player.getAdvancements().award(advancement, left);
	}

	public static void leave(ServerPlayer player) {
		if (!lives(player)) return;
		say(player, "leaves");
		player.removeAttached(SymbioteAttachments.BOND);
		forget(player.getUUID());
		show(player);
	}

	/** What the screens know follows what is true. */
	private static void show(ServerPlayer player) {
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		if (bond == null) {
			player.removeAttached(SymbioteAttachments.FOOD);
			player.removeAttached(SymbioteAttachments.COVERS);
			return;
		}
		int food = Math.round(bond.food());
		if (player.getAttachedOrElse(SymbioteAttachments.FOOD, -1) != food) player.setAttached(SymbioteAttachments.FOOD, food);
		Mood mood = mood(player);
		boolean covers = player.isAlive() && !player.isSpectator() && SymbioteRules.covers(player.level().getGameTime(), mood.blow, mood.stunned);
		if (covers == covers(player)) return;
		if (covers) player.setAttached(SymbioteAttachments.COVERS, true);
		else player.removeAttached(SymbioteAttachments.COVERS);
		player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, player.getSoundSource(), 0.7f, covers ? 0.6f : 0.8f);
	}

	/** It speaks to whoever it lives on, and to nobody else. One of three ways to say the same. */
	private static void say(ServerPlayer player, String what) {
		player.sendSystemMessage(Component.translatable("symbiote.mcu.says", Component.translatable("symbiote.mcu." + what + "." + (1 + player.getRandom().nextInt(3)))));
	}

	// ------------------------------------------------------------------------------------------------ living together

	static void tick(ServerPlayer player, boolean second) {
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		if (bond == null) return;
		if (second && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
			Mood mood = mood(player);
			float food = SymbioteRules.hunger(bond.food(), covers(player));
			int greedy = bond.greedy() > 0 && player.level().getGameTime() - mood.ate > SymbioteRules.DIGESTS * 20L ? 0 : bond.greedy();
			player.setAttached(SymbioteAttachments.BOND, new SymbioteBond(food, greedy));
			if (food >= SymbioteRules.HUNGRY) mood.asked = false;
			else if (!mood.asked) {
				mood.asked = true;
				say(player, "hungry");
			}
			mood.quiet++;
			if (SymbioteRules.decides(food, mood.quiet) && hunts(player)) mood.quiet = 0;
		}
		show(player);
	}

	/** It helps itself to what is near: a beast of nobody's or a monster. Never a player, a pet or a villager. */
	private static boolean hunts(ServerPlayer player) {
		ServerLevel level = player.level();
		LivingEntity prey = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(GRABS),
				e -> e.isAlive() && isPrey(e) && Combat.canHit(player, e) && player.hasLineOfSight(e)).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
		if (prey == null) return false;
		mood(player).blow = level.getGameTime();
		say(player, "decides");
		Combat.knock(prey, player.position().subtract(prey.position()), 0.9, 0.3);
		prey.hurtServer(level, player.damageSources().playerAttack(player), 8);
		return true;
	}

	private static boolean isPrey(LivingEntity one) {
		if (one.hasCustomName() || one instanceof OwnableEntity pet && pet.getOwnerReference() != null) return false;
		return one instanceof Enemy || one instanceof Animal;
	}

	// ------------------------------------------------------------------------------------------------ eating

	private static void feed(ServerPlayer player, float meal) {
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		if (bond == null) return;
		Mood mood = mood(player);
		mood.ate = player.level().getGameTime();
		int greedy = SymbioteRules.isTooMuch(bond.food(), meal) ? bond.greedy() + 1 : bond.greedy();
		player.setAttached(SymbioteAttachments.BOND, new SymbioteBond(SymbioteRules.eat(bond.food(), meal), greedy));
		if (greedy >= SymbioteRules.GREEDY && birth(player)) player.setAttached(SymbioteAttachments.BOND, new SymbioteBond(SymbioteRules.HUNGRY, 0));
		if (greedy == SymbioteRules.GREEDY / 2 && greedy > bond.greedy()) say(player, "full");
		show(player);
	}

	/** One meal too many: what it had too much of goes away on its own legs. @return false where there is no room, or no evil */
	private static boolean birth(ServerPlayer player) {
		ServerLevel level = player.level();
		if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
		Vec3 at = Garrison.spot(level, player.position(), 4, 8, 6);
		Carnage child = at == null ? null : SymbioteEntities.CARNAGE.create(level, EntitySpawnReason.TRIGGERED);
		if (child == null) return false;
		child.snapTo(at.x, at.y, at.z, 0, 0);
		child.setHomeTo(BlockPos.containing(at), 40);
		level.addFreshEntity(child);
		child.awaken();
		say(player, "birth");
		Alerts.around(level, at, 40, new Alert(Component.translatable("alert.mcu.carnage_1"), Component.translatable("alert.mcu.carnage_1.text"), 0xC81E24, SoundEvents.WARDEN_EMERGE, 100));
		return true;
	}

	static void killed(ServerPlayer player, LivingEntity victim) {
		if (!(victim instanceof Player)) feed(player, SymbioteRules.prey(victim.getMaxHealth()));
	}

	/** Meat they eat feeds both of them. Before the last one of it is gone. */
	public static void ate(LivingEntity one, ItemStack what) {
		if (one instanceof ServerPlayer player && what.is(ItemTags.MEAT)) feed(player, 12);
	}

	// ------------------------------------------------------------------------------------------------ blows

	/** Both ways: what its host gives with bare hands, and what they take. */
	public static float blow(LivingEntity victim, DamageSource source, float damage) {
		if (source.getEntity() instanceof ServerPlayer host && source.getDirectEntity() == host && source.is(DamageTypes.PLAYER_ATTACK) && host != victim
				&& player(host) instanceof SymbioteBond bond) {
			mood(host).blow = host.level().getGameTime();
			if (covers(host) && host.getMainHandItem().isEmpty()) damage += SymbioteRules.claws(bond.food()) * (victim instanceof Player ? 0.5f : 1);
		}
		if (!(victim instanceof ServerPlayer host) || !(player(host) instanceof SymbioteBond bond) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return damage;
		boolean fire = source.is(DamageTypeTags.IS_FIRE), sound = source.is(DamageTypes.SONIC_BOOM);
		Mood mood = mood(host);
		long now = host.level().getGameTime();
		if (fire || sound) {
			if (now >= mood.stunned) say(host, fire ? "fire" : "sound");
			mood.stunned = Math.max(mood.stunned, now + (fire ? SymbioteRules.BURNT : SymbioteRules.STUNNED));
			return damage * SymbioteRules.weakness(fire, sound);
		}
		if (source.getEntity() != null) mood.blow = now;
		return damage * SymbioteRules.left(covers(host), bond.food());
	}

	private static SymbioteBond player(ServerPlayer player) {
		return player.getAttached(SymbioteAttachments.BOND);
	}

	/** A bell, or a note: it draws back. Bells again and again tear it off. */
	public static void noise(ServerLevel level, BlockPos at, boolean bell) {
		for (Carnage one : level.getEntitiesOfClass(Carnage.class, new AABB(at).inflate(HEARS))) if (bell) one.stun();
		for (ServerPlayer player : level.players()) {
			if (!lives(player) || !player.isAlive() || player.position().distanceTo(Vec3.atCenterOf(at)) > HEARS) continue;
			Mood mood = mood(player);
			long now = level.getGameTime();
			if (now >= mood.stunned) say(player, "sound");
			mood.stunned = Math.max(mood.stunned, now + SymbioteRules.STUNNED);
			if (bell) {
				mood.tolls = now - mood.tolled > SymbioteRules.TOLLING ? 1 : mood.tolls + 1;
				if (mood.tolls == 1) mood.tolled = now;
				if (mood.tolls >= SymbioteRules.TOLLS) {
					leave(player);
					continue;
				}
			}
			show(player);
		}
	}
}
