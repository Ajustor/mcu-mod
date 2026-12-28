package com.mcumod.phases.stark.power;

import java.util.List;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiCache;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import team.reborn.energy.api.EnergyStorage;

/** Whatever stands there, reached from these sides of it. One machine is served once, however many cables touch it. */
public final class PowerReceiver implements PowerFlow.Taker<BlockPos> {

	private final BlockApiCache<EnergyStorage, Direction> cache;
	private final List<Direction> sides;

	public PowerReceiver(ServerLevel level, BlockPos pos, List<Direction> sides) {
		cache = BlockApiCache.create(EnergyStorage.SIDED, level, pos.immutable());
		this.sides = List.copyOf(sides);
	}

	@Override
	public BlockPos where() {
		return cache.getPos();
	}

	@Override
	public long take(long most, TransactionContext transaction) {
		if (!CableNetworks.isThere(cache.getLevel(), where())) return 0;
		long left = most;
		for (Direction side : sides) {
			if (left <= 0) break;
			EnergyStorage storage = cache.find(side);
			if (storage != null && storage.supportsInsertion()) left -= storage.insert(left, transaction);
		}
		return most - left;
	}
}
