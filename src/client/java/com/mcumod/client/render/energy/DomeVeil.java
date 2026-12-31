package com.mcumod.client.render.energy;

import com.mcumod.client.OldWorld;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.client.render.portal.SodiumBridge;
import com.mcumod.core.energy.DomeGaps;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * What a dome hides from those who are outside. Nothing is taken out of the world: the pieces of terrain above and around the place are
 * simply not drawn, {@link DomeMirage} or {@link DomeClearing} is drawn instead, and creatures and block entities within are skipped.
 * Stepping through changes nothing but that, so that the city is there at once.
 */
public final class DomeVeil {

	/** What a dome hides: columns of terrain, from a height up; or pieces of it. */
	private record Hidden(LongSet columns, int from, LongSet pieces) {

		private boolean holds(int x, int y, int z) {
			return pieces.contains(SectionPos.asLong(x, y, z)) || y >= from && columns.contains(ChunkPos.pack(x, z));
		}
	}

	/** Just before one walks out, what is behind the dome is already looked for. */
	private static final double SOON = -5;
	/** How far above a dome the smoke of a fire under it may have risen. */
	private static final double SMOKE = 24;

	private static final Map<EnergyDome, Hidden> KNOWN = new HashMap<>();
	private static final Map<ClearLand.Land, Hidden> WHOLE = new java.util.WeakHashMap<>();
	private static List<EnergyDome> last = List.of();
	private static Object level;
	/** Of the terrain, for the frame that is being drawn. */
	private static List<Hidden> now = List.of();
	private static int version;
	/** Pieces of terrain one sees through, whatever stands in them. Asked from other threads: never changed, only replaced. */
	private static volatile LongSet open = LongSets.EMPTY_SET;
	private static List<LongSet> opened = List.of();

	private DomeVeil() {
	}

	/** Only a frame with a dome in it lets go of the others: there may be none in the next world. */
	static void register() {
		OldWorld.forget(KNOWN::clear);
	}

	/** The middle of a column of terrain counts, not its corners: what is left over stands in the meadow around the city. */
	public static LongSet columns(EnergyDome dome) {
		LongOpenHashSet columns = new LongOpenHashSet();
		int cx = (int) Math.floor(dome.centre().x) >> 4, cz = (int) Math.floor(dome.centre().z) >> 4, reach = (int) (dome.core() / 16) + 2;
		for (int x = cx - reach; x <= cx + reach; x++) for (int z = cz - reach; z <= cz + reach; z++) {
			double dx = dome.centre().x - Math.clamp(dome.centre().x, x * 16.0, x * 16.0 + 16), dz = dome.centre().z - Math.clamp(dome.centre().z, z * 16.0, z * 16.0 + 16);
			if (dx * dx + dz * dz < dome.core() * dome.core()) columns.add(ChunkPos.pack(x, z));
		}
		return columns;
	}

	/** Lowest section that is hidden. */
	static int lowest(int ground) {
		return ground - 10 >> 4;
	}

	private static List<EnergyDome> domes(Minecraft mc) {
		return mc.level == null || LivePortals.isDrawing() ? List.of() : EnergyDomes.all(mc.level);
	}

