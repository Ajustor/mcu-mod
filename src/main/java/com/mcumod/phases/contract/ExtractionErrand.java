package com.mcumod.phases.contract;

import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.phase2.world.HydraBaseRooms;
import com.mcumod.phases.story.entity.Prisoner;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Post;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Somebody held in a base of the other side: untied, then brought alive to two of one's own who wait outside. They follow by themselves, and are lost if they die. */
final class ExtractionErrand extends BaseErrand {

	static final Type TYPE = new Type() {
		@Override
		public Errand make(Job job) {
			return new ExtractionErrand(job);
		}

		@Override
		public boolean isPossible(Contract contract) {
			return super.isPossible(contract) && seat(Bases.post(contract)) != null;
		}
	};

	/** Ticks after a click during which the button is thought to be down: the game sends one every four. */
	private static final int DOWN = 8;
	/** How far they are gone after, and how many ticks nothing may bring them closer before they are caught up with. */
	private static final double LEADS = 96, STUCK = 8;
	private static final int STANDS = 80;
	/** Looks for the seat alone that many times before anywhere in the same room will do. */
	private static final int SEATS = 60;

	private final Meeting meeting;
	private final Hold bonds = new Hold(Captivity.BONDS);
	private UUID captive;
	private BlockPos at;
	private boolean lost, delivered;
	private int looked, stands;
	private long touched = Long.MIN_VALUE / 2;

	private ExtractionErrand(Job job) {
		super(job);
		meeting = new Meeting(job, Captivity.NEAR, Captivity.FAR);
	}

	/** Where they sit now, in the world. Null when every cell is taken. */
	private BlockPos seat() {
		HydraBaseRooms rooms = rooms();
		if (rooms == null) return origin().offset(seat(post));
		return rooms.cells().stream().filter(cell -> job.level().getEntitiesOfClass(Prisoner.class, new AABB(cell).inflate(2, 1, 2)).isEmpty()).findFirst().orElse(null);
	}

	/** Where they sit, from the origin of the place, unless it has cells. Null where nobody is held. */
	private static BlockPos seat(Post post) {
		return switch (post) {
			case HYDRA_LABORATORY -> new BlockPos(-8, -12, -3);
			// Behind the bars of the old ones, which never had a door.
			case HYDRA_BASE -> new BlockPos(-5, -10, 1);
			case SHIELD_OUTPOST -> new BlockPos(3, 0, 1);
			default -> null;
		};
	}

	private Captive captive() {
		return captive != null && job.level().getEntity(captive) instanceof Captive one && one.isAlive() ? one : null;
	}

	/** Already on their feet. */
	private boolean isFree() {
		return bonds.isDone();
	}

	@Override
	public boolean ready() {
		return captive != null;
	}

	@Override
	protected void act() {
		if (captive == null) {
			put();
			return;
		}
		meeting.tick(isFree());
		Captive one = captive();
		if (one == null) return;
		at = one.blockPosition();
		if (isFree()) follow(one);
		else untie(one);
	}

	private void put() {
		ServerLevel level = job.level();
		if (level.getGameTime() % 5 != 0 || !(seat() instanceof BlockPos seat) || !level.isPositionEntityTicking(seat)) return;
		HydraBaseRooms rooms = rooms();
		Vec3 spot = ++looked < SEATS ? Garrison.spot(level, Vec3.atBottomCenterOf(seat), 0, 0.4, 1) : Garrison.spot(level, Vec3.atBottomCenterOf(seat), 0, rooms == null ? 6 : 1.4, 12);
		if (spot == null || Sites.isSeen(level, spot)) return;
		Captive one = ContractEntities.captive(job.contract().side()).create(level, EntitySpawnReason.EVENT);
		if (one == null) return;
		// Towards the door, and not with the face of whoever is held next to them.
		float turn = rooms == null ? 0 : (float) Math.toDegrees(Math.atan2(-rooms.east().getX(), rooms.east().getZ()));
		one.snapTo(spot.x, spot.y, spot.z, turn, 0);
		one.setYHeadRot(turn);
		one.setYBodyRot(turn);
		for (Prisoner other : level.getEntitiesOfClass(Prisoner.class, new AABB(seat).inflate(12))) while (Trooper.face(one.getUUID()) == Trooper.face(other.getUUID())) one.setUUID(UUID.randomUUID());
		one.bind();
		Crew.befriend(one, false);
		captive = one.getUUID();
		at = BlockPos.containing(spot);
		if (!job.bring(one, false)) captive = null;
	}

	private void untie(Captive one) {
		boolean down = job.level().getGameTime() - touched <= DOWN;
		if (bonds.isOn() && down && job.level().getGameTime() % 8 == 0) sound(SoundEvents.LEAD_UNTIED, 0.8f + 0.6f * bonds.done() / Captivity.BONDS);
		if (!bonds.tick(down)) return;
		one.free();
		sound(SoundEvents.LEAD_BREAK, 1);
		if (rooms() != null) Prisoner.unlock(job.level(), one);
		ring(at);
		Contracts.save(job.level());
		job.online().forEach(Contracts::refresh);
	}

