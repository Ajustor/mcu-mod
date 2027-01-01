package com.mcumod.phases.symbiote;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.platform.SuitRingBlockEntity;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Somebody who lives on a player, whatever hero they are: comes out when it is called, eats what they kill, talks, and cannot stand fire or bells. */
public final class Symbiote {

	private static final double HEARS = 12, GRABS = 6;

	/** What is forgotten when they leave. */
	private static final class Mood {
		long shown, stunned, tolled, ate, called;
		int tolls, quiet, strike = 2;
		long struck, soft;
		boolean asked, out;
	}

	private static final Map<UUID, Mood> MOODS = new HashMap<>();

	private Symbiote() {
	}

	public static boolean lives(Player player) {
		return player.hasAttached(SymbioteAttachments.BOND);
	}

	/** Known of anybody, on both sides. */
	public static SymbioteForm form(LivingEntity one) {
		return one.getAttachedOrElse(SymbioteAttachments.FORM, SymbioteForm.HIDDEN);
	}

	/** It was called, and has the keys. */
	public static boolean isOut(Player player) {
		return form(player) == SymbioteForm.OUT;
	}

	public static Strain strain(LivingEntity one) {
		return Strain.byId(one.getAttachedOrElse(SymbioteAttachments.STRAIN, Strain.VENOM.id()));
	}

	/** In an armour of Iron Man, whole or in part, or one like it: there is no room for a symbiote over it. Costumes, put on by hand, are in nobody's way. On both sides. */
	public static boolean isArmoured(Player player) {
		for (EquipmentSlot slot : EquipmentSlot.values())
			if (slot.isArmor() && player.getItemBySlot(slot).getItem() instanceof MarkSuitPieceItem worn && worn.suit().equipMode() != SuitEquipMode.MANUAL) return true;
		return false;
	}

	/** How full it is, -1 without one. In the game of its host as well, to the nearest percent. */
	public static float food(Player player) {
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		return bond != null ? bond.food() : player.getAttachedOrElse(SymbioteAttachments.FOOD, -1);
	}

	/** Which blow this one is, see {@link SymbioteRules#strike}. */
	static int strikes(ServerPlayer player) {
		Mood mood = mood(player);
		long now = player.level().getGameTime();
		mood.strike = SymbioteRules.strike(mood.strike, now - mood.struck, food(player) < SymbioteRules.STARVING);
		mood.struck = now;
		return mood.strike;
	}

	/** Pulled through the air, they do not fall hard for a while. */
	static void soften(ServerPlayer player) {
		mood(player).soft = player.level().getGameTime() + SymbioteRules.LASH_SOFT;
		player.resetFallDistance();
	}

	/** What a power takes out of it. */
	static void spend(ServerPlayer player, float food) {
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		if (bond == null || food <= 0) return;
		player.setAttached(SymbioteAttachments.BOND, bond.with(Math.max(0, bond.food() - food), bond.greedy()));
		show(player);
	}

