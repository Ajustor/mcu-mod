package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.JarvisSpeakerBlock.Voice;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public class JarvisSpeakerBlockEntity extends JarvisDeviceBlockEntity {

	/** Game time until which it shows that it speaks. */
	private long until;

	public JarvisSpeakerBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.JARVIS_SPEAKER_ENTITY, pos, state);
	}

	@Override
	public DeviceKind kind() {
		return DeviceKind.SPEAKER;
	}

	@Override
	protected void show(boolean on) {
		if (!on) until = 0;
		change(getBlockState().setValue(JarvisSpeakerBlock.STATE, !on ? Voice.OFF : until > 0 ? Voice.SPEAKING : Voice.ON));
	}

	/** Shows that it speaks for so many ticks: the voice itself is on the side of whoever hears it. */
	public void speak(int ticks) {
		if (!isOn() || ticks <= 0) return;
		until = Math.max(until, level.getGameTime() + ticks);
		show(true);
	}

	@Override
	void tick(ServerLevel here) {
		super.tick(here);
		if (until == 0 || here.getGameTime() < until) return;
		until = 0;
		show(isOn());
	}
}
