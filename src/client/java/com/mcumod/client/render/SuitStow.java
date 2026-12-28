package com.mcumod.client.render;

import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.SuitPart;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The way of a piece put on by hand: out of the back of whoever does, as out of a pack, then round to the side it opens on and onto the body.
 * Taken off, the same the other way. In the space of the model: blocks, y down, the front towards -z.
 */
final class SuitStow {

	/** Ticks before it is in its place, when all of it has come out. */
	static final float OUT = -9f;
	private static final float START = -PlateSequence.COMES, FAR = 0.8f, OVER = 0.72f, SKIN = 0.16f;

	private SuitStow() {
	}

	/** Where it is from its place, that many ticks before it is there. */
	static Vector3f aside(SuitPart part, float t) {
		if (part == SuitPart.HELMET) { // over the head, and down
			return new Vector3f(0f, -OVER * ease(t, -11f, -6f) * (1f - ease(t, -3.5f, 0f)), FAR * ease(t, START, OUT - 1f) * (1f - ease(t, -7f, -3f)));
		}
		float away = FAR * ease(t, START, OUT) * (1f - ease(t, -6f, 0f));
		return new Vector3f(0f, 0f, part == SuitPart.BOOTS ? -away : away);
	}

	/** Against the back; a boot goes the other way, for it opens at the heel. */
	static Slit slit(SuitPart part, PoseStack pose) {
		int side = part == SuitPart.BOOTS ? -1 : 1;
		float skin = part == SuitPart.HELMET ? 2 * SKIN : SKIN;
		return Slit.of(pose, 0f, 0f, side * skin, 0f, 0f, side);
	}

	private static float ease(float t, float from, float to) {
		float x = Mth.clamp((t - from) / (to - from), 0f, 1f);
		return x * x * (3f - 2f * x);
	}
}