	private void sound(net.minecraft.sounds.SoundEvent sound, float pitch) {
		job.level().playSound(null, at, sound, SoundSource.NEUTRAL, 0.8f, pitch);
	}

	private void follow(Captive one) {
		ServerLevel level = job.level();
		ServerPlayer leader = job.nearest(one.position(), LEADS);
		one.lead(leader);
		// They are after them as soon as they find out; and again on the way.
		int wave = meeting.left(at) < 0.5 && muster.isComplete(1) ? 2 : 1;
		Mob more = muster.send(wave, type -> wave == 1 ? come(type) : level.isPositionEntityTicking(at) ? job.put(type, false, Sites.unseen(level, at, 0, Math.PI, 26, 56), at, 8) : null);
		if (more != null) more.setTarget(mayAim(more, leader));
		if (level.getGameTime() % 10 == 0) hunt(one, leader);
		if (meeting.isReached(one.position())) {
			delivered = true;
			return;
		}
		if (leader != null) catchUp(one, leader);
	}

	/** Half of them at a time are after them, the others after the players. */
	private void hunt(Captive one, ServerPlayer leader) {
		for (Mob foe : job.foes()) {
			boolean near = foe.distanceTo(one) < 28;
			if (near && Captivity.isAfterThem(foe.getUUID(), job.level().getGameTime()) && foe.hasLineOfSight(one)) {
				if (foe.getTarget() != one) foe.setTarget(one);
			} else if (foe.getTarget() == one) foe.setTarget(mayAim(foe, leader));
			if (foe.hasHome() && foe.distanceTo(one) < 64 && meeting.left(at) < 0.8) foe.setHomeTo(at, 8);
		}
	}

	/** Whoever leads may have vanished, or look like one of them. */
	private static ServerPlayer mayAim(Mob foe, ServerPlayer leader) {
		return leader != null && foe.canAttack(leader) ? leader : null;
	}

	/** Not left behind for a ladder or a wall: they come up from behind, if nobody sees them go nor come. */
	private void catchUp(Captive one, ServerPlayer leader) {
		double away = one.distanceTo(leader);
		stands = away > STUCK && one.getNavigation().isDone() || away > STUCK && one.getDeltaMovement().horizontalDistance() < 0.02 ? stands + 1 : Math.max(0, stands - 2);
		if (away <= STUCK || away > Captivity.LEFT || away < Captivity.BEHIND && stands < STANDS || job.level().getGameTime() % 10 != 0) return;
		if (Sites.isSeen(job.level(), one.position())) return;
		Vec3 spot = Sites.behind(job.level(), leader);
		if (spot == null || spot.distanceTo(leader.position()) > away - 4 && stands < STANDS) return;
		one.getNavigation().stop();
		one.snapTo(spot.x, spot.y, spot.z, leader.getYRot(), 0);
		stands = 0;
	}

	@Override
	public boolean use(ServerPlayer player, Entity what) {
		if (!what.getUUID().equals(captive) || isFree()) return false;
		touched = job.level().getGameTime();
		if (!bonds.isOn()) bonds.begin();
		return true;
	}

	@Override
	public void fell(UUID one) {
		if (one.equals(captive)) lost = true;
	}

	/** Whether they were left behind: somebody has to go back for them. */
	private boolean isLeft() {
		return job.nearest(Vec3.atCenterOf(at), Captivity.LEFT) == null;
	}

	@Override
	public BlockPos goal() {
		if (at == null) return job.place();
		return isFree() && !isLeft() && meeting.at() != null ? meeting.at() : at;
	}

	@Override
	public String task() {
		return job.isThere() && isFree() ? "contract.mcu.task.extraction." + (isLeft() ? "back" : "bring") : super.task();
	}

	@Override
	public int total() {
		return 0;
	}

	@Override
	public boolean finished() {
		return delivered;
	}

	@Override
	public boolean lost() {
		return lost || super.lost();
	}

	@Override
	public CompoundTag save() {
		CompoundTag saved = super.save();
		meeting.save(saved);
		saved.putBoolean("free", isFree());
		if (captive == null) return saved;
		saved.store("captive", UUIDUtil.CODEC, captive);
		saved.putLong("at", at.asLong());
		return saved;
	}

	@Override
	public void load(CompoundTag saved) {
		super.load(saved);
		meeting.load(saved);
		if (saved.getBooleanOr("free", false)) bonds.resume(Captivity.BONDS);
		captive = saved.read("captive", UUIDUtil.CODEC).orElse(null);
		at = captive == null ? null : BlockPos.of(saved.getLongOr("at", 0));
	}
}
