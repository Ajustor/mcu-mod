package com.mcumod.phases.stark;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlock;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisSensorBlock;
import com.mcumod.phases.stark.jarvis.JarvisSensorBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisSpeakerBlock;
import com.mcumod.phases.stark.jarvis.JarvisSpeakerBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineBlock;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineItem;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.platform.FloorItem;
import com.mcumod.phases.stark.platform.SuitRingBlock;
import com.mcumod.phases.stark.platform.SuitRingBlockEntity;
import com.mcumod.phases.stark.station.PodStationBlock;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import com.mcumod.phases.stark.station.PodStationItem;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** What makes current, carries it and runs on it. Ids are frozen. */
public final class StarkBlocks {

	public static final Block GENERATOR = block("arc_generator", ArcGeneratorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> s.getValue(ArcGeneratorBlock.LIT) ? 11 : 0));
	public static final Block CABLE = block("stark_cable", StarkCableBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
			.strength(0.6f, 3f).sound(SoundType.COPPER).noOcclusion());
	public static final BlockEntityType<ArcGeneratorBlockEntity> GENERATOR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("arc_generator"), FabricBlockEntityTypeBuilder.create(ArcGeneratorBlockEntity::new, GENERATOR).build());

	public static final Block ACCELERATOR = block("particle_accelerator", ParticleAcceleratorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(ParticleAcceleratorBlock::light), "particle_accelerator");
	public static final BlockEntityType<ParticleAcceleratorBlockEntity> ACCELERATOR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("particle_accelerator"), FabricBlockEntityTypeBuilder.create(ParticleAcceleratorBlockEntity::new, ACCELERATOR).build());

	public static final Block STATION = block("suit_station", SuitStationBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().dynamicShape().pushReaction(PushReaction.IMMOVEABLE), "suit_station");
	public static final BlockEntityType<SuitStationBlockEntity> STATION_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("suit_station"), FabricBlockEntityTypeBuilder.create(SuitStationBlockEntity::new, STATION).build());

	/** Never dropped by a table: whichever of its 25 blocks is broken, it gives itself back once. */
	public static final Block PLATFORM = block("suit_platform", SuitPlatformBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noLootTable().pushReaction(PushReaction.IMMOVEABLE), "suit_platform", FloorItem::platform);
	public static final BlockEntityType<SuitPlatformBlockEntity> PLATFORM_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("suit_platform"), FabricBlockEntityTypeBuilder.create(SuitPlatformBlockEntity::new, PLATFORM).build());

	/** The same for the 27 blocks of the walkway of the ring. */
	public static final Block RING = block("suit_ring", SuitRingBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noLootTable().pushReaction(PushReaction.IMMOVEABLE), "suit_ring", FloorItem::ring);
	public static final BlockEntityType<SuitRingBlockEntity> RING_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("suit_ring"), FabricBlockEntityTypeBuilder.create(SuitRingBlockEntity::new, RING).build());

	/** Never dropped by a table either: whichever of its 12 blocks is broken, it gives itself back once. */
	public static final Block POD_STATION = block("pod_station", PodStationBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().dynamicShape().noLootTable().pushReaction(PushReaction.IMMOVEABLE), "pod_station", PodStationItem::new);
	public static final BlockEntityType<PodStationBlockEntity> POD_STATION_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("pod_station"), FabricBlockEntityTypeBuilder.create(PodStationBlockEntity::new, POD_STATION).build());
	/** What the makers of suits have, five blocks long: it makes them one piece after the other. */
	public static final Block LINE = block("production_line", ProductionLineBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().noLootTable().pushReaction(PushReaction.IMMOVEABLE), "production_line", ProductionLineItem::new);
	public static final BlockEntityType<ProductionLineBlockEntity> LINE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("production_line"), FabricBlockEntityTypeBuilder.create(ProductionLineBlockEntity::new, LINE).build());

	public static final Block JARVIS_SERVER = block("jarvis_server", JarvisServerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().pushReaction(PushReaction.IMMOVEABLE), "jarvis_server");
	public static final BlockEntityType<JarvisServerBlockEntity> JARVIS_SERVER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("jarvis_server"), FabricBlockEntityTypeBuilder.create(JarvisServerBlockEntity::new, JARVIS_SERVER).build());
	public static final Block JARVIS_SPEAKER = block("jarvis_speaker", JarvisSpeakerBlock::new, device(), "jarvis_speaker");
	public static final BlockEntityType<JarvisSpeakerBlockEntity> JARVIS_SPEAKER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("jarvis_speaker"), FabricBlockEntityTypeBuilder.create(JarvisSpeakerBlockEntity::new, JARVIS_SPEAKER).build());
	public static final Block JARVIS_RELAY = block("jarvis_relay", JarvisRelayBlock::new, device(), "jarvis_relay");
	public static final BlockEntityType<JarvisRelayBlockEntity> JARVIS_RELAY_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("jarvis_relay"), FabricBlockEntityTypeBuilder.create(JarvisRelayBlockEntity::new, JARVIS_RELAY).build());
	public static final Block JARVIS_SENSOR = block("jarvis_sensor", JarvisSensorBlock::new, device(), "jarvis_sensor");
	public static final BlockEntityType<JarvisSensorBlockEntity> JARVIS_SENSOR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("jarvis_sensor"), FabricBlockEntityTypeBuilder.create(JarvisSensorBlockEntity::new, JARVIS_SENSOR).build());
	public static final Block WORKSHOP = block("jarvis_workshop", com.mcumod.phases.stark.craft.WorkshopBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> s.getValue(com.mcumod.phases.stark.craft.WorkshopBlock.WORKING) ? 9 : 0), "jarvis_workshop");
	public static final BlockEntityType<com.mcumod.phases.stark.craft.WorkshopBlockEntity> WORKSHOP_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("jarvis_workshop"), FabricBlockEntityTypeBuilder.create(com.mcumod.phases.stark.craft.WorkshopBlockEntity::new, WORKSHOP).build());

	private StarkBlocks() {
	}

	/** Small things fixed to a wall. */
	private static BlockBehaviour.Properties device() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 6f).sound(SoundType.COPPER).noOcclusion();
	}

	public static List<Block> all() {
		return List.of(GENERATOR, CABLE, ACCELERATOR, STATION, PLATFORM, RING, POD_STATION, LINE, JARVIS_SERVER, JARVIS_SPEAKER, JARVIS_RELAY, JARVIS_SENSOR, WORKSHOP);
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		return block(name, factory, properties, null);
	}

	/** @param hint see {@link ItemHints}, null for none */
	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, String hint) {
		return block(name, factory, properties, hint, BlockItem::new);
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, String hint, BiFunction<Block, Item.Properties, Item> ofBlock) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		Item.Properties ofItem = new Item.Properties().setId(item).useBlockDescriptionPrefix();
		Registry.register(BuiltInRegistries.ITEM, item, ofBlock.apply(block, hint == null ? ofItem : ItemHints.hint(ofItem, hint)));
		return block;
	}

	public static void bootstrap() {
	}
}
