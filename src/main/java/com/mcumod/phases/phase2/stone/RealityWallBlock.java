package com.mcumod.phases.phase2.stone;

import com.mcumod.McuMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Matter that is only there for a while: it goes by itself, also after the world was closed in between. No item, and nothing to pick up. */
public final class RealityWallBlock extends Block {

	static final int LASTS = 300;
	private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, McuMod.id("reality_wall"));
	public static final Block WALL = Registry.register(BuiltInRegistries.BLOCK, KEY, new RealityWallBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
			.strength(8f, 1200f).noLootTable().pushReaction(PushReaction.IMMOVEABLE).lightLevel(s -> 6).sound(SoundType.AMETHYST).setId(KEY)));

	private RealityWallBlock(Properties properties) {
		super(properties);
	}

	static void bootstrap() {
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
		super.onPlace(state, level, pos, before, moved);
		if (!level.isClientSide()) level.scheduleTick(pos, this, LASTS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		level.removeBlock(pos, false);
		level.sendParticles(ParticleTypes.CRIMSON_SPORE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.01);
	}
}
