package com.mcumod.phases.story.world;

import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.story.Stories;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The radio of a base. As long as it works, whoever holds the place can call for more. It cannot be broken, only turned off. */
public class TransmitterBlock extends BaseEntityBlock {

	public static final EnumProperty<Post> POST = EnumProperty.create("post", Post.class);
	/** Turned off. */
	public static final BooleanProperty SILENT = BooleanProperty.create("silent");

	public TransmitterBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(POST, Post.SHIELD_OUTPOST).setValue(SILENT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(POST, SILENT);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TransmitterBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, StoryBlocks.TRANSMITTER_ENTITY, (l, pos, s, radio) -> radio.tick());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof TransmitterBlockEntity radio)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(server)) return InteractionResult.FAIL;
		if (Contracts.use(server, pos)) return InteractionResult.SUCCESS_SERVER;
		switch (state.getValue(POST)) {
			case SHIELD_OUTPOST -> server.sendOverlayMessage(Component.translatable("message.mcu.transmitter_shield"));
			case PEGASUS, DRONE_FACTORY, SOKOVIA -> radio.read(server);
			case GLASS_TOWER -> radio.start(server);
			default -> {
				if (state.getValue(POST).isHostileTo(server)) radio.silence(server);
				else server.sendOverlayMessage(Component.translatable("message.mcu.transmitter_hydra"));
			}
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
