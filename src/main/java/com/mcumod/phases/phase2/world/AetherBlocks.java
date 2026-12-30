package com.mcumod.phases.phase2.world;

import com.mcumod.McuMod;
import com.mcumod.core.McuSounds;
import com.mcumod.core.world.VeinBlock;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** What the monolith is made of that nothing else is. Pictures and models: tools/gen_veins.py. */
public final class AetherBlocks {

	/** The red that beats in the stone. */
	public static final VeinBlock VEIN = (VeinBlock) Phase1Blocks.block("red_vein", p -> new VeinBlock(p, new DustParticleOptions(0xE0201A, 0.7f), new VeinBlock.Voice(McuSounds.AETHER_PULSE, 0.45f, 0.95f, 1.05f, 110)),
			BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).strength(4f, 6f).noLootTable().lightLevel(state -> 10).sound(SoundType.POLISHED_DEEPSLATE));
	/** What pours out between the two halves. One goes through it, and any hand puts it out. */
	public static final AetherLightBlock LIGHT = (AetherLightBlock) Phase1Blocks.block("aether_light", p -> new AetherLightBlock(p, new DustParticleOptions(0xFF3A22, 1.1f), new VeinBlock.Voice(McuSounds.AETHER_WHISPER, 0.5f, 0.85f, 1.05f, 150)),
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.4f).noLootTable().noCollision().noOcclusion().lightLevel(state -> 14).pushReaction(PushReaction.POPPED).sound(SoundType.AMETHYST_CLUSTER));
	public static final BlockEntityType<AetherLightBlockEntity> LIGHT_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("aether_light"),
			FabricBlockEntityTypeBuilder.create(AetherLightBlockEntity::new, LIGHT).build());

	private AetherBlocks() {
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}
}
