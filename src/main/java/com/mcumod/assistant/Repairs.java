package com.mcumod.assistant;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.RepairRules;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mcumod.phases.stark.ward.SuitOrders;
import com.mcumod.phases.stark.ward.Wards;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * "Repair the Mark 43", "repair my suits". A station repairs the suit in it without being asked: what is left to do is to say how that goes or
 * what it lacks, and to call back a suit that is out. Never one that somebody is in, and one with an order only when it is named.
 */
final class Repairs {

	/** Lines in one answer. */
	private static final int MOST = 4;

	private Repairs() {
	}

	/** @param id empty for all of them */
	static List<Line.Said> answer(ServerPlayer player, String id) {
		SuitDefinition wanted = id.isEmpty() ? null : Suits.byId(id);
		if (wanted == null && !id.isEmpty()) return List.of(Line.SUIT_UNKNOWN.with(Suits.name(id)));
		if (wanted != null && !SuitStationBlockEntity.holds(wanted)) return List.of(Line.ORDER_ALONE.with(Suits.name(id)));
		ServerLevel level = player.level();
		List<Line.Said> said = new ArrayList<>();
		boolean there = false;
		Stations stations = Stations.of(level);
		for (KnownStation station : stations.of(player.getUUID())) {
			if (station.isEmpty() || wanted != null && !station.suit().equals(id) || stations.isAsked(station.pos())) continue;
			there = true;
			parked(level, station, said);
		}
		for (SuitSentry suit : level.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.belongsTo(player) && s.suit() != null && s.suit().isAutonomous())) {
			if (wanted != null && suit.suit() != wanted) continue;
			there = true;
			if (!isWorn(suit) || wanted == null && suit.task().isOrdered()) continue;
			SuitOrders.Reply reply = SuitOrders.home(suit);
			said.add(reply.isDone() ? Line.REPAIR_HOME.with(Suits.name(suit.suit().id())) : Orders.whyNot(reply, player, id));
		}
		if (!said.isEmpty()) return said.subList(0, Math.min(MOST, said.size()));
		if (wanted == null) return List.of(Line.REPAIR_NOTHING.with());
		return List.of(there ? Line.REPAIR_WHOLE.with(Suits.name(id)) : elsewhere(player, wanted));
	}

	private static void parked(ServerLevel level, KnownStation known, List<Line.Said> said) {
		Component name = Suits.name(known.suit());
		if (!CableNetworks.isThere(level, known.pos()) || !level.shouldTickBlocksAt(known.pos()) || !(level.getBlockEntity(known.pos()) instanceof SuitStationBlockEntity station)) {
			if (known.state() < 100) said.add(Line.REPAIR_FAR.with(name)); // nothing goes on there, and nothing is loaded for it
			return;
		}
		switch (station.repairs(level)) {
			case NOTHING -> {
				if (station.chest().isDamaged()) said.add(Line.SUIT_PARTIAL.with(name)); // some of its chestplate is elsewhere
			}
			case REPAIRING -> said.add(Line.REPAIR_ON.with(name, station.state()));
			case NO_METAL -> {
				said.add(Line.REPAIR_METAL.with(name, station.repairMetal(level)));
				if (!station.hasCurrent(level)) said.add(Line.REPAIR_CURRENT.with(name));
			}
			case NO_CURRENT -> said.add(Line.REPAIR_CURRENT.with(name));
			case CHARGES -> said.add(Line.REPAIR_CHARGES.with(name, Math.round(100 * RepairRules.CHARGE_FIRST)));
		}
	}

	private static boolean isWorn(SuitSentry suit) {
		for (SuitPiece piece : SuitPiece.values()) if (suit.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).isDamaged()) return true;
		return false;
	}

	/** Neither in a station nor standing anywhere. */
	private static Line.Said elsewhere(ServerPlayer player, SuitDefinition wanted) {
		Component name = Suits.name(wanted.id());
		if (Suits.worn(player) == wanted) return Line.SUIT_FIRST.with(name);
		for (ServerPlayer ward : Wards.of(player.level().getServer(), player.getUUID())) {
			if (Wards.of(ward).suit().equals(wanted.id())) return Line.ORDER_WORN.with(name, ward.getDisplayName());
		}
		SuitOrders.Reply reply = SuitOrders.home(player.level(), player.getUUID(), player.position(), wanted);
		return switch (reply.answer()) {
			case DONE -> Line.REPAIR_HOME.with(name);
			case ALREADY -> Line.ORDER_BUSY.with(name); // up there, on its way
			default -> Orders.whyNot(reply, player, wanted.id());
		};
	}
}
