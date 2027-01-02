package com.mcumod.phases.phase3.morag;

import com.mcumod.McuMod;
import com.mcumod.phases.multiverse.Universes;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Morag: a sea under a storm that does not end, and a temple the tide uncovers. One breathes there; only ships go there. */
public final class Morag {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("morag"));
	/** Where the Orb waits. Nobody breaks it, nobody carries it away. */
	public static final Block STAND = block("orb_stand", OrbStandBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_STEM).strength(-1f, 3600000f).noLootTable()
			.noOcclusion().pushReaction(PushReaction.IMMOVEABLE).sound(SoundType.STONE).randomTicks().lightLevel(s -> s.getValue(OrbStandBlock.HOLDS) ? 9 : 0));

	private Morag() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("morag"), MoragGenerator.CODEC);
		TideKeeper.register();
		OrbStandBlock.register();
		KorathHunt.register();
	}

	public static boolean isMorag(Level level) {
		return Universes.is(level, KEY);
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}
}
