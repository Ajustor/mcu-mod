package com.mcumod.phases.phase2.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.SuitCourse;
import com.mcumod.core.suit.SuitCourse.Air;
import com.mcumod.core.suit.SuitCourse.Body;
import com.mcumod.core.suit.SuitCourse.Way;
import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPilot;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.core.suit.SuitSwarm;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.SuitTask.Kind;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.ward.Legion;
import com.mcumod.phases.stark.ward.SuitOrders;
import com.mcumod.phases.stark.ward.Ward;
import com.mcumod.phases.stark.ward.Wards;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a suit on its own makes of its {@link SuitTask}: on foot or through the air, whole or in parts, whom it fights and what that costs. It only
 * ever goes where the world is running already, and nothing it does loads any of it. Server only; its pieces are never anywhere but in the
 * {@link SuitSentry}.
 */
final class SentryMind {

	/** As far as it would rather walk, and as much as it climbs on the way. */
	private static final double STROLL = 10, CLIMB = 1.2;
	/** How high above the ground it flies when it leaves or gets there. */
	private static final double HIGH = 2.2;
	/** Blocks of a longer way it goes in one go: whole, or in parts. */
	private static final double LEG = 48, PARTS_LEG = 80;
	/** From how far on, and for what detour, it comes apart. */
	private static final double FAR = 20, DETOUR = 6;
	/** The same in a fight: more than what it gathers at, or it would do nothing else while its target stays around there. */
	private static final double FAR_FOE = 32;
	/** Blocks looked at for one way. */
	private static final int LOOK = 4000;
	/** From how far it fires, how often, and how long it aims first. */
	private static final double RANGE = 16;
	private static final int RELOAD = 25, AIM = 8;
	/** How far from its post, or from whom it follows, it goes after something. */
	private static final double LEASH = 32;
	/** Ticks without a trace of its target before it gives up. */
	private static final int LOST = 1200;
	/** Ticks somebody it was sent to may be gone; that it tries to close on them; that a blow against them is worth an answer. */
	private static final int GONE = 200, TRIES = 600, FRESH = 100;

	private final SuitSentry suit;
	private SuitTask task;
	/** Spent, but still to be taken out of the battery: each time it is, all who see the suit are told. Below 0, what its own reactor has given. */
	private double owed;
	/** Went too low, and rests until its reactor has given enough. */
	private boolean low;

	/** Points still to go through. */
	private final List<Vec3> way = new ArrayList<>();
	/** What the way was looked for, and where it stands at the end of it: null for in the air. */
	private Vec3 goal, spot;
	/** The way goes all the way there. */
	private boolean there;
	/** Where it was going when it last came down, and where it did: that is as good as there. */
	private Vec3 reached, stood;
	/** It comes down whatever is below. */
	private boolean falling;
	private int clock, planned = -100, held, failed, rest, pause;
	private boolean braking, moving;
	/** Where it comes down to wait, once it has nowhere to go. */
	private Vec3 haven;
	/** Its parts on their way, and since when; null when it is whole, or does not know yet. */
	private SuitSwarm swarm;
	private int since;

	/** Whoever it was sent after, while they are there. */
	private LivingEntity foe;
	private int unseen, aimed, reload, chosen, side = 1;
	private boolean aloft;
	/** Whoever wants to step in as soon as it stands. */
	private UUID guest;
	private int patience;
	/** Whom it goes along with, at this moment. */
	private LivingEntity with;
	/** Without whoever it was sent to, then trying to close on them. */
	private int gone, tries;

	SentryMind(SuitSentry suit) {
		this.suit = suit;
	}

	// ------------------------------------------------------------------------------------------------ told what to do

	SuitTask task() {
		return task == null ? SuitTask.guard(suit.position()) : task;
	}

	/** Forgets all about what it did before. */
	void become(SuitTask next) {
		task = next;
		foe = null;
		haven = null;
		guest = null;
		moving = false;
		failed = rest = pause = unseen = gone = tries = 0;
		planned = -100;
		reached = null;
	}

	/** Its plates move: it stands there and does nothing else. */
	void still() {
		way.clear();
		goal = spot = null;
		swarm = null;
		moving = falling = braking = false;
		aimed = 0;
		guest = null;
		suit.aimAt(null);
	}

	/** It has done what it was asked for, or cannot: one that was called upon goes home, another stands guard. */
	private void end() {
		become(task().goesHome() ? SuitTask.home() : SuitTask.idle(suit.position()));
	}

	/** Only when it goes home changes. */
	void prolong(long until) {
		if (task().isCalled()) task = task.called(until);
	}

	boolean isOnTrack() {
		return unseen < 60;
	}

	void welcome(ServerPlayer player) {
		guest = player.getUUID();
		patience = 200;
		haven = null;
	}

