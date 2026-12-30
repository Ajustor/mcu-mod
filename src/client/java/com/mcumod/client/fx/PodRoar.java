package com.mcumod.client.fx;

import com.mcumod.core.McuSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** The jets of a pod that nothing in the world stands for, between its ramp and its owner: heard for as long as {@link #hold} is called every tick. */
public final class PodRoar extends AbstractTickableSoundInstance {

	private static final int LET_GO = 3;
	private static final float FADE = 0.12f;

	private float full, wanted;
	private int quiet;

	private PodRoar(Vec3 at) {
		super(McuSounds.THRUSTERS, SoundSource.BLOCKS, RandomSource.create());
		looping = true;
		volume = 0.05f;
		hold(at, 0.05f, 1f);
		pitch = 1f;
	}

	public static PodRoar play(Vec3 at) {
		PodRoar made = new PodRoar(at);
		Minecraft.getInstance().getSoundManager().play(made);
		return made;
	}

	public void hold(Vec3 at, float volume, float pitch) {
		x = at.x;
		y = at.y;
		z = at.z;
		full = volume;
		wanted = pitch;
		quiet = 0;
	}

	public boolean isPlaying() {
		return !isStopped() && Minecraft.getInstance().getSoundManager().isActive(this);
	}

	@Override
	public void tick() {
		boolean on = ++quiet < LET_GO;
		volume += Math.clamp((on ? full : 0f) - volume, -FADE, FADE);
		pitch += (wanted - pitch) * 0.2f;
		if (!on && volume <= 0.001f) stop();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}
}
