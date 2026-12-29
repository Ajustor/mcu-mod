package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.StarkBlocks;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Tells a server what the block it is fixed to is doing. */
public class JarvisSensorBlock extends JarvisDeviceBlock {

	public enum Lamp implements StringRepresentable {
		OFF, OK,
		/** Something is wrong with what it is fixed to, or there is nothing there to read. */
		WARNING;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Lamp> STATE = EnumProperty.create("state", Lamp.class);

	public JarvisSensorBlock(Properties properties) {
		super(properties, Block.box(5, 5, 9, 11, 11, 16));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, Lamp.OFF));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(STATE);
	}

	@Override
	protected BlockEntityType<? extends JarvisDeviceBlockEntity> entity() {
		return StarkBlocks.JARVIS_SENSOR_ENTITY;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new JarvisSensorBlockEntity(pos, state);
	}
}
