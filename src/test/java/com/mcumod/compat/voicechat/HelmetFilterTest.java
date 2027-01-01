package com.mcumod.compat.voicechat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.function.IntToDoubleFunction;
import org.junit.jupiter.api.Test;

/** Measured on sounds that are known, not by ear. */
class HelmetFilterTest {

	private static final int FRAME = 960, SECOND = 48000;

	private static short[] sound(int length, IntToDoubleFunction wave) {
		short[] sound = new short[length];
		for (int i = 0; i < length; i++) sound[i] = (short) Math.clamp(Math.round(wave.applyAsDouble(i) * 32767), -32768, 32767);
		return sound;
	}

	private static double sine(double hertz, int i) {
		return Math.sin(2 * Math.PI * hertz * i / SECOND);
	}

	private static short[] tone(double hertz, double loud) {
		return sound(SECOND, i -> loud * sine(hertz, i));
	}

	/** Something like a voice: a low note and all that goes with it, coming and going four times a second. */
	private static short[] speech(double note, double loud) {
		return sound(SECOND, i -> {
			double sum = 0;
			for (int k = 1; k <= 30; k++) sum += sine(note * k, i) / k;
			return loud * sum * (0.55 + 0.45 * sine(4, i));
		});
	}

	private static short[] through(short[] sound, Helmet helmet, int strength, int piece) {
		HelmetFilter filter = new HelmetFilter();
		short[] out = new short[sound.length];
		for (int at = 0; at < sound.length; at += piece) {
			short[] part = Arrays.copyOfRange(sound, at, Math.min(sound.length, at + piece));
			filter.process(part, helmet, strength);
			System.arraycopy(part, 0, out, at, part.length);
		}
		return out;
	}

	/** How loud, once it has settled. */
	private static double loudness(short[] sound) {
		double sum = 0;
		for (int i = sound.length / 2; i < sound.length; i++) sum += (double) sound[i] * sound[i];
		return Math.sqrt(sum / (sound.length - sound.length / 2));
	}

	/** In decibels, after against before. */
	private static double change(short[] before, short[] after) {
		return 20 * Math.log10(loudness(after) / loudness(before));
	}

	private static int step(short[] sound, int i) {
		return Math.abs(sound[i] - sound[i - 1]);
	}

	private static int steepest(short[] sound, int from, int to) {
		int most = 0;
		for (int i = Math.max(1, from); i < to; i++) most = Math.max(most, step(sound, i));
		return most;
	}

	@Test
	void silenceStaysSilent() {
		for (Helmet helmet : Helmet.values()) assertArrayEquals(new short[SECOND], through(new short[SECOND], helmet, 100, FRAME));
	}

	@Test
	void silenceAfterAVoice() {
		HelmetFilter filter = new HelmetFilter();
		short[] voice = speech(120, 0.5), after = new short[SECOND];
		filter.process(voice, Helmet.SUIT, 100);
		filter.process(after, Helmet.SUIT, 100);
		for (int i = SECOND / 10; i < SECOND; i++) assertEquals(0, after[i]);
	}

	@Test
	void theVoiceGoesThrough() {
		for (Helmet helmet : Helmet.values()) {
			for (int strength : new int[]{1, 30, 50, 80, 100}) {
				short[] before = tone(1000, 0.3);
				assertEquals(0, change(before, through(before, helmet, strength, FRAME)), 1, helmet + " " + strength);
			}
		}
	}

	@Test
	void theRestDoesNot() {
		for (Helmet helmet : Helmet.values()) {
			for (double hertz : new double[]{60, 8000}) {
				short[] before = tone(hertz, 0.3);
				double change = change(before, through(before, helmet, 100, FRAME));
				assertTrue(change < -20, helmet + " " + hertz + " Hz: " + change);
			}
		}
	}

	@Test
	void asLoudAsBefore() {
		for (Helmet helmet : Helmet.values()) {
			for (double note : new double[]{100, 150, 220}) {
				for (double loud : new double[]{0.05, 0.3}) {
					for (int strength : new int[]{25, 50, 100}) {
						short[] before = speech(note, loud);
						assertEquals(0, change(before, through(before, helmet, strength, FRAME)), 2.5, helmet + " " + note + " " + loud + " " + strength);
					}
				}
			}
		}
	}

	@Test
	void theHulkbusterIsDeeper() {
		short[] low = tone(200, 0.3), high = tone(5000, 0.3);
		assertTrue(change(low, through(low, Helmet.HULKBUSTER, 100, FRAME)) > change(low, through(low, Helmet.SUIT, 100, FRAME)) + 1);
		assertTrue(change(high, through(high, Helmet.HULKBUSTER, 100, FRAME)) < change(high, through(high, Helmet.SUIT, 100, FRAME)) - 3);
	}

	/** How much of the sound is at that pitch, 0 to 1, once it has settled. */
	private static double at(short[] sound, double hertz) {
		double a = 0, b = 0, all = 0;
		for (int i = SECOND / 2; i < SECOND; i++) {
			a += sound[i] * sine(hertz, i);
			b += sound[i] * Math.cos(2 * Math.PI * hertz * i / SECOND);
			all += (double) sound[i] * sound[i];
		}
		return 2 * (a * a + b * b) / (SECOND / 2.0) / all;
	}

