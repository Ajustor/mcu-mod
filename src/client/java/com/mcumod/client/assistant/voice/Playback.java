package com.mcumod.client.assistant.voice;

import java.nio.ShortBuffer;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.system.MemoryUtil;

/** A sentence played right in the ear, straight through OpenAL: the game only plays the sounds of its resources. On its thread. */
final class Playback {

	private final long context;
	private final int source, buffer;

	private Playback(long context, int source, int buffer) {
		this.context = context;
		this.source = source;
		this.buffer = buffer;
	}

	/** Null if there is no sound to be had. */
	static Playback start(WavFile.Sound sound, float gain) {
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
		Playback playback = new Playback(context, source, buffer);
		AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
		AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
		AL10.alSource3f(source, AL10.AL_POSITION, 0, 0, 0);
		AL10.alSourcef(source, AL10.AL_GAIN, gain);
		AL10.alSourcePlay(source);
		if (AL10.alGetError() == AL10.AL_NO_ERROR) return playback;
		playback.release();
		return null;
	}

	/** False once it is over, or the sound of the game was started again. */
	boolean goesOn(float gain, boolean paused) {
		if (ALC10.alcGetCurrentContext() != context) return false;
		AL10.alSourcef(source, AL10.AL_GAIN, gain);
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
