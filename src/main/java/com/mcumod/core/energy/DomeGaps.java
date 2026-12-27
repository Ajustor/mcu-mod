package com.mcumod.core.energy;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The section of a dome that is open now, if there is one: at most one on a level. */
public final class DomeGaps {

	/** On a level, sent to all who are there. */
	public static final AttachmentType<DomeGap> GAP = AttachmentRegistry.create(McuMod.id("dome_gap"), b -> b.syncWith(DomeGap.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private DomeGaps() {
	}

	/** From the start of the game: what is sent has to be known before anybody joins. */
	static void register() {
		ServerPlayerEvents.AFTER_RESPAWN.register((before, now, alive) -> again(now.level()));
	}

	/**
	 * Whoever lies dead is not among the players of a level, and never hears what changed there meanwhile. The same value again would not be
	 * sent: it is a tick older, or one that is nowhere, then none.
	 */
	private static void again(ServerLevel level) {
		DomeGap gap = level.getAttached(GAP);
		if (gap != null) level.setAttached(GAP, new DomeGap(gap.source(), gap.turn(), gap.half(), gap.high(), gap.since() - 1));
		else {
			level.setAttached(GAP, new DomeGap(BlockPos.ZERO, 0, 0, 0, 0));
			level.removeAttached(GAP);
		}
	}

	/** The one in that dome, or null. */
	public static DomeGap in(Level level, EnergyDome dome) {
		DomeGap gap = level.getAttached(GAP);
		return gap != null && gap.source().equals(dome.source()) ? gap : null;
	}

	/** Whether what is at that place of the surface, or near it, meets nothing. */
	public static boolean lets(Level level, EnergyDome dome, Vec3 at) {
		DomeGap gap = in(level, dome);
		return gap != null && gap.isIn(dome.centre(), dome.ground(), at, gap.open(level.getGameTime()));
	}
}