	SuitTask.Doing doing() {
		if (suit.isDark()) return SuitTask.Doing.EMPTY;
		if (suit.getTarget() != null) return SuitTask.Doing.FIGHT;
		if (task().kind() == Kind.FOLLOW || with != null) return SuitTask.Doing.FOLLOW;
		return task().kind() != Kind.GUARD || suit.mode() != Mode.GROUND || !suit.getNavigation().isDone() ? SuitTask.Doing.MOVE : SuitTask.Doing.GUARD;
	}

	// ------------------------------------------------------------------------------------------------ power

	private ItemStack chest() {
		return suit.getItemBySlot(EquipmentSlot.CHEST);
	}

	private long charge() {
		return Math.clamp(SuitCharge.get(chest()) - (long) owed, 0, StarkPower.SUIT_CAPACITY);
	}

	/** Not enough to be in the air for long. */
	private boolean isLow() {
		return low = StarkPower.isLow(SuitReactor.get(chest()), low, charge());
	}

	private void spend() {
		boolean empty = SuitCharge.get(chest()) == 0;
		owed += (suit.getTarget() != null ? StarkPower.SUIT_FIGHT : suit.mode() == Mode.GROUND ? StarkPower.SUIT_GUARD : StarkPower.SUIT_FLIGHT) * Legion.thrift(suit.master()) - StarkPower.regain(SuitReactor.get(chest()));
		if (empty || charge() == 0 || suit.tickCount % SuitCharge.PERIOD == 0) settle();
	}

	/** Out of the battery with what it has spent: before anybody else has the pieces too. */
	void settle() {
		float before = SuitCharge.ratio(chest());
		if (owed > 0) SuitCharge.take(chest(), (long) owed);
		else SuitCharge.add(chest(), -(long) owed); // what a full one has no room for is lost
		owed -= (long) owed;
		float now = SuitCharge.ratio(chest());
		if (now > 0) for (float mark : new float[]{StarkPower.SUIT_CRITICAL, StarkPower.SUIT_LOW}) {
			if (before <= mark || now > mark) continue;
			tell("low", Math.round(mark * 100));
			break;
		}
		// One that was empty goes out even if its reactor gives it something already.
		if (now > 0 && before > 0 || suit.mode() != Mode.GROUND || suit.isDark()) return;
		suit.setDark(true);
		suit.level().playSound(null, suit.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 0.8f);
		BlockPos at = suit.blockPosition();
		tell("empty", at.getX(), at.getY(), at.getZ());
	}

	private void tell(String key, Object... with) {
		if (!(suit.master() instanceof ServerPlayer master)) return;
		Object[] all = new Object[with.length + 1];
		all[0] = suit.getTypeName();
		System.arraycopy(with, 0, all, 1, with.length);
		master.sendOverlayMessage(Component.translatable("message.mcu.suit_alone." + key, all));
	}

	// ------------------------------------------------------------------------------------------------ every tick

	void tick(ServerLevel level) {
		if (task == null) task = SuitTask.guard(suit.position());
		if (suit.isDark()) {
			if (suit.tickCount % SuitCharge.PERIOD == 0) SuitCharge.regain(chest());
			ArcReactor own = SuitReactor.get(chest());
			if (!StarkPower.relights(own, charge())) return;
			suit.setDark(false);
			if (own == null) return;
			become(SuitTask.guard(suit.position()));
			SuitReactor.sound(level, suit);
			return;
		}
		spend();
		if (suit.isDark()) return;
		if (task.isOrdered() && suit.tickCount % 100 == 1 && SuitOrders.isOutdated(level, suit)) become(SuitTask.home());
		if (task.isCalled() && level.getGameTime() >= task.until()) become(SuitTask.home());
		with = with(level);
		if (with != null || suit.mode().isInTheAir()) Legion.enlist(suit, with);
		clock++;
		if (reload > 0) reload--;
		switch (suit.mode()) {
			case TAKE_OFF -> {
				suit.getNavigation().stop();
				if (clock < SuitMotion.CROUCH) return;
				turn(Mode.FLYING);
				suit.setDeltaMovement(0, 0.12, 0);
			}
			case LANDING -> {
				land(level);
				return;
			}
			case TOUCH -> {
				if (clock >= SuitMotion.SETTLE) turn(Mode.GROUND);
				return;
			}
			default -> {
			}
		}
		Mode mode = suit.mode();
		if (mode == Mode.GROUND && charge() >= StarkPower.SUIT_CRITICAL * StarkPower.SUIT_CAPACITY && (suit.isUnderWater() || suit.fallDistance > 2 && !suit.onGround())) {
			turn(Mode.FLYING); // it neither drowns nor falls
			mode = Mode.FLYING;
		}
		watchOver(level);
		LivingEntity target = target(level);
		if (guest != null) {
			open(level);
		} else if (mode.isInTheAir() && isLow()) {
			descend(level);
		} else if (target != null) {
			fight(level, target);
		} else {
			suit.aimAt(null);
			aimed = 0;
			obey(level);
		}
	}

