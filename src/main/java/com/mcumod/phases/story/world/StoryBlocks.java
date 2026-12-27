package com.mcumod.phases.story.world;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** No item: only structures place it. Ids are frozen. */
public final class StoryBlocks {

	private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, McuMod.id("transmitter"));
	public static final Block TRANSMITTER = Registry.register(BuiltInRegistries.BLOCK, KEY, new TransmitterBlock(BlockBehaviour.Properties.of().setId(KEY)
			.mapColor(MapColor.METAL).strength(-1f, 3600000f).noLootTable().noOcclusion().sound(SoundType.NETHERITE_BLOCK)
			.lightLevel(s -> s.getValue(TransmitterBlock.SILENT) ? 0 : 9)));
	public static final BlockEntityType<TransmitterBlockEntity> TRANSMITTER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("transmitter"), FabricBlockEntityTypeBuilder.create(TransmitterBlockEntity::new, TRANSMITTER).build());

	private StoryBlocks() {
	}

	public static void bootstrap() {
	}
}
