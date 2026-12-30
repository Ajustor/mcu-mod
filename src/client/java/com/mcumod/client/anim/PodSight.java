package com.mcumod.client.anim;

import com.mcumod.client.OldWorld;
import com.mcumod.client.anim.PodPose.Base;
import com.mcumod.client.anim.PodPose.Frame;
import com.mcumod.client.fx.PodRoar;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PodCatchUp;
import com.mcumod.core.suit.PodFlight;
import com.mcumod.core.suit.PodFlight.Moving;
import com.mcumod.core.suit.PodFlight.Winding;
import com.mcumod.core.suit.PodHeading;
import com.mcumod.core.suit.PodLaunch;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodRig.Load;
import com.mcumod.core.suit.PodRig.Shell;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.PodSortie;
import com.mcumod.core.suit.PodSortie.Phase;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What is seen of the pod of a ramp while it is not around somebody. The server says what it does ({@link PodSortie}) and this shows how, each
 * way from where the pod was seen last: {@link PodStep} takes over at the first frame of the arrival, and leaves it to this at the last. What
 * one of them has not heard yet, or has missed, never makes it jump: this knows where it was seen, and lets it catch up ({@link PodCatchUp}).
 */
public final class PodSight {

	private static final Map<PodStationBlockEntity, PodSight> ALL = new IdentityHashMap<>();
	/** Of those that are gone, for the land may be told again while one looks at it: then it is the same pod. */
	private static final List<PodSight> LEFT = new ArrayList<>();
	/** Ticks it goes on by itself while what takes over is not there yet. */
	private static final int WAITS = 10;
	/** Ticks it may outlive its ramp. */
	private static final int OUTLIVES = 40;
	/** Ticks it takes at most to be on its way down once it is told to while it climbs. */
	private static final float SINKS = 12f;
	/** Blocks that are caught up with in as many ticks as are left, or that many. */
	private static final float SLIGHT = 0.3f, SLIGHTLY = 4f;
	/** Blocks a tick that it may lose or gain at once as it is around whoever falls: that goes at a pace of its own. */
	private static final float BRUSQUE = 0.5f;
	/** What of a tick is short enough to tell a speed. */
	private static final float MOMENT = 1f / 16f;

	private PodStationBlockEntity ramp;
	private Phase phase = Phase.HOME;
	/** The clock of its ramp on the last tick. */
	private float was;
	private PodHeading heading;
	private Winding winding = new Winding();
	/** Where it was on the last tick, on the one before, and how long ago that is: in the space of the ramp. Null until it has been seen. */
	private Matrix4f last, before;
	private int since;
	/** Where it has begun its way home, and where to it goes when it is lost in the sky. */
	private Moving from;
	private float aimX, aimZ = -1f;
	/** Told to go home while it climbed: on the clock of its way down, how far above that it was, how fast it left it, and for how long. */
	private float turned, over, rose, sinks;
	/** Whoever it goes to, as last seen, or as told: they may be gone from here a moment before the ramp hears of it, or not have come yet. */
	private Base held;
	private Load heldLoad;
	/** The very one it goes to: whoever is back from the dead has the same number. */
	private Entity aimed;
	/** It has been seen around somebody; it goes on by itself until then, for it was all but there; and it was diving after them. */
	private boolean served, comes, dove;
	/** Between where it was seen and where it is said to be. */
	private final PodCatchUp late = new PodCatchUp();
	/** Where it was about to be as the last tick ended, in blocks and in blocks a tick; null when it was not to be seen. */
	private Matrix4f ends;
	private Vector3f speed = new Vector3f();
	/** What the last tick has gone by: what is heard since then only counts from the next one on. */
	private SuitCarrier shows;
	private boolean around;
	private float played;
	private int ticks = -1;
	/** Ticks since its ramp is gone, which it may outlive for a moment. */
	private int lost;
	private PodRoar roar;

	private PodSight(PodStationBlockEntity ramp) {
		this.ramp = ramp;
	}

