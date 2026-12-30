package com.mcumod.phases.stark.station;

import com.mcumod.assistant.Line;
import com.mcumod.assistant.ReplyPayload;
import com.mcumod.assistant.Suits;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.station.RepairRules.State;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.ticks.ContainerSingleItem;

/**
 * Repairs the pieces that hang in a station, one after the other and one point of wear at a time, with ingots out of whatever stands against it.
 * An ingot only leaves its chest once there is the current to use some of it, and what is left of it stays here for the next time.
 *
 * <p>It only ever touches the pieces of the station: whatever a suit does for itself on somebody, nanites or the core of Ultron, is never done twice.
 */
final class StationRepair {

	private static final Codec<Map<Item, Integer>> REST = Codec.unboundedMap(BuiltInRegistries.ITEM.byNameCodec(), Codec.INT);
	/** How far its owner still sees what the station has to say, in blocks. */
	private static final double NEAR = 32;

	private final SuitStationBlockEntity station;
	/** What is left of the last ingot of each metal, out of {@link RepairRules#INGOT}. */
	private final Map<Item, Integer> rest = new HashMap<>();
	/** FE that went in and did not make a whole point yet. */
	private long banked;
	/** The piece it is at, until that is done; -1 for none. */
	private int piece = -1;
	private State state = State.NOTHING;
	/** There is an ingot in reach, when that was last looked at. */
	private boolean stocked;
	private long nextLook;
	/** This suit had some of it done since it came. */
	private boolean begun;
	/** What its owner has been told about this suit, a bit for each {@link State}. */
	private int told;

	StationRepair(SuitStationBlockEntity station) {
		this.station = station;
	}

	// ------------------------------------------------------------------------------------------------ queries

	State state() {
		return state;
	}

	/** The piece it is working on, by number, or -1. */
	int working() {
		return state == State.REPAIRING ? piece : -1;
	}

	/** What that suit is repaired with. */
	Component metal(ServerLevel level) {
		return piece < 0 ? Component.empty() : RepairMetal.of(level, current()).name();
	}

	/** An arm is elsewhere, with wear of its own that this one would take back: a chestplate is only repaired once it has them all. */
	private static boolean isWorn(ItemStack stack) {
		return stack.isDamaged() && !SuitParts.isShare(stack);
	}

	private ItemStack current() {
		return station.piece(SuitPiece.values()[piece]);
	}

	private void choose() {
		if (piece >= 0 && isWorn(current())) return;
		piece = -1;
		nextLook = 0;
		double worst = 0;
		for (SuitPiece each : SuitPiece.values()) {
			ItemStack stack = station.piece(each);
			double wear = isWorn(stack) ? stack.getDamageValue() / (double) stack.getMaxDamage() : 0;
			if (wear <= worst) continue;
			worst = wear;
			piece = each.ordinal();
		}
	}

	// ------------------------------------------------------------------------------------------------ working

	/**
	 * Sees what can be done now.
	 *
	 * @param current there is some, or was a moment ago
	 * @param low     the battery comes first
	 * @return the FE it would use at most, 0 when it cannot go on
	 */
	long wants(ServerLevel level, boolean current, boolean low) {
		if (station.isEmpty() || Stations.of(level).isAsked(station.getBlockPos())) piece = -1; // about to leave: it is as good as gone
		else choose();
		state = RepairRules.state(piece >= 0, piece >= 0 && hasMetal(level), current, low);
		if (state == State.NOTHING) {
			begun = false;
			told = 0;
		}
		if (state != State.REPAIRING) return 0;
		ItemStack worn = current();
		return Math.max(0, worn.getDamageValue() * RepairRules.current(worn.getMaxDamage()) - banked);
	}

	/** The same at once, for somebody who has just asked. */
	State look(ServerLevel level, boolean current, boolean low) {
		nextLook = 0;
		wants(level, current, low);
		return state;
	}

	private boolean hasMetal(ServerLevel level) {
		RepairMetal metal = RepairMetal.of(level, current());
		if (rest(metal, need(metal, current())) != null) return true;
		if (level.getGameTime() >= nextLook) {
			nextLook = level.getGameTime() + RepairRules.LOOK;
			boolean before = stocked;
			stocked = fetch(level, metal, false);
			if (stocked && !before) told &= ~bit(State.NO_METAL); // somebody brought some: worth a word when that is gone too
		}
		return stocked;
	}

	private static int need(RepairMetal metal, ItemStack worn) {
		return RepairRules.metal(metal.ingots(), worn.getMaxDamage());
	}

	/** The metal there is that much left of here, or null. */
	private Item rest(RepairMetal metal, int need) {
		for (Map.Entry<Item, Integer> each : rest.entrySet()) if (each.getValue() >= need && metal.is(each.getKey())) return each.getKey();
		return null;
	}

