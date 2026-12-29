package com.mcumod.phases.stark.power;

import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkCableBlock;
import com.mcumod.phases.stark.StarkPower;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;

/** The networks of a level, worked out when somebody pushes current into them and kept until something changes. */
public final class CableNetworks {

	private static final Map<ServerLevel, CableNetworks> ALL = new IdentityHashMap<>();

	/** Known by all its cables. */
	private static final class Network {

		/** Those it reaches, and whether they were loaded: it stops where they were not. */
		final Map<Long, Boolean> chunks = new HashMap<>();
		PowerFlow<BlockPos> flow;
		Reach reach;
		boolean stale;
		/** Tick its chunks were last looked at. */
		int checked;
	}

	/** What a network leads to. It is the same one, not only an equal one, for as long as nothing about it changes. */
	public static final class Reach {

		private final Set<BlockPos> machines;
		private final boolean open;

		private Reach(Set<BlockPos> machines, boolean open) {
			this.machines = Set.copyOf(machines);
			this.open = open;
		}

		/** Whatever takes or gives current next to its cables. */
		public Set<BlockPos> machines() {
			return machines;
		}

		/** It goes on where the land is not loaded: there may be more of it. */
		public boolean open() {
			return open;
		}
	}

	/** What a cable shows on each side. */
	private record Side(ServerLevel level, BlockPos pos, Direction side) implements EnergyStorage {

		@Override
		public long insert(long most, TransactionContext transaction) {
			StoragePreconditions.notNegative(most);
			CableNetworks networks = of(level);
			if (!networks.isCable(pos)) return 0; // it was there when they asked
			return networks.at(pos).flow.insert(most, side == null ? null : pos.relative(side), level.getServer().getTickCount(), transaction);
		}

		@Override
		public boolean supportsExtraction() {
			return false;
		}

		@Override
		public long extract(long most, TransactionContext transaction) {
			return 0;
		}

		@Override
		public long getAmount() {
			return 0;
		}

		@Override
		public long getCapacity() {
			return StarkPower.CABLE_LIMIT;
		}
	}

	private final ServerLevel level;
	private final Map<BlockPos, Network> byCable = new HashMap<>();
	private int changes;

	private CableNetworks(ServerLevel level) {
		this.level = level;
	}

	public static void register() {
		EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) ->
				level instanceof ServerLevel server ? new Side(server, pos.immutable(), side) : EnergyStorage.EMPTY, StarkBlocks.CABLE);
		// Only to forget them: whether its chunks are still the same is checked every tick a network is used.
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			CableNetworks networks = ALL.get(level);
			if (networks != null) networks.byCable.values().removeIf(network -> network.chunks.containsKey(chunk.getPos().pack()));
		});
		ServerLevelEvents.UNLOAD.register((server, level) -> ALL.remove(level));
	}

	private static CableNetworks of(ServerLevel level) {
		return ALL.computeIfAbsent(level, CableNetworks::new);
	}

	/** Whether one can look there without loading anything. */
	public static boolean isThere(Level level, BlockPos pos) {
		return level instanceof ServerLevel server ? isThere(server, pos.getX() >> 4, pos.getZ() >> 4) : level.isLoaded(pos);
	}

	private static boolean isThere(ServerLevel level, int x, int z) {
		return level.getChunkSource().getChunkNow(x, z) != null;
	}

	/** A cable came, or has other connections. */
	public static void changed(ServerLevel level, BlockPos pos) {
		CableNetworks networks = of(level);
		networks.changes++;
		networks.outdate(pos);
		for (Direction side : Direction.values()) networks.outdate(pos.relative(side));
	}

	public static void removed(ServerLevel level, BlockPos pos) {
		changed(level, pos);
		of(level).byCable.remove(pos);
	}

	/** How many times a cable of that level came, went or joined something else: for those who only look again after that. */
	public static int changes(ServerLevel level) {
		return of(level).changes;
	}

	/** Where the network of that cable leads; null if there is no cable, or if it is not loaded. */
	public static Reach reach(ServerLevel level, BlockPos cable) {
		CableNetworks networks = of(level);
		return networks.isCable(cable) ? networks.at(cable).reach : null;
	}

	private void outdate(BlockPos pos) {
		Network network = byCable.get(pos);
		if (network != null) network.stale = true;
	}

	private boolean isCable(BlockPos pos) {
		return isThere(level, pos) && level.getBlockState(pos).is(StarkBlocks.CABLE);
	}

	private Network at(BlockPos cable) {
		Network network = byCable.get(cable);
		return network == null || network.stale || !isUpToDate(network) ? build(cable) : network;
	}

	private boolean isUpToDate(Network network) {
		int now = level.getServer().getTickCount();
		if (network.checked == now) return true;
		for (var chunk : network.chunks.entrySet()) {
			if (isThere(level, ChunkPos.getX(chunk.getKey()), ChunkPos.getZ(chunk.getKey())) != chunk.getValue()) return false;
		}
		network.checked = now;
		return true;
	}

	private Network build(BlockPos cable) {
		Network network = new Network();
		network.checked = level.getServer().getTickCount();
		CableGraph<BlockPos> graph = CableGraph.from(cable, new CableGraph.Place<>() {

			@Override
			public Iterable<BlockPos> around(BlockPos place) {
				List<BlockPos> around = new ArrayList<>(6);
				for (Direction side : Direction.values()) {
					BlockPos next = place.relative(side);
					if (network.chunks.computeIfAbsent(ChunkPos.pack(next), key -> isThere(level, next))) around.add(next);
				}
				return around;
			}

			@Override
			public boolean isCable(BlockPos place) {
				return level.getBlockState(place).is(StarkBlocks.CABLE);
			}

			@Override
			public boolean isMachine(BlockPos place, BlockPos cable) {
				BlockState state = level.getBlockState(place);
				return !state.isAir() && EnergyStorage.SIDED.find(level, place, state, null, side(place, cable)) != null;
			}
		});
		List<PowerReceiver> receivers = new ArrayList<>();
		graph.machines().forEach((machine, cables) -> receivers.add(new PowerReceiver(level, machine, cables.stream().map(next -> side(machine, next)).toList())));
		network.flow = new PowerFlow<>(StarkPower.CABLE_LIMIT, receivers);
		network.reach = new Reach(graph.machines().keySet(), graph.cables().stream().anyMatch(one -> goesOn(network, one)));
		for (BlockPos one : graph.cables()) {
			Network before = byCable.put(one, network);
			if (before != null) network.flow.follow(before.flow);
		}
		return network;
	}

	/** Whether that cable is joined to something that is not loaded. */
	private boolean goesOn(Network network, BlockPos cable) {
		BlockState state = null;
		for (Direction side : Direction.values()) {
			if (network.chunks.getOrDefault(ChunkPos.pack(cable.relative(side)), true)) continue;
			if (state == null) state = level.getBlockState(cable);
			if (state.getValue(StarkCableBlock.PROPERTY_BY_DIRECTION.get(side))) return true;
		}
		return false;
	}

	/** The side of the first that touches the second. */
	private static Direction side(BlockPos of, BlockPos next) {
		for (Direction side : Direction.values()) if (of.relative(side).equals(next)) return side;
		throw new IllegalArgumentException(of + " does not touch " + next);
	}
}
