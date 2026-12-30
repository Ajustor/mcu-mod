package com.mcumod.phases.phase1.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of the wall of Tønsberg, five wide and four high: the tree of the world, and the serpent around it. Light goes through its
 * cracks. The eye of the serpent opens the two blocks in the middle, that slide into their neighbours, and closes them; those that are
 * gone are gone, the others still answer, and any pickaxe goes through the wall.
 *
 * <p>One may go through as soon as they open, and until they are shut: whatever stops them on their way, a world left or somebody who
 * stands there, they are found open.
 */
public class WorldTreeBlock extends HorizontalDirectionalBlock implements EntityBlock {

	public static final int WIDE = 5, HIGH = 4;
	/** From the left to the right of whoever looks at it, then from the ground up. */
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, WIDE * HIGH - 1);
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	/** The eye, and what it opens. */
	public static final int EYE = WIDE + 3, LOW = WIDE + 2, UPPER = 2 * WIDE + 2;

	/** Told to those who look: 0 when they come back, 1 when they go again. */
	static final int SLIDES = 1;
	/** Of the Tesseract. */
	private static final int BLUE = 0x68CEFF;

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

	/** All of them have one, though two are enough: a world being made asks for that of each, and complains if there is none. */
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WorldTreeBlockEntity(pos, state);
	}

	@Override
	protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int event, int value) {
		return level.getBlockEntity(pos) instanceof WorldTreeBlockEntity half && half.triggerEvent(event, value);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(PART) != EYE) return InteractionResult.PASS;
		if (level instanceof ServerLevel here) touch(state, here, pos);
		return InteractionResult.SUCCESS;
	}

	/** What opens, of what is left of it. */
	private List<BlockPos> leaves(BlockState state, Level level, BlockPos pos) {
		List<BlockPos> leaves = new ArrayList<>();
		for (int part : new int[] {LOW, UPPER}) if (is(level.getBlockState(partOf(state, pos, part)), state, part)) leaves.add(partOf(state, pos, part));
		return leaves;
	}

	private void touch(BlockState eye, ServerLevel level, BlockPos pos) {
		List<BlockPos> leaves = leaves(eye, level, pos);
		level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.7f, 0.6f);
		// Two of them who touch it together open it once.
		if (leaves.isEmpty() || leaves.stream().anyMatch(at -> level.getBlockTicks().hasScheduledTick(at, this))) return;
		boolean opens = leaves.stream().anyMatch(at -> !level.getBlockState(at).getValue(OPEN));
		for (BlockPos at : leaves) {
			if (level.getBlockEntity(at) instanceof WorldTreeBlockEntity half) half.closing(!opens);
			if (opens) level.setBlockAndUpdate(at, level.getBlockState(at).setValue(OPEN, true));
			else level.blockEvent(at, this, SLIDES, 0);
			level.scheduleTick(at, this, WorldTreeBlockEntity.SLIDE);
		}
		rumble(level, leaves.getFirst(), opens ? 0.5f : 0.45f);
	}

	private static void rumble(ServerLevel level, BlockPos at, float pitch) {
		level.playSound(null, at, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.9f, pitch);
		level.playSound(null, at, SoundEvents.DEEPSLATE_TILES_BREAK, SoundSource.BLOCKS, 0.7f, 0.5f);
	}

	/** They have come to the end of their way. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(OPEN) || !(level.getBlockEntity(pos) instanceof WorldTreeBlockEntity half) || !half.closing()) return;
		half.closing(false);
		AABB both = AABB.encapsulatingFullBlocks(partOf(state, pos, LOW), partOf(state, pos, UPPER));
		if (level.getEntitiesOfClass(LivingEntity.class, both, LivingEntity::isAlive).isEmpty()) {
			level.setBlockAndUpdate(pos, state.setValue(OPEN, false));
			return;
		}
		level.blockEvent(pos, this, SLIDES, 1);
		if (state.getValue(PART) == LOW) rumble(level, pos, 0.5f);
	}

	/** Dust while it moves; and as long as the Tesseract is behind, its light finds a way through the stones. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		Direction out = state.getValue(FACING);
		if (level.getBlockEntity(pos) instanceof WorldTreeBlockEntity half && half.moves()) for (int i = 0; i < 12; i++) {
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_TILES.defaultBlockState()), pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0, 0);
		}
		if (random.nextInt(3) != 0 || !level.getBlockState(partOf(state, pos, LOW).relative(out.getOpposite())).is(Phase1Blocks.TESSERACT)) return;
		double across = random.nextDouble() - 0.5;
		Vec3 at = Vec3.atCenterOf(pos).add(out.getStepX() * 0.56 + out.getStepZ() * across, random.nextDouble() - 0.5, out.getStepZ() * 0.56 + out.getStepX() * across);
		level.addParticle(new DustParticleOptions(BLUE, 0.7f), at.x, at.y, at.z, out.getStepX() * 0.02, 0.01, out.getStepZ() * 0.02);
	}

	private boolean is(BlockState there, BlockState eye, int part) {
		return there.is(this) && there.getValue(PART) == part && there.getValue(FACING) == eye.getValue(FACING);
	}
}
