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

/** The ears and the voice of a server, in another room. */
public class JarvisSpeakerBlock extends JarvisDeviceBlock {

	public enum Voice implements StringRepresentable {
		OFF, ON, SPEAKING;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Voice> STATE = EnumProperty.create("state", Voice.class);

	public JarvisSpeakerBlock(Properties properties) {
		super(properties, Block.box(3, 3, 14, 13, 13, 16));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, Voice.OFF));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(STATE);
	}

	@Override
	protected BlockEntityType<? extends JarvisDeviceBlockEntity> entity() {
		return StarkBlocks.JARVIS_SPEAKER_ENTITY;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new JarvisSpeakerBlockEntity(pos, state);
	}
}