	private void turn(Mode mode) {
		clock = 0;
		if (mode != Mode.LANDING) falling = false;
		if (mode == Mode.GROUND || mode == Mode.TOUCH) {
			if (there && spot != null && goal != null) {
				reached = goal;
				stood = suit.position();
			}
			way.clear();
			goal = spot = null;
			haven = null;
			suit.setDeltaMovement(Vec3.ZERO);
		}
		suit.setMode(mode);
	}

	private void obey(ServerLevel level) {
		switch (task.kind()) {
			case GUARD -> {
				if (with != null) {
					task = SuitTask.idle(suit.position()); // wherever they leave it, that is where it stays
					follow(level, with, SuitOrders.BESIDE);
					return;
				}
				if (go(level, task.place(), 1.5, true) || failed < 3) return;
				become(task.loose() ? SuitTask.idle(suit.position()) : SuitTask.guard(suit.position()));
			}
			case GO -> {
				if (go(level, task.place(), 1.5, true)) become(SuitTask.guard(suit.position()));
				else giveUp();
			}
			case COME -> {
				LivingEntity whom = whom(level);
				if (whom == null) wait(level);
				else if (suit.mode() == Mode.GROUND && suit.distanceTo(whom) < 2.4 || go(level, beside(whom, 1.8), 1.2, true)) become(SuitTask.idle(suit.position()));
				else giveUp();
			}
			case FOLLOW -> {
				LivingEntity whom = whom(level);
				if (whom != null) follow(level, whom, task.distance());
				else if (task.goesHome() && ++gone > GONE) end();
				else wait(level);
			}
			case WEAR -> closeOn(level);
			// Out of sight for good, or not loaded yet.
			case ATTACK -> {
				wait(level);
				if (++unseen > (task.isOrdered() ? GONE : LOST)) end();
			}
			case HOME -> {
				if (suit.mode() == Mode.TAKE_OFF || Stations.of(level).sendBack(level, suit)) return;
				tell("no_station");
				become(SuitTask.idle(suit.position()));
			}
		}
	}

	/** It cannot get there: it stays as near as it got. */
	private void giveUp() {
		if (failed < 3) return;
		tell("no_way");
		become(task.kind() == Kind.COME ? SuitTask.idle(suit.position()) : SuitTask.guard(suit.position()));
	}

	/** Up to them, then its plates open: they are in it before they know. If that cannot be, it stays next to them. */
	private void closeOn(ServerLevel level) {
		if (!(whom(level) instanceof ServerPlayer player)) {
			wait(level);
			if (++gone > GONE) end();
			return;
		}
		gone = 0;
		if (Wards.refuses(player) || ++tries > TRIES || failed >= 3) {
			tell("as_drone", player.getDisplayName());
			become(SuitTask.follow(player.getUUID(), 4).ordered(task.order()));
		} else if (suit.comesApart()) {
			if (suit.distanceTo(player) < 48) suit.lendTo(level, player, task.order());
			else go(level, beside(player, 6), 3, false);
		} else if (suit.mode() == Mode.GROUND && suit.distanceTo(player) < 2.4 && suit.onGround() && player.onGround() && suit.getSensing().hasLineOfSight(player)) {
			suit.welcome(player);
		} else {
			go(level, beside(player, 1.7), 0.6, true);
		}
	}

	/** Whoever hurts the one it protects, monster or not, has to do with it. */
	private void watchOver(ServerLevel level) {
		if (task.kind() != Kind.FOLLOW || !task.isOrdered() || !(whom(level) instanceof LivingEntity whom)) return;
		LivingEntity by = whom.getLastHurtByMob();
		if (by != null && by != suit.getTarget() && whom.tickCount - whom.getLastHurtByMobTimestamp() < FRESH && by.distanceTo(whom) < LEASH && mayFight(by)) suit.setTarget(by);
	}

	/** Whoever it was told to follow, or its owner when they lead their suits and it has nothing better to do; null otherwise. */
	private LivingEntity with(ServerLevel level) {
		if (task.kind() == Kind.FOLLOW) return whom(level);
		return task.kind() == Kind.GUARD && task.loose() && Legion.leads(suit.master(), suit, with != null) ? suit.master() : null;
	}

	private LivingEntity whom(ServerLevel level) {
		return task.whom().isPresent() && level.getEntity(task.whom().get()) instanceof LivingEntity who && who.isAlive() && !who.isSpectator() ? who : null;
	}

	private void follow(ServerLevel level, LivingEntity whom, double near) {
		double far = suit.distanceTo(whom);
		// Not somebody who jumps or goes down some stairs.
		boolean up = !whom.onGround() && !whom.isInWater() && level.noCollision(whom.getBoundingBox().expandTowards(0, -2.5, 0));
		if (far > near + 3) moving = true;
		if (failed >= 3) { // no way to them for now
			failed = 0;
			pause = suit.tickCount + 200;
		}
		if (suit.tickCount < pause) {
			wait(level);
		} else if (moving) {
			Vec3 side = Legion.side(suit, whom), beside = side == null ? beside(whom, near) : whom.position().add(side.scale(near));
			if (go(level, up ? beside.add(0, 0.6, 0) : beside, 1.2, !up)) moving = false;
		} else if (!up) {
			wait(level);
		} else if (suit.mode() == Mode.APART) {
			moving = true;
		} else if (suit.mode() == Mode.FLYING) {
			way.clear();
			fly(SuitPilot.CRUISE, whom.position());
		}
	}