	private static double time(Minecraft mc) {
		return mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	/** Whether what is under this dome is hidden from there. */
	static boolean veils(EnergyDome dome, Vec3 eye, double time) {
		// Once a section of it is open, it does not hide anything any more.
		return dome.veils(time) && !dome.sphere().holds(eye) && DomeGaps.in(Minecraft.getInstance().level, dome) == null;
	}

	/** Once for each frame, before the terrain is chosen. @return whether anything is hidden */
	public static boolean refresh() {
		Minecraft mc = Minecraft.getInstance();
		List<Hidden> found = List.of();
		List<EnergyDome> domes = domes(mc), veiled = List.of();
		if (!domes.isEmpty()) {
			Vec3 eye = mc.gameRenderer.mainCamera().position();
			double time = time(mc);
			if (level != mc.level || last != domes) {
				KNOWN.keySet().retainAll(domes);
				last = domes;
				level = mc.level;
			}
			found = new java.util.ArrayList<>();
			veiled = domes.stream().filter(dome -> veils(dome, eye, time)).toList();
			for (EnergyDome dome : veiled) if (!dome.whole()) found.add(KNOWN.computeIfAbsent(dome, d -> new Hidden(columns(d), lowest(d.ground()), LongSets.EMPTY_SET)));
			for (EnergyDome dome : veiled) if (dome.whole()) {
				ClearLand.Land land = ClearLand.of(mc.level, dome.source());
				if (land != null) found.add(WHOLE.computeIfAbsent(land, l -> new Hidden(LongSets.EMPTY_SET, 0, l.hidden())));
			}
		}
		if (!LivePortals.isDrawing()) lookThrough(mc, domes);
		if (mc.level != null) FarVeil.follow(mc.level, domes, veiled);
		if (!found.equals(now)) {
			now = found;
			version++;
		}
		return !now.isEmpty();
	}

	/** The game does not draw what it believes to be behind something: a piece that is not drawn hides nothing. */
	private static void lookThrough(Minecraft mc, List<EnergyDome> domes) {
		List<LongSet> clear = new java.util.ArrayList<>();
		for (EnergyDome dome : domes) if (dome.whole() && dome.veils(time(mc)) && dome.sphere().beyond(mc.gameRenderer.mainCamera().position()) > SOON) {
			ClearLand.Land land = ClearLand.of(mc.level, dome.source());
			if (land != null) clear.add(land.open());
		}
		if (clear.equals(opened)) return;
		opened = clear;
		LongOpenHashSet all = new LongOpenHashSet();
		clear.forEach(all::addAll);
		open = all;
		mc.levelRenderer.sectionOcclusionGraph().invalidate();
		SodiumBridge.lookAgain(mc.levelRenderer);
	}

	/** In sections, from any thread: whether what is behind that piece of terrain is seen, even if it is full of blocks. */
	public static boolean seesThrough(long section) {
		return open.contains(section);
	}

	/** Changes whenever other pieces of terrain are hidden. */
	public static int version() {
		return version;
	}

	/** In sections. */
	public static boolean hidesSection(int x, int y, int z) {
		for (Hidden hidden : now) if (hidden.holds(x, y, z)) return true;
		return false;
	}

	/** Whether something that stands there is out of sight. */
	public static boolean hides(double x, double y, double z) {
		Minecraft mc = Minecraft.getInstance();
		List<EnergyDome> domes = domes(mc);
		if (domes.isEmpty()) return false;
		Vec3 eye = mc.gameRenderer.mainCamera().position(), at = new Vec3(x, y, z);
		double time = time(mc);
		for (EnergyDome dome : domes) if (dome.sphere().holds(at) && covers(mc, dome, at) && veils(dome, eye, time)) return true;
		return false;
	}

	/** Of a particle, when other places have just been hidden: whether it came from one of them. Smoke rises, and stays long. */
	public static boolean isLeftOver(double x, double y, double z) {
		Minecraft mc = Minecraft.getInstance();
		List<EnergyDome> domes = domes(mc);
		if (domes.isEmpty()) return false;
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		double time = time(mc);
		for (EnergyDome dome : domes) if (dome.whole() && y < dome.centre().y + dome.radius() + SMOKE && veils(dome, eye, time)) {
			ClearLand.Land land = ClearLand.of(mc.level, dome.source());
			if (land == null) continue;
			int column = land.ground().at((int) Math.floor(x), (int) Math.floor(z));
			if (land.ground().changes(column) && y >= land.ground().lowest(column)) return true;
		}
		return false;
	}

	/** What is in the ground below, or in a hill that is still seen, is not hidden. */
	private static boolean covers(Minecraft mc, EnergyDome dome, Vec3 at) {
		if (!dome.whole()) return at.y > dome.ground() - 12;
		ClearLand.Land land = ClearLand.of(mc.level, dome.source());
		if (land == null) return false;
		int column = land.ground().at((int) Math.floor(at.x), (int) Math.floor(at.z));
		return land.ground().changes(column) && at.y >= land.ground().lowest(column) && at.y <= land.ground().highest(column) + 1;
	}
}
