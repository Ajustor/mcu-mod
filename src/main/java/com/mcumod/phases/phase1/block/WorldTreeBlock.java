package com.mcumod.phases.phase1.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of the wall of Tønsberg, five wide and four high: the tree of the world, and the serpent around it. Light goes through its
 * cracks. The eye of the serpent opens the two blocks in the middle, and closes them; there is nothing else to it, so nothing that jams:
 * those that are gone are gone, the others still answer, and any pickaxe goes through the wall.
 */
public class WorldTreeBlock extends HorizontalDirectionalBlock {

	public static final int WIDE = 5, HIGH = 4;
	/** From the left to the right of whoever looks at it, then from the ground up. */
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, WIDE * HIGH - 1);
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	/** The eye, and what it opens. */
	public static final int EYE = WIDE + 3, LOW = WIDE + 2, UPPER = 2 * WIDE + 2;

	private static final VoxelShape FRAME_X = Shapes.or(Block.box(0, 0, 0, 1.5, 16, 16), Block.box(14.5, 0, 0, 16, 16, 16)), FRAME_Z = Shapes.or(Block.box(0, 0, 0, 16, 16, 1.5), Block.box(0, 0, 14.5, 16, 16, 16));

	public WorldTreeBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0).setValue(OPEN, false));
	}

	/** That part of the wall, seen by whoever stands on that side of it. */
	public BlockState part(int part, Direction facing) {
		return defaultBlockState().setValue(PART, part).setValue(FACING, facing);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART, OPEN);
	}

	/** Seen in a mirror, what was on the left is on the right. */
	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		if (mirror == Mirror.NONE) return state;
		int part = state.getValue(PART), row = part / WIDE;
		return state.rotate(mirror.getRotation(state.getValue(FACING))).setValue(PART, row * WIDE + WIDE - 1 - part % WIDE);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (!state.getValue(OPEN)) return Shapes.block();
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? FRAME_X : FRAME_Z;
	}

	/** Where another part of the same wall stands. */
	public static BlockPos partOf(BlockState state, BlockPos pos, int other) {
		int part = state.getValue(PART);
		return pos.relative(state.getValue(FACING).getCounterClockWise(), other % WIDE - part % WIDE).above(other / WIDE - part / WIDE);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(PART) != EYE) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		boolean open = false;
		for (int part : new int[] {LOW, UPPER}) open |= is(level.getBlockState(partOf(state, pos, part)), state, part) && !level.getBlockState(partOf(state, pos, part)).getValue(OPEN);
		for (int part : new int[] {LOW, UPPER}) {
			BlockPos at = partOf(state, pos, part);
			BlockState there = level.getBlockState(at);
			if (is(there, state, part)) level.setBlockAndUpdate(at, there.setValue(OPEN, open));
		}
		level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.7f, 0.6f);
		level.playSound(null, partOf(state, pos, LOW), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.8f, 0.5f);
		return InteractionResult.SUCCESS_SERVER;
	}

	private boolean is(BlockState there, BlockState eye, int part) {
		return there.is(this) && there.getValue(PART) == part && there.getValue(FACING) == eye.getValue(FACING);
	}
}
