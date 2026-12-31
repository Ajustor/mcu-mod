package com.mcumod.phases.stark.station;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.platform.SuitDresser;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Where the suits of the platforms and rings of a base wait: in its charging stations. Pieces only ever go from one to the other whole, in one go. */
public final class SuitRacks {

	private SuitRacks() {
	}

	/** The base that machine is plugged into, null without any at work. */
	public static JarvisServerBlockEntity base(ServerLevel level, BlockPos machine) {
		return JarvisBases.servers(level).stream().filter(base -> !base.isRemoved() && base.device(machine) != null).findFirst().orElse(null);
	}

	/** The stations of that player there, the nearest to its server first. */
	private static Stream<SuitStationBlockEntity> stations(JarvisServerBlockEntity base, UUID owner) {
		return base.devices().stream().filter(device -> device.kind() == DeviceKind.STATION && device.here()).map(Device::pos)
				.map(pos -> base.getLevel().getBlockEntity(pos) instanceof SuitStationBlockEntity station && !station.isRemoved() && station.owner().equals(owner) ? station : null).filter(Objects::nonNull);
	}

	/** The one that suit waits in, a whole one before the others; null if it is in none. @param suit null for any of the first six */
	public static SuitStationBlockEntity holding(JarvisServerBlockEntity base, UUID owner, SuitDefinition suit) {
		List<SuitStationBlockEntity> all = stations(base, owner).filter(station -> station.suit() != null && Phase1Suits.FIRST_SIX.contains(station.suit()) && (suit == null || station.suit() == suit)).toList();
		return all.stream().filter(SuitStationBlockEntity::isWhole).findFirst().orElse(all.isEmpty() ? null : all.getFirst());
	}

	/** Its own station if that is free, or the first that is and that no suit out there is to come back to; null without any. */
	private static SuitStationBlockEntity room(JarvisServerBlockEntity base, UUID owner, ItemStack chest) {
		ServerLevel level = (ServerLevel) base.getLevel();
		Stations known = Stations.of(level);
		List<SuitStationBlockEntity> free = stations(base, owner).filter(station -> known.takes(level, station.getBlockPos(), owner, null, Set.of(), null)).toList();
		GlobalPos home = SuitCharge.home(chest);
		Set<BlockPos> kept = known.kept(level, owner);
		return free.stream().filter(station -> home != null && home.dimension() == level.dimension() && home.pos().equals(station.getBlockPos())).findFirst()
				.or(() -> free.stream().filter(station -> !kept.contains(station.getBlockPos())).findFirst()).orElse(null);
	}

	/** Sends what a machine holds to a station of whoever it is of. Pieces of several suits stay where they are. @return whether it is empty now */
	public static boolean store(JarvisServerBlockEntity base, SuitDresser machine, UUID owner) {
		if (machine.isEmpty()) return true;
		List<ItemStack> pieces = List.copyOf(machine.rack());
		if (pieces.stream().filter(piece -> !piece.isEmpty()).map(piece -> ((MarkSuitPieceItem) piece.getItem()).suit()).distinct().count() != 1) return false;
		ItemStack chest = pieces.stream().filter(piece -> SuitCharge.home(piece) != null).findFirst().orElse(ItemStack.EMPTY);
		if (!(room(base, owner, chest) instanceof SuitStationBlockEntity station) || !station.accept(owner, pieces)) return false;
		machine.rack(List.of(), null);
		station.lift();
		return true;
	}

	/**
	 * Has the suit of that station come up in a machine. What was there goes back first, into the place that has just been left if there is no other.
	 *
	 * @return false if that one has nowhere to go: nothing has moved then
	 */
	public static boolean fetch(JarvisServerBlockEntity base, SuitStationBlockEntity from, SuitDresser machine) {
		List<ItemStack> pieces = new ArrayList<>(from.takeAll());
		UUID owner = from.owner();
		if (!store(base, machine, machine.keeper() == null ? owner : machine.keeper())) {
			from.accept(owner, pieces);
			return false;
		}
		machine.rack(pieces, owner);
		from.lift();
		return true;
	}

	/** The same from another machine. */
	public static boolean move(JarvisServerBlockEntity base, SuitDresser from, SuitDresser to) {
		List<ItemStack> pieces = List.copyOf(from.rack());
		UUID owner = from.keeper();
		if (to.keeper() == null && owner == null || !store(base, to, to.keeper() == null ? owner : to.keeper())) if (!to.isEmpty()) return false;
		from.rack(List.of(), null);
		to.rack(pieces, owner);
		return true;
	}
}
