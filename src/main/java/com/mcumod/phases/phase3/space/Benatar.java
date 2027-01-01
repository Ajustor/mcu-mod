package com.mcumod.phases.phase3.space;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.crew.CrewMate;
import com.mcumod.phases.phase3.crew.CrewRules;
import com.mcumod.phases.phase3.crew.Crews;
import com.mcumod.phases.phase3.knowhere.KnowhereItems;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The ship of the Guardians: a pilot and three passengers, their pets included. The pilot's game moves it, as it does a
 * boat; without a pilot the server lets it settle on the ground, where it waits. Shot down, it is a wreck again, which can
 * always be repaired: it is never lost.
 */
public class Benatar extends Entity {

	private static final EntityDataAccessor<Float> HULL = SynchedEntityData.defineId(Benatar.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> WRECK = SynchedEntityData.defineId(Benatar.class, EntityDataSerializers.BOOLEAN);

	/** Going through the jump points of the galaxy. */
	private static final EntityDataAccessor<Boolean> JUMPING = SynchedEntityData.defineId(Benatar.class, EntityDataSerializers.BOOLEAN);

	/** What the mechanics of Knowhere fit in it, each once and for good. */
	public enum Part {
		/** Half as much hull again, and more. */
		PLATING,
		/** A third faster, in the air and in space. */
		ENGINE,
		/** Twenty-seven slots, opened by a crouched click on the ship. */
		HOLD;

		private int bit() {
			return 1 << ordinal();
		}
	}

	private static final EntityDataAccessor<Integer> PARTS = SynchedEntityData.defineId(Benatar.class, EntityDataSerializers.INT);
	/** Where the pilot of the crew takes it: the place of a {@link Planet} in its list, or -1. */
	private static final EntityDataAccessor<Integer> COURSE = SynchedEntityData.defineId(Benatar.class, EntityDataSerializers.INT);
	private static final int ROOM = 27;
	/** How many it takes, besides the crew: there is one more seat, for them only. */
	private static final int ROOM_FOR = 4;

	/** What is carried in it. */
	private final SimpleContainer hold = new SimpleContainer(ROOM) {
		@Override
		public boolean stillValid(Player player) {
			return !isRemoved() && player.distanceToSqr(Benatar.this) < 64;
		}
	};

	public static final float MAX_HULL = 300f, PLATED_HULL = 500f;
	/** What one titanium ingot mends. */
	private static final float PATCH = 60f;
	private static final double PETS = 6;
	/** Pilot, copilot, and two behind: to the left, up, ahead. All within its box, so that nobody sits in a wall. */
	private static final Vec3[] SEATS = {new Vec3(0.55, 1.3, 1.25), new Vec3(-0.55, 1.3, 1.25), new Vec3(0.55, 1.3, 0.1), new Vec3(-0.55, 1.3, 0.1), new Vec3(0, 1.3, -0.6)};

	/** Client: how much the engines push, 0 to 1, and how far it leans. */
	private float thrust, thrustO, roll, rollO;
	/** Just drawn with its world: trees grow after it, some of them through it. */
	private boolean fresh;
	/** Aboard at the last tick. */
	private final Set<Integer> seated = new HashSet<>();
	/** Server: where it left the Earth, the world it is about to go to, and where it was a tick ago. */
	private Vec3 home = Vec3.ZERO;
	private ServerLevel bound;
	private Vec3 last = Vec3.ZERO;
	private int since;
	/** Server: ticks into a jump, and where it leads. */
	private int jump;
	private Planet goal;
	/** Client: it stands in for the real one, which the server has yet to send; the seat of whoever plays, or -1. */
	private int standIn = -1;
	/** Client: how it went on from another one, and the ticks left to do so by itself until the server says where it is. */
	private Vec3 coast = Vec3.ZERO;
	private int coasts;
	/** More than the server ever takes: it does not fly away if nothing comes. */
	private static final int COASTS = 10;
	/** Client: its last moves for whoever does not fly it. One alone says little: it may be a tick of catching up on several words at once. */
	private final Deque<Vec3> moves = new ArrayDeque<>();
	private static final int MOVES = 4;
	/** Slower than it was seen to go: too far, it would be pulled back. */
	private static final double COASTING = 0.6;
	/** Client: how it moves for whoever is aboard and does not fly it, and where that has put it last. */
	private final ShipFollow follow = new ShipFollow();
	private Vec3 shown;
	/** Ticks: when a jump comes out, and when the next one can start. */
	private static final int JUMP_OUT = 45, JUMP_AGAIN = 100;
	/** How far it may go between two ticks of a server that is late: a second of flight in space. */
	public static final double FARTHEST = ShipFlight.SPACE_CRUISE * ShipFlight.ENGINE * 20;

	public Benatar(EntityType<? extends Benatar> type, Level level) {
		super(type, level);
	}

	/** Lying where it fell, to be repaired. */
	public static Benatar wreck(Level level) {
		Benatar ship = new Benatar(Phase3Entities.BENATAR, level);
		ship.entityData.set(WRECK, true);
		ship.fresh = true;
		return ship;
	}

	public static Map<Item, Integer> repairs() {
		Map<Item, Integer> needed = new LinkedHashMap<>();
		needed.put(Phase1Items.TITANIUM_INGOT, 16);
		needed.put(Phase1Items.PALLADIUM_INGOT, 4);
		needed.put(Phase1Items.ARC_REACTOR, 1);
		return needed;
	}

	/** Seated in one: heroes keep their powers for when they get out. */
	public static boolean carries(Entity entity) {
		return entity.getVehicle() instanceof Benatar;
	}

	public boolean hasPlayer() {
		for (Entity one : getPassengers()) if (one instanceof Player) return true;
		return false;
	}

	public boolean has(Part part) {
		return (entityData.get(PARTS) & part.bit()) != 0;
	}

	/** False when it has it already. */
	public boolean fit(Part part) {
		if (has(part)) return false;
		entityData.set(PARTS, entityData.get(PARTS) | part.bit());
		if (part == Part.PLATING) entityData.set(HULL, hull() + PLATED_HULL - MAX_HULL);
		return true;
	}

	/** What is in its hold. */
	public SimpleContainer carried() {
		return hold;
	}

	/** By whoever looks after it on the way. */
	public void mend(float points) {
		if (!isWreck() && hull() < maxHull()) entityData.set(HULL, Math.min(maxHull(), hull() + points));
	}

	public int course() {
		return entityData.get(COURSE);
	}

	/** @param planet -1 to give the helm back */
	public void steerTo(int planet) {
		entityData.set(COURSE, planet);
	}

	/** Server: the first touch of the captain gives them the helm back, and so does getting there. */
	private void keepCourse() {
		if (course() < 0) return;
		Planet to = Planet.values()[course()];
		boolean there = Space.planet(level()) == to && Course.isThere(to, getY());
		if (!there && getControllingPassenger() instanceof ServerPlayer pilot && getPassengers().stream().anyMatch(one -> one instanceof CrewMate mate && mate.member() == CrewRules.Member.PILOT)) {
			Input in = pilot.getLastClientInput();
			if (!in.forward() && !in.backward() && !in.left() && !in.right() && !in.jump()) return;
		}
		steerTo(-1);
		if (getControllingPassenger() instanceof ServerPlayer pilot) pilot.sendOverlayMessage(Component.translatable(there ? "message.mcu.crew.there" : "message.mcu.crew.helm"));
	}

	/** Where the crew's pilot looks, or null when the captain flies. */
	private Course.Helm helm(Player pilot) {
		if (course() < 0 || pilot.zza != 0 || pilot.xxa != 0 || pilot.isJumping()) return null;
		Planet to = Planet.values()[course()], here = Space.planet(level());
		if (Space.isSpace(level())) return Course.inSpace(to, getX(), getY(), getZ());
		if (here == null) return null;
		return here == to ? new Course.Helm(getYRot(), 25) : Course.out(here, getX(), getY(), getZ(), getYRot());
	}

	public float maxHull() {
		return has(Part.PLATING) ? PLATED_HULL : MAX_HULL;
	}

	public boolean isWreck() {
		return entityData.get(WRECK);
	}

	public float hull() {
		return entityData.get(HULL);
	}

	public float thrust(float partial) {
		return Mth.lerp(partial, thrustO, thrust);
	}

	public float roll(float partial) {
		return Mth.lerp(partial, rollO, roll);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(HULL, MAX_HULL);
		builder.define(WRECK, false);
		builder.define(JUMPING, false);
		builder.define(PARTS, 0);
		builder.define(COURSE, -1);
	}

	// ------------------------------------------------------------------ flight

	@Override
	public LivingEntity getControllingPassenger() {
		if (isWreck() || standIn > 0) return null;
		for (Entity one : getPassengers()) if (one instanceof Player player) return player;
		return null;
	}

	@Override
	protected InterpolationHandler createInterpolationHandler() {
		return LinearInterpolationHandler.create(this, 3);
	}

	/**
	 * On clients, where there is no land yet as well: after a jump, or when it flies faster than the land comes. The game leaves out whatever stands on
	 * none, and those aboard with it: they were stuck in the look they had, which shook against the one they turned to.
	 */
	@Override
	public boolean isAlwaysTicking() {
		return level().isClientSide() || super.isAlwaysTicking();
	}

	/** Whether the game has all the land under it, once it has moved by that much. */
	private boolean hasLand(Vec3 moved) {
		return hasLand(getBoundingBox().move(moved));
	}

	private boolean hasLand(AABB box) {
		for (int x = Mth.floor(box.minX) >> 4; x <= Mth.floor(box.maxX) >> 4; x++) {
			for (int z = Mth.floor(box.minZ) >> 4; z <= Mth.floor(box.maxZ) >> 4; z++) if (!level().getChunkSource().hasChunk(x, z)) return false;
		}
		return true;
	}

	/** Client: straight on by itself, as long as there is land: whoever flies it waits for it too, and it would be pulled back. */
	private void goOn(Vec3 moved) {
		if (hasLand(moved)) setPos(position().add(moved));
	}

	/**
	 * Client: whether whoever plays is aboard without flying it, or was: between two worlds it is still seen for a tick after they have been taken out, and
	 * the game would have it leap to where the server last said. Then until it is where the server has it.
	 */
	private boolean isFollowed() {
		if (!level().isClientSide()) return false;
		for (Entity one : getPassengers()) if (one.isLocalInstanceAuthoritative()) return true;
		return shown != null && shown.distanceToSqr(word()) > 0.01;
	}

	/** Where the server last said that it is. */
	private Vec3 word() {
		return getPositionCodec().delta(Vec3.ZERO).scale(-1);
	}

	/** Client: as the server says, for whoever is aboard. While no word of it comes, neither onto missing land nor through a wall. */
	private void follow() {
		Vec3 from = new Vec3(xo, yo, zo), word = word();
		boolean moved = shown != null && shown.distanceToSqr(from) > 1e-6;
		shown = null;
		if (moved) follow.startOver(Vec3.ZERO); // it has been put somewhere else
		if (word.distanceTo(from) > ShipFollow.ELSEWHERE) return;
		Vec3 next = follow.next(from, word);
		if (follow.isAlone()) {
			AABB way = getBoundingBox().move(from.subtract(position())).expandTowards(next.subtract(from));
			if (!hasLand(way) || !level().noCollision(this, way)) next = from;
		}
		setPos(next);
		shown = next;
	}

	/** Client: slower and slower before land that has yet to come. There may be a wall on it, or a rock in space, that the server knows and would throw it back from. */
	private ShipFlight.Motion wary(ShipFlight.Motion now) {
		double speed = now.length(), far = ShipFlight.brakesFrom(speed);
		if (speed < 1e-4) return now;
		Vec3 way = new Vec3(now.x(), now.y(), now.z()).scale(1 / speed);
		double clear = 0;
		while (clear < far && hasLand(way.scale(clear + 1))) clear++;
		if (clear >= far) return now;
		for (double part = 0.5; part > 0.01; part /= 2) if (hasLand(way.scale(clear + part))) clear += part;
		return ShipFlight.wary(now, clear);
	}

	@Override
	public void tick() {
		// Held by the server, it is still told to turn, which aims it at where it already is: that is no word on where to go.
		if (coasts > 0 && isInterpolating() && getInterpolation().target().position().equals(position())) getInterpolation().cancel();
		super.tick();
		resetFallDistance();
		if (standIn > 0) {
			shown = null;
			goOn(getDeltaMovement()); // for the few ticks it lasts
		} else if (isLocalInstanceAuthoritative()) {
			coasts = 0;
			shown = null;
			Vec3 v = getDeltaMovement();
			// Come out of a jump before the land: it stays where the server has put it, with its speed for later.
			boolean held = level().isClientSide() && !hasLand(Vec3.ZERO);
			ShipFlight.Motion now = new ShipFlight.Motion(v.x, v.y, v.z), next;
			if (getControllingPassenger() instanceof Player pilot) {
				Course.Helm helm = helm(pilot);
				float before = getYRot(), yaw = helm == null ? pilot.getYRot() : (float) helm.yaw(), pitch = helm == null ? pilot.getXRot() : (float) helm.pitch();
				setYRot(ShipFlight.turn(getYRot(), yaw));
				setXRot(ShipFlight.pitch(getXRot(), pitch, Math.hypot(v.x, v.z)));
				if (helm != null) { // the captain turns with it, as any passenger does, and looks where they like
					float turned = ShipFlight.wrap(getYRot() - before);
					pilot.setYRot(pilot.getYRot() + turned);
					pilot.setYHeadRot(pilot.getYHeadRot() + turned);
				}
				next = ShipFlight.fly(now, getYRot(), pitch, helm == null ? pilot.zza : 1, pilot.xxa, pilot.isJumping(), onGround(), Space.isSpace(level()), has(Part.ENGINE) ? ShipFlight.ENGINE : 1);
				next = Space.steer(level(), position(), next, (helm != null || pilot.zza > 0) && !pilot.isJumping() && pitch > -10);
				if (level().isClientSide()) next = wary(next);
			} else {
				setXRot(getXRot() * 0.85f);
				next = Space.isSpace(level()) ? ShipFlight.hover(now) : ShipFlight.drift(now, isWreck(), onGround(), isInWater());
			}
			if (!held) {
				setDeltaMovement(next.x(), next.y(), next.z());
				move(MoverType.SELF, getDeltaMovement());
				// Against a wall it stops for good, instead of pushing on.
				Vec3 after = getDeltaMovement();
				if (horizontalCollision) setDeltaMovement(after.multiply(0.5, 1, 0.5));
			}
		} else if (coasts > 0 && !isInterpolating()) {
			coasts--; // for whoever is aboard and does not fly it: standing still, it would have to catch up afterwards
			goOn(coast);
		} else {
			coasts = 0;
			setDeltaMovement(Vec3.ZERO);
			if (isFollowed()) follow();
			else shown = null;
		}
		if (level().isClientSide()) {
			moves.addLast(new Vec3(getX() - xo, getY() - yo, getZ() - zo));
			if (moves.size() > MOVES) moves.removeFirst();
		}
		// On clients the ship may be there a few ticks before those in it.
		if (!level().isClientSide() || tickCount % 20 == 0) seated.clear();
		for (Entity one : getPassengers()) seated.add(one.getId());
		if (level() instanceof ServerLevel level) {
			look(level);
			travel(level);
		}
		else engines();
	}

	/** To space and back, for whoever flies high enough. */
	private void travel(ServerLevel level) {
		Vec3 moved = position().subtract(last);
		last = position();
		since++;
		keepCourse();
		jump(level);
		bound = getControllingPassenger() instanceof ServerPlayer ? Space.bound(this, level, bound) : null;
		if (bound == null) return;
		Space.keepReady(bound, arrival());
		if (since > 60 && Space.crossesNow(this, moved) && Space.ready(this, bound)) Space.cross(this, bound);
	}

	/** Client: how much of the jump is to be seen, 0 to 1. */
	public float jumping() {
		return entityData.get(JUMPING) ? 1 : 0;
	}

	/** Sprinting towards a planet far away: walls of light all around, and one comes out near it. */
	private void jump(ServerLevel level) {
		if (jump == 0) {
			if (!Space.isSpace(level) || !(getControllingPassenger() instanceof ServerPlayer pilot)) return;
			boolean steered = course() >= 0;
			if (!steered && !pilot.getLastClientInput().sprint()) return;
			Planet to = steered ? Planet.values()[course()] : null;
			goal = !steered ? Space.ahead(position(), pilot.getLookAngle()) : Course.jumps(to, getX(), getY(), getZ(), getYRot(), since) ? to : null;
			if (goal == null) return;
			entityData.set(JUMPING, true);
			level.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.6f);
		}
		jump++;
		if (jump == JUMP_OUT) {
			Vec3 to = Space.comesOut(goal, position());
			teleport(new TeleportTransition(level, to, Vec3.ZERO, 0f, 0f, Relative.union(Relative.DELTA, Relative.ROTATION), TeleportTransition.DO_NOTHING));
			last = position();
			level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.7f, 1.5f);
		} else if (jump == JUMP_OUT + 15) entityData.set(JUMPING, false);
		else if (jump >= JUMP_AGAIN) jump = 0;
	}

	ServerLevel bound() {
		return bound;
	}

	Vec3 arrival() {
		return Space.arrival(this);
	}

	Vec3 home() {
		return home;
	}

	void setHome(Vec3 at) {
		home = at;
	}

	/** The same ship in another world keeps its number, so that those aboard can tell. */
	@Override
	public void restoreFrom(Entity before) {
		super.restoreFrom(before);
		setId(before.getId());
		if (before instanceof Benatar ship) {
			seated.addAll(ship.seated);
			steerTo(ship.course());
		}
	}

	/** Client: goes on exactly as that one did, {@code shift} further. */
	public void goOnFrom(Benatar ship, Vec3 shift) {
		goOnFrom(ship, shift, ship.speed());
	}

	/** Client: how fast it can go on by itself. Whoever does not fly it only sees it move, and stays a little behind. */
	public Vec3 speed() {
		if (isLocalInstanceAuthoritative() || standIn >= 0) return getDeltaMovement();
		if (coasts > 0) return coast;
		Vec3 sum = Vec3.ZERO;
		for (Vec3 move : moves) sum = sum.add(move);
		return moves.isEmpty() ? sum : sum.scale(COASTING / moves.size());
	}

	/** @param speed the one it goes on with */
	public void goOnFrom(Benatar ship, Vec3 shift, Vec3 speed) {
		Vec3 at = ship.position().add(shift);
		setPos(at);
		xo = ship.xo + shift.x;
		yo = ship.yo + shift.y;
		zo = ship.zo + shift.z;
		xOld = ship.xOld + shift.x;
		yOld = ship.yOld + shift.y;
		zOld = ship.zOld + shift.z;
		setYRot(ship.getYRot());
		setXRot(ship.getXRot());
		yRotO = ship.yRotO;
		xRotO = ship.xRotO;
		setDeltaMovement(speed);
		coast = speed;
		coasts = COASTS;
		shown = null;
		follow.startOver(ship.isLocalInstanceAuthoritative() ? speed : ship.follow.pace());
		thrust = ship.thrust;
		thrustO = ship.thrustO;
		roll = ship.roll;
		rollO = ship.rollO;
		seated.addAll(ship.seated);
		entityData.set(HULL, ship.hull());
		entityData.set(PARTS, ship.entityData.get(PARTS));
		entityData.set(COURSE, ship.course());
	}

	/** Client: takes its place until the server shows it. */
	public void standIn(int seat) {
		standIn = seat;
	}

	/** Client: the server has said who is aboard. */
	public void confirmed() {
		standIn = -1;
	}

	public boolean isStandIn() {
		return standIn >= 0;
	}

	@Override
	public void recreateFromPacket(ClientboundAddEntityPacket packet) {
		super.recreateFromPacket(packet);
		if (!(level().getEntity(packet.getId()) instanceof Benatar ship)) return;
		// The server may show it twice around a change of world: whoever is aboard notices nothing.
		boolean mine = ship.isStandIn();
		for (Entity one : ship.getPassengers()) mine |= one.isLocalInstanceAuthoritative();
		if (mine) goOnFrom(ship, Vec3.ZERO);
		else seated.addAll(ship.seated);
	}

	/** Whoever may no longer be aboard gets out. */
	private void look(ServerLevel level) {
		if (fresh) settle(level);
		if (tickCount % 10 != 0) return;
		for (Entity one : List.copyOf(getPassengers())) {
			if (one instanceof Player player) {
				if (tooBig(player)) player.stopRiding();
			} else if (onGround() && (!(one instanceof OwnableEntity pet) || !(pet.getOwner() instanceof Player owner) || !hasPassenger(owner))) {
				one.stopRiding();
			}
		}
	}

	/** It broke the trees it fell on; whatever else is in the way, it lies on top of. */
	private void settle(ServerLevel level) {
		fresh = false;
		if (level.noCollision(this)) return;
		AABB box = getBoundingBox();
		for (BlockPos pos : BlockPos.betweenClosed(box)) {
			BlockState state = level.getBlockState(pos);
			if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
		}
		for (int i = 0; i < 24 && !level.noCollision(this); i++) setPos(getX(), Math.floor(getY() * 2 + 1) / 2, getZ());
	}

	private void engines() {
		thrustO = thrust;
		rollO = roll;
		double dx = getX() - xo, dy = getY() - yo, dz = getZ() - zo, speed = Math.sqrt(dx * dx + dy * dy + dz * dz);
		boolean manned = getControllingPassenger() != null;
		thrust += ((float) Math.min(1, speed / ShipFlight.cruise(Space.isSpace(level())) + (manned ? 0.12 : 0)) - thrust) * 0.2f;
		roll += (Math.clamp(ShipFlight.wrap(getYRot() - yRotO) * 5f, -28f, 28f) - roll) * 0.15f;
		if (isWreck()) {
			if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getRandomX(0.4), getY() + 1.6, getRandomZ(0.4), 0, 0.05, 0);
			return;
		}
		if (manned && tickCount % 12 == 0) {
			level().playLocalSound(getX(), getY(), getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.5f + thrust * 0.5f, 0.55f + thrust * 0.7f, false);
		}
		if (thrust > 0.5f && getY() < Orbit.HAZE && (Space.hasAir(level()) || Space.planet(level()) == null) && !Space.isSpace(level()) && tickCount % 2 == 0) {
			Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-4.6);
			for (int side = -1; side <= 1; side += 2) {
				Vec3 at = position().add(back).add(new Vec3(side * 1.6, 1.3, 0).yRot(-getYRot() * Mth.DEG_TO_RAD));
				level().addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, 0, 0);
			}
		}
	}

	@Override
	public boolean isFlyingVehicle() {
		return true; // servers throw out whoever hovers in anything else
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		if (onGround) resetFallDistance();
	}

	// ------------------------------------------------------------------ passengers

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		if (hasPassenger(player)) return InteractionResult.PASS;
		if (player.isSecondaryUseActive()) {
			if (!has(Part.HOLD)) return InteractionResult.PASS;
			if (player instanceof ServerPlayer) player.openMenu(new SimpleMenuProvider((id, inventory, who) -> ChestMenu.threeRows(id, inventory, hold), Component.translatable("container.mcu.ship_hold")));
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		ItemStack held = player.getItemInHand(hand);
		Part part = partOf(held);
		if (isWreck()) repair(server);
		else if (part != null) {
			if (!fit(part)) server.sendOverlayMessage(Component.translatable("message.mcu.ship_has_it"));
			else {
				server.sendOverlayMessage(Component.translatable("message.mcu.ship_fitted", held.getItemName()));
				held.consume(1, player);
				level().playSound(null, blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1f, 0.8f);
			}
		}
		else if (hull() < maxHull() && held.is(Phase1Items.TITANIUM_INGOT)) {
			held.consume(1, player);
			entityData.set(HULL, Math.min(maxHull(), hull() + PATCH));
			level().playSound(null, blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 1.3f);
			tellHull(server);
		} else if (tooBig(player)) server.sendOverlayMessage(Component.translatable("message.mcu.ship_too_big"));
		else board(server);
		return InteractionResult.SUCCESS;
	}

	private static Part partOf(ItemStack held) {
		return held.is(KnowhereItems.SHIP_PLATING) ? Part.PLATING : held.is(KnowhereItems.SHIP_ENGINE) ? Part.ENGINE : held.is(KnowhereItems.SHIP_HOLD) ? Part.HOLD : null;
	}

	private void board(ServerPlayer player) {
		if (!hasRoom(false)) {
			// People first: a pet gives up its seat, or one of the crew.
			boolean full = getPassengers().size() >= SEATS.length;
			Entity pet = getPassengers().stream().filter(one -> !(one instanceof Player) && (full || !(one instanceof CrewMate))).findFirst().orElse(null);
			if (pet == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.ship_full"));
				return;
			}
			pet.stopRiding();
			if (!hasRoom(false)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.ship_full"));
				return;
			}
		}
		McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
		if (!player.startRiding(this)) return;
		player.sendOverlayMessage(Component.translatable(getControllingPassenger() == player ? "message.mcu.ship_pilot" : "message.mcu.ship_passenger"));
		for (LivingEntity pet : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(PETS), e -> comesAlong(e, player))) {
			if (hasRoom(pet instanceof CrewMate)) pet.startRiding(this);
		}
	}

	private static boolean comesAlong(LivingEntity e, Player owner) {
		return e.isAlive() && !Crews.staysBehind(e) && !e.isPassenger() && !e.isVehicle() && e.getBbWidth() <= 1.4f && e instanceof OwnableEntity pet && pet.getOwner() == owner
				&& !(e instanceof TamableAnimal tame && tame.isOrderedToSit());
	}

	/** The Hulk, a giant, the Hulkbuster. */
	private static boolean tooBig(Player player) {
		return player.getScale() > 1.2f;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return !isWreck() && hasRoom(passenger instanceof CrewMate);
	}

	/** @param crew for one of the crew */
	public boolean hasRoom(boolean crew) {
		return getPassengers().size() < SEATS.length && (crew || getPassengers().stream().filter(one -> !(one instanceof CrewMate)).count() < ROOM_FOR);
	}

	/** The pilot in front, then the other players, then the rest, in the order they came. */
	int seat(Entity passenger) {
		if (standIn >= 0) return standIn;
		Entity pilot = getControllingPassenger();
		if (passenger == pilot) return 0;
		int seat = 1;
		boolean player = passenger instanceof Player, came = false;
		for (Entity one : getPassengers()) {
			if (one == passenger) came = true;
			else if (one != pilot && (one instanceof Player ? !player || !came : !player && !came)) seat++;
		}
		return Math.min(seat, SEATS.length - 1);
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		return SEATS[seat(passenger)].yRot(-getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	protected void positionRider(Entity passenger, MoveFunction move) {
		super.positionRider(passenger, move);
		if (passenger == getControllingPassenger() || !passenger.isLocalInstanceAuthoritative()) return;
		// Everyone else turns with the ship.
		float turned = ShipFlight.wrap(getYRot() - yRotO);
		passenger.setYRot(passenger.getYRot() + turned);
		passenger.setYHeadRot(passenger.getYHeadRot() + turned);
	}

	/** Whoever sits down faces the bow. On clients everyone is seated again each time somebody comes or goes: only the newcomers turn. */
	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		if (!seated.add(passenger.getId())) return;
		passenger.setYRot(getYRot());
		passenger.setXRot(0f);
		passenger.setYHeadRot(getYRot());
		passenger.setYBodyRot(getYRot());
	}

	/** Getting out of the air is allowed, dying of it is not. */
	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		if (!onGround() && passenger instanceof ServerPlayer player) FallGuard.protect(player, 600);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		double out = getBbWidth() / 2 + passenger.getBbWidth() / 2 + 0.3;
		double[][] around = {{out, 0.5}, {-out, 0.5}, {out, -1}, {-out, -1}, {0, -out}, {0, out}};
		for (int down : new int[]{0, 1, -1, 2, -2}) for (double[] side : around) {
			Vec3 at = position().add(new Vec3(side[0], 0, side[1]).yRot(-getYRot() * Mth.DEG_TO_RAD));
			BlockPos pos = BlockPos.containing(at.x, getY() - down + 0.01, at.z);
			double floor = level().getBlockFloorHeight(pos);
			if (!DismountHelper.isBlockFloorValid(floor)) continue;
			Vec3 feet = new Vec3(at.x, pos.getY() + floor, at.z);
			for (Pose pose : passenger.getDismountPoses()) {
				if (!DismountHelper.canDismountTo(level(), feet, passenger, pose)) continue;
				passenger.setPose(pose);
				return feet;
			}
		}
		// In the air: beside it, or above if that is a wall.
		for (double[] side : around) {
			Vec3 at = position().add(new Vec3(side[0], 0, side[1]).yRot(-getYRot() * Mth.DEG_TO_RAD));
			if (DismountHelper.canDismountTo(level(), at, passenger, Pose.STANDING)) return at;
		}
		return position().add(0, getBbHeight() + 0.05, 0);
	}

	// ------------------------------------------------------------------ hull

	/** Nothing is taken until everything is there. */
	private void repair(ServerPlayer player) {
		Map<Item, Integer> needed = repairs();
		if (!player.isCreative()) {
			MutableComponent bill = Component.empty();
			boolean ready = true;
			for (Map.Entry<Item, Integer> part : needed.entrySet()) {
				int has = Math.min(part.getValue(), player.getInventory().countItem(part.getKey()));
				ready &= has >= part.getValue();
				if (!bill.getSiblings().isEmpty()) bill.append(", ");
				bill.append(part.getKey().getName(new ItemStack(part.getKey()))).append(" " + has + "/" + part.getValue());
			}
			if (!ready) {
				player.sendSystemMessage(Component.translatable("message.mcu.ship_repair", bill)); // too long for the line above the hotbar
				return;
			}
			needed.forEach((item, count) -> take(player, item, count));
		}
		entityData.set(WRECK, false);
		entityData.set(HULL, maxHull());
		ServerLevel level = (ServerLevel) level();
		level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 0.8f);
		level.playSound(null, blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 0.9f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.4, getZ(), 60, 2, 0.8, 2, 0.1);
		player.sendOverlayMessage(Component.translatable("message.mcu.ship_repaired"));
	}

	private static void take(Player player, Item item, int count) {
		for (int slot = 0; slot < player.getInventory().getContainerSize() && count > 0; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.is(item)) continue;
			int some = Math.min(count, stack.getCount());
			stack.shrink(some);
			count -= some;
		}
	}

	private void tellHull(ServerPlayer player) {
		player.sendOverlayMessage(Component.translatable("message.mcu.ship_hull", Mth.ceil(hull() / maxHull() * 100)));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Entity by = source.getEntity();
		if (isRemoved() || isInvulnerableToBase(source) || by != null && hasPassenger(by)) return false;
		if (by instanceof Player player && player.isCreative() && player.isShiftKeyDown()) {
			ejectPassengers();
			if (level() instanceof ServerLevel here) Containers.dropContents(here, this, hold);
			discard(); // the only way to be rid of it
			return true;
		}
		if (isWreck() || amount <= 0) return false;
		entityData.set(HULL, Math.max(0, hull() - amount));
		level.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, 1.4f);
		for (Entity one : getPassengers()) if (one instanceof ServerPlayer player) tellHull(player);
		if (hull() <= 0) shotDown(level);
		return true;
	}

	private void shotDown(ServerLevel level) {
		ejectPassengers();
		entityData.set(WRECK, true);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.4, getZ(), 1, 0, 0, 0, 0);
		level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5f, 0.8f);
	}

	// ------------------------------------------------------------------ body

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean canBeCollidedWith(Entity by) {
		return !isRemoved();
	}

	/** It does not fit, and would leave its passengers behind. */
	@Override
	public boolean canUsePortal(boolean withPassengers) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 256 * 256;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		entityData.set(PARTS, input.getIntOr("parts", 0));
		hold.clearContent();
		ContainerHelper.loadAllItems(input.childOrEmpty("hold"), hold.getItems());
		entityData.set(HULL, input.getFloatOr("hull", MAX_HULL));
		entityData.set(WRECK, input.getBooleanOr("wreck", false));
		fresh = input.getBooleanOr("fresh", false);
		home = new Vec3(input.getDoubleOr("home_x", 0), 0, input.getDoubleOr("home_z", 0));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("parts", entityData.get(PARTS));
		ContainerHelper.saveAllItems(output.child("hold"), hold.getItems());
		output.putFloat("hull", hull());
		output.putBoolean("wreck", isWreck());
		output.putBoolean("fresh", fresh);
		output.putDouble("home_x", home.x);
		output.putDouble("home_z", home.z);
	}
}
