package com.mcumod.phases.stark.jarvis;

import com.mcumod.McuMod;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/**
 * Something that has just gone wrong in a base. Told once, and not again until it has been over for a while.
 *
 * @param what    one of those below, or whatever a {@link Probe} calls a trouble
 * @param source  the machine it is about, the server itself for {@link #ON_RESERVE}
 * @param device  the sensor or the station that saw it, null for {@link #ON_RESERVE}
 * @param reading what it said then
 */
public record JarvisAlert(Identifier what, BlockPos source, Device device, Reading reading) {

	/** A reactor that burns palladium is about to have none left. */
	public static final Identifier PALLADIUM_LOW = McuMod.id("palladium_low");
	/** A reserve of current, or a container, has nothing left in it: the reading says which. */
	public static final Identifier STORAGE_EMPTY = McuMod.id("storage_empty");
	/** The suit that is now in a station is worn down. */
	public static final Identifier SUIT_DAMAGED = McuMod.id("suit_damaged");
	/** What turns there with Create asks for more than what turns it can give, and it has all stopped. */
	public static final Identifier OVERSTRESSED = McuMod.id("overstressed");
	/** The production line has nothing left to make the next piece of. */
	public static final Identifier LINE_LACKS = McuMod.id("line_lacks");
	/** It has made a suit, that waits on its stand: no trouble, but somebody waits for it. */
	public static final Identifier LINE_DONE = McuMod.id("line_done");
	/** The server has no current any more and goes out in a minute. */
	public static final Identifier ON_RESERVE = McuMod.id("on_reserve");
}
