package com.mcumod.phases.story.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The switch knows its transmitter; the lamp only wants to be drawn. Neither has anything to work out. */
public class AlarmBlockEntity extends BlockEntity {

	/** The transmitter, from here. */
	private BlockPos radio = BlockPos.ZERO;

	public AlarmBlockEntity(BlockPos pos, BlockState state) {
		super(HydraBlocks.ALARM_ENTITY, pos, state);
	}

	public void belongs(BlockPos radio) {
		this.radio = radio;
		setChanged();
	}

	void pulled(ServerLevel level, Player by) {
		BlockPos at = worldPosition.offset(radio);
		level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8f, 0.6f);
		if (level.isLoaded(at) && level.getBlockEntity(at) instanceof TransmitterBlockEntity base && base.alarm().isOn()) base.alarm().calm(level);
		else if (by instanceof ServerPlayer player) player.sendOverlayMessage(Component.translatable("message.mcu.alarm_quiet"));
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		radio = input.read("radio", BlockPos.CODEC).orElse(BlockPos.ZERO);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("radio", BlockPos.CODEC, radio);
	}
}
