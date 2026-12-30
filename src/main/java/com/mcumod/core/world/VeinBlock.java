package com.mcumod.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Light that runs in the stone of a place, and beats: its picture does (tools/gen_veins.py), so that it costs nothing. Whoever comes near
 * sees a few motes rise from it and hears it now and then. All of that is the affair of each player's own game; the world does nothing.
 */
public class VeinBlock extends Block {

	/** What one hears of it, and how many ticks it keeps silent afterwards, at least. */
	public record Voice(SoundEvent sound, float volume, float low, float high, int rest) {
	}

	private final ParticleOptions mote;
	private final Voice voice;
	/** All the blocks of a kind have one voice. */
	private long next;
	private int heard;

	public VeinBlock(Properties properties, ParticleOptions mote, Voice voice) {
		super(properties);
		this.mote = mote;
		this.voice = voice;
	}

	/** How often this game heard it. */
	public int heard() {
		return heard;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(5) == 0) {
			Direction out = Direction.getRandom(random);
			if (!level.getBlockState(pos.relative(out)).isSolidRender()) level.addParticle(mote, beside(pos.getX(), out.getStepX(), random), beside(pos.getY(), out.getStepY(), random), beside(pos.getZ(), out.getStepZ(), random), 0, 0.02, 0);
		}
		long now = level.getGameTime();
		// Another world has another time.
		if (now < next && next - now <= voice.rest * 2L || random.nextInt(4) != 0) return;
		next = now + voice.rest + random.nextInt(voice.rest);
		heard++;
		level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, voice.sound, SoundSource.AMBIENT, voice.volume, voice.low + random.nextFloat() * (voice.high - voice.low), false);
	}

	private static double beside(int at, int out, RandomSource random) {
		return at + (out == 0 ? random.nextDouble() : out > 0 ? 1.06 : -0.06);
	}
}
