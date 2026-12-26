package com.mcumod.phases.phase2.ability;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.Comparator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * One key for the suits that need no gantry: takes off the one being worn (Mark 42 flies apart, Mark 43 stays as a
 * sentry, the Hulkbuster stays open, Mark V and VII go back to their carrier, and so does the Hulkbuster when crouching), otherwise calls one: the carrier in hand, Mark 42 pieces from the
 * inventory, armour stands or its own walk, the Mark 43 sentry, any other carrier ({@link SuitCarrierItem}).
 */
public final class SuitCall extends PlayerAbility {

	public static final AbilityId ID = AbilityId.mcu("suit_call");

	/** Asked for in words rather than with the key: that suit, or whichever comes if null; or off with the one being worn. */
	private record Wish(SuitDefinition suit, boolean off) {
	}

	/** Only while {@link #ask} runs, on the server thread. */
	private static Wish wish;

	/**
	 * The same as the key, with the same rules, cost and delay, but only one way: {@code off} never puts one on, and the other
	 * way round.
	 */
	public static CastResult ask(ServerPlayer player, SuitDefinition suit, boolean off) {
		wish = new Wish(suit, off);
		try {
			return McuCore.PIPELINE.cast(ID, new AbilityContext(new ServerPlayerCaster(player), ActionSlot.SLOT_5, AbilitySource.INNATE, 1));
		} finally {
			wish = null;
		}
	}

	public SuitCall() {
		super(ID, IronManAbilities.PATH, new AbilityCost(ResourceType.ARC_ENERGY, 60f, 0f, 60));
	}

	@Override
	protected boolean canUse(Player player) {
		return HeroPowers.has(player, IronManAbilities.PATH);
	}

	private static boolean isPiece(ItemStack stack, SuitDefinition suit, SuitPiece piece) {
		return stack.getItem() instanceof MarkSuitPieceItem item && item.suit() == suit && item.piece() == piece;
	}

