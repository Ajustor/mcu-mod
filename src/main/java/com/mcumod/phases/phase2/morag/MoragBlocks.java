package com.mcumod.phases.phase2.morag;

import com.mcumod.phases.phase1.block.Phase1Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** What only the ruins of Morag are made of. Broken, both are lost: their light does not travel. */
public final class MoragBlocks {

	public static final Block FIELD = Phase1Blocks.block("morag_field", LightFieldBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.DIAMOND).strength(3f, 1200f).noLootTable().noOcclusion().pushReaction(PushReaction.IMMOVEABLE).sound(SoundType.AMETHYST).lightLevel(s -> s.getValue(LightBlock.OPEN) ? 0 : 11));
	public static final Block RUNE = Phase1Blocks.block("morag_rune", LightRuneBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.WARPED_STEM).strength(1.5f, 6f).noLootTable().pushReaction(PushReaction.IMMOVEABLE).sound(SoundType.STONE).lightLevel(s -> s.getValue(LightBlock.OPEN) ? 0 : 6));

	private MoragBlocks() {
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}
}
