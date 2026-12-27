package com.mcumod.client.render.energy;

import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * What a dome hides from those who are outside. Nothing is taken out of the world: the pieces of terrain above and around the place are
 * simply not drawn, {@link DomeMirage} is drawn instead, and creatures and block entities within are skipped. Stepping through changes
 * nothing but that, so that the city is there at once.
 */
public final class DomeVeil {

	/** What a dome hides: columns of terrain, from a height up. */
	private record Hidden(LongSet columns, int from) {
	}

	private static final Map<EnergyDome, Hidden> KNOWN = new HashMap<>();
	private static List<EnergyDome> last = List.of();
	private static Object level;
	/** Of the terrain, for the frame that is being drawn. */
	private static List<Hidden> now = List.of();
	private static int version;

	private DomeVeil() {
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
	static int lowest(EnergyDome dome) {
		return dome.ground() - 10 >> 4;
	}

	private static List<EnergyDome> domes(Minecraft mc) {
		return mc.level == null || LivePortals.isDrawing() ? List.of() : EnergyDomes.all(mc.level);
	}

	private static double time(Minecraft mc) {
		return mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	/** Whether what is under this dome is hidden from there. */
	static boolean veils(EnergyDome dome, Vec3 eye, double time) {
		return dome.veils(time) && !dome.sphere().holds(eye);
	}

	/** Once for each frame, before the terrain is chosen. @return whether anything is hidden */
	public static boolean refresh() {
		Minecraft mc = Minecraft.getInstance();
		List<Hidden> found = List.of();
		List<EnergyDome> domes = domes(mc);
		if (!domes.isEmpty()) {
			Vec3 eye = mc.gameRenderer.mainCamera().position();
			double time = time(mc);
			if (level != mc.level || last != domes) {
				KNOWN.keySet().retainAll(domes);
				last = domes;
				level = mc.level;
			}
			found = new java.util.ArrayList<>();
			for (EnergyDome dome : domes) if (veils(dome, eye, time)) found.add(KNOWN.computeIfAbsent(dome, d -> new Hidden(columns(d), lowest(d))));
		}
		if (!found.equals(now)) {
			now = found;
			version++;
		}
		return !now.isEmpty();
	}

	/** Changes whenever other pieces of terrain are hidden. */
	public static int version() {
		return version;
	}

	/** In sections. */
	public static boolean hidesSection(int x, int y, int z) {
		for (Hidden hidden : now) if (y >= hidden.from && hidden.columns.contains(ChunkPos.pack(x, z))) return true;
		return false;
	}

	/** Whether something that stands there is out of sight. */
	public static boolean hides(double x, double y, double z) {
		Minecraft mc = Minecraft.getInstance();
		List<EnergyDome> domes = domes(mc);
		if (domes.isEmpty()) return false;
		Vec3 eye = mc.gameRenderer.mainCamera().position(), at = new Vec3(x, y, z);
		double time = time(mc);
		for (EnergyDome dome : domes) if (dome.sphere().holds(at) && y > dome.ground() - 12 && veils(dome, eye, time)) return true;
		return false;
	}
}
