package com.mcumod.phases.octopus;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The shape of one arm: a chain of short links, all of the same length whatever it does, from its socket to its palm. To get longer it has
 * more of them, which slide out of the harness one after the other: the last to come is only partly out. A curve leaves the socket one way
 * and comes to the palm the other, and swells until it is as long as the chain. Nothing of the shape before is kept: the same
 * pose at the same time gives the same arm on every screen, and two poses close to each other two arms close to each other. In pixels, see
 * {@link ArmPose}. No Minecraft types, unit-tested.
 */
public final class ArmChain {

	/** Right upper, right lower, left upper, left lower. */
	public static final int ARMS = 4;
	/** At rest; and at most, for those that carry their wearer high over the ground. */
	public static final int LINKS = 12, MOST = 88;
	public static final float PITCH = 4.4f, LENGTH = LINKS * PITCH, LONGEST = MOST * PITCH;
	/** From the last link to the ends of the fingers, shut; and how long an arm "is" when its claw is all in the harness as well. */
	public static final float CLAW = 7f, STOWED = -CLAW - 1f;
	/** Where the sockets are on the back; how far behind the neck depends on what is worn there. */
	public static final float SOCKET_X = 2.75f, SOCKET_BARE = 4.1f;
	private static final float[] SOCKET_Y = {2.3f, 9.7f};

	/** An arm rolled up: how wide, and how much further back with each link. */
	private static final float ROLL = 5f, DEEPER = 0.47f;

	private static final int SAMPLES = 28, TRIES = 14;
	/** A whole wave: the first half of it over the length of an arm, or all of it. */
	private static final float[] BELLY = new float[2 * SAMPLES + 1];

	static {
		for (int i = 0; i < BELLY.length; i++) BELLY[i] = (float) Math.sin(Math.PI * i / SAMPLES);
	}

	/** Half the thickness of a link, with some room around it. */
	private static final float THICK = 2f;

	/** How many there are now, and how much of the first one is still in the harness: behind its socket, none of it to be seen. */
	public int links = LINKS;
	/** How few there may be when all of it is out. */
	public int least = LINKS;
	public float hidden;
	/** Joints, one more than there are links: x, y, z. */
	public final float[] joints = new float[3 * (MOST + 1)];
	/** How each link is turned from straight along +y: x, y, z, w. Never twisted from one to the next. */
	public final float[] turns = new float[4 * MOST];

	/** Where it comes out of the harness, and which way: for one that is drawn in, all behind that is out of sight. */
	public final Vector3f socket = new Vector3f(), exit = new Vector3f();

	private final float[] whole = new float[3 * (MOST + 1)];
	private final float[] curve = new float[3 * (SAMPLES + 1)], along = new float[SAMPLES + 1];
	private final Vector3f start = new Vector3f(), end = new Vector3f(), first = new Vector3f(), last = new Vector3f(), from = new Vector3f(), to = new Vector3f(), belly = new Vector3f(), twist = new Vector3f();
	/** How long the handles of the curve get at most: past that it bows sideways. */
	private float longest;
	/** Of the arm, from its socket. */
	private float size = LENGTH;
	private final Quaternionf turn = new Quaternionf(), step = new Quaternionf();

	/** What it may not go through. */
	public enum Around {
		NOTHING, BODY
	}

	/** -1 for the two on the right of the body, 1 for the others. */
	public static int side(int arm) {
		return arm < 2 ? -1 : 1;
	}

	public static boolean isUpper(int arm) {
		return arm % 2 == 0;
	}

	public static Vector3f socket(int arm, float depth, Vector3f to) {
		return to.set(side(arm) * SOCKET_X, SOCKET_Y[arm % 2], depth);
	}

