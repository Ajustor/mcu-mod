package com.mcumod.phases.phase2.world;

import com.mcumod.phases.phase1.world.MeteoritePictures;
import net.minecraft.world.level.block.Blocks;

/** Pictures of the monolith without the game: the same words as for {@link MeteoritePictures}. The stones that move are not on them. */
public final class MonolithPictures {

	private MonolithPictures() {
	}

	public static void main(String[] args) throws Exception {
		MeteoritePictures.take(args, (s, kind) -> MonolithPlan.draw(s, MonolithPlan.Kind.valueOf(kind), Blocks.OCHRE_FROGLIGHT, Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState(), Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState()));
	}
}
