package com.mcumod.compat.create;

import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.ReactorBay;
import com.zurrtum.create.content.kinetics.base.DirectionalKineticBlock;
import com.zurrtum.create.foundation.block.IBE;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Turns a shaft of Create with an arc reactor. The reactor goes in at the back, palladium after it for those that burn some. */
public class ArcMotorBlock extends DirectionalKineticBlock implements IBE<ArcMotorBlockEntity> {

	/** 0 for none, then the reactors in their order. */
	public static final IntegerProperty REACTOR = ReactorBay.REACTOR;
	/** It is turning. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	/** Towards the north: as thick as the motor of Create, then the collar of the reactor. */
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateAll(Shapes.or(Block.box(3, 3, 2, 13, 13, 11), Block.box(0, 0, 11, 16, 16, 16)));

	public ArcMotorBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(REACTOR, 0).setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder.add(REACTOR, LIT));
	}

	/** Null when it is empty. */
	public static ArcReactor reactor(BlockState state) {
		return ReactorBay.reactor(state);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction to = getPreferredFacing(context); // the shaft that is already there
		if (to == null || context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) return super.getStateForPlacement(context);
		return defaultBlockState().setValue(FACING, to);
	}

	@Override
	public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
		return face == state.getValue(FACING);
	}

	@Override
	public Direction.Axis getRotationAxis(BlockState state) {
		return state.getValue(FACING).getAxis();
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean reactor = Phase1Items.reactors().contains(stack.getItem());
		if (!reactor && !stack.is(Phase1Items.PALLADIUM_INGOT) || !(level.getBlockEntity(pos) instanceof ArcMotorBlockEntity motor)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (reactor) motor.swap(server, hand, Phase1Items.reactors().indexOf(stack.getItem()) + 1);
		else motor.feed(server, stack);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof ArcMotorBlockEntity motor)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (player.isShiftKeyDown()) motor.swap(server, InteractionHand.MAIN_HAND, 0);
		else motor.open(server);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, Orientation orientation, boolean moved) {
		super.neighborChanged(state, level, pos, from, orientation, moved);
		if (level.getBlockEntity(pos) instanceof ArcMotorBlockEntity motor && level instanceof ServerLevel) motor.listen();
	}

	@Override
	public Class<ArcMotorBlockEntity> getBlockEntityClass() {
		return ArcMotorBlockEntity.class;
	}

	@Override
	public BlockEntityType<? extends ArcMotorBlockEntity> getBlockEntityType() {
		return ArcMotor.ENTITY;
	}
}
