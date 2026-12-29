package com.mcumod.client.assistant.voice;

import java.nio.ShortBuffer;
import net.minecraft.client.Minecraft;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.system.MemoryUtil;

/** A sentence played right in the ear, or from a place, straight through OpenAL: the game only plays the sounds of its resources. On its thread. */
final class Playback {

	private final long context;
	private final int source, buffer;
	private final Place from;

	private Playback(long context, int source, int buffer, Place from) {
		this.context = context;
		this.source = source;
		this.buffer = buffer;
		this.from = from;
	}

	/** Null if there is no sound to be had. @param from null for right in the ear */
	static Playback start(WavFile.Sound sound, Place from, float gain, Minecraft mc) {
		long context = ALC10.alcGetCurrentContext();
		if (context == 0 || sound.samples().length == 0) return null;
		AL10.alGetError();
		int buffer = AL10.alGenBuffers();
		if (AL10.alGetError() != AL10.AL_NO_ERROR) return null;
		ShortBuffer data = MemoryUtil.memAllocShort(sound.samples().length);
		try {
			data.put(sound.samples()).flip();
			AL10.alBufferData(buffer, AL10.AL_FORMAT_MONO16, data, sound.rate());
		} finally {
			MemoryUtil.memFree(data);
		}
		int source = AL10.alGenSources();
		if (AL10.alGetError() != AL10.AL_NO_ERROR) {
			// The game took them all.
			AL10.alDeleteBuffers(buffer);
			return null;
		}
		Playback playback = new Playback(context, source, buffer, from);
		AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
		// The game keeps the ear where the camera is. How far a voice carries is up to its place, and not to what the game sets for its own sounds.
		AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, from == null ? AL10.AL_TRUE : AL10.AL_FALSE);
		if (from == null) AL10.alSource3f(source, AL10.AL_POSITION, 0, 0, 0);
		else AL10.alSource3f(source, AL10.AL_POSITION, (float) from.at().x, (float) from.at().y, (float) from.at().z);
		AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 0);
		AL10.alSourcef(source, AL10.AL_GAIN, gain * carries(from, mc));
		AL10.alSourcePlay(source);
		if (AL10.alGetError() == AL10.AL_NO_ERROR) return playback;
		playback.release();
		return null;
	}

	private static float carries(Place from, Minecraft mc) {
		return from == null ? 1 : mc.level == null ? 0 : from.carries(mc.level.dimension(), mc.gameRenderer.mainCamera().position());
	}

	/** False once it is over, or the sound of the game was started again. */
	boolean goesOn(float gain, Minecraft mc) {
		if (ALC10.alcGetCurrentContext() != context) return false;
		boolean paused = mc.isPaused();
		AL10.alSourcef(source, AL10.AL_GAIN, gain * carries(from, mc));
		int state = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE);
		if (paused && state == AL10.AL_PLAYING) AL10.alSourcePause(source);
		else if (!paused && state == AL10.AL_PAUSED) AL10.alSourcePlay(source);
		return state != AL10.AL_STOPPED;
	}

	void release() {
		if (ALC10.alcGetCurrentContext() != context) return;
		AL10.alSourceStop(source);
		AL10.alDeleteSources(source);
		AL10.alDeleteBuffers(buffer);
	}
}
