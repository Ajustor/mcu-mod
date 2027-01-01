package com.mcumod.compat.voicechat;

/**
 * The voice of one speaker, 16 bits, one channel, 48,000 samples a second, as heard through their helmet. It remembers what it
 * was at from one piece of sound to the next, whatever their length, and goes from one helmet to another, or to none, over
 * {@link #FADE} samples: nothing clicks. No Minecraft here, and no voice chat.
 */
public final class HelmetFilter {

	static final double RATE = 48000;
	/** As long as what the voice chat brings at once: a fiftieth of a second. */
	static final int FADE = 960;

	private boolean started;
	/** Null for a bare voice. */
	private Shell now, next;
	/** Samples still to go from {@link #now} to {@link #next}. */
	private int fading;

	/**
	 * Changes the samples in place. The first ones ever are straight away as they have to be.
	 *
	 * @param helmet   null for none, or an open one
	 * @param strength from 0, nothing, to 100
	 * @return false if they were left exactly as they came
	 */
	public synchronized boolean process(short[] samples, Helmet helmet, int strength) {
		Helmet wanted = strength <= 0 ? null : helmet;
		if (!started) {
			started = true;
			now = shell(wanted, strength);
		}
		if (fading == 0 && now == null && wanted == null) return false;
		for (int i = 0; i < samples.length; i++) {
			if (fading == 0 && !(now == null ? wanted == null : now.is(wanted, strength))) {
				next = shell(wanted, strength);
				fading = FADE;
			}
			if (fading == 0 && now == null) break; // bare again: the rest stays as it is
			double in = samples[i] / 32768.0, out = now == null ? in : now.pass(in);
			if (fading > 0) {
				double after = next == null ? in : next.pass(in);
				out = after + (out - after) * fading / FADE;
				if (--fading == 0) {
					now = next;
					next = null;
				}
			}
			samples[i] = (short) Math.clamp(Math.round(out * 32768), Short.MIN_VALUE, Short.MAX_VALUE);
		}
		return true;
	}

	private static Shell shell(Helmet helmet, int strength) {
		return helmet == null ? null : new Shell(helmet, strength);
	}

	/**
	 * One helmet around the head. A lighter setting is a wider and duller one, rather than the bare voice laid over the other:
	 * the two are not in step, and would cut holes in each other.
	 */
	private static final class Shell {

		/** A tenth of a second to follow how loud the voice is; and what counts as nothing at all, a thousandth of the most. */
		private static final double FOLLOW = 1 / (0.1 * RATE), NOTHING = 1e-6;

		final Helmet helmet;
		final int strength;
		private final Pass low1, low2, high1, high2;
		private final double drive, ring, even, machine, turn;
		/** Where the hum is, in turns. */
		private double phase;
		private final double[] walls;
		private int at;
		private double came = NOTHING, went = NOTHING;

		Shell(Helmet helmet, int strength) {
			this.helmet = helmet;
			this.strength = strength;
			double much = Math.min(strength, 100) / 100.0;
			double from = helmet.low * much, to = 16000 * Math.pow(helmet.high / 16000, much);
			low1 = new Pass(true, from, 0.54);
			low2 = new Pass(true, from, 1.31);
			// The last one a little more than flat: it rings at the edge.
			high1 = new Pass(false, to, 0.54);
			high2 = new Pass(false, to, 1.31 + 0.5 * much);
			drive = 2 * much;
			ring = helmet.ring * much;
			machine = helmet.machine * much;
			turn = helmet.hum / RATE;
			even = Math.sqrt(1 - ring * ring);
			walls = new double[helmet.echo];
		}

		boolean is(Helmet helmet, int strength) {
			return this.helmet == helmet && this.strength == strength;
		}

		double pass(double in) {
			double voice = low2.pass(low1.pass(in));
			voice = Math.tanh(drive * voice) / drive;
			if (machine > 0) {
				voice *= 1 - machine + machine * 1.5 * Math.sin(2 * Math.PI * phase);
				phase = (phase + turn) % 1;
			}
			// Back and forth between the walls: that is the metal.
			voice = quiet(voice * even + ring * walls[at]);
			walls[at] = voice;
			at = (at + 1) % walls.length;
			// Last, so that what the metal and the saturation add stays in the helmet too.
			voice = high2.pass(high1.pass(voice));
			came += FOLLOW * (in * in + NOTHING - came);
			went += FOLLOW * (voice * voice + NOTHING - went);
			// As loud as it was; a hum that does not get through is not brought back.
			return ceiling(voice * Math.clamp(Math.sqrt(came / went), 0.5, 2));
		}

		/** Bends what would go over the top, instead of cutting it. */
		private static double ceiling(double v) {
			double over = Math.abs(v) - 0.8;
			return over <= 0 ? v : Math.copySign(0.8 + 0.2 * Math.tanh(over / 0.2), v);
		}
	}

	/** What is too small to be heard is nothing: numbers that never quite end are very slow to work with. */
	private static double quiet(double v) {
		return Math.abs(v) < 1e-30 ? 0 : v;
	}

	/** Lets through what is above or below a pitch: the usual second-order filter. */
	private static final class Pass {

		private final double b0, b1, b2, a1, a2;
		private double z1, z2;

		Pass(boolean above, double hertz, double q) {
			double w = 2 * Math.PI * hertz / RATE, cos = Math.cos(w), alpha = Math.sin(w) / (2 * q), a0 = 1 + alpha;
			b1 = (above ? -(1 + cos) : 1 - cos) / a0;
			b0 = b2 = Math.abs(b1) / 2;
			a1 = -2 * cos / a0;
			a2 = (1 - alpha) / a0;
		}

		double pass(double in) {
			double out = b0 * in + z1;
			z1 = quiet(b1 * in - a1 * out + z2);
			z2 = quiet(b2 * in - a2 * out);
			return out;
		}
	}
}
