package com.mcumod.phases.ultron.block;

import com.mcumod.McuMod;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** No items: only structures place them. Ids are frozen. */
public final class UltronBlocks {

	/** The engine of the town, in its church. */
	public static final Block CORE = register("sokovia_core", CoreBlock::new, metal().strength(-1f, 3600000f).noLootTable().lightLevel(s -> s.getValue(CoreBlock.LIT) ? 15 : 5));
	/** What puts the drones together. */
	public static final Block ASSEMBLER = register("drone_assembler", AssemblerBlock::new, metal().strength(-1f, 3600000f).noLootTable().lightLevel(s -> s.getValue(AssemblerBlock.RUNNING) ? 11 : 0));
	/** One that nobody woke up. */
	public static final Block SHELL = register("drone_shell", ShellBlock::new, metal().strength(3f, 6f).requiresCorrectToolForDrops());

	private UltronBlocks() {
	}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).noOcclusion().sound(SoundType.NETHERITE_BLOCK);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	public static void bootstrap() {
	}
}
