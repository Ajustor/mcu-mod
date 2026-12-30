package com.mcumod.phases.contract;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Where two of one's own wait for what has to be brought to them: in the wild, some way from where it was. They leave with it. */
final class Meeting {

	private static final int WAIT = 2, STRAYS = 3;
	/** How close one has to come; and for how long one waits at most for those who cannot come without being seen. */
	private static final double REACHED = 5;
	private static final int PATIENCE = 300;

	private final Job job;
	private final double near, far;
	private BlockPos at;
	private boolean settled;
	private int sent, looked, waited;

	/** @param near how far from the place of the job, at least and at most */
	Meeting(Job job, double near, double far) {
		this.job = job;
		this.near = near;
		this.far = far;
	}

	/** Every tick. @param wait whether those who wait may come: not before there is something to bring */
	void tick(boolean wait) {
		if (at == null) {
			if (job.level().getGameTime() % 20 != 0) return;
			// Further each time that there is none, never nearer.
			at = Sites.wild(job.level(), Vec3.atCenterOf(job.place()), near, far + 20 * looked++, job);
			if (at != null) Contracts.save(job.level());
			return;
		}
		if (job.level().getGameTime() % 5 != 0 || !job.level().isPositionEntityTicking(at)) return;
		if (!settled) {
			BlockPos ground = Sites.ground(job.level(), at);
			if (ground == null || Sites.flat(ground, job.place().getX() + 0.5, job.place().getZ() + 0.5) < near) {
				if (++looked % 30 == 0) at = null;
				return;
			}
			at = ground;
			settled = true;
		}
		if (!wait || sent >= WAIT) return;
		if (job.near(at, REACHED).isEmpty()) waited = 0;
		else waited += 5;
		sent++;
		if (job.side(at, STRAYS, false, Sites.unseen(job.level(), at)) == null) sent--;
	}

	/** Null as long as there is none. */
	BlockPos at() {
		return at;
	}

	/** Whether whoever is there has come to the end of it. */
	boolean isReached(Vec3 feet) {
		return at != null && settled && (sent >= WAIT || waited >= PATIENCE) && feet.distanceTo(Vec3.atBottomCenterOf(at)) <= REACHED;
	}

	/** The nearest of those who wait, or null if nobody is left. */
	Mob host(Vec3 to) {
		Mob best = null;
		for (Roster.Person person : job.roster().people()) {
			if (!(job.level().getEntity(person.id()) instanceof Mob one) || !one.isAlive() || !Crew.isFriend(one) || Crew.follows(one) || !at.equals(one.getHomePosition())) continue;
			if (best == null || one.position().distanceToSqr(to) < best.position().distanceToSqr(to)) best = one;
		}
		return best;
	}

	/** How much of the way is left, 1 at the place of the job. */
	double left(BlockPos from) {
		return at == null ? 1 : Sites.flat(at, from.getX() + 0.5, from.getZ() + 0.5) / Math.max(1, Sites.flat(at, job.place().getX() + 0.5, job.place().getZ() + 0.5));
	}

	void save(CompoundTag saved) {
		CompoundTag all = new CompoundTag();
		if (at != null) all.putLong("at", at.asLong());
		all.putBoolean("settled", settled);
		all.putInt("sent", sent);
		all.putInt("looked", looked);
		saved.put("meeting", all);
	}

	void load(CompoundTag saved) {
		CompoundTag all = saved.getCompoundOrEmpty("meeting");
		at = all.getLong("at").map(BlockPos::of).orElse(null);
		settled = all.getBooleanOr("settled", false);
		sent = all.getIntOr("sent", 0);
		looked = all.getIntOr("looked", 0);
	}
}
