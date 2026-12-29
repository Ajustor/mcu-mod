package com.mcumod.core.item;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ServerPlayerCaster;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;

/**
 * A hero weapon thrown with <b>sneak + left click</b> (vibranium shield, Mjolnir, Stormbreaker), and by no key. One that is
 * already on the move ({@link #isReady}: Mjolnir, spun) leaves with left click alone. The player's game
 * keeps that click from hitting or breaking anything and sends {@link com.mcumod.core.network.ThrowWeaponPayload}; the
 * throw itself is a normal ability, so costs, cooldowns and the client cast event go through
 * {@link com.mcumod.core.abilities.CastPipeline} like everything else.
 */
public interface ThrowableWeapon {

	/** The ability that throws this weapon. It throws the one in {@link #hand}. */
	AbilityId throwAbility();

	/** Whether what this player does with it, in that hand, leads to a throw: left click is then enough. Asked by both sides. */
	default boolean isReady(Player player, InteractionHand hand) {
		return false;
	}

	/** Whether left click throws the weapon of this player, sneaking or not. */
	static boolean isReadied(Player player) {
		InteractionHand hand = hand(player);
		return hand != null && ((ThrowableWeapon) player.getItemInHand(hand).getItem()).isReady(player, hand);
	}

	/** The hand whose weapon that click throws, or null: the off hand only counts when the main one has nothing else to do with it. */
	static InteractionHand hand(Player player) {
		if (player.getMainHandItem().getItem() instanceof ThrowableWeapon) return InteractionHand.MAIN_HAND;
		return player.getMainHandItem().isEmpty() && player.getOffhandItem().getItem() instanceof ThrowableWeapon ? InteractionHand.OFF_HAND : null;
	}

	/**
	 * Whether that click is a throw, even one that must wait for the stamina or the cooldown. Not for whoever may not throw it at
	 * all: their click stays a blow. Asked by both sides.
	 */
	static boolean isThrown(Player player) {
		if (!player.isAlive() || player.isSpectator() || player.isPassenger()) return false;
		if (!isReadied(player) && (!player.isShiftKeyDown() || player.isUsingItem())) return false;
		InteractionHand hand = hand(player);
		if (hand == null) return false;
		AbilityId ability = ((ThrowableWeapon) player.getItemInHand(hand).getItem()).throwAbility();
		PlayerCaster caster = new PlayerCaster(player);
		return caster.isUnlocked(ability) && McuCore.ABILITIES.get(ability)
				.filter(a -> a.checkPrerequisites(new AbilityContext(caster, ActionSlot.SECONDARY, AbilitySource.ITEM, 1))).isPresent();
	}

	/** A player asks for it: the server looks again at what they hold and how they stand. Says nothing when it cannot be. */
	static boolean launch(ServerPlayer player) {
		if (!isThrown(player)) return false;
		InteractionHand hand = hand(player);
		SwingAnimation swing = player.getItemInHand(hand).getInteractAnimation();
		CastResult result = McuCore.PIPELINE.cast(((ThrowableWeapon) player.getItemInHand(hand).getItem()).throwAbility(),
				new AbilityContext(new ServerPlayerCaster(player), ActionSlot.SECONDARY, AbilitySource.ITEM, 1));
		if (!result.succeeded()) return false;
		player.swing(hand, swing, true);
		return true;
	}
}