	/** A machine speaks: each note comes with two others beside it, which no throat makes. */
	@Test
	void ultronSoundsLikeAMachine() {
		short[] note = tone(1000, 0.3), ultron = through(note, Helmet.ULTRON, 100, FRAME), suit = through(note, Helmet.SUIT, 100, FRAME);
		double beside = at(ultron, 1000 - 70) + at(ultron, 1000 + 70);
		assertTrue(beside > 0.25 && beside < 0.75, "beside the note: " + beside);
		assertTrue(at(ultron, 1000) > 0.2, "the note itself, or nobody would be understood: " + at(ultron, 1000));
		assertTrue(at(suit, 930) + at(suit, 1070) < 0.001);
	}

	@Test
	void theSettingIsProgressive() {
		short[] hum = tone(60, 0.3);
		double last = 0;
		for (int strength = 20; strength <= 100; strength += 20) {
			double change = change(hum, through(hum, Helmet.SUIT, strength, FRAME));
			assertTrue(change <= last + 0.5, strength + ": " + change + " after " + last);
			last = change;
		}
		assertTrue(last < -20);
	}

	@Test
	void sameWhateverThePieces() {
		short[] voice = speech(130, 0.4);
		for (Helmet helmet : Helmet.values()) {
			short[] whole = through(voice, helmet, 100, voice.length);
			for (int piece : new int[]{1, 7, 480, FRAME, 1000}) assertArrayEquals(whole, through(voice, helmet, 100, piece), helmet + " by " + piece);
		}
	}

	@Test
	void noJumpBetweenFrames() {
		short[] out = through(tone(1000, 0.5), Helmet.SUIT, 100, FRAME);
		int inside = steepest(out, SECOND / 2, SECOND / 2 + 480);
		for (int at = SECOND / 2; at < SECOND; at += FRAME) assertTrue(step(out, at) <= inside * 1.05, at + ": " + step(out, at) + " for " + inside);
	}

	/** As loud as can be: bent under the top, neither turned around nor cut flat, but for a sample here and there. */
	@Test
	void nothingOverflows() {
		for (Helmet helmet : Helmet.values()) {
			for (double hertz : new double[]{100, 475, 950, 1000, 2400, 3200}) {
				for (boolean square : new boolean[]{false, true}) {
					short[] out = through(sound(SECOND, i -> square ? Math.signum(sine(hertz, i)) : sine(hertz, i)), helmet, 100, FRAME);
					String what = helmet + " " + hertz + (square ? " square: " : ": ");
					// So little is left above the band that a step from one end to the other can only be an overflow.
					assertTrue(steepest(out, 1, SECOND) < 32768, what + steepest(out, 1, SECOND));
					int cut = 0;
					for (short sample : out) if (Math.abs((int) sample) >= Short.MAX_VALUE) cut++;
					assertTrue(cut < SECOND / 1000, what + cut + " cut");
				}
			}
		}
	}

	@Test
	void untouchedWhenOpen() {
		HelmetFilter filter = new HelmetFilter();
		short[] voice = speech(130, 0.9), given = voice.clone();
		assertFalse(filter.process(given, null, 100));
		assertArrayEquals(voice, given);
		assertFalse(new HelmetFilter().process(given, Helmet.SUIT, 0));
		assertArrayEquals(voice, given);
	}

	@Test
	void opensAndClosesOverOneFrame() {
		short[] tone = tone(1000, 0.5), out = new short[tone.length];
		HelmetFilter filter = new HelmetFilter();
		int closes = 10 * FRAME, opens = 30 * FRAME;
		for (int at = 0; at < tone.length; at += FRAME) {
			short[] part = Arrays.copyOfRange(tone, at, at + FRAME);
			boolean touched = filter.process(part, at >= closes && at < opens ? Helmet.SUIT : null, 100);
			assertEquals(at >= closes && at <= opens, touched, "at " + at);
			System.arraycopy(part, 0, out, at, FRAME);
		}
		assertArrayEquals(Arrays.copyOf(tone, closes), Arrays.copyOf(out, closes));
		assertArrayEquals(Arrays.copyOfRange(tone, opens + FRAME, tone.length), Arrays.copyOfRange(out, opens + FRAME, out.length));
		int usual = steepest(tone, 1, FRAME);
		assertTrue(steepest(out, closes - 1, closes + 2 * FRAME) < 1.3 * usual, steepest(out, closes - 1, closes + 2 * FRAME) + " for " + usual);
		assertTrue(steepest(out, opens - 1, opens + 2 * FRAME) < 1.3 * usual, steepest(out, opens - 1, opens + 2 * FRAME) + " for " + usual);
	}

	/** Turned back before it was there: it gets there first, and nothing clicks. */
	@Test
	void changesItsMind() {
		short[] tone = tone(1000, 0.5), out = new short[tone.length];
		HelmetFilter filter = new HelmetFilter();
		for (int at = 0, turn = 0; at < tone.length; at += 480, turn++) {
			short[] part = Arrays.copyOfRange(tone, at, at + 480);
			filter.process(part, turn % 3 == 0 ? null : turn % 3 == 1 ? Helmet.SUIT : Helmet.HULKBUSTER, 100);
			System.arraycopy(part, 0, out, at, 480);
		}
		assertTrue(steepest(out, 1, out.length) < 1.6 * steepest(tone, 1, FRAME), steepest(out, 1, out.length) + " for " + steepest(tone, 1, FRAME));
	}
}