	public static void register() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof PodStationBlockEntity ramp) ALL.put(ramp, again(ramp));
		});
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof PodStationBlockEntity ramp && ALL.get(ramp) instanceof PodSight sight && !sight.outlives()) LEFT.add(ALL.remove(ramp));
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			LEFT.removeIf(sight -> sight.lost++ > 0);
			ALL.values().removeIf(sight -> sight.ramp.isRemoved() && (sight.lost++ > OUTLIVES || !sight.outlives()));
			for (PodSight sight : ALL.values()) if (sight.ramp.getLevel() == level) sight.tick(level);
		});
		OldWorld.forget(() -> {
			ALL.clear();
			LEFT.clear();
		});
	}

	/** What was seen of the ramp that stood there a moment ago, or of none. */
	private static PodSight again(PodStationBlockEntity ramp) {
		for (Collection<PodSight> all : List.of(LEFT, ALL.values())) for (PodSight sight : all) {
			if (sight.ramp == ramp || !sight.ramp.isRemoved() || sight.lost > 1 || sight.ramp.getLevel() != ramp.getLevel() || !sight.ramp.getBlockPos().equals(ramp.getBlockPos()) || sight.ramp.front() != ramp.front()) continue;
			all.remove(sight);
			sight.ramp = ramp;
			sight.lost = 0;
			return sight;
		}
		return new PodSight(ramp);
	}

	/** Broken as its pod comes to somebody: they have their suit all the same, from where that was. */
	private boolean outlives() {
		return phase == Phase.BRINGS || phase == Phase.DIVES || phase == Phase.SERVES;
	}

	/** Null for one that has just come. */
	public static PodSight of(PodStationBlockEntity ramp) {
		return ALL.get(ramp);
	}

	/** How the pod that comes from a ramp for that player already follows them, or a new one. */
	static PodHeading heading(Player player) {
		for (PodSight sight : ALL.values()) if (sight.heading != null && sight.ramp.target() == player.getId() && sight.ramp.getLevel() == player.level() && sight.phase != Phase.HOME) return sight.heading;
		return new PodHeading(player.yBodyRot);
	}

	// ------------------------------------------------------------------------------------------------ the space of the ramp

	private Matrix4f inRamp(Vec3 at) {
		return ramp.turned().invert().translate(at.subtract(ramp.middle()).toVector3f());
	}

	/** Around that player, as the arrival has it at its first moment. */
	private static Frame first(Player player, PodHeading heading, float partial) {
		float turn = heading == null ? 0f : -heading.behind(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), partial) * Mth.DEG_TO_RAD;
		return new Frame(0f, false, EnumSet.allOf(SuitPiece.class), Set.of(), Set.of(), null, 0f, turn, null, true);
	}

	private static Base base(Player player, float prone, float partial) {
		return new Base(player.getPosition(partial), Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), PodPose.lean(BodyAnim.lean(player, partial), prone), player.getScale());
	}

	private Matrix4f body(Base base, float t) {
		return inRamp(base.at()).mul(base.matrix()).mul(PodPose.rest(Limb.BODY, t));
	}

	private Entity target() {
		return ramp.target() < 0 ? null : ramp.getLevel().getEntity(ramp.target());
	}

	private Base standing(Entity target, float partial) {
		if (target instanceof Player player) return base(player, 0f, partial);
		float yaw = target instanceof LivingEntity suit ? Mth.rotLerp(partial, suit.yBodyRotO, suit.yBodyRot) : target.getYRot(); // the pod shuts on its body, wherever it looks
		return new Base(target.getPosition(partial), yaw, 0f, 1f);
	}

	/** Where in the world the middle of the pod is drawn: by the ramp, then by what is around somebody; each null when it is not. For whoever checks. */
	public Vec3[] seen(float partial) {
		SuitCarrier around = PodStep.draws(raw(partial)) ? carrier() : null;
		Matrix4f other = null;
		if (around != null) {
			Player wearer = PodStep.wearer(around);
			Frame frame = wearer == null ? PodStep.alone(around, partial) : PodStep.frame(wearer, partial);
			Base base = base(around, frame, partial);
			other = PodRig.place(Shell.HULL, frame.t(), body(base, frame.t()), frame.load(base.lean()));
		}
		return new Vec3[]{inWorld(hull(partial)), inWorld(other)};
	}

	/** How far that is from where it is said to be, in blocks. For whoever checks. */
	public double behind(float partial) {
		Matrix4f seen = drawn(partial), should = should(partial);
		return seen == null || should == null ? 0 : PodCatchUp.blocks(seen, should);
	}

	private Vec3 inWorld(Matrix4f hull) {
		return hull == null ? null : ramp.middle().add(new Vec3(ramp.turned().mul(hull).transformPosition(new Vector3f(0f, 8f, 0f))));
	}

	// ------------------------------------------------------------------------------------------------ around somebody

	/** What shows it around somebody, or is about to; null while it is on its own. */
	private SuitCarrier carrier() {
		Phase now = ramp.sortie().phase();
		boolean brings = now == Phase.BRINGS || now == Phase.DIVES;
		if (!brings && now != Phase.FETCHES && now != Phase.SERVES && now != Phase.RETURNS || now == Phase.RETURNS && ramp.carrier() < 0) return null;
		SuitCarrier one = PodStep.around(ramp.getLevel(), ramp.carrier(), ramp.target(), held == null ? null : held.at());
		return one == null || brings && one.isStoring() || now == Phase.FETCHES && !one.isStoring() ? null : one;
	}

	private Frame raw(float partial) {
		SuitCarrier around = carrier();
		return around == null ? null : PodStep.raw(around, partial);
	}

	private static Base base(SuitCarrier around, Frame frame, float partial) {
		if (frame.base() != null) return frame.base();
		Player wearer = PodStep.wearer(around);
		return wearer != null ? base(wearer, frame.prone(), partial) : new Base(around.getPosition(partial), around.getYRot(partial), 0f, 1f);
	}

	/** They tip over in a few ticks as it comes to them in a fall: far behind them, it is above their back at once instead of swinging round there. */
	private static boolean tips(SuitCarrier around, Frame frame) {
		return around.isFalling() && !frame.storing() && frame.base() == null && frame.prone() < 1f;
	}

	/** Where {@link PodStep} has it by itself; a tick that has begun with it ends with it, as fast. */
	private Matrix4f shown(float partial) {
		Frame frame = raw(partial);
		if (frame == null) return drifts(partial);
		SuitCarrier around = carrier();
		Base base = tips(around, frame) ? base(PodStep.wearer(around), 1f, partial) : base(around, frame, partial);
		Matrix4f body = body(base, frame.t());
		PodRig.Load load = frame.load(base.lean());
		if (PodStep.draws(frame)) return PodRig.place(Shell.HULL, frame.t(), body, load);
		return (frame.storing() ? PodFlight.stored(body, load) : PodFlight.left(body, load)).after(PodStep.over(around, partial)).pod();
	}

	/** From where that has the pod to where it is to be seen, in the space of the torso; null when it comes from no ramp, or is where it should be. */
	static Matrix4f late(SuitCarrier around, Frame frame, float partial) {
		for (PodSight sight : ALL.values()) {
			if (sight.ramp.getLevel() != around.level() || sight.carrier() != around) continue;
			if (!PodStep.draws(frame) || sight.isTold() && sight.late.isOver() && !tips(around, frame) || !(sight.drawn(partial) instanceof Matrix4f seen)) return null;
			Base base = base(around, frame, partial);
			PodRig.Load load = frame.load(base.lean());
			return sight.body(base, frame.t()).invert().mul(seen).mul(PodRig.place(Shell.HULL, frame.t(), new Matrix4f(), load).invert());
		}
		return null;
	}

	// ------------------------------------------------------------------------------------------------ every frame

	/** On the clock of {@link PodLaunch}: how its clamps and its lights are. */
	public float clock(float partial) {
		PodSortie sortie = ramp.sortie();
		return switch (sortie.phase()) {
			case HOME -> ramp.hasPod() ? 0f : PodLaunch.LIFT;
			case BRINGS, FETCHES, LEAVES -> Math.min(PodLaunch.CLEAR, sortie.ticks() + partial);
			case RETURNS, DOWN -> Math.clamp(sortie.ticks() - partial, 0f, PodLaunch.CLEAR);
			case DIVES, SERVES, AFAR -> PodLaunch.CLEAR;
		};
	}

	/** How hard its jets push, less than 0 when they are out. */
	public float push(float partial) {
		float t = clock(partial);
		return t < PodLaunch.IGNITE ? -1f : t >= PodLaunch.CLEAR ? 1f : PodLaunch.jets(t);
	}

	/** Where it is seen, from its pixels to the space of the ramp; null when there is nothing for the ramp to show. */
	public Matrix4f hull(float partial) {
		return PodStep.draws(raw(partial)) ? null : drawn(partial);
	}

	/** Nothing was heard since the last tick. */
	private boolean isTold() {
		PodSortie sortie = ramp.sortie();
		SuitCarrier around = carrier();
		return sortie.phase() == phase && sortie.ticks() == ticks && around == shows && (around == null || around.played(0f) == played);
	}

	/** Whoever shows it. */
	private Matrix4f drawn(float partial) {
		if (!isTold()) return ticks < 0 ? ramp.sortie().phase() == Phase.HOME ? should(partial) : null : phase == Phase.HOME ? ends : drifts(partial);
		Matrix4f should = should(partial);
		return should == null ? null : late.seen(should, partial, free(partial));
	}

	private float free(float partial) {
		Frame frame = raw(partial);
		return frame == null ? 1f : PodRig.free(frame.t());
	}

	/** Where it is said to be. */
	private Matrix4f should(float partial) {
		return around ? shown(partial) : way(partial);
	}

	/** The same as long as it is around nobody. */
	private Matrix4f way(float partial) {
		PodSortie sortie = ramp.sortie();
		float t = sortie.ticks() + partial, down = Math.max(0f, sortie.ticks() - partial);
		return switch (sortie.phase()) {
			case HOME -> ramp.hasPod() ? PodFlight.above(0f) : null;
			case BRINGS -> brings(t, partial);
			case FETCHES -> fetches(t, partial);
			case LEAVES -> t < PodFlight.AWAY ? PodFlight.away(t, aimX, aimZ) : null;
			case DIVES -> dives(t, partial);
			case DOWN -> PodFlight.away(down, aimX, aimZ);
			case AFAR -> null;
			case SERVES -> {
				if (!comes || served) yield since > WAITS ? null : drifts(partial);
				if (t > WAITS) yield null;
				yield dove ? dives(sortie.crossing() + t, partial) : brings(PodLaunch.CLEAR + sortie.crossing() + t, partial); // it goes into the arrival by itself
			}
			case RETURNS -> down <= PodLaunch.CLEAR || from == null ? above(Math.min(down, PodLaunch.CLEAR)) : PodFlight.home(down, sortie.crossing(), from);
		};
	}

	/** On its way down. */
	private Matrix4f above(float down) {
		Matrix4f there = PodFlight.above(down);
		return sinks <= 0f ? there : there.translateLocal(0f, PodFlight.slip(turned - down, over, rose, sinks), 0f);
	}

	private void holds(float partial) {
		if (!(target() instanceof Player player)) {
			if (held == null && (held = told(phase == Phase.DIVES ? 1f : 0f)) != null) heldLoad = load(held);
			return;
		}
		Frame frame = first(player, heading, partial);
		held = base(player, phase == Phase.DIVES || dove ? 1f : 0f, partial);
		heldLoad = frame.load(held.lean());
	}

	/** For whoever has just arrived here: its ramp may be there well before the one it goes to. */
	private Base told(float prone) {
		return ramp.target() < 0 ? null : new Base(ramp.at(), ramp.yaw(), PodPose.lean(0f, prone), 1f);
	}

	private Matrix4f dives(float t, float partial) {
		holds(partial);
		return held == null || from == null ? since > WAITS ? null : drifts(partial) : PodFlight.dives(t, ramp.sortie().crossing(), from, body(held, 0f), heldLoad.turn(), winding);
	}

	private Matrix4f brings(float t, float partial) {
		holds(partial);
		return held == null ? null : PodFlight.to(t, ramp.sortie().crossing(), body(held, 0f), heldLoad, 1f, winding);
	}

	private Matrix4f fetches(float t, float partial) {
		Entity target = target();
		if (target != null) held = standing(target, partial);
		else if (held == null) held = told(0f);
		return held == null ? null : PodFlight.fetch(t, ramp.sortie().crossing(), PodFlight.comes(body(held, PodSequence.GONE), load(held)), winding);
	}

	/** As it leans. */
	private static Load load(Base base) {
		return new Frame(0f, false, EnumSet.allOf(SuitPiece.class), Set.of(), Set.of(), null, 0f, 0f, null, true).load(base.lean());
	}

	private Matrix4f drifts(float partial) {
		return last == null ? null : before == null ? last : Moving.between(before, last).after(since + partial).pod();
	}

	// ------------------------------------------------------------------------------------------------ every tick

	private void tick(ClientLevel level) {
		PodSortie sortie = ramp.sortie();
		if (isForNobody(sortie.phase())) ramp.turnBack(held == null ? ramp.at() : held.at(), held == null ? ramp.yaw() : held.yaw());
		if (sortie.phase() != phase) begins(sortie);
		ramp.follow(); // the tick it is told in counts, as for the entity that takes over: one would jump ahead of the other
		if (heading == null && target() instanceof Player player && (phase == Phase.BRINGS || phase == Phase.DIVES)) heading = new PodHeading(player.yBodyRot);
		boolean alone = shows == null;
		shows = carrier();
		played = shows == null ? 0f : shows.played(0f);
		ticks = sortie.ticks();
		if (heading != null && shows == null && target() instanceof Player player && (phase == Phase.BRINGS || phase == Phase.DIVES)) heading.tick(player.yBodyRot, 0f);
		late.tick();
		remember(alone && shows != null && (shows.isFalling() || ramp.isRemoved()));
		if (phase != Phase.HOME || was > 0f) hear(level);
		was = phase == Phase.HOME ? 0f : clock(0f);
	}

	/** Whoever it goes to has died: it turns back, whenever its ramp is heard to say so. */
	private boolean isForNobody(Phase now) {
		if (now != Phase.BRINGS && now != Phase.DIVES && now != Phase.FETCHES) {
			aimed = null;
			return false;
		}
		Entity target = target(), before = aimed;
		if (target != null) aimed = target;
		return target instanceof Player player && (player.isDeadOrDying() || before instanceof LocalPlayer && before != target);
	}

	private void begins(PodSortie sortie) {
		Phase next = sortie.phase();
		if (phase == Phase.HOME) was = sortie.ticks() < WAITS ? 0f : clock(0f);
		if (next == Phase.RETURNS || next == Phase.DIVES) from = last == null ? ramp.from() : before == null ? new Moving(last, new Vector3f(), 0f) : Moving.between(before, last).after(since);
		comes = next == Phase.SERVES && heading != null && ticks > (phase == Phase.DIVES ? 0 : PodLaunch.CLEAR) + sortie.crossing() - WAITS;
		dove = phase == Phase.DIVES;
		sinks = 0f;
		if (next == Phase.RETURNS && sortie.crossing() == 0 && last != null && before != null && sortie.ticks() > PodLaunch.LIFT) {
			// The frame before showed the tick to come already, and that clock counts down from this tick on.
			turned = sortie.ticks() - 1f;
			float climbs = last.m31() - before.m31(), way = PodFlight.above(turned).m31();
			over = last.m31() + climbs - way;
			rose = climbs - PodFlight.above(turned - 1f).m31() + way;
			sinks = Math.clamp(turned - PodLaunch.LIFT, 1f, SINKS);
		}
		if (next == Phase.BRINGS || next == Phase.FETCHES || next == Phase.LEAVES) {
			winding = new Winding();
			held = null;
			Entity target = target();
			heading = next == Phase.BRINGS && target instanceof Player player ? new PodHeading(player.yBodyRot) : null;
			Vector3f aim = inRamp(target == null ? ramp.at() : target.position()).transformPosition(new Vector3f());
			aimX = aim.x;
			aimZ = aim.z;
		}
		if (next == Phase.HOME) {
			last = before = null;
			heading = null;
		}
		served = false;
		phase = next;
	}

	/** Where it is now, whoever shows it: from where it was, whatever is said. @param dives after somebody it was not close to, on purpose */
	private void remember(boolean dives) {
		around = PodStep.draws(raw(0f));
		boolean real = around || phase != Phase.SERVES;
		if (around && phase == Phase.SERVES) served = true;
		Matrix4f should = real ? should(0f) : null;
		if (should == null) since++;
		if (!real) should = should(0f);
		if (should == null) {
			ends = null;
			late.stops();
			return;
		}
		if (ends == null) late.stops();
		else goesOn(should, dives);
		if (real) {
			before = since > 0 ? null : last;
			last = phase == Phase.HOME ? null : drawn(0f);
			since = 0;
		}
		ends = drawn(1f);
		speed = speed(drawn(1f - MOMENT), ends);
	}

	/** Nothing was missed when a tick begins where the last one ended. */
	private void goesOn(Matrix4f should, boolean dives) {
		Matrix4f now = late.seen(should, 0f, free(0f));
		Vector3f faster = speed.sub(speed(should, should(MOMENT)), new Vector3f());
		if (!PodCatchUp.differs(ends, now) && !(dives && faster.length() > BRUSQUE)) return;
		if (!dives && PodCatchUp.blocks(ends, now) > PodCatchUp.LEAP) {
			late.stops();
			return;
		}
		Frame frame = raw(0f);
		float takes = dives && frame != null ? Math.max(PodCatchUp.TICKS, (PodSequence.PRESS - frame.t()) / shows.pace()) : PodCatchUp.blocks(ends, now) < SLIGHT && !late.isOver() ? SLIGHTLY : PodCatchUp.takes(PodCatchUp.blocks(ends, should), faster.length());
		takes = Math.max(takes, late.left());
		// As the suit touches them it is where they are, all of a sudden if anything is left by then.
		if (frame != null && !frame.storing() && frame.t() < PodSequence.PRESS) takes = Math.min(takes, Math.max(SLIGHTLY, (PodSequence.PRESS - frame.t()) / shows.pace()));
		late.begins(ends, should, faster, takes);
	}

	private static Vector3f speed(Matrix4f from, Matrix4f to) {
		Vector3f middle = new Vector3f(0f, 8f, 0f);
		if (from == null || to == null) return new Vector3f(); // out of sight in a moment
		return to.transformPosition(new Vector3f(middle)).sub(from.transformPosition(middle)).div(MOMENT);
	}

	private static boolean passes(float moment, float from, float to) {
		return from < moment && moment <= to;
	}

	/** Its clamps, its jets, and the smoke they raise on the grid: the same moments both ways. */
	private void hear(ClientLevel level) {
		boolean lands = phase == Phase.RETURNS || phase == Phase.DOWN || phase == Phase.HOME;
		float t = phase == Phase.HOME ? 0f : clock(0f), low = Math.min(was, t), high = Math.max(was, t);
		Vec3 foot = ramp.middle();
		for (float clamp : new float[]{PodLaunch.UPPER, PodLaunch.LOWER}) if (passes(clamp, low, high)) {
			sound(level, foot.add(0, clamp == PodLaunch.UPPER ? 2.3 : 1.2, 0), lands ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, 0.8f, 0.8f);
			if (lands) sound(level, foot.add(0, 1.2, 0), SoundEvents.IRON_DOOR_CLOSE, 0.6f, 0.8f);
		}
		if (passes(PodLaunch.IGNITE, low, high)) sound(level, foot.add(0, 0.5, 0), lands ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.FIRECHARGE_USE, 0.7f, lands ? 0.7f : 0.8f);
		Matrix4f hull = phase == Phase.HOME || phase == Phase.SERVES ? null : hull(0f);
		float push = hull == null ? 0f : Math.max(0f, push(0f));
		if (push > 0f) {
			Vector3f at = ramp.turned().mul(hull).transformPosition(new Vector3f(0f, 24f, 0f));
			Vec3 there = foot.add(at.x, at.y, at.z);
			if (roar == null || !roar.isPlaying()) roar = PodRoar.play(there);
			roar.hold(there, 0.4f + 0.6f * push, 0.75f + 0.15f * push);
		}
		float smoke = phase == Phase.HOME || phase == Phase.SERVES || phase == Phase.AFAR ? 0f : PodLaunch.smoke(t);
		RandomSource random = level.getRandom();
		for (int i = Math.round(8f * smoke); i > 0; i--) {
			double angle = random.nextDouble() * Mth.TWO_PI, x = Math.cos(angle), z = Math.sin(angle), out = 0.12 + 0.12 * random.nextDouble();
			level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CLOUD, foot.x + x * 0.55, foot.y + 0.3, foot.z + z * 0.55, x * out, 0.02 + 0.05 * random.nextDouble(), z * out);
		}
	}

	private static void sound(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
	}
}
