package com.mcumod.phases.phase2.world;

import com.mcumod.McuMod;
import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mojang.serialization.MapCodec;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Where Bor hid the Aether: a split black spire bleeding red, see {@link MonolithPlan}. The stone inside is bare: bring a containment orb. */
public record DarkMonolithFeature() implements Place {

	public static final MapCodec<DarkMonolithFeature> CODEC = MapCodec.unit(new DarkMonolithFeature());

	@Override
	public MapCodec<DarkMonolithFeature> codec() {
		return CODEC;
	}

	/** Which of them stands there, by the seed of its place. */
	public static String kind(Sketch sketch) {
		return MonolithPlan.kind(sketch).name().toLowerCase(Locale.ROOT);
	}

	@Override
	public boolean suits(Ground ground) {
		return ground.spread(12) <= 15 && ground.spread(20) <= 25;
	}

	@Override
	public int dry() {
		return 21;
	}

	@Override
	public int depth() {
		return -MonolithPlan.FLOOR + 1;
	}

	@Override
	public void draw(Sketch sketch) {
		BlockState light = AetherBlocks.LIGHT.defaultBlockState();
		MonolithPlan.Held held = MonolithPlan.draw(sketch, MonolithPlan.kind(sketch), AetherBlocks.VEIN, light, light.setValue(AetherLightBlock.HEART, true));
		sketch.then(MonolithPlan.MIDDLE, MonolithPlan.FLOOR + 1, 0, DarkMonolithFeature::chest);
		List<AetherLightBlockEntity.Stone> stones = held.adrift();
		BlockPos middle = sketch.turned(held.heart().getX(), held.heart().getY(), held.heart().getZ());
		List<BlockPos> hung = held.floating().stream().filter(at -> sketch.get(at.getX(), at.getY(), at.getZ()) != null).map(at -> sketch.turned(at.getX(), at.getY(), at.getZ()).subtract(middle))
				.sorted(Comparator.comparingInt(BlockPos::getY)).toList();
		sketch.then(held.heart().getX(), held.heart().getY(), held.heart().getZ(), (level, pos, turn) -> {
			if (level.getBlockEntity(pos) instanceof AetherLightBlockEntity heart) heart.hold(stones, hung);
		});
	}

	private static void chest(WorldGenLevel level, BlockPos pos, Rotation turn) {
		RandomSource random = RandomSource.create(Double.doubleToLongBits(new Grain(level.getSeed()).at(pos.getX(), pos.getY(), pos.getZ())));
		RandomizableContainer.setBlockEntityLootTable(level, random, pos, ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/dark_monolith")));
	}
}
