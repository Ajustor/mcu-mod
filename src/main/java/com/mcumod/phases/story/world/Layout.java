package com.mcumod.phases.story.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;

/**
 * What a base that follows its land tells its transmitter: where everything ended up, counted from the transmitter. Those whose numbers never
 * change, and all that stood before such bases existed, have none and go by their {@link Post}.
 *
 * @param origin   the middle of the place, where feet are
 * @param lamps    what turns red when somebody was seen, switches included
 * @param sirens   what one hears then
 * @param light    the lamp that sweeps the yard
 */
public record Layout(BlockPos origin, List<Stand> stands, List<Post.Cache> caches, List<BlockPos> lamps, List<BlockPos> sirens, BlockPos light) {

	/** @param rounds where they walk, one after the other and again; empty for those who stay */
	public record Stand(Post.Guard guard, BlockPos at, int radius, List<BlockPos> rounds) {
		private static final Codec<Stand> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.xmap(name -> Post.Guard.valueOf(name.toUpperCase(Locale.ROOT)), guard -> guard.name().toLowerCase(Locale.ROOT)).fieldOf("guard").forGetter(Stand::guard),
				BlockPos.CODEC.fieldOf("at").forGetter(Stand::at), Codec.INT.fieldOf("radius").forGetter(Stand::radius),
				BlockPos.CODEC.listOf().fieldOf("rounds").forGetter(Stand::rounds)).apply(i, Stand::new));
	}

	private static final Codec<Post.Cache> CACHE = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("at").forGetter(Post.Cache::at),
			Codec.STRING.fieldOf("table").forGetter(Post.Cache::table)).apply(i, Post.Cache::new));

	public static final Codec<Layout> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("origin").forGetter(Layout::origin),
			Stand.CODEC.listOf().fieldOf("stands").forGetter(Layout::stands), CACHE.listOf().fieldOf("caches").forGetter(Layout::caches),
			BlockPos.CODEC.listOf().fieldOf("lamps").forGetter(Layout::lamps), BlockPos.CODEC.listOf().fieldOf("sirens").forGetter(Layout::sirens),
			BlockPos.CODEC.fieldOf("light").forGetter(Layout::light)).apply(i, Layout::new));
}
