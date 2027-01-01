package com.mcumod.phases.stark.craft;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import com.mcumod.phases.stark.power.CableNetworks;

/**
 * Chests, drawers, or a whole network of another mod behind one block of it. Only what is as it was made counts: a named sword or an enchanted
 * helmet is somebody's. Nothing is loaded for it.
 */
public final class CraftStock {

	private final List<Storage<ItemVariant>> all;

	private CraftStock(List<Storage<ItemVariant>> all) {
		this.all = all;
	}

	static CraftStock of(Collection<Storage<ItemVariant>> some) {
		return new CraftStock(List.copyOf(some));
	}

	/** What is kept there, seen from that side; null for what is no chest: a machine, a hopper, a treasure nobody opened. */
	static Storage<ItemVariant> at(ServerLevel level, BlockPos pos, Direction side, Set<BlockPos> seen) {
		if (seen.contains(pos) || !CableNetworks.isThere(level, pos)) return null;
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) return null;
		BlockEntity block = level.getBlockEntity(pos);
		if (block instanceof Hopper || block instanceof RandomizableContainer treasure && treasure.getLootTable() != null) return null;
		if (state.getBlock() instanceof WorldlyContainerHolder || block instanceof WorldlyContainer && !(block instanceof ShulkerBoxBlockEntity)) return null;
		if (CraftMethods.known(level).stations().contains(state.getBlock().asItem())) return null;
		if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
			if (!CableNetworks.isThere(level, other)) return null;
			seen.add(other); // both halves are one chest
		}
		Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, state, block, side);
		if (storage != null) seen.add(pos);
		return storage;
	}

	public boolean isNone() {
		return all.isEmpty();
	}

	/** How many there are of everything. Taken out for good, but for a moment only: whatever is seen twice is only there once. */
	public Map<Item, Long> count() {
		Map<Item, Long> counts = new HashMap<>();
		try (Transaction look = Transaction.openOuter()) {
			for (Storage<ItemVariant> one : all) {
				if (!one.supportsExtraction()) continue;
				Set<ItemVariant> kinds = new HashSet<>();
				for (StorageView<ItemVariant> view : one.nonEmptyViews()) if (!view.getResource().hasComponents()) kinds.add(view.getResource());
				for (ItemVariant kind : kinds) {
					long there = one.extract(kind, Long.MAX_VALUE, look);
					if (there > 0) counts.merge(kind.getItem(), there, Long::sum);
				}
			}
		}
		return counts;
	}

	/** @return how many were there, up to that many */
	long take(ItemVariant what, long count, TransactionContext transaction) {
		long taken = 0;
		for (Storage<ItemVariant> one : all) if (taken < count && one.supportsExtraction()) taken += one.extract(what, count - taken, transaction);
		return taken;
	}

	/** @return how many went in */
	long give(ItemVariant what, long count, TransactionContext transaction) {
		long given = 0;
		for (Storage<ItemVariant> one : all) if (given < count && one.supportsInsertion()) given += one.insert(what, count - given, transaction);
		return given;
	}

	boolean giveAll(List<ItemStack> stacks, TransactionContext transaction) {
		for (ItemStack stack : stacks) if (!stack.isEmpty() && give(ItemVariant.of(stack), stack.getCount(), transaction) != stack.getCount()) return false;
		return true;
	}
}
