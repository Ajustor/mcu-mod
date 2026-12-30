package com.mcumod.phases.stark.station;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.stark.SuitReactor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What the bracelets, the key and JARVIS ask of a pod station: one line in each of them. Without a station none of it does anything. */
public final class PodCalls {

	private PodCalls() {
	}

	/** Why they cannot have the suit put on them, as with the bracelets; or null. */
	static Component refusal(ServerPlayer player, ItemStack chest) {
		if (!HeroPowers.has(player, IronManAbilities.PATH) && !HeroPowers.opens(player, SuitReactor.get(chest))) return Component.translatable("message.mcu.carrier_reactor");
		for (SuitPiece piece : SuitPiece.values()) {
			if (MarkSuitPieceItem.isStationOnly(player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)))) return Component.translatable("message.mcu.carrier_busy");
		}
		return UnderSuit.isFull(player) ? Component.translatable("message.mcu.carrier_layers") : null;
	}

	/** Empty bracelets, with nothing to put in them: they call the pod. @return null when no pod station has a suit */
	public static Boolean call(ServerPlayer player) {
		Stations.Reply reply = Stations.of(player.level()).callPod(player);
		return reply.answer() == Stations.Answer.NONE ? null : (Boolean) tell(player, reply);
	}

	static boolean tell(ServerPlayer player, Stations.Reply reply) {
		player.sendOverlayMessage(reply.message());
		return reply.comes();
	}

	private static List<ItemStack> worn(LivingEntity body) {
		List<ItemStack> worn = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack stack = body.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (stack.getItem() instanceof MarkSuitPieceItem item && item.suit() == PodStationBlockEntity.SUIT) worn.add(stack);
		}
		return worn;
	}

	static boolean wears(Player player, UUID mark) {
		return PodMark.isOnAny(worn(player), mark);
	}

	static boolean isIn(SuitSentry suit, UUID mark) {
		return !suit.isRemoved() && PodMark.isOnAny(worn(suit), mark);
	}

	/** All they wear of it comes off. */
	static List<ItemStack> strip(ServerPlayer player) {
		List<ItemStack> off = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			if (!(player.getItemBySlot(slot).getItem() instanceof MarkSuitPieceItem item) || item.suit() != PodStationBlockEntity.SUIT) continue;
			off.add(player.getItemBySlot(slot).copy());
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		return off;
	}

	/** Their empty bracelets take these, wherever they are. */
	static boolean intoBracelets(ServerPlayer player, List<ItemStack> pieces) {
		ItemStack bracelets = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == PodStationBlockEntity.SUIT && !SuitCarrierItem.isLoaded(s));
		if (bracelets.isEmpty()) return false;
		SuitCarrierItem.setContents(player, bracelets, pieces);
		return true;
	}

	/** The suit they wear goes home by its pod. @return false when it has no ramp in this land: it is taken off as ever */
	public static boolean fetch(ServerPlayer player) {
		ServerLevel level = player.level();
		Stations stations = Stations.of(level);
		KnownStation ramp = stations.ramp(player.getUUID(), worn(player));
		if (ramp == null) return false;
		PodStationBlockEntity station = stations.pod(level, ramp.pos());
		if (station != null && said(player, station.fetch(player))) return true;
		// Out of sight from there: it comes from the sky, and goes back to it.
		List<ItemStack> off = strip(player);
		if (station == null || !station.accept(player.getUUID(), off)) stations.podReturns(player.getUUID(), ramp.pos(), off, player.position(), PodSequence.GONE);
		UnderSuit.update(player);
		SuitCarrier.fold(level, player, PodStationBlockEntity.SUIT, off);
		return true;
	}

	/** The same for one that stands there on its own. */
	public static boolean fetch(ServerLevel level, SuitSentry suit) {
		Stations stations = Stations.of(level);
		KnownStation ramp = suit.owner() == null || suit.isRemoved() || suit.isBusy() || suit.isDeaf() ? null : stations.ramp(suit.owner(), worn(suit));
		if (ramp == null) return false;
		ServerPlayer owner = level.getPlayerByUUID(suit.owner()) instanceof ServerPlayer player ? player : null;
		PodStationBlockEntity station = stations.pod(level, ramp.pos());
		if (station != null && owner != null && said(owner, station.fetch(suit))) return true;
		List<ItemStack> off = suit.takeApart();
		if (station == null || !station.accept(suit.owner(), off)) stations.podReturns(suit.owner(), ramp.pos(), off, suit.position(), PodSequence.GONE);
		if (owner != null) SuitCarrier.takeAway(level, owner, PodStationBlockEntity.SUIT, suit, off);
		return true;
	}

	/** @return false when it cannot be seen from its ramp */
	private static boolean said(ServerPlayer owner, PodStationBlockEntity.Fetch what) {
		if (what == PodStationBlockEntity.Fetch.AWAY) return false;
		owner.sendOverlayMessage(Component.translatable("message.mcu.pod_station." + (what == PodStationBlockEntity.Fetch.COMES ? "fetches" : "on_its_way")));
		return true;
	}
}