	/** On the side it comes from. */
	private Vec3 beside(LivingEntity whom, double far) {
		Vec3 out = suit.position().subtract(whom.position()).multiply(1, 0, 1);
		if (out.length() < 0.3) out = Vec3.directionFromRotation(0f, whom.getYRot() + 90);
		return whom.position().add(out.normalize().scale(far));
	}

	/** Nowhere to go: it comes down where it is, if it is not down already. */
	private void wait(ServerLevel level) {
		if (suit.mode() == Mode.GROUND) {
			if (!suit.getNavigation().isDone()) suit.getNavigation().stop();
			return;
		}
		if (haven == null && suit.tickCount % 10 == 0) haven = landing(level, suit.position(), 12);
		if (haven != null) go(level, haven, 1.5, true);
		else if (suit.mode() == Mode.APART) go(level, suit.position(), 1.5, false);
		else {
			way.clear();
			fly(SuitPilot.CRUISE, null);
		}
	}

	/** There is somebody to be let in. */
	private void open(ServerLevel level) {
		suit.aimAt(null);
		if (--patience < 0 || !(level.getPlayerByUUID(guest) instanceof ServerPlayer player)) {
			guest = null;
			return;
		}
		if (suit.mode() != Mode.GROUND) wait(level);
		else suit.welcome(player);
	}

	/** While it still can: onto the nearest ground, or to its station when there is only water, or straight down. */
	private void descend(ServerLevel level) {
		suit.aimAt(null);
		if (haven == null && charge() > 0) {
			if (suit.tickCount % 10 != 0) {
				wait(level);
				return;
			}
			haven = landing(level, suit.position(), 40);
		}
		if (haven != null && charge() > 0) {
			go(level, haven, 1.5, true);
			return;
		}
		if (haven == null && charge() > 0 && Stations.of(level).sendBack(level, suit)) return;
		if (charge() > StarkPower.SUIT_FLIGHT * 200) {
			wait(level);
			return;
		}
		Vec3 at = suit.position();
		if (isDeadly(level, at)) { // whoever comes for it finds it there
			suit.setDeltaMovement(Vec3.ZERO);
			return;
		}
		if (suit.mode() == Mode.APART) swarm = null;
		falling = true;
		spot = new Vec3(at.x, Math.max(level.getMinY(), floor(level, at)), at.z);
		suit.setMode(Mode.LANDING);
	}

	/** What is straight below, whatever it is, through water too; less than any height if there is nothing. */
	private static double floor(ServerLevel level, Vec3 at) {
		for (BlockPos below = BlockPos.containing(at); below.getY() >= level.getMinY(); below = below.below()) {
			VoxelShape shape = level.getBlockState(below).getCollisionShape(level, below);
			if (!shape.isEmpty() && below.getY() + shape.max(Direction.Axis.Y) <= at.y + 0.1) return below.getY() + shape.max(Direction.Axis.Y);
		}
		return Double.NEGATIVE_INFINITY;
	}

	/** Nothing below at all, or lava. */
	private static boolean isDeadly(ServerLevel level, Vec3 at) {
		if (at.y < level.getMinY() + 2 && floor(level, at) < level.getMinY()) return true;
		for (int down = 0; down < 3; down++) if (level.getFluidState(BlockPos.containing(at).below(down)).is(FluidTags.LAVA)) return true;
		return false;
	}

	// ------------------------------------------------------------------------------------------------ on its way

