package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.VeinBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Aether in the open air. One of them holds up the stones around it: {@link AetherLightBlockEntity}. */
public class AetherLightBlock extends VeinBlock implements EntityBlock {

	public static final BooleanProperty HEART = BooleanProperty.create("heart");
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

	public AetherLightBlock(Properties properties, ParticleOptions mote, Voice voice) {
		super(properties, mote, voice);
		registerDefaultState(stateDefinition.any().setValue(HEART, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HEART);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(HEART) ? new AetherLightBlockEntity(pos, state) : null;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState next, Direction way) {
		return next.is(this) && way.getAxis().isVertical();
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}
}