	/** Uses that much current, a point of wear at a time. */
	void work(ServerLevel level, long fe) {
		if (state != State.REPAIRING) return;
		banked += fe;
		ItemStack worn = current();
		RepairMetal metal = RepairMetal.of(level, worn);
		long cost = RepairRules.current(worn.getMaxDamage());
		int need = need(metal, worn);
		while (banked >= cost && worn.isDamaged()) {
			Item from = rest(metal, need);
			if (from == null) {
				if (fetch(level, metal, true)) continue;
				stocked = false;
				nextLook = level.getGameTime() + RepairRules.LOOK;
				return;
			}
			rest.merge(from, -need, Integer::sum);
			banked -= cost;
			worn.setDamageValue(worn.getDamageValue() - 1);
			begun = true;
		}
	}

	/** The station is gone: what is left of an ingot goes into the suit, and does not vanish with it unless there is nothing to repair. */
	void finish(ServerLevel level) {
		for (SuitPiece each : SuitPiece.values()) {
			ItemStack worn = station.piece(each);
			if (!isWorn(worn)) continue;
			RepairMetal metal = RepairMetal.of(level, worn);
			int need = need(metal, worn);
			for (Item from = rest(metal, need); from != null && worn.isDamaged(); from = rest(metal, need)) {
				rest.merge(from, -need, Integer::sum);
				worn.setDamageValue(worn.getDamageValue() - 1);
			}
		}
		rest.clear();
		banked = 0;
	}

	// ------------------------------------------------------------------------------------------------ the chests

	/** Takes one ingot out of a chest, or only sees whether there is one. */
	private boolean fetch(ServerLevel level, RepairMetal metal, boolean take) {
		return anyChest(level, (block, storage) -> {
			for (StorageView<ItemVariant> view : storage.nonEmptyViews()) {
				ItemVariant what = view.getResource();
				if (!metal.is(what.getItem())) continue;
				try (Transaction transaction = Transaction.openOuter()) {
					if (view.extract(what, 1, transaction) != 1) continue;
					if (!take) return true; // and it is still there
					transaction.commit();
				}
				rest.merge(what.getItem(), RepairRules.INGOT, Integer::sum);
				return true;
			}
			return false;
		});
	}

	/** Whatever has an inventory and stands against one of its blocks, or under them. Not a hopper: what is in it is on its way somewhere else. */
	private boolean anyChest(ServerLevel level, BiPredicate<BlockEntity, Storage<ItemVariant>> which) {
		for (BlockPos own : station.blocks()) {
			for (Direction side : Direction.values()) {
				if (side == Direction.UP || side == Direction.DOWN && own.getY() > station.getBlockPos().getY()) continue;
				BlockPos at = own.relative(side);
				if (!CableNetworks.isThere(level, at)) continue;
				BlockEntity block = level.getBlockEntity(at);
				if (block instanceof Hopper) continue;
				Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, at, side.getOpposite());
				if (storage != null && storage.supportsExtraction() && which.test(block, storage)) return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------------ what it says

	/** Tells its owner why it stopped, once: over the hotbar if they are around, and through their assistant wherever they are in that land. */
	void tell(ServerLevel level) {
		if (state != State.NO_METAL && state != State.NO_CURRENT || (told & bit(state)) != 0) return;
		// A station nobody ever put a chest against is only there to charge. A generator has a place for one thing, which is no chest.
		if (state == State.NO_METAL && !begun && !anyChest(level, (block, storage) -> !(block instanceof ContainerSingleItem))) return;
		SuitDefinition suit = station.suit();
		ServerPlayer owner = level.getServer().getPlayerList().getPlayer(station.owner());
		if (suit == null || owner == null || owner.level() != level) return;
		boolean near = owner.position().closerThan(station.stand(), NEAR), heard = Assistants.available(owner);
		if (!near && !heard) return;
		told |= bit(state);
		Component name = Component.translatable("suit.mcu." + suit.id());
		boolean metal = state == State.NO_METAL;
		if (near) owner.sendOverlayMessage(metal ? Component.translatable("message.mcu.suit_station.repair_metal", name, metal(level)) : Component.translatable("message.mcu.suit_station.repair_current", name));
		if (heard) ServerPlayNetworking.send(owner, new ReplyPayload(List.of(metal ? Line.REPAIR_METAL.with(Suits.name(suit.id()), metal(level)) : Line.REPAIR_CURRENT.with(Suits.name(suit.id())))));
	}

	private static int bit(State state) {
		return 1 << state.ordinal();
	}

	// ------------------------------------------------------------------------------------------------ persistence

	void save(ValueOutput out) {
		Map<Item, Integer> some = new HashMap<>(rest);
		some.values().removeIf(left -> left <= 0);
		if (!some.isEmpty()) out.store("repair_metal", REST, some);
		if (banked > 0) out.putLong("repair_current", banked);
		if (told != 0) out.putInt("repair_told", told);
	}

	void load(ValueInput in) {
		rest.clear();
		in.read("repair_metal", REST).ifPresent(rest::putAll);
		banked = Math.max(0, in.getLongOr("repair_current", 0));
		told = in.getIntOr("repair_told", 0);
		piece = -1;
		state = State.NOTHING;
		nextLook = 0;
	}
}