	/** For the scenes and the commands. */
	public static void setFood(ServerPlayer player, float food, int greedy) {
		if (player(player) instanceof SymbioteBond bond) player.setAttached(SymbioteAttachments.BOND, bond.with(food, greedy));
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
		mood(player).shown = player.level().getGameTime() + SymbioteRules.SHOWS; // it is seen over them at once
		show(player);
		say(player, "joins");
		player.sendSystemMessage(isArmoured(player) ? Component.translatable("message.mcu.symbiote.armour") : Component.translatable("message.mcu.symbiote.key", Component.keybind("key.mcu.helmet")));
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

	/** Out if it was in, in if it was out. Says why when nothing comes of it. */
	public static void toggle(ServerPlayer player) {
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		if (bond == null || !player.isAlive() || player.isSpectator() || Astral.is(player)) return;
		Mood mood = mood(player);
		if (!mood.out) {
			long now = player.level().getGameTime();
			String why = isArmoured(player) ? "armour" : bond.food() <= 0 ? "empty" : !SymbioteRules.mayComeOut(bond.food(), now, mood.stunned) ? "stunned" : isBusy(player) ? "busy" : null;
			if (why != null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.symbiote." + why));
				return;
			}
		}
		mood.out = !mood.out;
		mood.shown = 0;
		show(player);
	}

	/** Their hands are full: a power of theirs goes on, or a suit closes on them. */
	private static boolean isBusy(ServerPlayer player) {
		if (McuCore.PIPELINE.channels().isChanneling(new ServerPlayerCaster(player)) || SuitCarrier.isPlaying(player)) return true;
		for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-1, -1, -1), player.blockPosition().offset(1, 1, 1))) {
			switch (player.level().getBlockEntity(pos)) {
				case SuitPlatformBlockEntity platform when platform.isBusy() && platform.wearer() == player -> {
					return true;
				}
				case SuitRingBlockEntity ring when ring.isBusy() && ring.wearer() == player -> {
					return true;
				}
				case null, default -> { }
			}
		}
		return false;
	}

	/** They leave the game: it will be under their skin when they come back. */
	static void left(ServerPlayer player) {
		Mood mood = MOODS.get(player.getUUID());
		if (mood == null) return;
		mood.out = false;
		mood.shown = 0;
	}

	/** What the screens know follows what is true. */
	private static void show(ServerPlayer player) {
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		if (bond == null) {
			player.removeAttached(SymbioteAttachments.FOOD);
			player.removeAttached(SymbioteAttachments.STRAIN);
			turn(player, SymbioteForm.HIDDEN);
			return;
		}
		int food = Math.round(bond.food());
		if (player.getAttachedOrElse(SymbioteAttachments.FOOD, -1) != food) player.setAttached(SymbioteAttachments.FOOD, food);
		if (!bond.strain().equals(player.getAttached(SymbioteAttachments.STRAIN))) player.setAttached(SymbioteAttachments.STRAIN, bond.strain());
		Mood mood = mood(player);
		long now = player.level().getGameTime();
		if (!player.isAlive() || player.isSpectator() || Astral.is(player) || isArmoured(player) || !SymbioteRules.mayComeOut(bond.food(), now, mood.stunned)) {
			mood.out = false;
			mood.shown = 0;
		}
		turn(player, mood.out ? SymbioteForm.OUT : now < mood.shown ? SymbioteForm.SHOWING : SymbioteForm.HIDDEN);
	}

	private static void turn(ServerPlayer player, SymbioteForm form) {
		SymbioteForm before = form(player);
		if (form == before) return;
		if (before == SymbioteForm.OUT) letGo(player);
		if (form == SymbioteForm.HIDDEN) player.removeAttached(SymbioteAttachments.FORM);
		else player.setAttached(SymbioteAttachments.FORM, form);
		if (form.isSeen() != before.isSeen()) player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, player.getSoundSource(), 0.7f, form.isSeen() ? 0.6f : 0.8f);
	}

	/** Whatever they were doing with it ends with it. Nothing else can be going on: it does not come out over a power of theirs. */
	private static void letGo(ServerPlayer player) {
		McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
		Lash.end(player);
	}

	/** It speaks to whoever it lives on, and to nobody else. One of three ways to say the same. */
	private static void say(ServerPlayer player, String what) {
		player.sendSystemMessage(Component.translatable("symbiote.mcu.says", Component.translatable("symbiote.mcu." + what + "." + (1 + player.getRandom().nextInt(3)))));
	}

	// ------------------------------------------------------------------------------------------------ living together

	static void tick(ServerPlayer player, boolean second) {
		SymbiotePowers.weigh(player);
		SymbioteBond bond = player.getAttached(SymbioteAttachments.BOND);
		if (bond == null) return;
		if (player.level().getGameTime() < mood(player).soft) {
			player.resetFallDistance();
			if (player.onGround() && !Lash.pulls(player)) mood(player).soft = 0;
		}
		if (second && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
			Mood mood = mood(player);
			float food = SymbioteRules.hunger(bond.food(), isOut(player));
			int greedy = bond.greedy() > 0 && player.level().getGameTime() - mood.ate > SymbioteRules.DIGESTS * 20L ? 0 : bond.greedy();
			player.setAttached(SymbioteAttachments.BOND, bond.with(food, greedy));
			if (food >= SymbioteRules.HUNGRY) mood.asked = false;
			else if (!mood.asked) {
				mood.asked = true;
				say(player, "hungry");
			}
			mood.quiet++;
			if (SymbioteRules.decides(food, mood.quiet) && !isArmoured(player) && hunts(player)) mood.quiet = 0;
		}
		show(player);
	}

	/** It helps itself to what is near: a beast of nobody's or a monster. Never a player, a pet or a villager. */
	private static boolean hunts(ServerPlayer player) {
		ServerLevel level = player.level();
		LivingEntity prey = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(GRABS),
				e -> e.isAlive() && isPrey(e) && Combat.canHit(player, e) && player.hasLineOfSight(e)).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
		if (prey == null) return false;
		mood(player).shown = level.getGameTime() + SymbioteRules.SHOWS;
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
		player.setAttached(SymbioteAttachments.BOND, bond.with(SymbioteRules.eat(bond.food(), meal), greedy));
		if (greedy >= SymbioteRules.GREEDY && birth(player)) player.setAttached(SymbioteAttachments.BOND, bond.with(SymbioteRules.HUNGRY, 0));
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
			if (isOut(host) && !Combat.isBurning() && host.getMainHandItem().isEmpty()) damage += SymbioteRules.claws(bond.food()) * (victim instanceof Player ? 0.5f : 1);
		}
		if (!(victim instanceof ServerPlayer host) || !(player(host) instanceof SymbioteBond bond) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return damage;
		if (SymbiotePowers.stops(host, source)) return damage; // it is about to come to nothing
		boolean fire = source.is(DamageTypeTags.IS_FIRE), sound = source.is(DamageTypes.SONIC_BOOM);
		Mood mood = mood(host);
		long now = host.level().getGameTime();
		if (fire || sound) {
			if (now >= mood.stunned) say(host, fire ? "fire" : "sound");
			mood.stunned = Math.max(mood.stunned, now + (fire ? SymbioteRules.BURNT : SymbioteRules.STUNNED));
			return damage * SymbioteRules.weakness(fire, sound);
		}
		boolean out = isOut(host);
		if (source.getEntity() != null && !out && !isArmoured(host) && now - mood.called > SymbioteRules.DECIDES * 20L && SymbioteRules.mayComeOut(bond.food(), now, mood.stunned)) {
			mood.called = now;
			say(host, "calls");
		}
		return damage * (SymbiotePowers.guards(host, source) ? SymbioteRules.SHIELD_LEFT : SymbioteRules.left(out, bond.food()));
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