	/**
	 * One more tick of the way to a place, by whatever means.
	 *
	 * @param near  how close is close enough
	 * @param stand on its feet; hanging in the air otherwise
	 * @return whether it is there
	 */
	private boolean go(ServerLevel level, Vec3 to, double near, boolean stand) {
		Vec3 at = suit.position();
		if (!to.equals(haven)) haven = null;
		boolean moved = goal == null || goal.distanceToSqr(to) > 2.25;
		int now = suit.tickCount;
		return switch (suit.mode()) {
			case GROUND -> {
				if (stand && (at.subtract(to).horizontalDistance() <= near && Math.abs(at.y - to.y) < 1.6 || reached != null && reached.distanceToSqr(to) <= 2.25 && at.distanceTo(stood) < 2)) {
					suit.getNavigation().stop();
					goal = null;
					failed = 0;
					yield true;
				}
				if (!suit.onGround() && clock < 20) yield false; // put down there this very moment
				if (now < rest && !moved || now - planned < 10 || !moved && !suit.getNavigation().isDone()) yield false;
				goal = to;
				planned = now;
				if (stand && strolls(to)) yield false;
				suit.getNavigation().stop();
				if (!isLow() && plan(level, to, stand)) {
					if (suit.mode() == Mode.GROUND) turn(Mode.TAKE_OFF);
				} else {
					rest = now + 100 * ++failed;
					suit.getNavigation().moveTo(to.x, to.y, to.z, 1.2);
				}
				yield false;
			}
			case FLYING -> {
				if (way.isEmpty() || moved && now - planned >= 10 || held > 10 || !there && spot == null && left() < 14 && now - planned >= 20) {
					if (held > 10) failed++;
					if (!braking && !moved && way.isEmpty() && goal != null && there && !stand && at.distanceTo(to) < near + 1) yield true;
					if (now - planned >= (failed > 0 ? 40 : 1) && !plan(level, to, stand)) failed++;
					if (suit.mode() == Mode.APART) yield false;
				}
				Vec3 speed = suit.getDeltaMovement();
				if (spot != null && way.size() == 1 && at.distanceTo(way.getFirst()) < 1.1 && speed.length() < 0.3) {
					turn(Mode.LANDING);
					yield false;
				}
				fly(SuitPilot.CRUISE, null);
				yield !stand && there && way.size() == 1 && at.distanceTo(way.getFirst()) < near;
			}
			case APART -> {
				drift(level, to, stand, moved);
				yield false;
			}
			default -> false;
		};
	}

	private boolean strolls(Vec3 to) {
		Vec3 away = to.subtract(suit.position());
		double far = away.horizontalDistance();
		if (far > STROLL || Math.abs(away.y) > CLIMB || !suit.onGround()) return false;
		Path path = suit.getNavigation().createPath(BlockPos.containing(to.add(0, 0.1, 0)), 0);
		return path != null && path.canReach() && path.getNodeCount() <= far * 1.6 + 4 && suit.getNavigation().moveTo(path, task.kind() == Kind.GUARD && with == null ? 1.0 : 1.4);
	}

	/** Blocks left of the way. */
	private double left() {
		return new Way(way, true).length(suit.position());
	}

	private void fly(double top, Vec3 look) {
		Vec3 at = suit.position(), speed = suit.getDeltaMovement(), moved = at.subtract(suit.xo, suit.yo, suit.zo);
		held = speed.length() > 0.08 && moved.length() < speed.length() * 0.25 ? held + 1 : 0;
		SuitPilot.pass(at, speed, way);
		speed = SuitPilot.steer(at, speed, way, top).add(Legion.apart(suit));
		suit.setDeltaMovement(speed);
		float wanted = look != null ? SuitPilot.heading(look.subtract(at)) : speed.horizontalDistance() > 0.12 ? SuitPilot.heading(speed) : suit.getYRot();
		suit.setYRot(SuitPilot.turn(suit.getYRot(), wanted, 0.2f, 9));
	}

	private void land(ServerLevel level) {
		Vec3 at = suit.position();
		if (suit.onGround() || at.y <= spot.y + 0.02 || falling && suit.isInWater() && suit.getDeltaMovement().y > -0.01) {
			turn(Mode.TOUCH);
			return;
		}
		if (falling ? isDeadly(level, at) : clock % 5 == 0 && !SuitSentry.isRoom(level, spot, suit) || clock > 120) {
			turn(Mode.FLYING);
			way.clear();
			planned = -100;
			haven = null;
			return;
		}
		suit.setDeltaMovement(SuitPilot.land(at, suit.getDeltaMovement(), spot));
	}

	/** Looks for a way there. Off the ground it is only thought of: who asked takes off. @return whether there is one, or one that gets nearer */
	private boolean plan(ServerLevel level, Vec3 to, boolean stand) {
		boolean loose = suit.mode() == Mode.APART;
		if (!loose && suit.getDeltaMovement().length() > 0.1 && suit.comesApart() && suit.mode() == Mode.FLYING && splits(suit.position().distanceTo(to), null, 0)) {
			braking = true; // it stops before it comes apart
			way.clear();
			return true;
		}
		braking = false;
		goal = to;
		planned = suit.tickCount;
		held = 0;
		way.clear();
		spot = null;
		there = false;
		Air air = air(level);
		Vec3 feet = suit.position(), end = reach(level, feet, to);
		if (end == null) return false;
		boolean last = end == to;
		if (stand && last) {
			spot = landing(level, to, 24);
			if (spot != null) end = above(level, spot);
		}
		Vec3 from = suit.mode() == Mode.GROUND ? above(level, feet) : feet;
		Way whole = loose ? null : SuitCourse.find(air, Body.WHOLE, from, end, LOOK);
		double far = feet.distanceTo(spot != null ? spot : end);
		if (loose || suit.comesApart() && splits(far, whole, from.distanceTo(end))) {
			if (scatter(level, air, feet, spot != null ? spot : end, last, loose, whole)) return true;
			if (loose) return false;
		}
		if (whole.points().isEmpty()) return false;
		there = last && whole.there();
		List<Vec3> points = new ArrayList<>();
		points.add(feet);
		if (from != feet) points.add(from);
		points.addAll(over(air, from, whole));
		way.addAll(SuitCourse.round(air, Body.WHOLE, points));
		if (way.size() > 1) way.removeFirst();
		if (last && !whole.there()) { // as near as it gets
			failed++;
			spot = stand ? landing(level, whole.points().getLast(), 3) : null;
			if (spot != null) way.add(above(level, spot));
		}
		return true;
	}

