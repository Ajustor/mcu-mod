package com.mcumod.phases.stark.line;

import com.mcumod.core.suit.LineCells;
import com.mcumod.core.suit.LineMatch;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.power.CableNetworks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/** What is in the chests that touch the line, on any side or under it, at that very moment. Nothing is loaded for it. */
final class LineStock {

	/** How willingly something is used. */
	private enum Use {
		GOOD,
		/** It has a name, enchantments, wear: only when nothing else is there. */
		POOR, NEVER
	}

	private final List<Storage<ItemVariant>> chests;
	private final List<ItemVariant> things = new ArrayList<>();
	private final List<Use> uses = new ArrayList<>();
	private final long[] amounts;

	private LineStock(List<Storage<ItemVariant>> chests) {
		this.chests = chests;
		Map<ItemVariant, Long> all = new LinkedHashMap<>();
		// Taken out for good, but for a moment only: whatever is seen twice is only there once.
		try (Transaction look = Transaction.openOuter()) {
			for (Storage<ItemVariant> chest : chests) {
				if (!chest.supportsExtraction()) continue;
				Set<ItemVariant> kinds = new HashSet<>();
				for (StorageView<ItemVariant> view : chest.nonEmptyViews()) kinds.add(view.getResource());
				for (ItemVariant kind : kinds) {
					long there = chest.extract(kind, Long.MAX_VALUE, look);
					if (there > 0) all.merge(kind, there, Long::sum);
				}
			}
		}
		amounts = new long[all.size()];
		all.forEach((kind, amount) -> {
			amounts[things.size()] = amount;
			things.add(kind);
			uses.add(use(kind));
		});
	}

	private static Use use(ItemVariant kind) {
		if (!kind.hasComponents()) return Use.GOOD;
		ItemStack one = kind.toStack();
		if (one.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().findAny().isPresent() || !one.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty()) return Use.NEVER;
		// A chestplate somebody wore, or enchanted, is theirs; so is a suit, with the reactor in it.
		boolean armour = one.has(DataComponents.EQUIPPABLE) && one.isDamageableItem();
		return one.getItem() instanceof MarkSuitPieceItem || armour && (one.isDamaged() || one.isEnchanted()) ? Use.NEVER : Use.POOR;
	}

	/** Around that line. Not hoppers: what is in one is on its way somewhere else. */
	static LineStock of(ServerLevel level, ProductionLineBlockEntity line) {
		List<Storage<ItemVariant>> chests = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		for (int i = 0; i < LineCells.COUNT; i++) {
			BlockPos cell = ProductionLineBlock.cell(line.getBlockPos(), i, line.facing());
			for (Direction side : Direction.values()) {
				if (side == Direction.UP) continue;
				BlockPos at = cell.relative(side);
				if (seen.contains(at) || !CableNetworks.isThere(level, at)) continue;
				BlockState state = level.getBlockState(at);
				if (state.isAir() || state.is(StarkBlocks.LINE)) continue;
				BlockEntity block = level.getBlockEntity(at);
				if (block instanceof Hopper || block instanceof RandomizableContainer treasure && treasure.getLootTable() != null) continue;
				if (state.getBlock() instanceof WorldlyContainerHolder || block instanceof WorldlyContainer && !(block instanceof ShulkerBoxBlockEntity)) continue; // the coal of a furnace is not there to be taken
				if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
					BlockPos other = ChestBlock.getConnectedBlockPos(at, state);
					if (!CableNetworks.isThere(level, other)) continue;
					seen.add(other); // both halves are one chest
				}
				if (!(ItemStorage.SIDED.find(level, at, side.getOpposite()) instanceof Storage<ItemVariant> storage)) continue;
				seen.add(at);
				chests.add(storage);
			}
		}
		return new LineStock(chests);
	}

	boolean hasChest() {
		return !chests.isEmpty();
	}

	/** How many of them could be that ingredient. */
	long count(Ingredient wanted) {
		long count = 0;
		for (int i = 0; i < amounts.length; i++) if (takes(wanted, i, Use.GOOD) || takes(wanted, i, Use.POOR)) count += amounts[i];
		return count;
	}

	private boolean takes(Ingredient wanted, int thing, Use use) {
		return uses.get(thing) == use && wanted.test(things.get(thing).toStack());
	}

	/** One to show: of those that are there, or the first there is. */
	ItemStack example(Ingredient wanted) {
		for (Use use : new Use[]{Use.GOOD, Use.POOR}) for (int i = 0; i < amounts.length; i++) if (takes(wanted, i, use)) return new ItemStack(things.get(i).getItem());
		return wanted.items().findFirst().map(item -> new ItemStack((net.minecraft.core.Holder<Item>) item)).orElse(ItemStack.EMPTY);
	}

	/** Which of them goes for which ingredient, {@link LineMatch#NONE} where there is not enough. */
	int[] assign(List<Ingredient> wanted) {
		int[][] good = new int[wanted.size()][], poor = new int[wanted.size()][];
		for (int i = 0; i < good.length; i++) {
			good[i] = which(wanted.get(i), Use.GOOD);
			poor[i] = which(wanted.get(i), Use.POOR);
		}
		return LineMatch.assign(amounts, good, poor);
	}

	private int[] which(Ingredient wanted, Use use) {
		return java.util.stream.IntStream.range(0, amounts.length).filter(i -> takes(wanted, i, use)).toArray();
	}

	/** One of what is there for each of them, null if something is lacking. Nothing is taken yet. */
	List<ItemStack> pick(List<Ingredient> wanted) {
		List<ItemStack> picked = new ArrayList<>();
		for (int thing : assign(wanted)) {
			if (thing == LineMatch.NONE) return null;
			picked.add(things.get(thing).toStack());
		}
		return picked;
	}

	/** Takes all of them out of the chests, or nothing at all. */
	boolean take(List<ItemStack> picked) {
		try (Transaction transaction = Transaction.openOuter()) {
			for (ItemStack one : picked) if (!takeOne(ItemVariant.of(one), transaction)) return false;
			transaction.commit();
		}
		return true;
	}

	private boolean takeOne(ItemVariant what, Transaction transaction) {
		for (Storage<ItemVariant> chest : chests) if (chest.supportsExtraction() && chest.extract(what, 1, transaction) == 1) return true;
		return false;
	}

	/** Puts it back into them. @return what there was no room for, or nothing */
	ItemStack give(ItemStack stack) {
		ItemStack left = stack.copy();
		if (left.isEmpty()) return left;
		try (Transaction transaction = Transaction.openOuter()) {
			for (Storage<ItemVariant> chest : chests) {
				if (left.isEmpty()) break;
				if (chest.supportsInsertion()) left.shrink((int) chest.insert(ItemVariant.of(left), left.getCount(), transaction));
			}
			transaction.commit();
		}
		return left;
	}
}
