package com.mcumod.phases.story.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What hangs on the walls of a base and wakes with its alarm: the lamp that turns, the horn, and the box with a handle that ends it. */
public class AlarmBlock extends BaseEntityBlock {

	public enum Kind {
		LAMP(3, 13, 7), SIREN(3, 13, 9), SWITCH(3, 13, 4);

		private final VoxelShape[] shapes = new VoxelShape[6];

		Kind(int low, int high, int deep) {
			for (Direction out : Direction.values()) shapes[out.ordinal()] = switch (out) {
				case UP -> Block.box(low, 0, low, high, deep, high);
				case DOWN -> Block.box(low, 16 - deep, low, high, 16, high);
				case SOUTH -> Block.box(low, low, 0, high, high, deep);
				case NORTH -> Block.box(low, low, 16 - deep, high, high, 16);
				case EAST -> Block.box(0, low, low, deep, high, high);
				case WEST -> Block.box(16 - deep, low, low, 16, high, high);
			};
		}
	}

	/** Away from what it hangs on. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	private final Kind kind;

	public AlarmBlock(Properties properties, Kind kind) {
		super(properties);
		this.kind = kind;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(LIT, false));
	}

	public Kind kind() {
		return kind;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation turn) {
		return state.setValue(FACING, turn.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return kind.shapes[state.getValue(FACING).ordinal()];
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return kind == Kind.SIREN ? null : new AlarmBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (kind != Kind.SWITCH) return InteractionResult.PASS;
		if (level instanceof ServerLevel here && level.getBlockEntity(pos) instanceof AlarmBlockEntity box) box.pulled(here, player);
		return InteractionResult.SUCCESS;
	}
}
