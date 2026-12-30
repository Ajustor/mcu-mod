package com.mcumod.phases.story.world;

import com.mcumod.McuMod;
import com.mcumod.core.world.VeinBlock;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import java.util.List;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What only the base of HYDRA has. No item: only the place puts them there. Pictures and models: tools/gen_hydra_base.py. */
public final class HydraBlocks {

	public static final Block ALARM_LAMP = alarm("alarm_lamp", AlarmBlock.Kind.LAMP, 9), SIREN = alarm("siren", AlarmBlock.Kind.SIREN, 0), ALARM_SWITCH = alarm("alarm_switch", AlarmBlock.Kind.SWITCH, 6);
	public static final Block SEARCHLIGHT = Phase1Blocks.block("searchlight", SearchlightBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3f, 6f).noLootTable().noOcclusion().lightLevel(state -> state.getValue(SearchlightBlock.LIT) ? 12 : 0).sound(SoundType.METAL));
	/** Blue, and never still. */
	public static final ChargeBlock CHARGE = (ChargeBlock) Phase1Blocks.block("unstable_charge", p -> new ChargeBlock(p, new DustParticleOptions(0x57B8FF, 0.9f), new VeinBlock.Voice(SoundEvents.BEACON_AMBIENT, 0.6f, 1.3f, 1.6f, 70)),
			BlockBehaviour.Properties.of().mapColor(MapColor.DIAMOND).strength(6f, 1200f).noLootTable().lightLevel(state -> 14).sound(SoundType.AMETHYST));

	public static final BlockEntityType<AlarmBlockEntity> ALARM_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("alarm"),
			FabricBlockEntityTypeBuilder.create(AlarmBlockEntity::new, ALARM_LAMP, ALARM_SWITCH).build());
	public static final BlockEntityType<SearchlightBlockEntity> SEARCHLIGHT_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("searchlight"),
			FabricBlockEntityTypeBuilder.create(SearchlightBlockEntity::new, SEARCHLIGHT).build());

	private HydraBlocks() {
	}

	public static List<Block> all() {
		return List.of(ALARM_LAMP, SIREN, ALARM_SWITCH, SEARCHLIGHT, CHARGE);
	}

	private static Block alarm(String name, AlarmBlock.Kind kind, int light) {
		return Phase1Blocks.block(name, p -> new AlarmBlock(p, kind), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2f, 6f).noLootTable().noOcclusion()
				.lightLevel(state -> state.getValue(AlarmBlock.LIT) ? light : 0).sound(SoundType.METAL));
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}
}
