package com.mcumod.phases.story.world;

import com.mcumod.McuMod;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

/**
 * A place somebody holds: where its transmitter stands and who keeps it, all counted from the origin of the structure. The
 * features draw around these numbers, the transmitter keeps the place manned. Saved in block states by name.
 */
public enum Post implements StringRepresentable {
	SHIELD_OUTPOST(new BlockPos(0, 0, -3), List.of(
			new Station(Guard.FURY, 0, 0, -1, 0), new Station(Guard.AGENT, -3, 0, 1, 3), new Station(Guard.AGENT, 3, 0, 6, 5), new Station(Guard.AGENT, -3, 0, 6, 5)),
			List.of(new Cache(4, 0, -3, "shield_outpost"))),
	HYDRA_OUTPOST(new BlockPos(0, 0, -4), List.of(
			new Station(Guard.OFFICER, 0, 0, -2, 4), new Station(Guard.RIFLEMAN, -4, 0, 2, 6), new Station(Guard.RIFLEMAN, 4, 0, 2, 6),
			new Station(Guard.RIFLEMAN, 0, 0, 5, 6), new Station(Guard.RIFLEMAN, 6, 6, 6, 1)),
			List.of(new Cache(-7, 0, -7, "hydra_outpost"))),
	/** The one with Loki's scepter. */
	HYDRA_BASE(new BlockPos(3, -10, 8), List.of(
			new Station(Guard.RIFLEMAN, 1, 0, 1, 4), new Station(Guard.RIFLEMAN, -2, -10, 4, 5), new Station(Guard.RIFLEMAN, 2, -10, 4, 5),
			new Station(Guard.OFFICER, -1, -10, 6, 3), new Station(Guard.HEAVY, 1, -10, 6, 3)),
			List.of(new Cache(0, -9, 8, "hydra_base"))),
	HYDRA_LABORATORY(new BlockPos(0, -12, 11), List.of(
			new Station(Guard.HEAVY, -2, -12, 8, 5), new Station(Guard.HEAVY, 2, -12, 8, 5), new Station(Guard.OFFICER, 0, -12, 9, 4),
			new Station(Guard.RIFLEMAN, -8, -12, 4, 5), new Station(Guard.RIFLEMAN, 8, -12, 4, 5), new Station(Guard.RIFLEMAN, 0, -12, 4, 5)),
			List.of(new Cache(-11, -12, 11, "hydra_laboratory"), new Cache(11, -12, 11, "hydra_laboratory"))),
	HYDRA_FORTRESS(new BlockPos(0, 0, -11), List.of(
			new Station(Guard.OFFICER, 0, 0, -7, 4), new Station(Guard.HEAVY, -5, 0, 4, 6), new Station(Guard.HEAVY, 5, 0, 4, 6),
			new Station(Guard.RIFLEMAN, -4, 0, 9, 6), new Station(Guard.RIFLEMAN, 4, 0, 9, 6), new Station(Guard.RIFLEMAN, 0, 0, 1, 6),
			new Station(Guard.RIFLEMAN, 5, 6, 13, 4)),
			List.of(new Cache(-6, 0, -12, "hydra_fortress"), new Cache(6, 0, -12, "hydra_fortress")));

	/** Those one may find at a station. */
	public enum Guard {
		FURY, AGENT, RIFLEMAN, HEAVY, OFFICER
	}

	/** @param radius how far they stray from it */
	public record Station(Guard guard, BlockPos at, int radius) {
		Station(Guard guard, int x, int y, int z, int radius) {
			this(guard, new BlockPos(x, y, z), radius);
		}
	}

	/** @param table of its chest */
	public record Cache(BlockPos at, String table) {
		Cache(int x, int y, int z, String table) {
			this(new BlockPos(x, y, z), table);
		}
	}

	/** Under the fortress: its floor, its ceiling, how far its walls are, and where its master stands. */
	public static final int HALL_FLOOR = -14, HALL_CEILING = -5, HALL_WIDE = 12;
	private static final double STAIRS_EAST = -5.5, STAIRS_NORTH = 5.5;
	public static final BlockPos THRONE = new BlockPos(0, HALL_FLOOR + 2, -9);

	/** Where the transmitter stands. */
	public final BlockPos at;
	public final List<Station> stations;
	public final List<Cache> caches;

	Post(BlockPos at, List<Station> stations, List<Cache> caches) {
		this.at = at;
		this.stations = stations;
		this.caches = caches;
	}

	/** Also what the missions call it. */
	public String structure() {
		return McuMod.id(getSerializedName()).toString();
	}

	public boolean isHydra() {
		return this != SHIELD_OUTPOST;
	}

	/** Whether that is where one meets the master of the place: his hall, not the stairs that lead to it. */
	boolean isInHall(BlockPos origin, Vec3 at) {
		if (this != HYDRA_FORTRESS) return false;
		double x = at.x - origin.getX() - 0.5, y = at.y - origin.getY(), z = at.z - origin.getZ() - 0.5;
		boolean stairs = x < STAIRS_EAST && z > STAIRS_NORTH;
		return Math.abs(x) <= HALL_WIDE + 0.5 && Math.abs(z) <= HALL_WIDE + 0.5 && y > HALL_FLOOR && y < HALL_CEILING && !stairs;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
