package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.JarvisSensorBlock.Lamp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public class JarvisSensorBlockEntity extends JarvisDeviceBlockEntity {

	public JarvisSensorBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.JARVIS_SENSOR_ENTITY, pos, state);
	}

	@Override
	public DeviceKind kind() {
		return DeviceKind.SENSOR;
	}

	/** What it is fixed to. */
	public BlockPos source() {
		return worldPosition.relative(front().getOpposite());
	}

	/** Right now, whether it has current or not: that is up to its server. */
	Reading read(ServerLevel here) {
		return Probes.read(here, source(), front());
	}

	@Override
	protected void show(boolean on) {
		if (!on) change(getBlockState().setValue(JarvisSensorBlock.STATE, Lamp.OFF));
	}

	/** Its server has just read it. */
	void sensed(Reading reading) {
		if (isOn()) change(getBlockState().setValue(JarvisSensorBlock.STATE, reading.isKnown() && reading.troubles().isEmpty() ? Lamp.OK : Lamp.WARNING));
	}
}
