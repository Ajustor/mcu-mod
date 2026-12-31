package com.mcumod.gametest;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.SuitAloft;
import com.mcumod.phases.phase2.entity.SuitFlight;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Follows the parts of the one suit of a scene as they are drawn, whatever draws them: a station, something that flies, a suit that stands, a
 * body. At every tick of the client each has to be drawn once, and not far from where it was.
 */
final class Trajectories {

	/** Up to here from the eye, a part that comes or goes for no reason is seen to; from there on nobody looks. */
	private static final double IN_SIGHT = 30, TOO_FAR = 50;
	/** Blocks a tick, and how much of that may change within one: a little more than what the paths are tested for. */
	private static final double SPEED = 3.6, PULL = 1.3;
	/** Degrees a tick around itself, twice what it takes to go half round on the way. */
	private static final float TURN = 16;

	private static volatile List<BlockPos> stations = List.of();
	private static boolean registered, on;
	private static int time;
	private static final Map<SuitPart, Vec3> LAST = new EnumMap<>(SuitPart.class), PACE = new EnumMap<>(SuitPart.class);
	private static final Map<SuitPart, Float> YAW = new EnumMap<>(SuitPart.class);
	private static final Map<SuitPart, String> WHO = new EnumMap<>(SuitPart.class);
	private static final Map<SuitPart, Integer> LEFT = new EnumMap<>(SuitPart.class), THERE = new EnumMap<>(SuitPart.class);
	private static final List<String> WRONG = new ArrayList<>();
	private static double fastest, pulled;
	private static float turned;

	private record Seen(String by, Vec3 at, float yaw, boolean hiding) {
	}

	private Trajectories() {
	}

	/** On the client. */
	static void start(List<BlockPos> places) {
		if (!registered) ClientTickEvents.END_CLIENT_TICK.register(Trajectories::tick);
		registered = on = true;
		stations = places;
		time = 0;
		fastest = pulled = turned = 0;
		for (Map<?, ?> map : List.of(LAST, PACE, YAW, WHO, LEFT, THERE)) map.clear();
		WRONG.clear();
	}

	/** @return what was wrong, nothing if all is well */
	static List<String> stop() {
		on = false;
		return List.copyOf(WRONG);
	}

	static String summary() {
		return "%d ticks, at most %.2f blocks a tick, changing by %.2f, turning by %.0f degrees".formatted(time, fastest, pulled, turned);
	}

	/** At how many different ticks the parts left, and got where they went. */
	static int departures() {
		return new TreeSet<>(LEFT.values()).size();
	}

	static int arrivals() {
		return new TreeSet<>(THERE.values()).size();
	}