	/**
	 * @param time  in ticks: the chain is never quite still
	 * @param own   any number, another for each arm: they do not move together
	 * @param floor how far down the ground is, from the neck
	 */
	public ArmChain solve(Vector3fc socket, ArmPose pose, float time, float own, float floor, Around around) {
		start.set(socket);
		this.socket.set(socket);
		end.set(pose.tip);
		size = Math.clamp(pose.length, least * PITCH, LONGEST);
		links = Math.clamp((int) Math.ceil(size / PITCH - 1.0E-3f), least, MOST);
		hidden = Math.max(0f, links * PITCH - size);
		if (around == Around.BODY) end.y = Math.min(end.y, floor - THICK);
		float far = start.distance(end), most = size * 0.985f;
		if (far > most) end.sub(start).mul(most / far).add(start); // out of reach: straight at it
		first.set(pose.out).add(pose.bend);
		last.set(pose.bend).sub(pose.aim);
		bow();
		swell();
		spread();
		stir(time, own);
		if (around == Around.BODY) clear(floor);
		for (int i = 0; i < 4; i++) {
			pull(links, -1, end, links - 1);
			if (around == Around.BODY && i < 3) clear(floor);
			root();
		}
		if (pose.coil > 0f) roll(Math.min(1f, pose.coil) * smooth(2f - size / LENGTH), time, own); // too long to be rolled up, until most of it is back in
		if (pose.in > 0f) draw(Math.min(1f, pose.in));
		turn();
		return this;
	}

	public Vector3f joint(int i, Vector3f to) {
		return to.set(joints[3 * i], joints[3 * i + 1], joints[3 * i + 2]);
	}

	/** Where the last link ends. */
	public Vector3f palm(Vector3f to) {
		return joint(links, to);
	}

	/** The claw is at its socket, or through it: what is behind that must not be seen. Further out, a curl of the arm may well go behind it. */
	public boolean goesIn(ArmPose pose) {
		return pose.in > 0f && out(links) < 2 * PITCH;
	}

	/** How far from the socket that joint is along the arm: nothing or less for the first one. */
	private float out(int i) {
		return i * PITCH - hidden;
	}

	public Quaternionf turned(int link, Quaternionf to) {
		return to.set(turns[4 * link], turns[4 * link + 1], turns[4 * link + 2], turns[4 * link + 3]);
	}

	// ------------------------------------------------------------------------------------------------ the curve

	/** An arm stretched from one end towards the other takes up its slack in a belly: its handles would cross, and make a knot. */
	private void bow() {
		to.set(end).sub(start);
		float far = to.length();
		to.div(Math.max(far, 1.0E-3f));
		float facing = smooth((Math.min(first.dot(to) / Math.max(first.length(), 1.0E-3f), -last.dot(to) / Math.max(last.length(), 1.0E-3f)) - 0.05f) / 0.6f);
		longest = 0.42f * far / Math.max(facing, 1.0E-3f) / Math.max(1.0E-3f, Math.max(first.length(), last.length()));
		belly.set(first).add(last).add(0f, -0.03f, 0.05f); // the way it bulges already
		belly.sub(twist.set(to).mul(belly.dot(to)));
		belly.div(Math.max(belly.length(), 1.0E-3f));
		twist.set(belly).cross(to).mul(0.4f);
	}

	/** Finds how long its two handles have to be for it to be as long as the chain. */
	private void swell() {
		float low = 0f, high = 0.35f, atLow = drawn(low) - size, atHigh;
		for (; (atHigh = drawn(high) - size) < 0f && high < 12f; high *= 1.8f) {
			low = high;
			atLow = atHigh;
		}
		// Regula falsi, whose end that does not move counts for less and less.
		int stuck = 0;
		float now = atHigh;
		for (int i = 0; i < TRIES && Math.abs(now) > 0.01f; i++) {
			float gap = atHigh - atLow, mid = Math.abs(gap) < 1.0E-6f ? (low + high) / 2f : (low * atHigh - high * atLow) / gap;
			now = drawn(mid) - size;
			if (now < 0f) {
				low = mid;
				atLow = now;
				if (stuck == -1) atHigh /= 2f;
				stuck = -1;
			} else {
				high = mid;
				atHigh = now;
				if (stuck == 1) atLow /= 2f;
				stuck = 1;
			}
		}
	}

