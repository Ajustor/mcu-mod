package com.mcumod.phases.phase2.ability;

import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mcumod.phases.stark.ward.Lent;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The suits that come apart, the Mark 42: every part flies to its owner, or off them, on its own. The questions can be asked on both sides. */
public final class ModularSuit {

	/** Up to here a part goes straight to its owner or back, in full view. */
	public static final double RANGE = 48;
	private static final float COST = 8f;

	private ModularSuit() {
	}

	/** The suits that come apart. */
	private static List<SuitDefinition> all() {
		return BuiltInRegistries.ITEM.stream().filter(item -> item instanceof MarkSuitPieceItem piece && piece.suit().travelsInPieces()).map(item -> ((MarkSuitPieceItem) item).suit()).distinct().toList();
	}

	private static boolean isPart(ItemStack stack, SuitPart part) {
		return stack.getItem() instanceof MarkSuitPieceItem item && item.suit().travelsInPieces() && SuitParts.of(stack).contains(part);
	}

	/** The one a player has something of on, or null. */
	public static SuitDefinition of(Player player) {
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			if (player.getItemBySlot(slot).getItem() instanceof MarkSuitPieceItem worn && worn.suit().travelsInPieces()) return worn.suit();
		}
		return null;
	}

	/** The one with a part on that player or around, or null. */
	static SuitDefinition around(ServerPlayer player) {
		for (SuitDefinition suit : all()) {
			if (player.getInventory().contains(stack -> stack.getItem() instanceof MarkSuitPieceItem item && item.suit() == suit) || sentry(player, suit) != null
					|| SuitStationBlockEntity.around(player, RANGE).stream().anyMatch(station -> station.suit() == suit)) return suit;
		}
		return null;
	}

	public static Set<SuitPart> worn(Player player) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPart part : SuitPart.values()) if (isPart(player.getItemBySlot(slot(part)), part)) parts.add(part);
		return parts;
	}

	/** On their way to that player, from however far. */
	public static Set<SuitPart> coming(Player player) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (FlyingSuitPiece flying : player.level().getEntitiesOfClass(FlyingSuitPiece.class, player.getBoundingBox().inflate(RANGE * 2),
				f -> f.wearerId() == player.getId())) {
			for (SuitPart part : SuitParts.of(flying.getItem())) if (isPart(flying.getItem(), part)) parts.add(part);
		}
		parts.addAll(SuitPart.of(player.getAttachedOrElse(McuAttachments.PARTS_AFAR, 0) >> SuitPart.values().length));
		return parts;
	}

	/** Parts that would answer: in the inventory or in a station, for a slot no other suit holds. */
	public static Set<SuitPart> near(Player player) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		List<SuitStationBlockEntity> stations = SuitStationBlockEntity.around(player, RANGE);
		Set<SuitPart> afar = SuitPart.of(player.getAttachedOrElse(McuAttachments.PARTS_AFAR, 0));
		for (SuitPart part : SuitPart.values()) {
			if (!isTaken(player, null, part) && (afar.contains(part) || player.getInventory().getNonEquipmentItems().stream().anyMatch(stack -> isPart(stack, part))
					|| stations.stream().anyMatch(station -> isPart(station.piece(part.piece()), part)))) parts.add(part);
		}
		return parts;
	}

	private static EquipmentSlot slot(SuitPart part) {
		return ArmorGantryBlockEntity.slotOf(part.piece());
	}

	/** Another suit is there: bolted on, or waiting to go back whole to its case, its pod or its post. @param suit null for any that comes apart */
	public static boolean isTaken(Player player, SuitDefinition suit, SuitPart part) {
		return player.getItemBySlot(slot(part)).getItem() instanceof MarkSuitPieceItem worn && (suit == null ? !worn.suit().travelsInPieces() : worn.suit() != suit) && worn.equipMode() != SuitEquipMode.MANUAL;
	}

	private static ItemStack stored(Player player, SuitDefinition suit, SuitPart part) {
		return player.getInventory().getNonEquipmentItems().stream().filter(s -> SuitParts.holds(s, suit, part)).findFirst().orElse(ItemStack.EMPTY);
	}

	/** The stack that has that part, worn or in the inventory; empty without any. */
	public static ItemStack carried(Player player, SuitDefinition suit, SuitPart part) {
		ItemStack worn = player.getItemBySlot(slot(part));
		return SuitParts.holds(worn, suit, part) ? worn : stored(player, suit, part);
	}

	/** On an armour stand, which holds a suit but does not send it: it takes a station. */
	static boolean isOnStand(Player player) {
		return !player.level().getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(RANGE),
				s -> Stream.of(SuitPart.values()).anyMatch(part -> isPart(s.getItemBySlot(slot(part)), part))).isEmpty();
	}

	/** Standing guard around. */
	private static SuitSentry sentry(ServerPlayer player, SuitDefinition suit) {
		return player.level().getEntitiesOfClass(SuitSentry.class, player.getBoundingBox().inflate(RANGE), s -> s.belongsTo(player) && s.suit() == suit && !s.isBusy() && !s.isDark()).stream().findFirst().orElse(null);
	}

	/**
	 * Calls parts from wherever they are: out of the inventory, off the suit that stands guard, back from the air, and out of any station.
	 *
	 * @param parts of which those that are on, or on their way, are left alone
	 * @param go    false to only know
	 */
	public static Stations.Reply call(ServerPlayer player, SuitDefinition suit, Set<SuitPart> parts, boolean go) {
		ServerLevel level = player.level();
		Set<SuitPart> left = EnumSet.noneOf(SuitPart.class);
		left.addAll(parts);
		left.removeIf(part -> SuitParts.holds(player.getItemBySlot(slot(part)), suit, part));
		boolean coming = left.removeIf(part -> !level.getEntities(Phase2Entities.FLYING_SUIT_PIECE, f -> f.isComingTo(player) && SuitParts.holds(f.getItem(), suit, part)).isEmpty());
		boolean taken = left.removeIf(part -> isTaken(player, suit, part)), here = false;
		int wait = 0;
		for (SuitPart part : List.copyOf(left)) {
			ItemStack stack = stored(player, suit, part);
			if (stack.isEmpty()) continue;
			left.remove(part);
			here = true;
			if (!go) continue;
			ItemStack taking = SuitParts.take(stack, part);
			Vec3 push = part.out(player.yBodyRot, true).add(Vec3.directionFromRotation(0f, player.yBodyRot + 180)).scale(1.6).add(0, 0.5, 0);
			if (!FlyingSuitPiece.unpack(level, player, taking, push, wait)) player.getInventory().placeItemBackInInventory(taking, Prediction.SERVER_ONLY);
			wait += 3;
		}
		SuitSentry sentry = sentry(player, suit);
		if (sentry != null && !Collections.disjoint(sentry.parts(), left)) {
			left.removeAll(sentry.parts());
			here = true;
			if (go) sentry.flyBack(level, player);
		}
		Stations.Reply afar = Stations.of(level).gather(player, suit, left, go);
		if (afar.answer() != Stations.Answer.NONE && !here) return afar;
		Stations.Answer answer = here ? afar.comes() || left.isEmpty() || afar.answer() == Stations.Answer.NONE || afar.answer() == Stations.Answer.ON_ITS_WAY ? Stations.Answer.HERE : Stations.Answer.PARTLY
				: coming ? Stations.Answer.ON_ITS_WAY : taken ? Stations.Answer.TAKEN : Stations.Answer.NONE;
		return new Stations.Reply(answer, suit.id(), afar.percent(), afar.needed());
	}

	/** Off it goes: to the station that has the rest of the suit or that it comes from, or else into the inventory. */
	private static void sendOff(ServerPlayer player, SuitPart part, int wait) {
		SuitDefinition suit = ((MarkSuitPieceItem) player.getItemBySlot(slot(part)).getItem()).suit();
		Stations stations = Stations.of(player.level());
		BlockPos station = stations.backTo(player, suit, part);
		ItemStack left = player.getItemBySlot(slot(part)).copy();
		ItemStack taken = SuitParts.take(left, part);
		player.setItemSlot(slot(part), left);
		float yaw = part.turned(player);
		Vec3 from = part.place(player), push = part.from(player.yBodyRot).scale(1.3).add(0, 0.4, 0);
		wait += PlateSequence.LEAVES; // it opens first
		if (station != null) stations.sendBack(player.level(), player.getUUID(), suit, taken, part, from, yaw, push, station, wait);
		else if (FlyingSuitPiece.launch(player.level(), player, taken, from, yaw, push, wait, false, null) == null) player.getInventory().placeItemBackInInventory(taken, Prediction.SERVER_ONLY);
	}

	static void sendAllOff(ServerPlayer player) {
		int wait = 1;
		for (SuitPart part : worn(player)) {
			sendOff(player, part, wait);
			wait += 3;
		}
	}

	/** One part was picked on the panel: the server trusts nothing but the wish. */
	public static void toggle(ServerPlayer player, int index) {
		if (index < 0 || index >= SuitPart.values().length || !player.isAlive() || player.isSpectator()) return;
		if (!HeroPowers.has(player, IronManAbilities.PATH) || HeroPowers.rank(player, SuitCall.ID.path()) == 0 || Lent.wears(player)) return;
		SuitPart part = SuitPart.values()[index];
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		float cost = COST / ArcReactor.worth(player); // before the torso leaves with its reactor
		if (!pool.canAfford(ResourceType.ARC_ENERGY, cost)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.cast.not_enough_resource"));
			return;
		}
		if (worn(player).contains(part)) {
			sendOff(player, part, 1);
		} else {
			Stations.Reply reply = one(player, part);
			if (reply == null || !reply.comes()) {
				if (reply == null) player.sendOverlayMessage(Component.translatable("message.mcu.no_part", SuitParts.name(part)));
				else if (reply.answer() != Stations.Answer.ON_ITS_WAY) player.sendOverlayMessage(reply.message());
				return;
			}
		}
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.ARC_ENERGY, -cost));
	}

	/** Calls that part of whichever suit has one, the one that is on first. @return null if none has */
	private static Stations.Reply one(ServerPlayer player, SuitPart part) {
		Stations.Reply best = null;
		List<SuitDefinition> suits = of(player) instanceof SuitDefinition on ? List.of(on) : all();
		for (SuitDefinition suit : suits) {
			Stations.Reply reply = call(player, suit, Set.of(part), true);
			if (reply.comes()) return reply;
			if (reply.answer() != Stations.Answer.NONE && reply.answer() != Stations.Answer.TAKEN) best = reply;
		}
		return best;
	}
}
