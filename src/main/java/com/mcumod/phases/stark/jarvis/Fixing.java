package com.mcumod.phases.stark.jarvis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * How a speaker, a relay or a sensor joins a network: by the block it is fixed to, so that the cables can stay behind the wall. That block is a
 * cable, or the server, or something a cable touches. A cable that only passes beside the device is none of its business. No world here,
 * unit-tested.
 */
final class Fixing {

	/** What there is around it. */
	interface Place {

		/** Whether one can look there without loading anything. */
		boolean isThere(BlockPos pos);

		boolean isCable(BlockPos pos);

		boolean isServer(BlockPos pos);

		/** Where cables join what stands there: machines two blocks high have everything in the lower one. */
		BlockPos foot(BlockPos pos);

		/** Whether a cable on that side of it makes it part of a network: the sockets of a machine, any side of an ordinary full block. */
		boolean takes(BlockPos pos, Direction side);
	}

	enum Kind {
		CABLE, SERVER, NONE,
		/** Something that would tell is not loaded. */
		UNSURE
	}

	/** @param at the cable, or the server, that it is joined to; null without any */
	record Joint(Kind kind, BlockPos at) {
	}

	static final Joint NONE = new Joint(Kind.NONE, null), UNSURE = new Joint(Kind.UNSURE, null);

	private Fixing() {
	}

	/** With several cables around the block it is fixed to, the one straight behind, or else the first in the order of the directions. */
	static Joint of(BlockPos device, Direction front, Place place) {
		Direction behind = front.getOpposite();
		BlockPos support = device.relative(behind);
		if (!place.isThere(support)) return UNSURE;
		if (place.isCable(support)) return new Joint(Kind.CABLE, support);
		BlockPos foot = place.foot(support);
		if (place.isServer(foot)) return new Joint(Kind.SERVER, foot);
		Joint first = joint(foot, behind, device, place);
		if (first != NONE) return first;
		for (Direction side : Direction.values()) {
			Joint next = side == behind ? NONE : joint(foot, side, device, place);
			if (next != NONE) return next;
		}
		return NONE;
	}

	private static Joint joint(BlockPos foot, Direction side, BlockPos device, Place place) {
		BlockPos next = foot.relative(side);
		if (next.equals(device) || !place.takes(foot, side)) return NONE;
		return !place.isThere(next) ? UNSURE : place.isCable(next) ? new Joint(Kind.CABLE, next) : NONE;
	}
}
