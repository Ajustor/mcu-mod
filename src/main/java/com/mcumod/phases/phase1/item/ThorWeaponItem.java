package com.mcumod.phases.phase1.item;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.ability.HammerSpin;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.Worthiness;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Mjolnir and Stormbreaker: heavy melee, sneak + left click to throw. Right click held spins Mjolnir ({@link HammerSpin}).
 * They stand in the world instead of lying there as items, come when their owner calls, and give {@link ThorAbilities} to whoever they obey.
 */
public class ThorWeaponItem extends Item implements ThrowableWeapon {

	/**
	 * What the powers are worth with it.
	 *
	 * @param arc     lightning around whoever it hits in flight
	 * @param bounces more enemies it goes to before coming back
	 * @param jumps   more enemies its lightning reaches
	 * @param players share of the damage kept against players
	 * @param dives   flown towards the ground, it strikes it
	 */
	public record Might(float thrown, float arc, int bounces, float bolt, float storm, int jumps, double reach, float players, boolean dives) {
	}

	private final Might might;
	private final Predicate<Player> obeys;
	private final String refusal;

	/** @param refusal message to those it does not obey */
	public ThorWeaponItem(Properties properties, Might might, Predicate<Player> obeys, String refusal) {
		super(properties);
		this.might = might;
		this.obeys = obeys;
		this.refusal = refusal;
	}

	public static boolean is(ItemStack stack) {
		return stack.getItem() instanceof ThorWeaponItem;
	}

	public Might might() {
		return might;
	}

	public boolean obeys(Player player) {
		return SyntheticBody.of(player) != SyntheticBody.ULTRON && HeroPowers.against(player, ThorAbilities.PATH) == null && obeys.test(player);
	}

	/** What it answers to whoever it does not obey. */
	public Component refusal(Player player) {
		String other = HeroPowers.against(player, ThorAbilities.PATH);
		return other == null ? Component.translatable(refusal) : HeroPowers.conflict(ThorAbilities.PATH, other);
	}

	@Override
	public AbilityId throwAbility() {
		return ThorAbilities.THROW;
	}

	/** Whether it turns by its strap: an axe has none. */
	public boolean spins() {
		return this == Phase1Items.MJOLNIR;
	}

	@Override
	public boolean isReady(Player player, InteractionHand hand) {
		return spins() && (player.isUsingItem() ? player.getUsedItemHand() == hand : HammerSpin.isCharged(player, hand));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		// Given up, the power comes back to whoever takes the weapon up again.
		if (player instanceof ServerPlayer server && server.getAttachedOrElse(McuAttachments.HAMMER_LAID_DOWN, false) && obeys(server)) Worthiness.inherit(server);
		if (!HammerSpin.canSpin(player, hand)) return super.use(level, player, hand);
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return spins() ? APPROXIMATELY_INFINITE_USE_DURATION : super.getUseDuration(stack, user);
	}
}
