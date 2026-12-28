package com.mcumod.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** A sound that follows somebody, for as long as {@link #hold} is called every tick, then dies away. */
public final class HeldSound extends AbstractTickableSoundInstance {

	private static final int LET_GO = 3, LOST = 10;
	private static final float FADE = 0.12f;

	private final Entity body;
	private float full, wanted;
	private int held, heard;

	private HeldSound(Entity body, SoundEvent sound, float volume, float pitch, boolean loop) {
		super(sound, SoundSource.PLAYERS, body.getRandom());
		this.body = body;
		looping = loop;
		hold(volume, pitch);
		this.volume = loop ? 0.05f : volume;
		this.pitch = pitch;
		heard = body.tickCount;
		follow();
	}

	public static HeldSound play(Entity body, SoundEvent sound, float volume, float pitch, boolean loop) {
		HeldSound made = new HeldSound(body, sound, volume, pitch, loop);
		Minecraft.getInstance().getSoundManager().play(made);
		return made;
	}

	public void hold(float volume, float pitch) {
		full = volume;
		wanted = pitch;
		held = body.tickCount;
	}

	/** False once over, or dropped by the game: resources reloaded, volume at zero, another world. */
	public boolean isPlaying() {
		return !isStopped() && body.tickCount - heard < LOST;
	}

	@Override
	public void tick() {
		heard = body.tickCount;
		boolean on = !body.isRemoved() && body.tickCount - held < LET_GO;
		volume += Math.clamp((on ? full : 0f) - volume, -FADE, FADE);
		pitch += (wanted - pitch) * 0.2f;
		if (!on && volume <= 0.001f) stop();
		follow();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	private void follow() {
		x = body.getX();
		y = body.getY() + body.getBbHeight() / 2;
		z = body.getZ();
	}
}
