package com.mcumod.phases.warmachine;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.entity.HeavyMissile;
import com.mcumod.phases.phase1.item.Phase1Suits;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The suit of Rhodes: slower than those of Stark, thicker, and nothing but guns. It runs on the same reactor and the same path. */
public final class WarMachine {

	public static final AbilityId CANNONS = AbilityId.mcu("forearm_cannons");
	public static final AbilityId MINIGUN = AbilityId.mcu("shoulder_minigun");
	public static final AbilityId EX_WIFE = AbilityId.mcu("ex_wife");

	public static final SuitDefinition SUIT = Phase1Suits.full("war_machine", SuitEquipMode.WALK_IN, Map.of(
			ActionSlot.PRIMARY, CANNONS,
			ActionSlot.SECONDARY, MINIGUN,
			ActionSlot.SLOT_6, IronManAbilities.MISSILES,
			ActionSlot.SLOT_7, EX_WIFE));

	public static final double CANNON_RANGE = 26, GUN_RANGE = 34;
	/** Ticks between the first turn of the barrels and their full speed. */
	public static final int SPIN_UP = 30;
	/** And before it is too hot to go on, however well the suit cools. */
	public static final int TOO_HOT = 120;
	/** One missile out of so many is a dud. */
	public static final int DUD = 5;
	private static final float CANNON = 2.2f, CANNON_PLAYERS = 0.35f, GUN = 2f, GUN_PLAYERS = 0.2f;

	private WarMachine() {
	}

	public static void register(AbilityRegistry registry) {
		HeroHealth.add("war_machine", 28);
		SuitTraits.add("war_machine", SuitTraits.flight(0.045f, 0.75f, true, 0));
		registry.register(new Cannons());
		registry.register(new Minigun());
		registry.register(new ExWife());
	}

	/** Whether the minigun fires on that tick of its burst: one tick in four at first, then faster and faster, up to every tick. */
	public static boolean fires(int tick) {
		return tick % pause(tick) == 0;
	}

	static int pause(int tick) {
		return tick >= SPIN_UP ? 1 : tick >= SPIN_UP / 2 ? 2 : 4;
	}

	/** Whoever is first in the way. */
	private static LivingEntity ahead(Player player, double range, double wide) {
		return Combat.alongBeam(player, Combat.lookEnd(player, range), wide).stream().findFirst().orElse(null);
	}

	/** One forearm after the other, as long as the key is held. */
	private static final class Cannons extends PlayerAbility.Channeled {
		Cannons() {
			super(CANNONS, IronManAbilities.PATH, SuitWeapons.arc(8f, 1f, 4), SuitWeapons.arc(1.2f, 0.35f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, CANNONS);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % 3 == 1) {
				LivingEntity target = ahead(player, CANNON_RANGE, 0.45);
				if (target != null) Combat.burn(target, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, target, CANNON, CANNON_PLAYERS));
			}
			return canUse(player);
		}
	}

	/** It comes up from the back, turns faster and faster, and heats the suit until it has to stop. */
	private static final class Minigun extends PlayerAbility.Channeled {
		Minigun() {
			super(MINIGUN, IronManAbilities.PATH, SuitWeapons.arc(20f, 4f, 20), SuitWeapons.arc(2f, 1.15f, 0), 8);
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, MINIGUN);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (fires(tick)) {
				LivingEntity target = ahead(player, GUN_RANGE, 0.5);
				if (target != null) Combat.burn(target, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, target, GUN, GUN_PLAYERS));
			}
			ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
			if (tick < TOO_HOT && !pool.isSaturated(ResourceType.OVERHEAT)) return canUse(player);
			player.setAttached(McuAttachments.RESOURCES, pool.with(ResourceType.OVERHEAT, ResourceType.OVERHEAT.max()));
			player.sendOverlayMessage(Component.translatable("message.mcu.cast.overheated").withStyle(ChatFormatting.RED));
			level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.7f, 1.4f);
			return false;
		}
	}

	/** Goes through a wall and bursts in the room behind it; when it does not simply fall at one's feet. */
	private static final class ExWife extends PlayerAbility {
		ExWife() {
			super(EX_WIFE, IronManAbilities.PATH, SuitWeapons.arc(170f, 20f, 400));
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, EX_WIFE);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			launch(player, level, player.getRandom().nextInt(DUD) == 0);
			return true;
		}
	}

	/** @param dud it clinks and falls */
	public static void launch(ServerPlayer player, ServerLevel level, boolean dud) {
		Vec3 look = player.getLookAngle(), left = Vec3.directionFromRotation(0f, player.getYRot() - 90f);
		HeavyMissile missile = new HeavyMissile(level, player, dud ? HeavyMissile.Kind.DUD : HeavyMissile.Kind.EX_WIFE, dud ? 1f : HeroPowers.damage(player, IronManAbilities.PATH, HeavyMissile.Kind.EX_WIFE.damage));
		missile.setPos(player.getEyePosition().add(left.scale(0.5)).add(look.scale(0.4)));
		missile.setDeltaMovement(look.scale(dud ? 0.3 : 1.2));
		level.addFreshEntity(missile);
		if (dud) player.sendOverlayMessage(Component.translatable("message.mcu.ex_wife_dud"));
		else IronManAbilities.recoil(player, 0.2);
	}
}
