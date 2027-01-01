package com.mcumod.phases.stark.craft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

/**
 * What the workshop has put in a machine, and waits for. It is saved with it: what comes out is still fetched once the world is opened again.
 *
 * @param put   what went in, to have it back if nothing comes of it
 * @param since ticks without anything out of it
 */
record MachineLoad(BlockPos pos, Item makes, int left, List<Item> put, int since) {

	static final Codec<MachineLoad> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(MachineLoad::pos), BuiltInRegistries.ITEM.byNameCodec().fieldOf("makes").forGetter(MachineLoad::makes),
			Codec.INT.fieldOf("left").forGetter(MachineLoad::left), BuiltInRegistries.ITEM.byNameCodec().listOf().fieldOf("put").forGetter(MachineLoad::put), Codec.INT.optionalFieldOf("since", 0).forGetter(MachineLoad::since)).apply(i, MachineLoad::new));

	/** A furnace takes ten seconds for one. */
	static final int PATIENCE = 60 * 20;
	/** Things a lump of coal cooks. */
	static final int COOKS = 8;
	private static final Direction[] IN = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, null}, OUT = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, null};
	private static final List<Item> FUELS = List.of(Items.COAL, Items.CHARCOAL);

	private static List<Storage<ItemVariant>> sides(ServerLevel level, BlockPos pos, Direction[] sides) {
		List<Storage<ItemVariant>> all = new ArrayList<>();
		for (Direction side : sides) if (ItemStorage.SIDED.find(level, pos, side) instanceof Storage<ItemVariant> one && !all.contains(one)) all.add(one);
		return all;
	}

	/** Nobody else's things are in it; the coal of a furnace is no matter. */
	static boolean isFree(ServerLevel level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace) return furnace.getItem(0).isEmpty() && furnace.getItem(2).isEmpty();
		List<Storage<ItemVariant>> all = sides(level, pos, OUT);
		for (Storage<ItemVariant> one : all) if (one.nonEmptyIterator().hasNext()) return false;
		return !all.isEmpty();
	}

	/** Lit, or with something to light. */
	static boolean isHot(ServerLevel level, BlockPos pos) {
		return !(level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace) || !furnace.getItem(1).isEmpty();
	}

	/**
	 * As many crafts as it takes at once, up to that many.
	 *
	 * @param each what one craft takes
	 * @return null if it takes none
	 */
	static MachineLoad load(ServerLevel level, BlockPos pos, CraftStock stock, List<ItemStack> each, int times, Item makes, int count) {
		int most = each.stream().mapToInt(one -> one.getMaxStackSize() / one.getCount()).min().orElse(1);
		for (int now = Math.min(times, Math.min(most, Math.max(1, new ItemStack(makes).getMaxStackSize() / count))); now > 0; now /= 2) {
			try (Transaction transaction = Transaction.openOuter()) {
				if (!put(level, pos, stock, each, now, transaction)) continue;
				transaction.commit();
				List<Item> put = new ArrayList<>();
				for (ItemStack one : each) for (int i = 0; i < one.getCount() * now; i++) put.add(one.getItem());
				return new MachineLoad(pos, makes, now * count, put, 0);
			}
		}
		return null;
	}

	private static boolean put(ServerLevel level, BlockPos pos, CraftStock stock, List<ItemStack> each, int times, Transaction transaction) {
		for (ItemStack one : each) {
			ItemVariant what = ItemVariant.of(one.getItem());
			long wanted = (long) one.getCount() * times, left = wanted;
			if (stock.take(what, wanted, transaction) != wanted) return false;
			for (Storage<ItemVariant> side : sides(level, pos, IN)) if (left > 0 && side.supportsInsertion()) left -= side.insert(what, left, transaction);
			if (left > 0) return false;
		}
		return true;
	}

	/** Coal for so many. @return false if it stays cold: there is none left */
	static boolean heat(ServerLevel level, BlockPos pos, CraftStock stock, int things) {
		if (!(level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace)) return true;
		int there = FUELS.contains(furnace.getItem(1).getItem()) ? furnace.getItem(1).getCount() : furnace.getItem(1).isEmpty() ? 0 : 64;
		int more = Math.ceilDiv(things, COOKS) - there;
		if (more <= 0) return true;
		for (Item fuel : FUELS) {
			if (there > 0 && !furnace.getItem(1).is(fuel)) continue;
			try (Transaction transaction = Transaction.openOuter()) {
				long taken = stock.take(ItemVariant.of(fuel), more, transaction);
				if (taken == 0) continue;
				for (Storage<ItemVariant> side : sides(level, pos, new Direction[]{Direction.NORTH})) if (side.insert(ItemVariant.of(fuel), taken, transaction) == taken) {
					transaction.commit();
					return true;
				}
			}
		}
		return there > 0;
	}

	static long fuel(java.util.Map<Item, Long> counts) {
		return FUELS.stream().mapToLong(fuel -> counts.getOrDefault(fuel, 0L)).sum();
	}

	/** Takes out what is done. @return what is still to come */
	MachineLoad fetch(ServerLevel level, CraftStock stock, int ticks) {
		long got = 0;
		ItemVariant what = ItemVariant.of(makes);
		for (Storage<ItemVariant> side : sides(level, pos, OUT)) {
			if (got >= left || !side.supportsExtraction()) continue;
			try (Transaction transaction = Transaction.openOuter()) {
				long out = side.extract(what, left - got, transaction);
				if (out == 0 || stock.give(what, out, transaction) != out) continue;
				transaction.commit();
				got += out;
			}
		}
		return new MachineLoad(pos, makes, (int) (left - got), put, got > 0 ? 0 : since + ticks);
	}

	/** What went in and is still there comes back. */
	void empty(ServerLevel level, CraftStock stock) {
		java.util.Map<Item, Long> counts = new java.util.LinkedHashMap<>();
		put.forEach(one -> counts.merge(one, 1L, Long::sum));
		counts.forEach((one, count) -> {
			ItemVariant what = ItemVariant.of(one);
			long left = count;
			for (Storage<ItemVariant> side : sides(level, pos, IN)) {
				if (left == 0 || !side.supportsExtraction()) continue;
				try (Transaction transaction = Transaction.openOuter()) {
					long out = side.extract(what, left, transaction);
					if (out == 0 || stock.give(what, out, transaction) != out) continue;
					transaction.commit();
					left -= out;
				}
			}
		});
	}
}
