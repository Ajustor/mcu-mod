package com.mcumod.client.datagen;

import com.mcumod.core.suit.RingWalk;
import com.mcumod.phases.stark.platform.SuitRingBlock;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.client.renderer.item.properties.conditional.CustomModelDataProperty;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.EmptyModel;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.ArrayList;
import com.mcumod.phases.hela.HelaItems;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.outriders.OutriderItems;
import com.mcumod.phases.thanos.ThanosItems;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.village.McuVillagers;
import com.mcumod.phases.wakanda.block.DomeGeneratorBlock;
import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.phases.wakanda.dome.BaseDomeBlock;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.item.WakandaItems;
import com.mcumod.McuMod;
import com.mcumod.core.suit.PlatformCells;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.block.WorldTreeBlock;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.fabricmc.fabric.api.client.datagen.v1.provider.FabricModelProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import com.mcumod.phases.phase2.synth.CradleBlock;
import net.minecraft.world.item.Item;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.morag.LightFieldBlock;
import com.mcumod.phases.phase2.morag.LightRuneBlock;
import com.mcumod.phases.phase2.morag.MoragBlocks;
import com.mcumod.phases.phase3.asgard.AsgardBlocks;
import com.mcumod.phases.phase3.asgard.RainbowBridgeBlock;
import com.mcumod.phases.phase3.knowhere.DancingSaplingBlock;
import com.mcumod.phases.phase3.knowhere.KnowhereBlocks;
import com.mcumod.phases.phase3.knowhere.KnowhereItems;
import com.mcumod.phases.phase3.nidavellir.NidavellirBlocks;
import com.mcumod.phases.phase3.space.OxygenCompressorBlock;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.phase3.morag.Morag;
import com.mcumod.phases.phase3.morag.OrbStandBlock;
import com.mcumod.phases.phase3.vormir.VormirBlocks;
import com.mcumod.phases.dormammu.DormammuItems;
import com.mcumod.phases.phase3.nidavellir.StarCrucibleBlock;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.invasion.InvasionBlocks;
import com.mcumod.phases.invasion.InvasionItems;
import com.mcumod.phases.invasion.PortalDeviceBlock;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.AlarmBlock;
import com.mcumod.phases.story.world.HydraBlocks;
import com.mcumod.phases.story.world.StoryBlocks;
import com.mcumod.phases.story.world.TransmitterBlock;
import com.mcumod.phases.ultron.UltronItems;
import com.mcumod.phases.ultron.block.AssemblerBlock;
import com.mcumod.phases.ultron.block.CoreBlock;
import com.mcumod.phases.ultron.block.UltronBlocks;
import com.mcumod.phases.stark.ArcGeneratorBlock;
import com.mcumod.phases.stark.ParticleAcceleratorBlock;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlock;
import com.mcumod.phases.stark.jarvis.JarvisSensorBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.jarvis.JarvisSpeakerBlock;
import com.mcumod.phases.stark.line.ProductionLineBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.station.PodCells;
import com.mcumod.phases.stark.station.PodStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlock;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.renderer.block.dispatch.multipart.CombinedCondition;
import net.minecraft.client.renderer.block.dispatch.multipart.Condition;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Block states + item models. Flat sprites for materials; 3D models come from the generators in {@code tools/}.
 */
public class McuModelProvider extends FabricModelProvider {

	public McuModelProvider(FabricPackOutput output) {
		super(output);
	}