	/** Draws the curve that much swollen. @return its length */
	private float drawn(float swollen) {
		float handle = Math.min(swollen * size, longest), bow = 0.6f * (swollen * size - handle), all = 0f;
		float ax = start.x + first.x * handle, ay = start.y + first.y * handle, az = start.z + first.z * handle;
		float bx = end.x + last.x * handle, by = end.y + last.y * handle, bz = end.z + last.z * handle;
		for (int i = 0; i <= SAMPLES; i++) {
			float t = i / (float) SAMPLES, u = 1f - t, p = u * u * u, q = 3f * u * u * t, r = 3f * u * t * t, s = t * t * t;
			float x = p * start.x + q * ax + r * bx + s * end.x, y = p * start.y + q * ay + r * by + s * end.y, z = p * start.z + q * az + r * bz + s * end.z;
			if (bow > 0f) {
				float wide = bow * BELLY[i], turned = bow * BELLY[2 * i % (2 * SAMPLES)];
				x += belly.x * wide + twist.x * turned;
				y += belly.y * wide + twist.y * turned;
				z += belly.z * wide + twist.z * turned;
			}
			int at = 3 * i;
			curve[at] = x;
			curve[at + 1] = y;
			curve[at + 2] = z;
			if (i > 0) {
				float dx = x - curve[at - 3], dy = y - curve[at - 2], dz = z - curve[at - 1];
				all += (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			}
			along[i] = all;
		}
		return all;
	}

	/** The joints, evenly along it. */
	private void spread() {
		int k = 1;
		for (int i = 0; i <= links; i++) {
			float at = Math.max(0f, along[SAMPLES] * out(i) / size);
			while (k < SAMPLES && along[k] < at) k++;
			float share = Math.clamp((at - along[k - 1]) / Math.max(1.0E-6f, along[k] - along[k - 1]), 0f, 1f);
			for (int c = 0; c < 3; c++) joints[3 * i + c] = curve[3 * k - 3 + c] + (curve[3 * k + c] - curve[3 * k - 3 + c]) * share;
		}
	}

	/** A slow wave from the socket to the claw, none at either end. */
	private void stir(float time, float own) {
		for (int i = 1; i < links; i++) {
			float s = out(i) / size, much = 0.75f * (float) Math.sin(Math.PI * s);
			joints[3 * i] += much * (float) Math.sin(time * 0.071f - 4f * s + own);
			joints[3 * i + 1] += much * (float) Math.sin(time * 0.053f - 5f * s + own * 1.7f);
			joints[3 * i + 2] += much * (float) Math.sin(time * 0.062f - 3f * s + own * 2.3f);
		}
	}

	// ------------------------------------------------------------------------------------------------ what it goes around

	/** Out of the head and the trunk, sideways, and over the ground. The first link comes out of the back, and the last joint is where it is wanted. */
	private void clear(float floor) {
		for (int i = 1; i < links; i++) {
			float share = Math.min(1f, out(i) / PITCH - 1f); // all of it from the second one on
			if (share <= 0f) continue;
			int at = 3 * i;
			float x = joints[at], y = joints[at + 1], z = joints[at + 2];
			if (y > floor - THICK) joints[at + 1] = y = y + (floor - THICK - y) * share;
			float over = smooth((y + 13f) / 3.5f), deep = 4.6f + 1.6f * smooth(1f - (y - 0.5f) / 3f), wide = 6.4f;
			float ex = x / wide, ez = z / deep, e = (float) Math.sqrt(ex * ex + ez * ez);
			if (e >= over || over <= 0f) continue;
			// Towards the side it hangs on, for one that would go right through the middle.
			float lean = (over - e) * (start.x < 0f ? -1f : 1f);
			ex += lean * 0.5f;
			float f = over / Math.max(0.05f, (float) Math.sqrt(ex * ex + ez * ez));
			joints[at] = x + (ex * f * wide - x) * share;
			joints[at + 2] = z + (ez * f * deep - z) * share;
		}
	}

	/** Rolled up against the back, two turns one behind the other: the upper ones upwards, the lower ones down. @param much 0 not at all */
	private void roll(float much, float time, float own) {
		int side = start.x < 0f ? -1 : 1, way = start.y < 6f ? -1 : 1;
		float wide = ROLL + 0.12f * (float) Math.sin(time * 0.05f + own), lean = way < 0 ? 0.8f : 0.62f, middleX = wide * (float) Math.cos(lean), middleY = wide * (float) Math.sin(lean);
		float turn = 2f * (float) Math.asin(PITCH / 2f / wide);
		for (int i = 1; i <= links; i++) {
			float at = lean + (float) Math.PI - turn * out(i) / PITCH;
			float x = start.x + side * (middleX + wide * (float) Math.cos(at)), y = start.y + way * (middleY + wide * (float) Math.sin(at)), z = start.z + 1f + DEEPER * out(i) / PITCH;
			joints[3 * i] += (x - joints[3 * i]) * much;
			joints[3 * i + 1] += (y - joints[3 * i + 1]) * much;
			joints[3 * i + 2] += (z - joints[3 * i + 2]) * much;
		}
		root();
	}

	/**
	 * Part of it is back in the harness: what is left lies where the whole of it would, and the claw comes in along that line, so it goes through
	 * nothing the arm did not. Behind the socket, straight on. Fewer links: down to one, and that one hidden.
	 */
	private void draw(float in) {
		System.arraycopy(joints, 0, whole, 0, 3 * (links + 1));
		float before = hidden, left = STOWED + (size - STOWED) * (1f - in);
		int many = links;
		links = Math.clamp((int) Math.ceil(left / PITCH - 1.0E-3f), 1, many);
		hidden = links * PITCH - left;
		to.set(whole[3] - whole[0], whole[4] - whole[1], whole[5] - whole[2]).normalize();
		exit.set(to);
		for (int i = 0; i <= links; i++) {
			float at = out(i);
			if (at <= 0f) {
				joints[3 * i] = start.x + to.x * at;
				joints[3 * i + 1] = start.y + to.y * at;
				joints[3 * i + 2] = start.z + to.z * at;
				continue;
			}
			float along = (at + before) / PITCH;
			int k = Math.min(many - 1, (int) along);
			for (int c = 0; c < 3; c++) joints[3 * i + c] = whole[3 * k + c] + (whole[3 * k + 3 + c] - whole[3 * k + c]) * (along - k);
		}
	}

	public static float smooth(float t) {
		float c = Math.clamp(t, 0f, 1f);
		return c * c * (3f - 2f * c);
	}

	// ------------------------------------------------------------------------------------------------ the links

	/** From the socket: the first link goes through it, whatever is still behind; the others follow. One just coming is in line with the next, so that nothing jumps when there is one more. */
	private void root() {
		float x = joints[3] - start.x, y = joints[4] - start.y, z = joints[5] - start.z, far = Math.max(1.0E-4f, (float) Math.sqrt(x * x + y * y + z * z)), in = 1f - smooth(1f - hidden / PITCH);
		to.set(x, y, z).div(far);
		if (in > 0f) to.lerp(from.set(joints[6] - joints[3], joints[7] - joints[4], joints[8] - joints[5]).div(PITCH), in);
		far = to.length();
		if (far < 1.0E-3f) to.set(0f, 1f, 0f);
		else to.div(far);
		joints[0] = start.x - to.x * hidden;
		joints[1] = start.y - to.y * hidden;
		joints[2] = start.z - to.z * hidden;
		pull(1, 1, from.set(joints[0] + to.x * PITCH, joints[1] + to.y * PITCH, joints[2] + to.z * PITCH), links - 1);
	}

	/** Puts one end back where it belongs, then that many joints at the length of a link from the one before. */
	private void pull(int begin, int way, Vector3f anchor, int many) {
		int at = 3 * begin;
		joints[at] = anchor.x;
		joints[at + 1] = anchor.y;
		joints[at + 2] = anchor.z;
		for (int n = 0; n < many; n++) {
			int next = at + 3 * way;
			float x = joints[next] - joints[at], y = joints[next + 1] - joints[at + 1], z = joints[next + 2] - joints[at + 2], far = (float) Math.sqrt(x * x + y * y + z * z);
			if (far < 1.0E-4f) {
				x = 0f;
				y = far = 1f;
				z = 0f;
			}
			float f = PITCH / far;
			joints[next] = joints[at] + x * f;
			joints[next + 1] = joints[at + 1] + y * f;
			joints[next + 2] = joints[at + 2] + z * f;
			at = next;
		}
	}

	private void turn() {
		from.set(0f, 1f, 0f);
		turn.identity();
		for (int i = 0; i < links; i++) {
			int at = 3 * i;
			to.set(joints[at + 3] - joints[at], joints[at + 4] - joints[at + 1], joints[at + 5] - joints[at + 2]).div(PITCH);
			turn.premul(step.rotationTo(from, to)).normalize();
			turns[4 * i] = turn.x;
			turns[4 * i + 1] = turn.y;
			turns[4 * i + 2] = turn.z;
			turns[4 * i + 3] = turn.w;
			from.set(to);
		}
	}
}
