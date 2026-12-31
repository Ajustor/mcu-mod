package com.mcumod.phases.stark.platform;

import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.Suits;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisBases.Heard;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity.Ready;
import com.mcumod.phases.stark.station.SuitRacks;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What a base answers when somebody wants one of the first suits, which only a platform or a ring puts on. */
public final class PlatformCalls {

	private PlatformCalls() {
	}

	/** The one there if that land is loaded, or null. */
	public static SuitDresser at(ServerLevel level, BlockPos pos) {
		return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SuitDresser machine ? machine : null;
	}

	private static List<SuitDresser> machines(JarvisServerBlockEntity base, List<Device> among) {
		return among.stream().filter(device -> device.kind().dresses() && device.here()).map(device -> at((ServerLevel) base.getLevel(), device.pos())).filter(Objects::nonNull).toList();
	}

	/**
	 * The one they stand on first, then one that can, then the nearest. A suit that is in none of them comes out of a station.
	 *
	 * @param suit  null for any
	 * @param stood only the one they stand on
	 * @return what is answered; null if the base that hears them has it nowhere, or if its suits are not theirs to command
	 */
	public static Line.Said prepare(ServerPlayer player, SuitDefinition suit, boolean stood) {
		if (!(JarvisBases.hearing(player) instanceof Heard heard) || !heard.base().commandsSuits(player)) return null;
		List<SuitDresser> all = machines(heard.base(), heard.base().devices()).stream().filter(machine -> !stood || machine.isInMiddle(player)).toList();
		if (holding(player, all, suit) instanceof SuitDresser there) return told(player, there, suit);
		if (all.isEmpty() || suit == null || !Phase1Suits.FIRST_SIX.contains(suit) || !(SuitRacks.holding(heard.base(), player.getUUID(), suit) instanceof SuitStationBlockEntity station)) return null;
		return fetched(player, heard.base(), station, nearest(player, all));
	}

	/**
	 * The same where it was asked for.
	 *
	 * @param among the machines that were named, or all there are
	 * @param which one of {@link BaseRequest#PLATFORM} and {@link BaseRequest#RING}, or {@link BaseRequest#NONE} for either
	 */
	public static Line.Said prepare(ServerPlayer player, JarvisServerBlockEntity base, SuitDefinition suit, List<Device> among, int which) {
		List<SuitDresser> all = machines(base, among).stream().filter(machine -> which == BaseRequest.NONE || which == BaseRequest.PLATFORM == machine instanceof SuitPlatformBlockEntity).toList();
		if (all.isEmpty()) return Line.SUIT_NO_MACHINE.with();
		if (suit != null && !Phase1Suits.FIRST_SIX.contains(suit)) return Line.SUIT_NOT_THERE.with(Suits.name(suit.id()));
		if (holding(player, all, suit) instanceof SuitDresser there) return told(player, there, suit);
		SuitDresser to = nearest(player, all);
		if (SuitRacks.holding(base, player.getUUID(), suit) instanceof SuitStationBlockEntity station) return fetched(player, base, station, to);
		// It waits somewhere else.
		SuitDresser from = holding(player, machines(base, base.devices()).stream().filter(machine -> !machine.isBusy()).toList(), suit);
		if (from == null) return suit == null ? Line.BASE_NO_SUIT.with() : Line.SUIT_NOWHERE.with(Suits.name(suit.id()));
		SuitDefinition one = suit == null ? from.suit() : suit;
		Ready no = refusal(player, to, from.rack().get(SuitPiece.CHEST.ordinal()), from.count());
		if (no != null) return failed(one, no, to.lacks(from.count()));
		return SuitRacks.move(base, from, to) ? told(player, to, one) : Line.SUIT_NO_PLACE.with(Suits.name(to.suit().id()));
	}

	/** The best of those that have it. */
	private static SuitDresser holding(ServerPlayer player, List<SuitDresser> all, SuitDefinition suit) {
		return all.stream().filter(machine -> suit == null ? !machine.isEmpty() : machine.rack().stream().anyMatch(piece -> Phase1Suits.isOf(piece, suit)))
				.min(Comparator.comparing((SuitDresser machine) -> !machine.isInMiddle(player)).thenComparing(machine -> machine.ready(player, true) != Ready.DRESS).thenComparingDouble(machine -> far(player, machine)))
				.orElse(null);
	}

	private static SuitDresser nearest(ServerPlayer player, List<SuitDresser> all) {
		return all.stream().min(Comparator.comparing((SuitDresser machine) -> !machine.isInMiddle(player)).thenComparing(SuitDresser::isBusy).thenComparingDouble(machine -> far(player, machine))).orElseThrow();
	}

	private static double far(ServerPlayer player, SuitDresser machine) {
		return machine.middle().distanceToSqr(player.position());
	}

	/** Nothing moves before it is sure to be of use. */
	private static Line.Said fetched(ServerPlayer player, JarvisServerBlockEntity base, SuitStationBlockEntity station, SuitDresser to) {
		SuitDefinition suit = station.suit();
		if (!station.isWhole()) return Line.SUIT_PARTIAL.with(Suits.name(suit.id()));
		int pieces = SuitPiece.values().length;
		Ready no = refusal(player, to, station.chest(), pieces);
		if (no != null) return failed(suit, no, to.lacks(pieces));
		return SuitRacks.fetch(base, station, to) ? told(player, to, suit) : Line.SUIT_NO_PLACE.with(Suits.name(to.suit().id()));
	}

	/** Why it is no use bringing them that suit there, or null. */
	private static Ready refusal(ServerPlayer player, SuitDresser to, net.minecraft.world.item.ItemStack chest, int pieces) {
		if (to.isBusy()) return Ready.BUSY;
		if (SuitPlatformBlockEntity.wearsAny(player)) return Ready.WORN;
		if (!SuitPlatformBlockEntity.powers(player, chest)) return Ready.REACTOR;
		return to.lacks(pieces) > 0 ? Ready.LACKS : null;
	}

	private static Line.Said failed(SuitDefinition suit, Ready why, long lacks) {
		return Line.BASE_FAILED.with(Suits.name(suit.id()), why == Ready.LACKS ? Component.translatable("message.mcu.platform.lacks", lacks) : SuitPlatformBlockEntity.why(why));
	}

	private static Line.Said told(ServerPlayer player, SuitDresser machine, SuitDefinition suit) {
		SuitDefinition one = suit == null ? machine.suit() : suit;
		long lacks = machine.lacks(machine.count());
		Ready ready = machine.call(player);
		return switch (ready) {
			case DRESS -> (!machine.isAwaiting() ? Line.SUIT_CLOSES : machine instanceof SuitPlatformBlockEntity ? Line.SUIT_READY : Line.SUIT_READY_RING).with(Suits.name(one.id()));
			// Part of it is on them already, and the rest cannot follow.
			case UNDRESS -> failed(one, lacks > 0 ? Ready.LACKS : Ready.WORN, lacks);
			case LACKS, BUSY, AWAY, REACTOR, EMPTY, WORN -> failed(one, ready, lacks);
		};
	}
}