	@Override
	public void generateBlockStateModels(BlockModelGenerators blocks) {
		blocks.createTrivialCube(Phase1Blocks.ARMOR_GANTRY);
		// Models written by tools/gen_hero_assets.py.
		for (Block ore : Phase1Blocks.ores()) existing(blocks, ore);
		existing(blocks, Phase1Blocks.TESSERACT);
		existing(blocks, Phase1Blocks.MJOLNIR_ROCK);
		for (Block block : List.of(Phase1Blocks.VIOLET_VEIN, com.mcumod.phases.phase2.world.AetherBlocks.VEIN, com.mcumod.phases.phase2.world.AetherBlocks.LIGHT)) existing(blocks, block); // tools/gen_veins.py
		// tools/gen_fresco.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(Phase1Blocks.WORLD_TREE).with(PropertyDispatch.initial(WorldTreeBlock.PART, WorldTreeBlock.OPEN)
				.generate((part, open) -> BlockModelGenerators.plainVariant(McuMod.id("block/world_tree_" + part + (open && (part == WorldTreeBlock.LOW || part == WorldTreeBlock.UPPER) ? "_open" : "")))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		// tools/gen_morag.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(MoragBlocks.RUNE).with(PropertyDispatch.initial(LightRuneBlock.OPEN)
				.generate(open -> BlockModelGenerators.plainVariant(McuMod.id("block/morag_rune" + (open ? "_open" : ""))))));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(MoragBlocks.FIELD).with(PropertyDispatch.initial(LightFieldBlock.OPEN)
				.generate(open -> BlockModelGenerators.plainVariant(McuMod.id("block/morag_field" + (open ? "_open" : "")))))
				.with(PropertyDispatch.modify(LightFieldBlock.AXIS).select(Direction.Axis.X, BlockModelGenerators.NOP).select(Direction.Axis.Z, BlockModelGenerators.Y_ROT_90)));
		// tools/gen_morag_world.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(Morag.STAND).with(PropertyDispatch.initial(OrbStandBlock.HOLDS)
				.generate(holds -> BlockModelGenerators.plainVariant(McuMod.id("block/orb_stand" + (holds ? "" : "_empty"))))));
		existing(blocks, Phase3Blocks.HEART_SHAPED_HERB); // tools/gen_phase3_assets.py
		for (Block block : List.of(AsgardBlocks.GOLD, AsgardBlocks.TRIM, AsgardBlocks.PILLAR, AsgardBlocks.LEAVES, AsgardBlocks.SEA_FALL)) existing(blocks, block); // tools/gen_asgard_world.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(AsgardBlocks.BRIDGE).with(PropertyDispatch.initial(RainbowBridgeBlock.HUE)
				.generate(hue -> BlockModelGenerators.plainVariant(McuMod.id("block/rainbow_bridge_" + hue)))));
		VormirBlocks.all().forEach(block -> existing(blocks, block)); // tools/gen_vormir.py
		existing(blocks, VormirBlocks.ALTAR);
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(com.mcumod.phases.phase3.svartalfheim.Svartalfheim.ALTAR).with(PropertyDispatch.initial(com.mcumod.phases.phase3.svartalfheim.AetherAltarBlock.FULL)
				.generate(full -> BlockModelGenerators.plainVariant(McuMod.id("block/aether_altar" + (full ? "" : "_empty")))))); // tools/gen_svartalfheim.py
		// tools/gen_space.py
		for (Block block : List.of(SpaceBlocks.ROCK, SpaceBlocks.CRUST, SpaceBlocks.PALLADIUM_ORE, SpaceBlocks.VIBRANIUM_ORE)) existing(blocks, block);
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(SpaceBlocks.COMPRESSOR).with(PropertyDispatch.initial(OxygenCompressorBlock.BOTTLES, OxygenCompressorBlock.RUNNING)
				.generate((bottles, on) -> BlockModelGenerators.plainVariant(McuMod.id("block/oxygen_compressor_" + bottles + (on ? "_on" : ""))))));
		// tools/gen_knowhere.py
		KnowhereBlocks.all().forEach(block -> existing(blocks, block));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(KnowhereBlocks.BOARD, BlockModelGenerators.plainVariant(McuMod.id("block/bounty_board"))));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(KnowhereBlocks.SAPLING).with(PropertyDispatch.initial(DancingSaplingBlock.STEP)
				.generate(step -> BlockModelGenerators.plainVariant(McuMod.id("block/dancing_sapling_" + step)))));
		// tools/gen_cosmic.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(com.mcumod.phases.multiverse.MultiverseModule.BREACHER).with(PropertyDispatch.initial(com.mcumod.phases.multiverse.BreacherBlock.RUNNING)
				.generate(on -> BlockModelGenerators.plainVariant(McuMod.id("block/universe_breacher" + (on ? "_on" : ""))))).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(com.mcumod.phases.cosmic.LightEngineBlock.ENGINE).with(PropertyDispatch.initial(com.mcumod.phases.cosmic.LightEngineBlock.HEAT)
				.generate(heat -> BlockModelGenerators.plainVariant(McuMod.id("block/light_engine_" + (heat + 2) / 3)))));
		// tools/gen_nidavellir.py
		NidavellirBlocks.all().forEach(block -> existing(blocks, block));
		for (Block block : List.of(NidavellirBlocks.STAR_HEART, NidavellirBlocks.STAR_CRUST, NidavellirBlocks.IRIS, NidavellirBlocks.HANDLE)) existing(blocks, block);
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(NidavellirBlocks.CRUCIBLE).with(PropertyDispatch.initial(StarCrucibleBlock.FILL)
				.generate(fill -> BlockModelGenerators.plainVariant(McuMod.id("block/star_crucible" + new String[]{"", "_filled", "_molten"}[fill])))));
		existing(blocks, com.mcumod.phases.phase2.stone.RealityWallBlock.WALL); // tools/drawn_icons/stones.py
		// tools/gen_synth.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(Phase2Items.CRADLE).with(PropertyDispatch.initial(CradleBlock.PART, CradleBlock.CONTENT)
				.generate((part, content) -> BlockModelGenerators.plainVariant(McuMod.id("block/regeneration_cradle_" + part.getSerializedName() + "_" + content))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		for (McuVillagers.Job job : McuVillagers.all()) existing(blocks, job.block()); // tools/gen_villagers.py
		// tools/gen_hydra.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StoryBlocks.TRANSMITTER).with(PropertyDispatch.initial(TransmitterBlock.POST, TransmitterBlock.SILENT)
				.generate((post, silent) -> BlockModelGenerators.plainVariant(McuMod.id("block/transmitter_" + (silent ? "off" : post == Post.DRONE_FACTORY ? "ultron" : post.isHydra() ? "hydra" : "shield"))))));
		// tools/gen_hydra_base.py
		for (Block block : List.of(HydraBlocks.ALARM_LAMP, HydraBlocks.ALARM_SWITCH, HydraBlocks.SIREN)) {
			String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
			blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(AlarmBlock.LIT)
					.generate(lit -> BlockModelGenerators.plainVariant(McuMod.id("block/" + name + (lit && block != HydraBlocks.SIREN ? "_on" : ""))))).with(BlockModelGenerators.ROTATION_FACING));
		}
		existing(blocks, HydraBlocks.SEARCHLIGHT);
		existing(blocks, HydraBlocks.CHARGE);
		// tools/gen_ultron.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(UltronBlocks.CORE).with(PropertyDispatch.initial(CoreBlock.LIT)
				.generate(lit -> BlockModelGenerators.plainVariant(McuMod.id("block/sokovia_core_" + (lit ? "lit" : "off"))))));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(UltronBlocks.ASSEMBLER).with(PropertyDispatch.initial(AssemblerBlock.RUNNING)
				.generate(on -> BlockModelGenerators.plainVariant(McuMod.id("block/drone_assembler_" + (on ? "on" : "off"))))));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(UltronBlocks.SHELL, BlockModelGenerators.plainVariant(McuMod.id("block/drone_shell"))).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		wakanda(blocks);
		stark(blocks);
		accelerator(blocks);
		station(blocks);
		platform(blocks);
		ring(blocks);
		podStation(blocks);
		line(blocks);
		jarvis(blocks);
		com.mcumod.phases.dormammu.dark.DarkBlocks.all().forEach(block -> existing(blocks, block)); // tools/gen_dormammu.py
		// tools/gen_invasion.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionBlocks.PORTAL_DEVICE).with(PropertyDispatch.initial(PortalDeviceBlock.CONTENT, PortalDeviceBlock.ACTIVE)
				.generate((content, active) -> BlockModelGenerators.plainVariant(McuMod.id("block/portal_device_" + (content == PortalDeviceBlock.Content.EMPTY ? "empty" : active ? "active" : "ready"))))));
	}

	/** Written by tools/gen_wakanda.py, but for the stairs. */
	private static void wakanda(BlockModelGenerators blocks) {
		for (Block block : WakandaBlocks.cubes()) existing(blocks, block);
		existing(blocks, WakandaBlocks.BENCH);
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(WakandaBlocks.GENERATOR).with(PropertyDispatch.initial(DomeGeneratorBlock.ON)
				.generate(on -> BlockModelGenerators.plainVariant(McuMod.id("block/dome_generator" + (on ? "" : "_off"))))));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(BaseDomes.GENERATOR).with(PropertyDispatch.initial(BaseDomeBlock.REACTOR, BaseDomeBlock.ON)
				.generate((reactor, on) -> BlockModelGenerators.plainVariant(McuMod.id("block/base_dome_generator" + (on ? "_on" : reactor ? "_ready" : ""))))));
		TextureMapping clay = TextureMapping.cube(WakandaBlocks.CLAY);
		blocks.blockStateOutput.accept(BlockModelGenerators.createStairs(WakandaBlocks.STAIRS,
				BlockModelGenerators.plainVariant(ModelTemplates.STAIRS_INNER.create(WakandaBlocks.STAIRS, clay, blocks.modelOutput)),
				BlockModelGenerators.plainVariant(ModelTemplates.STAIRS_STRAIGHT.create(WakandaBlocks.STAIRS, clay, blocks.modelOutput)),
				BlockModelGenerators.plainVariant(ModelTemplates.STAIRS_OUTER.create(WakandaBlocks.STAIRS, clay, blocks.modelOutput))));
	}

	/** Written by tools/gen_arc_motor.py. */
	private static void stark(BlockModelGenerators blocks) {
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.GENERATOR).with(PropertyDispatch.initial(ArcGeneratorBlock.REACTOR, ArcGeneratorBlock.LIT)
				.generate((reactor, on) -> BlockModelGenerators.plainVariant(McuMod.id("block/arc_generator_" + reactor + (on && reactor > 0 ? "_on" : "")))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING_ALT)); // the housing of the model faces south
		MultiVariant straight = BlockModelGenerators.plainVariant(McuMod.id("block/stark_cable_straight"));
		// The joint is in all of them but the straight ones: a side without the one across, two sides of a corner, or nothing at all.
		List<Condition> joints = new ArrayList<>(List.of(cable()));
		MultiPartGenerator cable = MultiPartGenerator.multiPart(StarkBlocks.CABLE)
				.with(cable(Direction.NORTH, Direction.SOUTH), straight)
				.with(cable(Direction.EAST, Direction.WEST), straight.with(BlockModelGenerators.Y_ROT_90))
				.with(cable(Direction.UP, Direction.DOWN), straight.with(BlockModelGenerators.X_ROT_90));
		for (Direction side : Direction.values()) {
			VariantMutator turn = switch (side) {
				case NORTH -> BlockModelGenerators.NOP;
				case EAST -> BlockModelGenerators.Y_ROT_90;
				case SOUTH -> BlockModelGenerators.Y_ROT_180;
				case WEST -> BlockModelGenerators.Y_ROT_270;
				case UP -> BlockModelGenerators.X_ROT_270;
				case DOWN -> BlockModelGenerators.X_ROT_90;
			};
			BooleanProperty to = PipeBlock.PROPERTY_BY_DIRECTION.get(side);
			List<Condition> bent = new ArrayList<>(List.of(new ConditionBuilder().term(to, true).term(PipeBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite()), false).build()));
			for (Direction other : Direction.values()) {
				if (other.getAxis() == side.getAxis()) continue;
				bent.add(new ConditionBuilder().term(to, true).term(PipeBlock.PROPERTY_BY_DIRECTION.get(other), true).build());
			}
			cable.with(new ConditionBuilder().term(to, true), BlockModelGenerators.plainVariant(McuMod.id("block/stark_cable_arm")).with(turn))
					.with(new CombinedCondition(CombinedCondition.Operation.OR, bent), BlockModelGenerators.plainVariant(McuMod.id("block/stark_cable_collar")).with(turn));
			joints.addAll(bent);
		}
		blocks.blockStateOutput.accept(cable.with(new CombinedCondition(CombinedCondition.Operation.OR, joints), BlockModelGenerators.plainVariant(McuMod.id("block/stark_cable_core"))));
	}

	/** Joined on these sides and on no other. */
	private static Condition cable(Direction... sides) {
		ConditionBuilder all = new ConditionBuilder();
		for (Direction side : Direction.values()) all.term(PipeBlock.PROPERTY_BY_DIRECTION.get(side), List.of(sides).contains(side));
		return all.build();
	}

	/** Written by tools/gen_accelerator.py: at rest, working, and once the element is there. */
	private static void accelerator(BlockModelGenerators blocks) {
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.ACCELERATOR).with(PropertyDispatch.initial(ParticleAcceleratorBlock.STAGE)
				.generate(stage -> BlockModelGenerators.plainVariant(McuMod.id("block/particle_accelerator" + (stage == 0 ? "" : "_on"))))));
	}

	/** Written by tools/gen_jarvis_blocks.py: the server is all in its lower half, the others look north and are fixed to what is behind them. */
	private static void jarvis(BlockModelGenerators blocks) {
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.JARVIS_SERVER).with(PropertyDispatch.initial(JarvisServerBlock.HALF, JarvisServerBlock.STATE)
				.generate((half, state) -> BlockModelGenerators.plainVariant(McuMod.id("block/jarvis_server_" + (half == DoubleBlockHalf.UPPER ? "upper" : state.getSerializedName())))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.WORKSHOP).with(PropertyDispatch.initial(com.mcumod.phases.stark.craft.WorkshopBlock.WORKING)
				.generate(on -> BlockModelGenerators.plainVariant(McuMod.id("block/jarvis_workshop" + (on ? "_on" : ""))))).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.JARVIS_SPEAKER).with(PropertyDispatch.initial(JarvisSpeakerBlock.STATE)
				.generate(state -> BlockModelGenerators.plainVariant(McuMod.id("block/jarvis_speaker_" + state.getSerializedName())))).with(BlockModelGenerators.ROTATION_FACING));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.JARVIS_RELAY).with(PropertyDispatch.initial(JarvisRelayBlock.POWERED)
				.generate(on -> BlockModelGenerators.plainVariant(McuMod.id("block/jarvis_relay" + (on ? "_on" : ""))))).with(BlockModelGenerators.ROTATION_FACING));
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.JARVIS_SENSOR).with(PropertyDispatch.initial(JarvisSensorBlock.STATE)
				.generate(state -> BlockModelGenerators.plainVariant(McuMod.id("block/jarvis_sensor_" + state.getSerializedName())))).with(BlockModelGenerators.ROTATION_FACING));
	}

	/** Written by tools/gen_station.py: all of it is in the lower half, but the two holders that move. */
	private static void station(BlockModelGenerators blocks) {
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.STATION).with(PropertyDispatch.initial(SuitStationBlock.HALF)
				.generate(half -> BlockModelGenerators.plainVariant(McuMod.id("block/suit_station" + (half == SuitStationBlock.Half.LOWER ? "" : "_" + half.getSerializedName())))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
	}

	/**
	 * Written by tools/gen_platform.py: a quarter of the floor in each of the four blocks around the middle one, a strip in each of the four between
	 * them, the one of the entrance under glass, and a casing around it all. What moves is drawn by the block entity.
	 */
	private static void platform(BlockModelGenerators blocks) {
		VariantMutator[] turns = {BlockModelGenerators.NOP, BlockModelGenerators.Y_ROT_90, BlockModelGenerators.Y_ROT_180, BlockModelGenerators.Y_ROT_270};
		MultiPartGenerator all = MultiPartGenerator.multiPart(StarkBlocks.PLATFORM).with(BlockModelGenerators.plainVariant(McuMod.id("block/platform/casing")))
				.with(platform(0, 0), BlockModelGenerators.plainVariant(McuMod.id("block/platform/disc")));
		for (int turn = 0; turn < 4; turn++) {
			all.with(platform(PlatformCells.turnedX(1, 1, turn), PlatformCells.turnedZ(1, 1, turn)), BlockModelGenerators.plainVariant(McuMod.id("block/platform/floor")).with(turns[turn]));
			int x = PlatformCells.turnedX(0, 1, turn), z = PlatformCells.turnedZ(0, 1, turn);
			Direction side = Direction.getNearest(x, 0, z, Direction.NORTH);
			all.with(platform(x, z).term(SuitPlatformBlock.FACING, side), BlockModelGenerators.plainVariant(McuMod.id("block/platform/tray")).with(turns[turn]));
			all.with(platform(x, z).negatedTerm(SuitPlatformBlock.FACING, side), BlockModelGenerators.plainVariant(McuMod.id("block/platform/inlay")).with(turns[turn]));
		}
		blocks.blockStateOutput.accept(all);
	}

	/** Written by tools/gen_ring.py: a slot on each side, a line of light at both ends. The ring is drawn by the block entity. */
	private static void ring(BlockModelGenerators blocks) {
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.RING).with(PropertyDispatch.initial(SuitRingBlock.X, SuitRingBlock.Z)
				.generate((x, z) -> BlockModelGenerators.plainVariant(McuMod.id("block/ring/floor_" + x + (z == 0 ? "_in" : z == RingWalk.LENGTH - 1 ? "_out" : z % 2 == 0 ? "_lit" : "")))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
	}

	/** Written by tools/gen_podstation.py: all that stands still is drawn by two of its twelve blocks, the crown by the upper one. The block entity draws the rest. */
	private static void podStation(BlockModelGenerators blocks) {
		MultiPartGenerator all = MultiPartGenerator.multiPart(StarkBlocks.POD_STATION).with(BlockModelGenerators.plainVariant(McuMod.id("block/podstation/empty")));
		Map<Direction, VariantMutator> turns = Map.of(Direction.NORTH, BlockModelGenerators.NOP, Direction.EAST, BlockModelGenerators.Y_ROT_90, Direction.SOUTH, BlockModelGenerators.Y_ROT_180, Direction.WEST, BlockModelGenerators.Y_ROT_270);
		for (Direction front : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) for (String part : List.of("base", "frame", "crown")) {
			all.with(new ConditionBuilder().term(PodStationBlock.FACING, front).term(PodStationBlock.X, PodCells.mainX(front)).term(PodStationBlock.Z, PodCells.mainZ(front)).term(PodStationBlock.Y, part.equals("crown") ? 2 : 0),
					BlockModelGenerators.plainVariant(McuMod.id("block/podstation/" + part)).with(turns.get(front)));
		}
		blocks.blockStateOutput.accept(all);
	}

	/** Written by tools/gen_line.py: five of its blocks, over the ground at the back, draw all that never moves; the others are there to be bumped into. */
	private static void line(BlockModelGenerators blocks) {
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(StarkBlocks.LINE).with(PropertyDispatch.initial(ProductionLineBlock.X, ProductionLineBlock.Y, ProductionLineBlock.Z)
				.generate((x, y, z) -> BlockModelGenerators.plainVariant(McuMod.id("block/line/" + (y == 1 && z == 1 ? "bench_" + x : "cell")))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
	}

	/** One of its blocks, counted from the middle. */
	private static ConditionBuilder platform(int x, int z) {
		return new ConditionBuilder().term(SuitPlatformBlock.X, x + PlatformCells.REACH).term(SuitPlatformBlock.Z, z + PlatformCells.REACH);
	}

	private static void existing(BlockModelGenerators blocks, Block block) {
		blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block,
				BlockModelGenerators.plainVariant(ModelLocationUtils.getModelLocation(block))));
	}

	@Override
	public void generateItemModels(ItemModelGenerators items) {
		for (Item reactor : Phase1Items.reactors()) items.itemModelOutput.accept(reactor,
				ItemModelUtils.plainModel(McuMod.id("item/" + BuiltInRegistries.ITEM.getKey(reactor).getPath()))); // tools/gen_reactors.py
		// 3D models written by tools/gen_shield_model.py; only the resting/guarding switch is generated here.
		items.itemModelOutput.accept(Phase1Items.VIBRANIUM_SHIELD, ItemModelUtils.conditional(ItemModelUtils.isUsingItem(),
				ItemModelUtils.plainModel(McuMod.id("item/vibranium_shield_blocking")),
				ItemModelUtils.plainModel(McuMod.id("item/vibranium_shield"))));
		for (Item flat : List.of(Phase1Items.RAW_PALLADIUM, Phase1Items.PALLADIUM_INGOT, Phase1Items.RAW_TITANIUM,
				Phase1Items.TITANIUM_INGOT, Phase1Items.GOLD_TITANIUM_INGOT, Phase1Items.RAW_VIBRANIUM,
				Phase1Items.VIBRANIUM_INGOT, Phase1Items.REPULSOR_EMITTER, Phase1Items.SUPER_SOLDIER_SERUM, Phase1Items.GAMMA_SERUM)) {
			items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM);
		}
		for (Item flat : Phase2Items.all()) if (flat != Phase2Items.ICER && flat != Phase2Items.GRAPPLE_GUN) items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM);
		for (Item gun : List.of(Phase2Items.ICER, Phase2Items.GRAPPLE_GUN)) flatGun(items, gun);
		for (Item scepter : List.of(Phase2Items.LOKI_SCEPTER, Phase2Items.SCEPTER_EMPTY)) items.itemModelOutput.accept(scepter,
				ItemModelUtils.plainModel(McuMod.id("item/" + BuiltInRegistries.ITEM.getKey(scepter).getPath()))); // tools/gen_scepter.py
		items.itemModelOutput.accept(Phase2Items.INFINITY_GAUNTLET, ItemModelUtils.select(new DisplayContext(), gauntlet("infinity_gauntlet_worn", "infinity_gauntlet_worn_"),
				ItemModelUtils.when(List.of(ItemDisplayContext.GUI, ItemDisplayContext.GROUND, ItemDisplayContext.FIXED), gauntlet("infinity_gauntlet", "infinity_gauntlet_"))));
		ModelTemplates.FLAT_ITEM.create(McuMod.id("item/infinity_gauntlet"), TextureMapping.layer0(Phase2Items.INFINITY_GAUNTLET), items.modelOutput);
		items.itemModelOutput.accept(Phase2Items.CRADLE_ITEM, ItemModelUtils.plainModel(McuMod.id("item/regeneration_cradle")));
		items.generateFlatItem(McuVillagers.MYSTIC_TOME, ModelTemplates.FLAT_ITEM);
		items.generateFlatItem(com.mcumod.phases.loki.LokiModule.GRIMOIRE, ModelTemplates.FLAT_ITEM);
		items.generateFlatItem(com.mcumod.phases.skull.SkullModule.FLAWED_SERUM, ModelTemplates.FLAT_ITEM);
		items.generateFlatItem(com.mcumod.phases.winter.WinterModule.SERUM, ModelTemplates.FLAT_ITEM);
		for (Item flat : Phase3Items.all()) items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM);
		for (Item disc : new Item[]{Phase3Items.BLUE_DISC, Phase3Items.RED_DISC}) items.generateFlatItem(disc, ModelTemplates.FLAT_ITEM);
		items.itemModelOutput.accept(com.mcumod.phases.cosmic.LightEngineBlock.ENGINE.asItem(), ItemModelUtils.plainModel(McuMod.id("block/light_engine_0")));
		items.itemModelOutput.accept(com.mcumod.phases.multiverse.MultiverseModule.BREACHER.asItem(), ItemModelUtils.plainModel(McuMod.id("block/universe_breacher")));
		items.itemModelOutput.accept(SpaceBlocks.COMPRESSOR.asItem(), ItemModelUtils.plainModel(McuMod.id("block/oxygen_compressor_2")));
		items.itemModelOutput.accept(StarkBlocks.GENERATOR.asItem(), ItemModelUtils.select(new DisplayContext(), ItemModelUtils.plainModel(McuMod.id("block/arc_generator_0")),
				ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(McuMod.id("block/arc_generator_item"))))); // tools/gen_arc_motor.py
		items.itemModelOutput.accept(StarkBlocks.CABLE.asItem(), ItemModelUtils.plainModel(McuMod.id("block/stark_cable_item")));
		items.itemModelOutput.accept(StarkBlocks.ACCELERATOR.asItem(), ItemModelUtils.plainModel(McuMod.id("block/particle_accelerator_on"))); // tools/gen_accelerator.py
		items.itemModelOutput.accept(StarkItems.NEW_ELEMENT, ItemModelUtils.composite(ItemModelUtils.plainModel(McuMod.id("item/new_element")),
				ItemModelUtils.specialModel(McuMod.id("item/new_element"), new com.mcumod.client.render.stark.NewElementGlow.Unbaked())));
		for (Item circuit : StarkItems.circuits()) items.generateFlatItem(circuit, ModelTemplates.FLAT_ITEM);
		items.itemModelOutput.accept(StarkBlocks.RING.asItem(), ItemModelUtils.plainModel(McuMod.id("block/ring/item"))); // tools/gen_ring.py
		items.itemModelOutput.accept(StarkBlocks.PLATFORM.asItem(), ItemModelUtils.plainModel(McuMod.id("block/platform/item"))); // tools/gen_platform.py
		items.itemModelOutput.accept(StarkBlocks.POD_STATION.asItem(), ItemModelUtils.plainModel(McuMod.id("block/podstation/item"))); // tools/gen_podstation.py
		items.itemModelOutput.accept(StarkBlocks.LINE.asItem(), ItemModelUtils.plainModel(McuMod.id("block/line/item"))); // tools/gen_line.py
		items.itemModelOutput.accept(StarkBlocks.STATION.asItem(), ItemModelUtils.plainModel(McuMod.id("block/suit_station_item")));
		for (Block block : List.of(StarkBlocks.JARVIS_SERVER, StarkBlocks.JARVIS_SPEAKER, StarkBlocks.JARVIS_RELAY, StarkBlocks.JARVIS_SENSOR, StarkBlocks.WORKSHOP)) {
			items.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(McuMod.id("block/" + BuiltInRegistries.BLOCK.getKey(block).getPath() + "_item")));
		}
		items.itemModelOutput.accept(AsgardBlocks.BRIDGE.asItem(), ItemModelUtils.plainModel(McuMod.id("block/rainbow_bridge_4")));
		items.itemModelOutput.accept(Phase3Blocks.HEART_SHAPED_HERB_ITEM, ItemModelUtils.plainModel(McuMod.id("item/heart_shaped_herb")));
		items.itemModelOutput.accept(Phase2Items.MARK_5_CASE, ItemModelUtils.plainModel(McuMod.id("item/mark5_case"))); // tools/gen_carriers.py
		items.itemModelOutput.accept(Phase1Items.MJOLNIR, ItemModelUtils.plainModel(McuMod.id("item/mjolnir")));
		items.itemModelOutput.accept(Phase3Items.STORMBREAKER, ItemModelUtils.plainModel(McuMod.id("item/stormbreaker"))); // tools/gen_asgard_assets.py
		// tools/gen_hydra.py
		for (Item gun : List.of(StoryItems.HYDRA_RIFLE, StoryItems.HYDRA_CANNON, StoryItems.HYDRA_PISTOL, StoryItems.SHIELD_PISTOL, StoryItems.SKULL_PISTOL, StoryItems.LOKI_DAGGER)) items.itemModelOutput.accept(gun,
				ItemModelUtils.plainModel(McuMod.id("item/" + BuiltInRegistries.ITEM.getKey(gun).getPath())));
		for (Item flat : List.of(StoryItems.TESSERACT_CELL, StoryItems.FURY_PAGER, StoryItems.HYDRA_INSIGNIA)) items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM);
		// tools/gen_knowhere.py
		items.itemModelOutput.accept(KnowhereItems.QUAD_BLASTER, ItemModelUtils.plainModel(McuMod.id("item/quad_blaster")));
		items.itemModelOutput.accept(KnowhereBlocks.SAPLING.asItem(), ItemModelUtils.plainModel(McuMod.id("block/dancing_sapling_0")));
		for (Item flat : List.of(KnowhereItems.UNITS, KnowhereItems.SHIP_PLATING, KnowhereItems.SHIP_ENGINE, KnowhereItems.SHIP_HOLD, KnowhereItems.ORLONI_SKEWER, KnowhereItems.NEBULA_BREW, KnowhereItems.CASSETTE_PLAYER))
			items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM);
		// tools/gen_invasion.py
		for (Item solid : List.of(InvasionItems.CHITAURI_RIFLE, InvasionItems.CHITAURI_LANCE, InvasionItems.LEVIATHAN_TROPHY)) items.itemModelOutput.accept(solid,
				ItemModelUtils.plainModel(McuMod.id("item/" + BuiltInRegistries.ITEM.getKey(solid).getPath())));
		items.generateFlatItem(InvasionItems.CHITAURI_METAL, ModelTemplates.FLAT_ITEM);
		items.itemModelOutput.accept(InvasionBlocks.PORTAL_DEVICE_ITEM, ItemModelUtils.plainModel(McuMod.id("block/portal_device_empty")));
		items.generateFlatItem(UltronItems.ULTRON_CORE, ModelTemplates.FLAT_ITEM);
		for (Item flat : List.of(DormammuItems.SEAL, DormammuItems.PAGES, DormammuItems.BOOK)) items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM); // tools/gen_dormammu.py
		items.itemModelOutput.accept(WakandaItems.SPEAR, ItemModelUtils.plainModel(McuMod.id("item/wakandan_spear"))); // tools/gen_wakanda.py
		items.itemModelOutput.accept(OutriderItems.SPEAR, ItemModelUtils.select(new DisplayContext(), ItemModelUtils.plainModel(McuMod.id("item/proxima_spear")), // tools/gen_outriders.py
				ItemModelUtils.when(List.of(ItemDisplayContext.GUI, ItemDisplayContext.GROUND, ItemDisplayContext.FIXED), ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(McuMod.id("item/proxima_spear_icon"),
						TextureMapping.layer0(new Material(McuMod.id("item/proxima_spear_icon"))), items.modelOutput)))));
		items.itemModelOutput.accept(ThanosItems.BLADE, ItemModelUtils.select(new DisplayContext(), ItemModelUtils.plainModel(McuMod.id("item/thanos_blade")), // tools/gen_thanos.py
				ItemModelUtils.when(List.of(ItemDisplayContext.GUI, ItemDisplayContext.GROUND, ItemDisplayContext.FIXED), ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(McuMod.id("item/thanos_blade_icon"),
						TextureMapping.layer0(new Material(McuMod.id("item/thanos_blade_icon"))), items.modelOutput)))));
		items.itemModelOutput.accept(OctopusItems.ARMS, ItemModelUtils.select(new DisplayContext(), ItemModelUtils.specialModel(McuMod.id("item/octopus_arms_held"), new com.mcumod.client.render.octopus.ArmsItem.Unbaked()), // tools/gen_octopus.py
				ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(OctopusItems.ARMS, TextureMapping.layer0(OctopusItems.ARMS), items.modelOutput)))));
		for (Item flat : List.of(com.mcumod.phases.falcon.FalconItems.PLANS, com.mcumod.phases.falcon.FalconItems.WINGS)) items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM); // tools/drawn_icons/falcon.py
		for (Item flat : com.mcumod.phases.hawkeye.HawkeyeItems.flat()) items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM); // tools/drawn_icons/hawkeye.py
		bow(items, com.mcumod.phases.hawkeye.HawkeyeItems.BOW);
		for (Item part : List.of(OctopusItems.MECHANICAL_ARM, OctopusItems.HARNESS)) items.generateFlatItem(part, ModelTemplates.FLAT_ITEM);
		items.generateFlatItem(OutriderItems.AMPLIFIER, ModelTemplates.FLAT_ITEM);
		items.itemModelOutput.accept(HelaItems.NECROSWORD, ItemModelUtils.plainModel(McuMod.id("item/necrosword"))); // tools/gen_hela.py
		for (Item piece : Phase1Items.allSuitPieces()) {
			items.generateFlatItem(piece, ModelTemplates.FLAT_ITEM);
		}
	}

	/** Held as the game holds its own. */
	private static void bow(ItemModelGenerators items, Item bow) {
		JsonObject model = new JsonObject(), textures = new JsonObject();
		String path = "item/" + BuiltInRegistries.ITEM.getKey(bow).getPath();
		textures.addProperty("layer0", McuMod.id(path).toString());
		model.addProperty("parent", "minecraft:item/bow");
		model.add("textures", textures);
		items.modelOutput.accept(McuMod.id(path), () -> model);
		items.itemModelOutput.accept(bow, ItemModelUtils.plainModel(McuMod.id(path)));
	}

	/** A pistol drawn from the side, its muzzle to the right: in a hand it is turned to point ahead, and made as thick as it should be. The game mirrors what it is given for the left hand. */
	private static void flatGun(ItemModelGenerators items, Item gun) {
		JsonObject model = new JsonObject(), textures = new JsonObject(), display = new JsonObject();
		String path = "item/" + BuiltInRegistries.ITEM.getKey(gun).getPath();
		textures.addProperty("layer0", McuMod.id(path).toString());
		for (boolean right : new boolean[]{true, false}) {
			String hand = right ? "_righthand" : "_lefthand";
			display.add("thirdperson" + hand, held(right, 0f, 0f, -0.5f));
			display.add("firstperson" + hand, held(right, 1f, 4.2f, 0.2f));
		}
		model.addProperty("parent", "minecraft:item/generated");
		model.add("textures", textures);
		model.add("display", display);
		items.modelOutput.accept(McuMod.id(path), () -> model);
		items.itemModelOutput.accept(gun, ItemModelUtils.plainModel(McuMod.id(path)));
	}

	private static JsonObject held(boolean right, float x, float y, float z) {
		JsonObject one = new JsonObject();
		one.add("rotation", numbers(0f, right ? 90f : -90f, 0f));
		one.add("translation", numbers(x, y, z));
		one.add("scale", numbers(0.42f, 0.42f, 1.3f));
		return one;
	}

	private static JsonArray numbers(float... all) {
		JsonArray array = new JsonArray();
		for (float one : all) array.add(one);
		return array;
	}

	/** The glove, and each gem it holds: flags of the custom model data, in the order of the stones (tools/gen_gauntlet.py). */
	private static ItemModel.Unbaked gauntlet(String glove, String gem) {
		List<ItemModel.Unbaked> parts = new ArrayList<>();
		parts.add(ItemModelUtils.plainModel(McuMod.id("item/" + glove)));
		for (InfinityStone stone : InfinityStone.values()) {
			parts.add(ItemModelUtils.conditional(new CustomModelDataProperty(stone.ordinal()),
					ItemModelUtils.plainModel(McuMod.id("item/" + gem + stone.name().toLowerCase(Locale.ROOT))), new EmptyModel.Unbaked()));
		}
		return ItemModelUtils.composite(parts.toArray(ItemModel.Unbaked[]::new));
	}
}
