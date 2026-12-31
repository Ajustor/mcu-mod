package com.mcumod.phases.phase2.morag;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;

/**
 * What the light of Morag runs through, from one block to the next: the field that shuts a room and the runes that lead to it. A signal
 * on any of them puts out all of them for a while. The light comes back by itself, never on somebody.
 */
public abstract class LightBlock extends Block {

	/** Put out. */
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	/** How long it stays out, in ticks, then how often it looks again. */
	public static final int HOLD = 160;
	private static final int AGAIN = 10, MOST = 400;

	protected LightBlock(Properties properties) {
		super(properties);
	}

	/** Whether one cannot be where it is. */
	abstract boolean shuts();

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(OPEN);
	}

	/** Everything the light goes through from there. */
	private static List<BlockPos> net(Level level, BlockPos from) {
		List<BlockPos> net = new ArrayList<>(List.of(from.immutable()));
		Set<BlockPos> seen = new HashSet<>(net);
		for (int i = 0; i < net.size() && net.size() < MOST; i++) for (Direction way : Direction.values()) {
			BlockPos next = net.get(i).relative(way);
			if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof LightBlock && seen.add(next)) net.add(next);
		}
		return net;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean moved) {
		if (level instanceof ServerLevel here && level.hasNeighborSignal(pos)) putOut(here, pos);
	}

	/** The light that goes through there, for as long as a signal would. Nothing if there is none, or if it is out already. */
	public static void putOut(ServerLevel level, BlockPos pos) {
		if (!(level.getBlockState(pos).getBlock() instanceof LightBlock) || level.getBlockState(pos).getValue(OPEN)) return;
		List<BlockPos> net = net(level, pos);
		for (BlockPos at : net) {
			BlockState there = level.getBlockState(at);
			// Quiet: each of them would ask the others again.
			level.setBlock(at, there.setValue(OPEN, true), Block.UPDATE_CLIENTS);
			level.scheduleTick(at, there.getBlock(), HOLD);
		}
		level.playSound(null, heart(level, net), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 1.3f);
	}

	/** Where it is heard: the field, if there is one. */
	private static BlockPos heart(Level level, List<BlockPos> net) {
		return net.stream().filter(at -> ((LightBlock) level.getBlockState(at).getBlock()).shuts()).findFirst().orElse(net.getFirst());
	}

	/** All of them at the same time, so whoever stands in one of them keeps it open. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(OPEN)) return;
		List<BlockPos> net = net(level, pos);
		if (net.stream().anyMatch(at -> level.hasNeighborSignal(at) || ((LightBlock) level.getBlockState(at).getBlock()).shuts()
				&& !level.getEntitiesOfClass(LivingEntity.class, new AABB(at), e -> !e.isSpectator()).isEmpty())) {
			level.scheduleTick(pos, this, AGAIN);
			return;
		}
		for (BlockPos at : net) level.setBlock(at, level.getBlockState(at).setValue(OPEN, false), Block.UPDATE_CLIENTS);
		level.playSound(null, heart(level, net), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8f, 1.5f);
	}
}
