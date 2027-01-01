package com.mcumod.phases.symbiote;

import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;

/** A small black rock at the bottom of a burnt bowl, open on one side. Something in it is alive. */
public record BlackMeteoriteFeature() implements Place {

	public static final MapCodec<BlackMeteoriteFeature> CODEC = MapCodec.unit(new BlackMeteoriteFeature());
	private static final double BOWL = 11, FLAT = 7, ROCK = 4.2;
	private static final int DEEP = 3;
	private static final List<Block> STONES = List.of(Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.OBSIDIAN, Blocks.COAL_BLOCK), BURNT = List.of(Blocks.COARSE_DIRT, Blocks.BLACKSTONE, Blocks.GRAVEL, Blocks.TUFF);

	@Override
	public MapCodec<BlackMeteoriteFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean suits(Ground ground) {
		return ground.spread(10) <= 7 && ground.spread(16) <= 11;
	}

	@Override
	public int dry() {
		return 14;
	}

	@Override
	public int depth() {
		return 7;
	}

	@Override
	public void draw(Sketch s) {
		s.clear(0, 0, BOWL + 2);
		Sketch.disc(0, 0, BOWL + 3, (x, z) -> {
			double far = Math.sqrt(x * x + z * z), wall = Math.max(0, (far - FLAT) / (BOWL - FLAT));
			// Flat around the rock: one walks in.
			double feet = wall < 1 ? -DEEP * (1 - wall * wall) : Math.max(0, 1.2 - Math.abs(far - BOWL - 1));
			s.land(x, z, feet, far < BOWL ? 1 : Math.max(0, 1 - (far - BOWL) / 3));
			if (far < BOWL - 1 + 3 * s.grain.at(x, z)) s.soil(x, z, s.grain.pick(BURNT, x, 1, z), Blocks.COARSE_DIRT);
		});
		for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = -4; y <= 5; y++) {
			double far = Math.sqrt(x * x + y * y * 1.15 + z * z);
			if (far > ROCK + 0.7 * s.grain.at(x, y + 9, z) - 0.3) continue;
			// The heart, and the way in from the south.
			boolean open = y >= 0 && y <= 2 && (Math.abs(x) <= 1 && z >= 0 || x * x + z * z <= (y < 2 ? 5 : 2));
			if (open) s.put(x, y - DEEP, z, Blocks.AIR);
			else s.put(x, y - DEEP, z, s.grain.pick(STONES, x, y, z));
		}
		s.fill(-1, -DEEP - 1, -1, 1, -DEEP - 1, 5, Blocks.BLACKSTONE);
		s.air(-1, -DEEP, 3, 1, -DEEP + 2, 6);
		s.then(0, -DEEP, 0, BlackMeteoriteFeature::egg);
	}

	private static void egg(WorldGenLevel level, BlockPos pos, Rotation turn) {
		SymbioteMass mass = SymbioteEntities.MASS.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (mass == null) return;
		mass.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
		mass.setPersistenceRequired();
		level.addFreshEntity(mass);
	}
}
