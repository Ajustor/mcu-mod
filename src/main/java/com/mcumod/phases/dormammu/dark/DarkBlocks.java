package com.mcumod.phases.dormammu.dark;

import com.mcumod.McuMod;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What the Dark Dimension is made of. Nothing there can be broken nor taken home, hence no items. Ids are frozen. */
public final class DarkBlocks {

	public static final Block STONE = block("dark_stone", MapColor.COLOR_BLACK, 0);
	/** Veined with light. */
	public static final Block CRUST = block("dark_crust", MapColor.COLOR_PURPLE, 7);
	public static final Block FILAMENT = block("dark_filament", MapColor.COLOR_MAGENTA, 12);
	/** The spheres, of two makes. */
	public static final Block ORB = block("dark_orb", MapColor.COLOR_LIGHT_BLUE, 9);
	public static final Block EMBER = block("dark_ember", MapColor.COLOR_ORANGE, 10);

	private DarkBlocks() {
	}

	public static List<Block> all() {
		return List.of(STONE, CRUST, FILAMENT, ORB, EMBER);
	}

	private static Block block(String name, MapColor colour, int light) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, new Block(BlockBehaviour.Properties.of().mapColor(colour).strength(-1f, 3600000f).noLootTable()
				.sound(SoundType.SCULK).lightLevel(state -> light).setId(key)));
	}

	public static void bootstrap() {
	}
}
