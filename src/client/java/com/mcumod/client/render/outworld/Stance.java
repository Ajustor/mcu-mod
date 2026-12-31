package com.mcumod.client.render.outworld;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How someone holds what they hold: the angles of the arms, of the weapon, how far the shoulders are turned and the back bent. Radians, as tools/morag_bodies.py
 * draws them. A left arm left out goes under the barrel by itself.
 *
 * @param held of a rifle: which way it points, whatever the arms do; of a blade: from the hand that has it
 */
record Stance(Turn right, Turn left, Turn held, float twist, float bend) {

	/** In the right arm, where the grip is; in the rifle, where the other hand goes from there. In pixels of the model. */
	static final Vector3f GRIP = new Vector3f(-1, 9, -0.4f), FORE = new Vector3f(0, -1.6f, -7.5f);
	/** How long the arm takes to come down once it is up. */
	static final float FALLS = 4;

	record Turn(float x, float y, float z) {
		static final Turn NONE = new Turn(0, 0, 0);

		Turn to(Turn other, float t) {
			return new Turn(x + (other.x - x) * t, y + (other.y - y) * t, z + (other.z - z) * t);
		}

		Turn plus(float x, float y, float z) {
			return new Turn(this.x + x, this.y + y, this.z + z);
		}

		/** That point, turned as the model turns its parts. */
		Vector3f apply(Vector3f point) {
			return new Quaternionf().rotationZYX(z, y, x).transform(new Vector3f(point));
		}
	}

	static Stance both(Turn right, Turn rifle, float twist, float bend) {
		return new Stance(right, null, rifle, twist, bend);
	}

	boolean isTwoHanded() {
		return left == null;
	}

	/** Part of the way to another one, held with as many hands. */
	Stance to(Stance other, float t) {
		return new Stance(right.to(other.right, t), isTwoHanded() ? null : left.to(other.left, t), held.to(other.held, t), twist + (other.twist - twist) * t, bend + (other.bend - bend) * t);
	}

	/** One blow: up slowly, down at once a little before {@code sign}, and back to rest at the end. */
	static Stance blow(float time, int sign, int lasts, Stance rest, Stance up, Stance down) {
		float falls = sign - FALLS + 1, back = (lasts - sign) * 0.6f;
		if (time < falls) return rest.to(up, smooth(time / (falls - 1)));
		if (time < falls + FALLS) return up.to(down, smooth((time - falls) / FALLS));
		return down.to(rest, smooth((time - (lasts - back)) / back));
	}

	static float smooth(float t) {
		float in = Math.clamp(t, 0f, 1f);
		return in * in * (3 - 2 * in);
	}

	/** Where a point of an arm is once the arm has turned about its shoulder. */
	static Vector3f at(Vector3f shoulder, Turn arm, Vector3f point) {
		return arm.apply(point).add(shoulder);
	}

	/** From the shoulder to the palm; and how far a shoulder goes with the hand that lacks a little. */
	private static final float ARM = 10, GIVES = 2;

	/** How much of the way to that point an arm lacks: the shoulder moves by it. */
	static Vector3f lean(Vector3f shoulder, Vector3f point) {
		Vector3f way = new Vector3f(point).sub(shoulder);
		return way.normalize(Math.clamp(way.length() - ARM, 0f, GIVES));
	}

	/** How an arm that hangs turns for its hand to go towards that point. */
	static Turn reach(Vector3f shoulder, Vector3f point) {
		Vector3f way = new Vector3f(point).sub(shoulder).normalize();
		return new Turn((float) -Math.acos(way.y), (float) Math.atan2(-way.x, -way.z), 0);
	}
}
