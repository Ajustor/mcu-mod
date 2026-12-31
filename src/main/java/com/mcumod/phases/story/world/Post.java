package com.mcumod.phases.story.world;

import com.mcumod.McuMod;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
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
			List.of(new Cache(-6, 0, -12, "hydra_fortress"), new Cache(6, 0, -12, "hydra_fortress"))),
	/** What is left of a laboratory. Its machine is the log of the project. */
	PEGASUS(new BlockPos(0, -13, -12), List.of(
			new Station(Guard.THRALL, -8, 0, -4, 5), new Station(Guard.THRALL, -2, 0, -3, 5), new Station(Guard.THRALL, -5, -13, 1, 5),
			new Station(Guard.THRALL, 5, -13, 1, 5), new Station(Guard.THRALL, 0, -13, -8, 4)),
			List.of(new Cache(-10, -13, -12, "pegasus"), new Cache(10, -13, -12, "pegasus_vault"))),
	/** Loki's. Its machine is the console of the portal. */
	GLASS_TOWER(new BlockPos(4, 48, -11), List.of(
			new Station(Guard.THRALL, 5, 0, -2, 5), new Station(Guard.THRALL, 0, 0, -4, 5), new Station(Guard.THRALL, 1, 12, 0, 4),
			new Station(Guard.THRALL, 1, 24, -4, 4), new Station(Guard.THRALL, 6, 24, 5, 4), new Station(Guard.THRALL, 6, 36, 0, 4)),
			List.of(new Cache(0, 42, -8, "glass_tower"), new Cache(6, 42, -8, "glass_tower"))),
	/** Ultron's. Its machine is a terminal; what keeps it going is {@link #ASSEMBLER}. */
	DRONE_FACTORY(new BlockPos(9, -13, -11), List.of(
			new Station(Guard.SENTINEL, 5, 0, 3, 6), new Station(Guard.SENTINEL, -4, 0, -6, 6), new Station(Guard.STRIKER, 0, -13, 3, 5),
			new Station(Guard.STRIKER, 0, -13, -3, 5), new Station(Guard.SENTINEL, 9, -13, -1, 4)),
			List.of(new Cache(-11, -13, -11, "drone_factory"), new Cache(11, -13, 10, "drone_factory"))),
	/** The church of a town that is about to leave the ground. */
	SOKOVIA(new BlockPos(4, 0, -13), List.of(
			new Station(Guard.SENTINEL, -6, 0, 9, 6), new Station(Guard.SENTINEL, 6, 0, 10, 6), new Station(Guard.STRIKER, 0, 0, 12, 6)),
			List.of(new Cache(-4, 0, -13, "sokovia"), new Cache(-12, 0, 3, "sokovia")));

	/** Those one may find at a station. */
	public enum Guard {
		FURY, AGENT, RIFLEMAN, HEAVY, OFFICER, THRALL, SENTINEL, STRIKER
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

	/** At the top of the tower: its terrace, the machine on it, and where Loki waits. */
	public static final int TERRACE = 48;
	public static final BlockPos DEVICE = new BlockPos(0, TERRACE + 1, -10), WAITS = new BlockPos(0, TERRACE, -5);
	/** In the factory. */
	public static final BlockPos ASSEMBLER = new BlockPos(0, HALL_FLOOR + 1, -9);
	/** In the church, and where its master comes down, in front of it. */
	public static final BlockPos SOKOVIA_CORE = new BlockPos(0, 1, -8), SQUARE = new BlockPos(0, 0, 9);
	private static final double SIGHT = 48;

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

	/** Held by somebody one has to fight, unless one is of their side. */
	public boolean isHostile() {
		return this != SHIELD_OUTPOST;
	}

	/** One whose machine is a radio, to be turned off. */
	public boolean isHydra() {
		return isHostile() && ordinal() < PEGASUS.ordinal();
	}

	/** Whose players are at home there. */
	public Side side() {
		return this == SHIELD_OUTPOST ? Side.SHIELD : isHydra() ? Side.HYDRA : Side.FREE;
	}

	/** Whether its people are after that player. */
	public boolean isHostileTo(Player player) {
		return side() == Side.FREE || Sides.shoots(side(), player);
	}

	/** Whether somebody there is noticed. The tower is tall: from its foot as well as from its top. */
	boolean notices(BlockPos origin, Vec3 at) {
		if (this != GLASS_TOWER) return at.distanceTo(Vec3.atCenterOf(origin.offset(this.at))) < SIGHT;
		return Math.hypot(at.x - origin.getX() - 0.5, at.z - origin.getZ() - 0.5) < SIGHT && at.y > origin.getY() - SIGHT / 2 && at.y < origin.getY() + TERRACE + SIGHT;
	}

	/** Where its people may be. */
	AABB grounds(BlockPos origin) {
		AABB around = new AABB(origin).inflate(SIGHT);
		return this == GLASS_TOWER ? around.expandTowards(0, SIGHT, 0) : around;
	}

	/** On the terrace, from its middle: where the staircase comes out. */
	public static boolean isOverStairs(double x, double z) {
		return x > -9 && x < -1 && z > -1 && z < 9;
	}

	/** Whether that is where one meets the master of the place: his hall, not the stairs that lead to it. */
	public boolean isInHall(BlockPos origin, Vec3 at) {
		double x = at.x - origin.getX() - 0.5, y = at.y - origin.getY(), z = at.z - origin.getZ() - 0.5;
		if (this == GLASS_TOWER) return y > TERRACE - 0.5 && y < TERRACE + 12 && Math.abs(x) < 13 && Math.abs(z) < 13 && !isOverStairs(x, z);
		if (this != HYDRA_FORTRESS) return false;
		boolean stairs = x < STAIRS_EAST && z > STAIRS_NORTH;
		return Math.abs(x) <= HALL_WIDE + 0.5 && Math.abs(z) <= HALL_WIDE + 0.5 && y > HALL_FLOOR && y < HALL_CEILING && !stairs;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
