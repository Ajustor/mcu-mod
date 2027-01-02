package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import com.mcumod.phases.phase3.item.Phase3Suits;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The Infinity Stones in the Mark 85. They are kept in its breastplate, where they burn nobody, and go wherever its torso goes; the
 * nanites carry them to the right hand on demand, which then does what the Infinity Gauntlet does. The suit takes part of the strain, and wears out.
 */
public final class NanoGauntlet {

	public static final AbilityId ID = AbilityId.mcu("nano_gauntlet");
	/** Of the strain, what is left for the body; and what each point of it costs the breastplate. */
	private static final float LEFT = 0.5f, WEAR = 1.5f;
	/** How worn the snap leaves every piece, and the health it leaves at most. */
	private static final float RUINED = 0.95f;
	private static final float SPARED = 6f;

	private NanoGauntlet() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Form());
		StonePouch.register();
	}

	/** The breastplate of the Mark 85 they wear, or an empty stack. Both sides. */
	public static ItemStack chest(Player player) {
		return HeroPowers.has(player, IronManAbilities.PATH) && NanoSuit.has(player, Phase3Suits.MARK_85, SuitPart.TORSO) ? player.getItemBySlot(EquipmentSlot.CHEST) : ItemStack.EMPTY;
	}

	private static boolean hasArm(Player player) {
		return NanoSuit.has(player, Phase3Suits.MARK_85, SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE);
	}

	/** What holds the stones on their hand right now, or an empty stack. Both sides. */
	public static ItemStack worn(Player player) {
		if (!player.getAttachedOrElse(McuAttachments.NANO_GAUNTLET, false) || !hasArm(player)) return ItemStack.EMPTY;
		ItemStack chest = chest(player);
		return InfinityGauntletItem.stones(chest).isEmpty() ? ItemStack.EMPTY : chest;
	}

	/** Batched every period: it goes with the suit, and with the last stone. */
	public static void update(ServerPlayer player) {
		if (player.getAttachedOrElse(McuAttachments.NANO_GAUNTLET, false) && (!player.isAlive() || worn(player).isEmpty())) player.setAttached(McuAttachments.NANO_GAUNTLET, false);
	}

	/** The bare one they carry, or an empty stack. */
	public static ItemStack carried(Player player, InfinityStone stone) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(stone.bare())) return stack;
		}
		return ItemStack.EMPTY;
	}

	/** What the panel asks for besides the stones: the gauntlet itself. */
	public static final int FORM = GauntletStones.STONES;

	/** One was picked on the panel, or the gauntlet: the server trusts nothing but the wish. */
	public static void toggle(ServerPlayer player, int index) {
		if (index == FORM && player.isAlive() && !player.isSpectator() && !chest(player).isEmpty() && worn(player).isEmpty()) make(player, player.level());
		if (index < 0 || index >= GauntletStones.STONES || !player.isAlive() || player.isSpectator()) return;
		ItemStack chest = chest(player);
		if (chest.isEmpty()) return;
		InfinityStone stone = InfinityStone.values()[index];
		GauntletStones stones = InfinityGauntletItem.stones(chest);
		if (stones.has(index)) {
			InfinityGauntletItem.put(chest, stones.without(index));
			player.getInventory().placeItemBackInInventory(stone.bare(stones.universe(index)), Prediction.SERVER_ONLY);
			sound(player, false);
			return;
		}
		ItemStack carried = carried(player, stone);
		if (carried.isEmpty()) return;
		InfinityGauntletItem.put(chest, stones.with(index, StoneOrigin.of(carried)));
		carried.shrink(1);
		sound(player, true);
	}

	private static void sound(ServerPlayer player, boolean in) {
		player.level().playSound(null, player.blockPosition(), in ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.2f, in ? 0.8f : 0.7f);
	}

	/** For a share without the torso. */
	public static void forget(ItemStack share) {
		share.remove(Phase2Items.GAUNTLET_STONES);
	}

	/** Worn out by the blows: the stones are not. */
	public static void broken(LivingEntity wearer, ItemStack chest) {
		if (!SuitParts.holds(chest, Phase3Suits.MARK_85, SuitPart.TORSO) || !(wearer.level() instanceof ServerLevel level)) return;
		GauntletStones stones = InfinityGauntletItem.stones(chest);
		forget(chest);
		for (InfinityStone stone : InfinityStone.values()) {
			if (!stones.has(stone.ordinal())) continue;
			ItemStack bare = stone.bare(stones.universe(stone.ordinal()));
			if (wearer instanceof ServerPlayer player && player.isAlive()) player.getInventory().placeItemBackInInventory(bare, Prediction.SERVER_ONLY);
			else wearer.spawnAtLocation(level, bare);
		}
	}

	// ------------------------------------------------------------------------------------------------ what it takes

	private static boolean serves(ServerPlayer player) {
		ItemStack worn = worn(player);
		return !worn.isEmpty() && InfinityGauntletItem.worn(player) == worn;
	}

	/** @return what is left of the strain of a power for the body */
	public static float absorb(ServerPlayer player, float strain) {
		if (player.isCreative() || !serves(player)) return strain;
		ItemStack chest = worn(player);
		wear(chest, chest.getDamageValue() + Math.max(1, Math.round(strain * WEAR)));
		return strain * LEFT;
	}

	/** @return the health the snap leaves them at most */
	public static float snapped(ServerPlayer player, float bare) {
		if (!serves(player)) return bare;
		if (!player.isCreative()) for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (NanoSuit.wears(player, piece)) wear(worn, Math.round(worn.getMaxDamage() * RUINED));
		}
		return SPARED;
	}

	/** Never whole again by it, and never broken. */
	private static void wear(ItemStack piece, int damage) {
		piece.setDamageValue(Math.max(piece.getDamageValue(), Math.min(piece.getMaxDamage() - 1, damage)));
	}

	// ------------------------------------------------------------------------------------------------ on and off

	/** The stones run down the arm to the hand, or back. */
	private static final class Form extends PlayerAbility {
		Form() {
			super(ID, IronManAbilities.PATH, AbilityCost.free(10));
		}

		@Override
		protected boolean canUse(Player player) {
			return !chest(player).isEmpty();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return make(player, level);
		}
	}

	/** Makes it, or unmakes it. */
	private static boolean make(ServerPlayer player, ServerLevel level) {
		GauntletStones stones = InfinityGauntletItem.stones(chest(player));
		boolean on = worn(player).isEmpty();
		if (on && (stones.isEmpty() || !hasArm(player))) {
			player.sendOverlayMessage(Component.translatable(stones.isEmpty() ? "message.mcu.nano_gauntlet_empty" : "message.mcu.nano_gauntlet_arm"));
			return false;
		}
		player.setAttached(McuAttachments.NANO_GAUNTLET, on);
		if (on) {
			player.setAttached(McuAttachments.ENERGY_BLADE, 0L); // the same forearm
			player.sendOverlayMessage(InfinityStone.values()[stones.selected()].title());
		}
		level.playSound(null, player.blockPosition(), on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7f, 1.8f);
		if (on) level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 0.7f);
		return true;
	}
}
