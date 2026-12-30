package com.mcumod.client.anim;

import com.mcumod.client.anim.PodPose.Base;
import com.mcumod.client.anim.PodPose.Frame;
import com.mcumod.client.fx.PodRoar;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.suit.CaseRig.Limb;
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
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.multiplayer.ClientLevel;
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
 * way from where the pod was seen last: {@link PodStep} takes over at the first frame of the arrival, and leaves it to this at the last.
 */
public final class PodSight {

	private static final Map<PodStationBlockEntity, PodSight> ALL = new IdentityHashMap<>();
	/** Ticks it goes on by itself while what takes over is not there yet. */
	private static final int WAITS = 10;
	/** Ticks it takes at most to be on its way down once it is told to while it climbs. */
	private static final float SINKS = 12f;

	private final PodStationBlockEntity ramp;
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
	/** Whoever it goes to, as last seen: they may be gone from here a moment before the ramp hears of it. */
	private Base held;
	private Load heldLoad;
	/** It has been seen around somebody. */
	private boolean served;
	private PodRoar roar;

	private PodSight(PodStationBlockEntity ramp) {
		this.ramp = ramp;
	}

	public static void register() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof PodStationBlockEntity ramp) ALL.put(ramp, new PodSight(ramp));
		});
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof PodStationBlockEntity ramp) ALL.remove(ramp);
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			ALL.keySet().removeIf(PodStationBlockEntity::isRemoved);
			for (PodSight sight : ALL.values()) if (sight.ramp.getLevel() == level) sight.tick(level);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(ALL::clear));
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

	private static Base base(Player player, Frame frame, float partial) {
		return new Base(player.getPosition(partial), Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), PodPose.lean(BodyAnim.lean(player, partial), frame.prone()), player.getScale());
	}

	private Matrix4f body(Base base, float t) {
		return inRamp(base.at()).mul(base.matrix()).mul(PodPose.rest(Limb.BODY, t));
	}

	private Entity target() {
		return ramp.target() < 0 ? null : ramp.getLevel().getEntity(ramp.target());
	}

	private Base standing(Entity target, float partial) {
		if (target instanceof Player player) return base(player, first(player, null, partial), partial);
		float yaw = target instanceof LivingEntity suit ? Mth.rotLerp(partial, suit.yBodyRotO, suit.yBodyRot) : target.getYRot(); // the pod shuts on its body, wherever it looks
		return new Base(target.getPosition(partial), yaw, 0f, 1f);
	}

	/** Where in the world the middle of the pod is, whoever shows it: of the ramp then of what is around somebody; each null when it does not. For whoever checks. */
	public Vec3[] seen(float partial) {
		Matrix4f own = hull(partial), other = shown(partial);
		return new Vec3[]{inWorld(own), inWorld(other)};
	}

	private Vec3 inWorld(Matrix4f hull) {
		return hull == null ? null : ramp.middle().add(new Vec3(ramp.turned().mul(hull).transformPosition(new Vector3f(0f, 8f, 0f))));
	}

	/** What {@link PodStep} shows of it around whoever it is around; null once it is over, or not there yet. */
	private Matrix4f shown(float partial) {
		if (ramp.carrier() < 0 || !(ramp.getLevel().getEntity(ramp.carrier()) instanceof SuitCarrier carrier) || !carrier.isPod()) return null;
		Player wearer = ramp.getLevel().getEntity(carrier.podWearerId()) instanceof Player player ? player : null;
		Frame frame = wearer == null ? PodStep.alone(carrier, partial) : PodStep.frame(wearer, partial);
		if (frame == null || (frame.storing() ? frame.t() <= 0f : frame.t() >= PodSequence.GONE)) return null;
		Base base = frame.base() != null ? frame.base() : wearer != null ? base(wearer, frame, partial) : new Base(carrier.getPosition(partial), carrier.getYRot(partial), 0f, 1f);
		return PodRig.place(Shell.HULL, frame.t(), body(base, frame.t()), frame.load(base.lean()));
	}

	// ------------------------------------------------------------------------------------------------ every frame

	/** On the clock of {@link PodLaunch}: how its clamps and its lights are. */
	public float clock(float partial) {
		PodSortie sortie = ramp.sortie();
		return switch (sortie.phase()) {
			case HOME -> ramp.hasPod() ? 0f : PodLaunch.LIFT;
			case BRINGS, FETCHES, LEAVES -> Math.min(PodLaunch.CLEAR, sortie.ticks() + partial);
			case RETURNS, DOWN -> Math.clamp(sortie.ticks() - partial, 0f, PodLaunch.CLEAR);
			case SERVES, AFAR -> PodLaunch.CLEAR;
		};
	}

	/** How hard its jets push, less than 0 when they are out. */
	public float push(float partial) {
		float t = clock(partial);
		return t < PodLaunch.IGNITE ? -1f : t >= PodLaunch.CLEAR ? 1f : PodLaunch.jets(t);
	}

	/** Where it is, from its pixels to the space of the ramp; null when there is nothing for the ramp to show. */
	public Matrix4f hull(float partial) {
		PodSortie sortie = ramp.sortie();
		float t = sortie.ticks() + partial, down = Math.max(0f, sortie.ticks() - partial);
		return switch (sortie.phase()) {
			case HOME -> ramp.hasPod() ? PodFlight.above(0f) : null;
			case BRINGS -> brings(t, partial);
			case FETCHES -> fetches(t, partial);
			case LEAVES -> t < PodFlight.AWAY ? PodFlight.away(t, aimX, aimZ) : null;
			case DOWN -> PodFlight.away(down, aimX, aimZ);
			case AFAR -> null;
			case SERVES -> {
				if (shown(partial) != null) yield null;
				if (served) yield since > WAITS ? null : drifts(partial);
				if (t > WAITS) yield null;
				yield heading == null ? drifts(partial) : brings(PodLaunch.CLEAR + sortie.crossing() + t, partial); // it goes into the arrival by itself
			}
			case RETURNS -> down <= PodLaunch.CLEAR || from == null ? above(Math.min(down, PodLaunch.CLEAR)) : PodFlight.home(down, sortie.crossing(), from);
		};
	}

	/** On its way down. */
	private Matrix4f above(float down) {
		Matrix4f there = PodFlight.above(down);
		return sinks <= 0f ? there : there.translateLocal(0f, PodFlight.slip(turned - down, over, rose, sinks), 0f);
	}

	private Matrix4f brings(float t, float partial) {
		if (target() instanceof Player player) {
			Frame frame = first(player, heading, partial);
			held = base(player, frame, partial);
			heldLoad = frame.load(held.lean());
		}
		if (held == null) return t < PodFlight.AWAY ? PodFlight.away(t, aimX, aimZ) : null;
		return PodFlight.to(t, ramp.sortie().crossing(), body(held, 0f), heldLoad, 1f, winding);
	}

	private Matrix4f fetches(float t, float partial) {
		Entity target = target();
		if (target != null) held = standing(target, partial);
		if (held == null) return t < PodFlight.AWAY ? PodFlight.away(t, aimX, aimZ) : null;
		return PodFlight.fetch(t, ramp.sortie().crossing(), PodFlight.comes(body(held, PodSequence.GONE), load(held)), winding);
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
		if (sortie.phase() != phase) begins(sortie);
		ramp.follow(); // the tick it is told in counts, as for the entity that takes over: one would jump ahead of the other
		if (heading != null && target() instanceof Player player && phase == Phase.BRINGS) heading.tick(player.yBodyRot, 0f);
		remember();
		if (phase != Phase.HOME || was > 0f) hear(level);
		was = phase == Phase.HOME ? 0f : clock(0f);
	}

	private void begins(PodSortie sortie) {
		Phase next = sortie.phase();
		if (phase == Phase.HOME) was = sortie.ticks() < WAITS ? 0f : clock(0f);
		if (next == Phase.RETURNS) from = last == null ? null : before == null ? new Moving(last, new Vector3f(), 0f) : Moving.between(before, last).after(since);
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
			Vector3f aim = target == null ? new Vector3f(0f, 0f, -1f) : inRamp(target.position()).transformPosition(new Vector3f());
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

	/** Where it is now, whoever shows it. */
	private void remember() {
		Matrix4f shown = phase == Phase.SERVES ? shown(0f) : null;
		if (shown != null) served = true;
		Matrix4f now = shown != null || phase == Phase.SERVES ? shown : phase == Phase.HOME ? null : hull(0f);
		if (now == null) {
			since++;
			return;
		}
		before = since > 0 ? null : last;
		last = now;
		since = 0;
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
