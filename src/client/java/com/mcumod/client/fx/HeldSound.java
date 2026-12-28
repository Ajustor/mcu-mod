package com.mcumod.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** A sound that follows somebody, for as long as {@link #hold} is called every tick, then dies away. */
public final class HeldSound extends AbstractTickableSoundInstance {

	private static final int LET_GO = 3, LOST = 10;
	private static final float FADE = 0.12f;

	private final Player player;
	private float full, wanted;
	private int held, heard;

	private HeldSound(Player player, SoundEvent sound, float volume, float pitch, boolean loop) {
		super(sound, SoundSource.PLAYERS, player.getRandom());
		this.player = player;
		looping = loop;
		hold(volume, pitch);
		this.volume = loop ? 0.05f : volume;
		this.pitch = pitch;
		heard = player.tickCount;
		follow();
	}

	public static HeldSound play(Player player, SoundEvent sound, float volume, float pitch, boolean loop) {
		HeldSound made = new HeldSound(player, sound, volume, pitch, loop);
		Minecraft.getInstance().getSoundManager().play(made);
		return made;
	}

	public void hold(float volume, float pitch) {
		full = volume;
		wanted = pitch;
		held = player.tickCount;
	}

	/** False once over, or dropped by the game: resources reloaded, volume at zero, another world. */
	public boolean isPlaying() {
		return !isStopped() && player.tickCount - heard < LOST;
	}

	@Override
	public void tick() {
		heard = player.tickCount;
		boolean on = !player.isRemoved() && player.tickCount - held < LET_GO;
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
		x = player.getX();
		y = player.getY() + player.getBbHeight() / 2;
		z = player.getZ();
	}
}
