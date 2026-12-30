package com.mcumod.client.render;

import java.util.ArrayList;
import java.util.List;

/** Cuts a face where the gate of the production line is: on one side of it, it is painted. A corner is x, y, z, u, v. No world here, unit-tested. */
final class LineCut {

	private LineCut() {
	}

	/** What is left of it beyond that place along x, or before it; its corners stay in the same order. Empty when nothing is. */
	static List<float[]> cut(List<float[]> corners, float place, boolean beyond) {
		List<float[]> left = new ArrayList<>();
		for (int i = 0; i < corners.size(); i++) {
			float[] here = corners.get(i), next = corners.get((i + 1) % corners.size());
			boolean stays = here[0] > place == beyond;
			if (stays) left.add(here);
			if (next[0] > place == beyond == stays) continue;
			float part = (place - here[0]) / (next[0] - here[0]);
			float[] edge = new float[here.length];
			for (int k = 0; k < edge.length; k++) edge[k] = here[k] + (next[k] - here[k]) * part;
			left.add(edge);
		}
		return left;
	}

	/** The same, four corners at a time: the graphics card only takes that. */
	static List<float[]> quads(List<float[]> corners) {
		List<float[]> all = new ArrayList<>();
		for (int i = 1; i + 1 < corners.size(); i += 2) {
			all.add(corners.getFirst());
			all.add(corners.get(i));
			all.add(corners.get(i + 1));
			all.add(corners.get(Math.min(i + 2, corners.size() - 1)));
		}
		return all;
	}
}
