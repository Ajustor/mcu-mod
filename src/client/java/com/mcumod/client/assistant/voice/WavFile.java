package com.mcumod.client.assistant.voice;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Reads a WAV file (8 or 16 bits, one or two channels) as one channel of 16 bits. No Minecraft here. */
final class WavFile {

	private static final int RIFF = 0x46464952, WAVE = 0x45564157, FMT = 0x20746d66, DATA = 0x61746164, PCM = 1, EXTENSIBLE = 0xFFFE;

	private WavFile() {
	}

	record Sound(short[] samples, int rate) {
	}

	static Sound read(byte[] bytes) throws IOException {
		ByteBuffer in = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
		if (bytes.length < 12 || in.getInt(0) != RIFF || in.getInt(8) != WAVE) throw new IOException("not a WAV file");
		int channels = 0, rate = 0, bits = 0, format = 0;
		for (long at = 12; at + 8 <= bytes.length; ) {
			int id = in.getInt((int) at), start = (int) at + 8;
			long size = Integer.toUnsignedLong(in.getInt((int) at + 4));
			if (id == FMT && start + 16 <= bytes.length) {
				format = Short.toUnsignedInt(in.getShort(start));
				channels = Short.toUnsignedInt(in.getShort(start + 2));
				rate = in.getInt(start + 4);
				bits = Short.toUnsignedInt(in.getShort(start + 14));
				if (format == EXTENSIBLE && size >= 26 && start + 26 <= bytes.length) format = Short.toUnsignedInt(in.getShort(start + 24));
			} else if (id == DATA) {
				if (format != PCM || bits != 8 && bits != 16 || channels < 1 || rate <= 0) throw new IOException("unknown WAV format");
				// Engines that write as they go leave no size, or a huge one: to the end.
				int end = size == 0 || start + size > bytes.length ? bytes.length : (int) (start + size);
				return new Sound(mono(in, start, end, channels, bits), rate);
			}
			at = start + size + (size & 1);
		}
		throw new IOException("no sound in it");
	}

	private static short[] mono(ByteBuffer in, int start, int end, int channels, int bits) {
		int frame = channels * bits / 8;
		short[] out = new short[(end - start) / frame];
		for (int f = 0; f < out.length; f++) {
			int sum = 0;
			for (int c = 0; c < channels; c++) {
				int at = start + f * frame + c * bits / 8;
				sum += bits == 16 ? in.getShort(at) : ((in.get(at) & 0xFF) - 128) << 8;
			}
			out[f] = (short) (sum / channels);
		}
		return out;
	}
}
