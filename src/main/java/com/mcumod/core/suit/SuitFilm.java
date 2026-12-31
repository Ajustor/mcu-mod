package com.mcumod.core.suit;

import com.mcumod.core.suit.PlatformRig.Load;
import org.joml.Matrix4f;

/** How the plates of a suit come to somebody: where each load is, and how far it is open. In the space of whoever stands there and looks towards -z. */
public interface SuitFilm {

	/** From where the wearer would have it on to where it is. @param limb of a humanoid model: a load may come in several bits */
	Matrix4f place(Load load, String limb, float t);

	/** 1 while that plate is apart, 0 once shut. */
	float open(Load load, int plate, float t);

	/** How far that plate is from what carries it. */
	float loose(Load load, int plate, float t);

	/** When it is taken from where it waits, around the body, and all shut. */
	float taken(Load load);

	float there(Load load);

	float shut(Load load);

	SuitFilm PLATFORM = new SuitFilm() {
		@Override
		public Matrix4f place(Load load, String limb, float t) {
			return PlatformRig.place(load, t);
		}

		@Override
		public float open(Load load, int plate, float t) {
			return PlatformRig.open(load, plate, t);
		}

		@Override
		public float loose(Load load, int plate, float t) {
			return PlatformRig.loose(load, plate, t);
		}

		@Override
		public float taken(Load load) {
			return load.taken - 1f;
		}

		@Override
		public float there(Load load) {
			return load.there;
		}

		@Override
		public float shut(Load load) {
			return load.shut;
		}
	};
}
