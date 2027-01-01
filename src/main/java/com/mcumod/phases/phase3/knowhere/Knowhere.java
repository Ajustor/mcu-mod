package com.mcumod.phases.phase3.knowhere;

import com.mcumod.McuMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** The free port in the head of a dead god, where everything is for sale. One gets there by ship, or by flying through space. */
public final class Knowhere {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("knowhere"));
	public static final BlockPos ARRIVAL = new BlockPos(0, KnowherePlan.GROUND, KnowherePlan.LAND_Z);
	/** Facing the street. */
	static final float NORTH = 180f;

	private Knowhere() {
	}

	public static void register() {
		KnowhereBlocks.bootstrap();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("knowhere"), KnowhereGenerator.CODEC);
	}

	public static boolean isKnowhere(Level level) {
		return level.dimension().equals(KEY);
	}
}
