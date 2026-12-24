package com.mcumod.phases.phase3.asgard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Crystal of the rainbow bridge. Laid side by side, the seven colours follow one another across the way one faces. */
public class RainbowBridgeBlock extends Block {

	public static final IntegerProperty HUE = IntegerProperty.create("hue", 0, 6);

	public RainbowBridgeBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(HUE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HUE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		int across = context.getHorizontalDirection().getAxis() == Direction.Axis.Z ? pos.getX() : pos.getZ();
		return defaultBlockState().setValue(HUE, Math.floorMod(across + 3, 7));
	}
}
