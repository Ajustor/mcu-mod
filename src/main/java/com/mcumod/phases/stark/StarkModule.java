package com.mcumod.phases.stark;

import com.mcumod.phases.stark.platform.SuitRingBlock;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.talk.BaseTalk;
import com.mcumod.phases.stark.line.LinePayloads;
import com.mcumod.phases.stark.line.ProductionLineBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.power.MachineBuffer;
import com.mcumod.phases.stark.station.PodMark;
import com.mcumod.phases.stark.station.PodStationBlock;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mcumod.phases.stark.ward.Wards;

/** The machines of Tony Stark and the current they run on, in FE like those of other mods. */
public final class StarkModule {

	private StarkModule() {
	}

	public static void register() {
		StarkBlocks.bootstrap();
		CableNetworks.register();
		ArcGeneratorBlockEntity.register();

		StarkItems.bootstrap();
		com.mcumod.phases.stark.menu.AcceleratorMenu.bootstrap();
		com.mcumod.phases.stark.menu.ReactorMenu.bootstrap();
		CrouchClick.register(StarkBlocks.ACCELERATOR, ParticleAcceleratorBlock::isIngredient);
		CrouchClick.register(StarkBlocks.GENERATOR, ArcGeneratorBlock::takes);
		CrouchClick.register(StarkBlocks.PLATFORM, SuitPlatformBlockEntity::takes);
		SuitPlatformBlock.register();
		CrouchClick.register(StarkBlocks.RING, SuitPlatformBlockEntity::takes);
		SuitRingBlock.register();
		CrouchClick.register(StarkBlocks.LINE, stack -> false);
		ProductionLineBlock.register();
		LinePayloads.register();
		com.mcumod.phases.stark.craft.ShopPayloads.register();
		MachineBuffer.register(StarkBlocks.ACCELERATOR_ENTITY);
		MachineBuffer.register(StarkBlocks.WORKSHOP_ENTITY);
		MachineBuffer.register(SpaceBlocks.COMPRESSOR_ENTITY);
		SuitCharge.register();
		SuitReactor.register();
		SuitStationBlockEntity.register();
		PodMark.register();
		PodStationBlock.register();
		Stations.register();
		Wards.register();
		JarvisServerBlockEntity.register();
		JarvisBases.register();
		BaseTalk.register();
	}
}