	/** A long straight line is flown in a wide arc. */
	private static List<Vec3> over(Air air, Vec3 from, Way whole) {
		if (!whole.isStraight()) return whole.points();
		Vec3 to = whole.points().getFirst();
		double far = to.subtract(from).horizontalDistance();
		if (far > 14) for (double high = Math.min(5, far / 7); high > 0.5; high *= 0.6) {
			Vec3 up = from.lerp(to, 0.35).add(0, high, 0), down = from.lerp(to, 0.7).add(0, high * 0.8, 0);
			if (SuitCourse.isClear(air, Body.WHOLE, from, up) && SuitCourse.isClear(air, Body.WHOLE, up, down) && SuitCourse.isClear(air, Body.WHOLE, down, to)) return List.of(up, down, to);
		}
		return whole.points();
	}

	/** That place, or as far towards it as the world is running. Null if it cannot go any nearer. */
	private Vec3 reach(ServerLevel level, Vec3 from, Vec3 to) {
		double far = from.distanceTo(to), leg = suit.comesApart() ? PARTS_LEG : LEG;
		if (far <= leg && level.isPositionEntityTicking(BlockPos.containing(to))) return to;
		for (double length = Math.min(leg, far); length > 6; length -= 6) {
			Vec3 at = from.lerp(to, length / far);
			if (!level.isPositionEntityTicking(BlockPos.containing(at))) continue;
			return new Vec3(at.x, Math.max(at.y, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z)) + 4), at.z);
		}
		return null;
	}

	/** Up from there, as far as there is room. */
	private Vec3 above(ServerLevel level, Vec3 feet) {
		for (double up = HIGH; up > 0.3; up -= 0.4) {
			var body = Phase2Entities.SUIT_SENTRY.getDimensions().makeBoundingBox(feet.add(0, 0.02, 0)).expandTowards(0, up, 0);
			if (level.noCollision(suit, body)) return feet.add(0, up, 0);
		}
		return feet.add(0, 0.05, 0);
	}

	/** Somewhere to stand there, or as near as possible. */
	private Vec3 landing(ServerLevel level, Vec3 to, double most) {
		for (double far = 0; far <= most; far += far < 6 ? 1 : 4) {
			for (int turn = 0; turn < (far == 0 ? 1 : 8); turn++) {
				Vec3 at = to.add(Vec3.directionFromRotation(0f, 45 * turn).scale(far));
				if (!level.isPositionEntityTicking(BlockPos.containing(at))) continue;
				Vec3 ground = SuitSentry.ground(level, at, suit);
				if (ground != null) return ground;
			}
		}
		return null;
	}

	private Air air(ServerLevel level) {
		boolean wet = suit.isInWater();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		return (x, y, z) -> {
			if (y < level.getMinY() || y > level.getMaxY()) return false;
			LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
			if (chunk == null) return false;
			BlockState state = chunk.getBlockState(pos.set(x, y, z));
			if (state.isAir()) return true;
			if (!state.getFluidState().isEmpty() && !(wet && state.getFluidState().is(FluidTags.WATER))) return false;
			return state.getCollisionShape(level, pos).isEmpty() && !state.is(BlockTags.FIRE) && !state.is(Blocks.COBWEB) && !state.is(BlockTags.PORTALS);
		};
	}

	// ------------------------------------------------------------------------------------------------ in parts

	/** @param whole the way there for all of it, or null when nobody has looked yet; straight: how long it would be with nothing in between */
	private boolean splits(double far, Way whole, double straight) {
		if (isLow() || suit.getTarget() != null && far < FAR_FOE) return false;
		return far >= FAR || whole != null && (!whole.there() || whole.length(suit.position()) > straight + DETOUR);
	}

	/**
	 * Every part on its own way there, all around the same path.
	 *
	 * @param to   its feet once it is whole again
	 * @param last whether that is where it was going, not only some of the way
	 * @return whether they can: if not, nothing has changed
	 */
	private boolean scatter(ServerLevel level, Air air, Vec3 feet, Vec3 to, boolean last, boolean loose, Way whole) {
		Vec3 up = new Vec3(0, 0.7, 0), low = loose ? feet : feet.add(up);
		Way parts = SuitCourse.find(air, Body.PART, low, to.add(up), LOOK);
		if (!loose && !parts.there() && (whole.there() || last)) return false;
		boolean gathers = last && parts.there() && SuitCourse.fits(air, Body.WHOLE, to.add(0, 0.02, 0)), partway = last && !gathers;
		if (partway) { // as near as they get
			failed++;
			Vec3 near = landing(level, parts.points().isEmpty() ? feet : parts.points().getLast(), 5);
			Way back = near == null ? null : SuitCourse.find(air, Body.PART, low, near.add(up), LOOK);
			if (back != null && back.there()) {
				parts = back;
				spot = to = near;
				gathers = true;
			}
		}
		Vec3 middle = loose ? feet.add(0, 0.3, 0) : feet.add(0, 1, 0), end = to;
		List<Vec3> points = parts.points().stream().map(p -> p.add(0, 0.3, 0)).toList();
		Vec3 before = points.size() < 2 ? feet : points.get(points.size() - 2), facing = whom(level) instanceof LivingEntity who ? who.position().subtract(end) : end.subtract(before);
		float yaw = suit.getYRot(), turned = facing.horizontalDistance() < 0.5 ? yaw : SuitPilot.heading(facing);
		there = gathers && !partway;
		int t = suit.tickCount - since;
		Vec3 speed = loose && swarm != null ? swarm.middle(t).subtract(swarm.middle(t - 1)) : Vec3.ZERO;
		swarm = new SuitSwarm(SuitSwarm.plan(air, feet, yaw, middle, points, end, turned, loose, gathers, suit.parts(), speed));
		since = suit.tickCount;
		if (!loose) {
			suit.getNavigation().stop();
			level.playSound(null, suit.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.7f, 1.7f);
		}
		clock = 0;
		suit.setDeltaMovement(Vec3.ZERO);
		suit.scatter(swarm.plan());
		return true;
	}

	private void drift(ServerLevel level, Vec3 to, boolean stand, boolean moved) {
		int t = suit.tickCount - since;
		boolean joins = swarm != null && swarm.plan().gathers();
		if (joins && t >= swarm.end() + 2) {
			gather(level);
			return;
		}
		boolean late = joins && t > swarm.end() - 34; // they are finding each other already
		if (swarm == null || !joins && t >= swarm.end() || !late && t >= 20 && (moved || t % 10 == 0 && !isOpen(level, t))) {
			if (!plan(level, to, stand)) {
				swarm = new SuitSwarm(SuitSwarm.hover(air(level), suit.position().add(0, 0.3, 0), suit.getYRot(), suit.parts()));
				since = suit.tickCount;
				suit.scatter(swarm.plan());
			}
			t = suit.tickCount - since;
		}
		suit.setPos(swarm.middle(t));
		suit.setYRot(swarm.yaw(t));
	}

	/** Nothing has been built across what is left of the way. */
	private boolean isOpen(ServerLevel level, int t) {
		Air air = air(level);
		for (int ahead = 0; ahead <= 20; ahead += 4) if (!SuitCourse.fits(air, new Body(0.1, 0.2), swarm.middle(Math.min(t + ahead, swarm.end())).add(0, 0.2, 0))) return false;
		return true;
	}

	/** All of them are in their place. */
	private void gather(ServerLevel level) {
		Vec3 at = swarm.plan().to();
		float yaw = swarm.plan().turned();
		boolean stands = spot != null;
		swarm = null;
		suit.setPos(at);
		suit.setYRot(yaw);
		suit.setYHeadRot(yaw);
		suit.setYBodyRot(yaw);
		turn(stands ? Mode.GROUND : Mode.FLYING);
		planned = suit.tickCount;
		level.playSound(null, suit.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1f, 1.1f);
	}

	/** Where that part is, and how fast it goes. Its place on the suit when that is whole. */
	Frame where(SuitPart part) {
		return suit.mode() == Mode.APART && swarm != null ? swarm.at(part, suit.tickCount - since) : Frame.still(part.place(suit.position(), suit.yBodyRot, SuitSentry.TALL, 1), part.turned(suit));
	}

	int apartFor() {
		return swarm == null ? 0 : suit.tickCount - since;
	}

	// ------------------------------------------------------------------------------------------------ fighting

	/** Whoever it fights now, or null. */
	private LivingEntity target(ServerLevel level) {
		if (task.kind() == Kind.ATTACK) {
			if (foe == null || foe.isRemoved() && foe.getRemovalReason() != null && !foe.getRemovalReason().shouldDestroy()) {
				foe = level.getEntity(task.whom().orElse(suit.getUUID())) instanceof LivingEntity who && who != suit ? who : null;
			}
			if (foe != null && (!foe.isAlive() || !mayFight(foe))) end();
			suit.setTarget(foe);
			return foe;
		}
		LivingEntity target = suit.getTarget();
		if (target == null) return null;
		Vec3 post = with != null ? with.position() : task.place();
		if (task.kind().isWatchful() && target.isAlive() && mayFight(target) && target.position().distanceTo(post) < LEASH) return target;
		suit.setTarget(null);
		return null;
	}

	/** Never its owner nor whoever it protects, and nobody they may not hurt. */
	boolean mayFight(LivingEntity target) {
		ServerPlayer master = suit.master();
		if (target == suit || target.getUUID().equals(suit.owner()) || target instanceof Player && master == null) return false;
		if (task().kind() != Kind.ATTACK && task().whom().filter(target.getUUID()::equals).isPresent()) return false;
		if (Wards.of(target) instanceof Ward ward && ward.owner().equals(suit.owner()) || task().kind() == Kind.FOLLOW && target instanceof Player && suit.isSpent()) return false;
		return Combat.canHit(master == null ? suit : master, target);
	}

	private void fight(ServerLevel level, LivingEntity target) {
		int now = suit.tickCount;
		double far = suit.distanceTo(target);
		boolean sees = suit.mode() != Mode.APART && suit.getSensing().hasLineOfSight(target);
		unseen = sees ? 0 : unseen + 1;
		if (unseen > LOST) {
			if (task().kind() != Kind.FOLLOW || !task.goesHome()) end();
			unseen = 0;
			suit.setTarget(null);
			return;
		}
		boolean close = far <= RANGE && unseen < 20;
		if (now >= chosen) {
			chosen = now + 80;
			aloft = !isLow() && SuitCharge.ratio(chest()) > StarkPower.SUIT_LOW && level.noCollision(suit, suit.getBoundingBox().expandTowards(0, suit.mode() == Mode.GROUND ? 3.2 : 0, 0));
		}
		Vec3 over = target.position().add(0, 3, 0);
		switch (suit.mode()) {
			case GROUND -> {
				if (!close) {
					go(level, aloft ? over : target.position(), 3, !aloft);
				} else if (aloft) {
					suit.getNavigation().stop();
					circle(level, target);
					turn(Mode.TAKE_OFF);
				} else {
					suit.getNavigation().stop();
					if (now % 30 == 0 && suit.getRandom().nextInt(3) == 0) side = -side;
					suit.getMoveControl().strafe(far > 12 ? 0.5f : far < 6 ? -0.5f : 0f, 0.5f * side);
					suit.lookAt(target, 30f, 30f);
				}
			}
			case FLYING -> {
				if (!aloft) {
					wait(level);
				} else if (!close) {
					go(level, over, 2, false);
				} else {
					if (goal != null) way.clear();
					goal = spot = null;
					if ((way.size() < 2 || held > 5) && now - planned > 8 || now - planned > 60) circle(level, target);
					fly(SuitPilot.HUNT, target.position());
				}
			}
			case APART -> {
				com.mcumod.McuMod.LOGGER.info("[apart] {} far {} at {} foe {} t {} of {} haven {} goal {} gathers {}", now, far, suit.position(), target.position(), now - since, swarm == null ? -1 : swarm.end(), haven, goal, swarm != null && swarm.plan().gathers());
				if (far > FAR) go(level, over.add(beside(target, 9).subtract(target.position())), 2, false);
				else wait(level);
			}
			default -> {
			}
		}
		aim(level, target, sees && far <= RANGE);
	}

	/** Round its target, up and down a little, on whichever side there is room. */
	private void circle(ServerLevel level, LivingEntity target) {
		Air air = air(level);
		Vec3 at = suit.position(), out = at.subtract(target.position());
		double angle = Math.atan2(out.z, out.x), far = Math.clamp(out.horizontalDistance(), 6.5, 9.5);
		way.clear();
		planned = suit.tickCount;
		held = 0;
		for (int side : new int[]{this.side, -this.side}) {
			Vec3 from = at;
			for (int i = 1; i <= 4; i++) {
				double turn = angle + side * 0.55 * i;
				Vec3 next = null;
				for (double high = 3 + Math.sin(suit.tickCount * 0.02 + i); high >= 0.5 && next == null; high -= 1.2) {
					Vec3 point = target.position().add(Math.cos(turn) * far, high, Math.sin(turn) * far);
					if (SuitCourse.isClear(air, Body.WHOLE, from, point)) next = point;
				}
				if (next == null) break;
				way.add(next);
				from = next;
			}
			if (way.size() < 2) {
				way.clear();
				continue;
			}
			this.side = side;
			return;
		}
	}

	/** Its arm goes up first, then it fires at regular intervals, as long as that lasts. */
	private void aim(ServerLevel level, LivingEntity target, boolean clear) {
		suit.getLookControl().setLookAt(target, 30f, 40f);
		suit.aimAt(clear ? target : null);
		aimed = clear ? aimed + 1 : 0;
		if (aimed < AIM || reload > 0 || charge() < StarkPower.SUIT_SHOT || suit.mode() == Mode.APART) return;
		if (Math.abs(Mth.wrapDegrees(SuitPilot.heading(target.position().subtract(suit.position())) - suit.yBodyRot)) > 70) return;
		reload = RELOAD;
		if (suit.fire(level, target)) owed += StarkPower.SUIT_SHOT * Legion.thrift(suit.master());
		else if (task().kind() != Kind.FOLLOW || !task.goesHome()) end();
	}
}
