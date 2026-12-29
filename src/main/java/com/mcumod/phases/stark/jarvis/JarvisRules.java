package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.wakanda.dome.BaseDomeRules;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Who may do what in a base, who is heard, and which server has a network. Nothing of the game is asked here. */
public final class JarvisRules {

	/** Relays and sensors of a server, together; then its speakers, and as many stations. */
	public static final int DEVICES = 64;
	/** Blocks around a speaker. */
	public static final double HEARS = 12;
	/** Who can be in a server, as in a helmet: their ids, the first of them until somebody chooses. */
	public static final List<String> ASSISTANTS = List.of("jarvis", "friday", "edith", "karen");
	/** Minutes of palladium left, and state of a suit out of a hundred, under which it is told. */
	public static final int PALLADIUM_LOW = 5, SUIT_DAMAGED = 50;

	/** A server that wants a network. @param since game time at which it was put there */
	public record Claim(BlockPos pos, long since) {
	}

	private JarvisRules() {
	}

	/** The same list as that of a dome, and the same rights: those on it use what is there, the owner says who is on it. */
	public static Right right(UUID owner, List<Friend> friends, UUID who, boolean operator) {
		return BaseDomeRules.mayManage(owner, who, operator) ? Right.MANAGE : BaseDomeRules.mayUse(owner, friends, who, operator) ? Right.COMMAND : Right.NONE;
	}

	/** Whether the suits listen to that one when only the base hears them: to its owner, and to nobody else, whatever they may do otherwise. */
	public static boolean commandsSuits(UUID owner, UUID who) {
		return who.equals(owner);
	}

	/** What makes the round of what there is to read, and what makes a server look at its network: ticks between two. */
	static final int ROUND = 20, LOOK = 5;

	public static boolean hears(Vec3 speaker, Vec3 who) {
		return speaker.distanceToSqr(who) <= HEARS * HEARS;
	}

	/** The one that has the network: the first that was put there. Null for none. */
	public static Claim oldest(Collection<Claim> claims) {
		return claims.stream().min(Comparator.comparingLong(Claim::since).thenComparingLong(claim -> claim.pos().asLong())).orElse(null);
	}
}