	/** Any piece of it. */
	public static boolean wears(Player player, SuitDefinition suit) {
		for (SuitPiece piece : SuitPiece.values()) {
			if (isPiece(player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)), suit, piece)) return true;
		}
		return false;
	}

	/** The suit being worn, if it is one that opens for its wearer. */
	private static SuitDefinition walkIn(Player player) {
		return player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem worn && worn.equipMode() == SuitEquipMode.WALK_IN ? worn.suit() : null;
	}

	/** One does not open a suit in mid-air. */
	static boolean canStepOut(ServerPlayer player) {
		if (player.onGround() || player.isInWater()) return true;
		player.sendOverlayMessage(Component.translatable("message.mcu.land_first"));
		return false;
	}

	@Override
	protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
		boolean off = wish != null && wish.off;
		if (off && wears(player, Phase2Suits.MARK_42)) {
			if (!ModularSuit.coming(player).isEmpty()) return false;
			ModularSuit.sendAllOff(player);
			return true;
		}
		if (off && wears(player, Phase3Suits.MARK_50) && NanoSuit.isMissing(player)) {
			for (SuitPart part : NanoSuit.worn(player)) NanoSuit.toggle(player, part.ordinal());
			return true;
		}
		if (wish != null && wish.suit != null && !off) return named(player, level, wish.suit);
		if (Hulkbuster.wearsAll(player, Phase2Suits.HULKBUSTER) && !player.isShiftKeyDown() && !MirrorDimension.isMirror(level)) {
			if (SuitCarrier.isDelivering(player) || !canStepOut(player)) return false;
			SuitSentry.stepOut(level, player);
			player.sendOverlayMessage(Component.translatable("message.mcu.hulkbuster_waits"));
			return true;
		}
		for (SuitDefinition suit : new SuitDefinition[]{Phase1Suits.MARK_V, Phase1Suits.MARK_VII, Phase2Suits.HULKBUSTER, Phase3Suits.MARK_50}) {
			if (!wears(player, suit)) continue;
			if (suit == Phase3Suits.MARK_50 && NanoSuit.isMissing(player)) {
				ItemStack rest = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && SuitCarrierItem.isLoaded(s));
				if (!rest.isEmpty()) return SuitCarrierItem.toggle(player, rest); // the rest of it first
			}
			ItemStack carrier = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && !SuitCarrierItem.isLoaded(s));
			if (!carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
			player.sendOverlayMessage(Component.translatable("message.mcu.no_carrier"));
			return false;
		}
		if (wears(player, Phase2Suits.MARK_42)) {
			if (ModularSuit.callAll(player)) return true; // the rest of it first
			if (!ModularSuit.coming(player).isEmpty()) return false;
			ModularSuit.sendAllOff(player);
			return true;
		}
		SuitDefinition standing = walkIn(player);
		if (standing == Phase2Suits.MARK_43 && !off) {
			// Loaded, it sends the Hulkbuster; empty, it takes back the one left standing.
			boolean waiting = SuitSentry.hulkbusterOf(player) != null;
			ItemStack beacon = player.isShiftKeyDown() ? SuitCarrierItem.find(player, s -> s.is(Phase2Items.VERONICA_BEACON) && SuitCarrierItem.isLoaded(s) != waiting) : player.getMainHandItem();
			if (beacon.is(Phase2Items.VERONICA_BEACON) && SuitCarrierItem.isLoaded(beacon) != waiting) return SuitCarrierItem.toggle(player, beacon);
		}
		if (standing != null) {
			if (MirrorDimension.isMirror(level)) return false; // the suit would be left behind
			if (!canStepOut(player)) return false;
			SuitSentry.stepOut(level, player);
			return true;
		}
		if (off) return false;
		ItemStack carrier = SuitCarrierItem.find(player, s -> SuitCarrierItem.isLoaded(s) && !s.is(Phase2Items.VERONICA_BEACON));
		if (carrier == player.getMainHandItem() && !carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
		if (ModularSuit.callAll(player)) return true;
		SuitSentry sentry = level.getEntitiesOfClass(SuitSentry.class, player.getBoundingBox().inflate(ModularSuit.RANGE), s -> s.belongsTo(player) && !s.isHulkbuster())
				.stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
		if (sentry != null) {
			if (sentry.isBusy()) return false;
			if (sentry.isRemote()) sentry.flyBack(level, player);
			else sentry.summon();
			return true;
		}
		if (!carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
		// Just made: it takes in the pieces one has with them.
		ItemStack empty = SuitCarrierItem.find(player, s -> !SuitCarrierItem.isLoaded(s) && player.getInventory().contains(
				piece -> piece.getItem() instanceof MarkSuitPieceItem item && item.suit() == ((SuitCarrierItem) s.getItem()).suit()));
		if (!empty.isEmpty()) return SuitCarrierItem.toggle(player, empty);
		player.sendOverlayMessage(Component.translatable("message.mcu.no_suit"));
		return false;
	}

	/** That suit and no other, wherever it answers from. */
	private static boolean named(ServerPlayer player, ServerLevel level, SuitDefinition suit) {
		ItemStack carrier = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && SuitCarrierItem.isLoaded(s));
		if (!carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
		if (suit == Phase2Suits.MARK_42 && ModularSuit.callAll(player)) return true;
		SuitSentry sentry = standing(player, level, suit);
		if (sentry == null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.no_suit"));
			return false;
		}
		if (sentry.isBusy()) return false;
		if (sentry.isRemote()) sentry.flyBack(level, player);
		else sentry.summon();
		return true;
	}

	/** The nearest one of that suit standing guard within call, or null. */
	private static SuitSentry standing(ServerPlayer player, ServerLevel level, SuitDefinition suit) {
		return level.getEntitiesOfClass(SuitSentry.class, player.getBoundingBox().inflate(ModularSuit.RANGE), s -> s.belongsTo(player) && !s.isHulkbuster()
				&& s.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem worn && worn.suit() == suit).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
	}

	/** Whether that suit would answer from where it is: its carrier on oneself, its pieces, or itself on guard. */
	public static boolean answers(ServerPlayer player, SuitDefinition suit) {
		return !SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && SuitCarrierItem.isLoaded(s)).isEmpty()
				|| suit == Phase2Suits.MARK_42 && !ModularSuit.near(player).isEmpty() || standing(player, player.level(), suit) != null;
	}
}