	private static void tick(Minecraft mc) {
		if (!on || mc.level == null || mc.player == null) return;
		time++;
		Map<SuitPart, List<Seen>> seen = new EnumMap<>(SuitPart.class);
		for (BlockPos at : stations) if (mc.level.getBlockEntity(at) instanceof SuitStationBlockEntity station) for (SuitPart part : station.parts()) see(seen, part, "station", station.place(part), station.front().toYRot(), false);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof SuitSentry suit) {
				Frame body = suit.look(0f);
				boolean flies = suit.mode() != Mode.GROUND;
				for (SuitPart part : suit.parts()) {
					Frame alone = suit.mode() == Mode.APART ? suit.look(part, 0f) : null;
					if (alone != null) see(seen, part, "flying", alone.at(), alone.yaw(), false);
					else see(seen, part, flies ? "flying" : "standing", leaning(body, part.place(body.at(), body.yaw(), SuitSentry.TALL, 1)), part.turned(suit), false);
				}
			} else if (e instanceof Player player) {
				for (SuitPart part : SuitPart.values()) {
					ItemStack on = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(part.piece()));
					if (on.getItem() instanceof MarkSuitPieceItem && SuitParts.of(on).contains(part)) see(seen, part, "worn", Hulkbuster.place(part, on, player), part == SuitPart.HELMET ? player.yHeadRot : player.yBodyRot, false);
				}
				for (BodyAnim.Leaving off : BodyAnim.leaving(player, 0f)) for (SuitPart part : SuitParts.of(off.stack())) {
					if (off.slot() == ArmorGantryBlockEntity.slotOf(part.piece())) see(seen, part, "coming off", part.place(player), player.yBodyRot, off.plates().coming()[part.ordinal()] < 0f);
				}
			} else if (e instanceof SuitAloft aloft) {
				if (aloft.isInStation() || aloft instanceof SuitFlight flight && flight.isReplaced() || aloft.isStillOn()) continue;
				if (aloft instanceof FlyingSuitPiece piece && piece.isWorn()) continue;
				Frame now = aloft.look(0f);
				for (SuitPart part : aloft.parts()) {
					see(seen, part, "flying", aloft.plan().whole() ? part.place(now.at(), now.yaw(), SuitSentry.TALL, 1) : now.at(), now.yaw() + (part == SuitPart.HELMET ? aside(aloft, now) : 0), aloft instanceof FlyingSuitPiece piece && piece.opening(0f) != null);
				}
			}
		}
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		seen.values().forEach(them -> them.removeIf(one -> one.at.distanceTo(eye) > TOO_FAR));
		for (SuitPart part : SuitPart.values()) {
			List<Seen> now = seen.getOrDefault(part, List.of());
			Vec3 last = LAST.get(part);
			if (now.size() > 1) wrong(part + " is drawn " + now.size() + " times: " + now.stream().map(Seen::by).toList());
			if (now.isEmpty() && last != null && last.distanceTo(eye) < IN_SIGHT && !WHO.get(part).equals("hiding")) wrong(part + " vanishes, " + WHO.get(part) + " until then");
			if (now.isEmpty()) {
				for (Map<SuitPart, ?> map : List.of(LAST, PACE, YAW, WHO)) map.remove(part);
				continue;
			}
			Seen one = now.getFirst();
			if (last == null && time > 1 && one.at.distanceTo(eye) < IN_SIGHT && !one.hiding) wrong(part + " appears, " + one.by);
			if (last != null) {
				Vec3 pace = one.at.subtract(last), before = PACE.getOrDefault(part, pace);
				double speed = pace.length(), pull = pace.subtract(before).length();
				fastest = Math.max(fastest, speed);
				pulled = Math.max(pulled, pull);
				if (speed > SPEED || pull > PULL) wrong("%s jumps: %.2f blocks, %.2f more than before, from %s to %s".formatted(part, speed, pull, WHO.get(part), one.by));
				// A body or a suit that stands turns as it likes.
				float turn = one.by.equals("flying") || "flying".equals(WHO.get(part)) ? Math.abs(Mth.wrapDegrees(one.yaw - YAW.get(part))) : 0;
				turned = Math.max(turned, turn);
				if (part == SuitPart.HELMET) for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SuitSentry suit) com.mcumod.McuMod.LOGGER.info("HEAD {} {} body {} head {} y {} turn {}", time, suit.mode(), suit.yBodyRot, suit.yHeadRot, suit.getYRot(), turn);
				if (turn > TURN) wrong("%s snaps round by %.0f degrees, from %s to %s".formatted(part, turn, WHO.get(part), one.by));
				if (one.by.equals("flying") && speed > 0.02) LEFT.putIfAbsent(part, time);
				if (!one.by.equals("flying") && "flying".equals(WHO.get(part))) THERE.put(part, time);
				PACE.put(part, pace);
			}
			LAST.put(part, one.at);
			YAW.put(part, one.yaw);
			WHO.put(part, one.hiding ? "hiding" : one.by);
		}
	}

	/** A body turns around its hips. */
	private static Vec3 leaning(Frame body, Vec3 at) {
		Vec3 ahead = Vec3.directionFromRotation(0f, body.yaw()), right = new Vec3(-ahead.z, 0, ahead.x), hips = body.at().add(0, 0.9, 0), from = at.subtract(hips);
		double lean = Math.toRadians(body.lean()), roll = Math.toRadians(body.roll()), up = from.y, forward = from.dot(ahead), aside = from.dot(right);
		double high = up * Math.cos(lean) - forward * Math.sin(lean), far = forward * Math.cos(lean) + up * Math.sin(lean);
		return hips.add(ahead.scale(far)).add(right.scale(aside * Math.cos(roll) + high * Math.sin(roll))).add(0, high * Math.cos(roll) - aside * Math.sin(roll), 0);
	}

	/** Degrees between the way it flies and the way that helmet looks. */
	private static float aside(SuitAloft aloft, Frame now) {
		if (aloft instanceof SuitFlight flight) return flight.aside(0f);
		if (!(aloft instanceof FlyingSuitPiece piece) || piece.wearerId() < 0 || piece.target() == null || piece.nearness(0f) < 0.5f) return 0;
		return BodyAnim.standing(piece.target(), 0f)[1] * Mth.RAD_TO_DEG * (1 - now.air());
	}

	private static void see(Map<SuitPart, List<Seen>> seen, SuitPart part, String by, Vec3 at, float yaw, boolean hiding) {
		seen.computeIfAbsent(part, p -> new ArrayList<>()).add(new Seen(by, at, yaw, hiding));
	}

	private static void wrong(String what) {
		if (WRONG.size() < 12) WRONG.add("tick " + time + ": " + what);
	}
}
