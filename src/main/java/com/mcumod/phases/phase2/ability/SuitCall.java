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
import com.mcumod.core.network.McuNetworking;
import com.mcumod.core.suit.SuitDefinition;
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
import com.mcumod.phases.stark.station.PodCalls;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.ward.Lent;
import com.mcumod.phases.stark.ward.Wards;
import java.util.Comparator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * One key for the suits that need no gantry: takes off the one being worn (Mark 42 flies apart, Mark 43 stays as a
 * sentry, the Hulkbuster stays open, Mark V and VII go back to their carrier, and so does the Hulkbuster when crouching; the Mark VII stays as a
 * sentry when crouching, or without its bracelets), otherwise calls one: the carrier in hand, Mark 42 pieces from the
 * inventory, a station nearby or its own walk, the Mark 43 sentry, any other carrier ({@link SuitCarrierItem}), then whatever waits in a station of
 * its owner anywhere in the same dimension ({@link Stations}).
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

	/** One picked it there: the same as {@link #ask}, and one is told why if it does not come. */
	static void fromWheel(ServerPlayer player, SuitDefinition suit) {
		McuNetworking.explain(player, ask(player, suit, false));
	}

	public SuitCall() {
		super(ID, IronManAbilities.PATH, new AbilityCost(ResourceType.ARC_ENERGY, 60f, 0f, 60));
	}

	@Override
	protected boolean canUse(Player player) {
		return HeroPowers.has(player, IronManAbilities.PATH) || Lent.wears(player);
	}

	/** Leaving a suit one was lent costs nothing: one always can. */
	@Override
	protected float expense(Player player) {
		return Lent.wears(player) ? 0 : super.expense(player);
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
		return player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem worn && worn.suit().isAutonomous() && !worn.suit().travelsInPieces() ? worn.suit() : null;
	}

	/** One does not open a suit in mid-air. */
	static boolean canStepOut(ServerPlayer player) {
		if (player.onGround() || player.isInWater()) return true;
		player.sendOverlayMessage(Component.translatable("message.mcu.land_first"));
		return false;
	}

	@Override
	protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
		if (Lent.wears(player)) return Wards.leave(player);
		if (SuitCarrier.isPlaying(player)) return false; // the suitcase is busy with that body
		boolean off = wish != null && wish.off;
		SuitDefinition apart = ModularSuit.of(player);
		if (off && apart != null) {
			if (!ModularSuit.coming(player).isEmpty()) return false;
			ModularSuit.sendAllOff(player);
			return true;
		}
		if (off && NanoSuit.isMissing(player)) {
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
		for (SuitDefinition suit : new SuitDefinition[]{Phase1Suits.MARK_V, Phase1Suits.MARK_VII, Phase2Suits.HULKBUSTER, Phase3Suits.MARK_50, Phase3Suits.MARK_85}) {
			if (!wears(player, suit)) continue;
			if (suit == Phase1Suits.MARK_VII && !player.isShiftKeyDown() && PodCalls.fetch(player)) return true; // to its ramp, bracelets or not
			if (NanoSuit.isNano(suit) && NanoSuit.isMissing(player)) {
				ItemStack rest = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && SuitCarrierItem.isLoaded(s));
				if (!rest.isEmpty()) return SuitCarrierItem.toggle(player, rest); // the rest of it first
			}
			ItemStack carrier = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && !SuitCarrierItem.isLoaded(s));
			if (suit == walkIn(player) && (carrier.isEmpty() || player.isShiftKeyDown())) break; // it can do without
			if (!carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
			player.sendOverlayMessage(Component.translatable("message.mcu.no_carrier"));
			return false;
		}
		if (apart != null && HeroPowers.isGiven(player)) { // they have no call to bring its parts back with
			if (MirrorDimension.isMirror(level) || !canStepOut(player)) return false;
			SuitSentry.stepOut(level, player);
			return true;
		}
		if (apart != null) {
			Stations.Reply rest = ModularSuit.call(player, apart, SuitPart.ALL, true);
			if (rest.comes()) return tell(player, rest); // the rest of it first
			if (rest.answer() == Stations.Answer.ON_ITS_WAY || !ModularSuit.coming(player).isEmpty()) return false;
			if (rest.answer() == Stations.Answer.NO_CHARGE || rest.answer() == Stations.Answer.NO_TORSO) tell(player, rest); // why what is on goes, and nothing comes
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
		if (wish == null && SuitChoice.of(player).definition() instanceof SuitDefinition chosen) {
			Stations.Reply reply = answers(player, chosen);
			if (reply.comes()) return named(player, level, chosen);
			if (!SuitChoice.of(player).orFirst()) {
				player.sendOverlayMessage(reply.answer() == Stations.Answer.NONE ? SuitChoice.absent(chosen) : reply.message());
				return false;
			}
		}
		ItemStack carrier = SuitCarrierItem.find(player, s -> SuitCarrierItem.isLoaded(s) && !s.is(Phase2Items.VERONICA_BEACON));
		if (carrier == player.getMainHandItem() && !carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
		SuitDefinition around = ModularSuit.around(player);
		if (around != null) {
			Stations.Reply reply = ModularSuit.call(player, around, SuitPart.ALL, true);
			if (reply.comes()) return tell(player, reply);
		}
		SuitSentry sentry = standing(player, level, null);
		if (sentry != null) {
			return come(player, sentry);
		}
		if (!carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
		Stations.Reply reply = Stations.of(level).call(player, null);
		if (reply.answer() != Stations.Answer.NONE) return tell(player, reply);
		// Just made: it takes in the pieces one has with them.
		ItemStack empty = SuitCarrierItem.find(player, s -> !SuitCarrierItem.isLoaded(s) && player.getInventory().contains(
				piece -> piece.getItem() instanceof MarkSuitPieceItem item && item.suit() == ((SuitCarrierItem) s.getItem()).suit()));
		if (!empty.isEmpty()) return SuitCarrierItem.toggle(player, empty);
		player.sendOverlayMessage(Component.translatable(ModularSuit.isOnStand(player) ? "message.mcu.suit_station.on_stand" : "message.mcu.no_suit"));
		return false;
	}

	/** @return whether it comes */
	private static boolean tell(ServerPlayer player, Stations.Reply reply) {
		if (reply.answer() != Stations.Answer.HERE) player.sendOverlayMessage(reply.message());
		return reply.comes();
	}

	/** That suit and no other, wherever it answers from. */
	private static boolean named(ServerPlayer player, ServerLevel level, SuitDefinition suit) {
		ItemStack carrier = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && SuitCarrierItem.isLoaded(s));
		if (!carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
		SuitSentry sentry = suit.travelsInPieces() ? null : standing(player, level, suit);
		if (sentry == null) {
			Stations.Reply reply = Stations.of(level).call(player, suit);
			if (reply.answer() != Stations.Answer.NONE || !suit.travelsInPieces() || !ModularSuit.isOnStand(player)) return tell(player, reply);
			player.sendOverlayMessage(Component.translatable("message.mcu.suit_station.on_stand"));
			return false;
		}
		return come(player, sentry);
	}

	/** On foot or through the air, in parts if it is one of those. */
	private static boolean come(ServerPlayer player, SuitSentry sentry) {
		if (sentry.isBusy()) return false;
		if (sentry.isDark()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.suit_alone.dark", sentry.getTypeName()));
			return false;
		}
		if (sentry.isRemote()) sentry.flyBack(player.level(), player);
		else sentry.come(player);
		return true;
	}

	/** The nearest one of that suit, or of any if null, on its own within call: one without power only if there is no other. Null if there is none. */
	private static SuitSentry standing(ServerPlayer player, ServerLevel level, SuitDefinition suit) {
		return level.getEntitiesOfClass(SuitSentry.class, player.getBoundingBox().inflate(ModularSuit.RANGE), s -> s.belongsTo(player) && !s.isHulkbuster()
				&& (suit == null || s.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem worn && worn.suit() == suit)).stream().min(Comparator.comparing(SuitSentry::isDark).thenComparingDouble(player::distanceToSqr)).orElse(null);
	}

	/**
	 * Whether that suit would answer from where it is, and if not why: its carrier on oneself, its pieces, itself on guard, or a station.
	 *
	 * @param suit null for any of them
	 */
	public static Stations.Reply answers(ServerPlayer player, SuitDefinition suit) {
		SuitSentry standing = suit != null && suit.travelsInPieces() ? null : standing(player, player.level(), suit);
		boolean here = !SuitCarrierItem.find(player, s -> (suit == null || ((SuitCarrierItem) s.getItem()).suit() == suit) && SuitCarrierItem.isLoaded(s)).isEmpty()
				|| standing != null && !standing.isDark();
		if (!here && suit == null && ModularSuit.around(player) instanceof SuitDefinition around) {
			Stations.Reply reply = ModularSuit.call(player, around, SuitPart.ALL, false);
			if (reply.comes()) return reply;
		}
		if (here) return new Stations.Reply(Stations.Answer.HERE, suit == null ? "" : suit.id(), 0, 0);
		Stations.Reply afar = Stations.of(player.level()).ask(player, suit);
		return standing == null || afar.answer() != Stations.Answer.NONE ? afar : new Stations.Reply(Stations.Answer.NO_CHARGE, standing.suit().id(), 0, 1);
	}

	/** Its pieces are on an armour stand around, and nowhere better. */
	public static boolean isOnStand(ServerPlayer player, SuitDefinition suit) {
		return (suit == null || suit.travelsInPieces()) && ModularSuit.isOnStand(player);
	}
}
