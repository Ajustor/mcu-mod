package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.phases.dormammu.entity.Footing;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Somebody in the light of the ship: they come down or go up in it, do nothing else, and nothing happens to them. */
final class Lift {

	private final Mob mob;
	/** -1 down, 1 up, 2 once up there. */
	private int way;

	Lift(Mob mob) {
		this.mob = mob;
	}

	void down() {
		go(-1);
	}

	void up() {
		if (way == 0) go(1);
	}

	private void go(int way) {
		this.way = way;
		mob.stopRiding();
		mob.setTarget(null);
		mob.setNoAi(true);
		mob.setDeltaMovement(Vec3.ZERO);
	}

	boolean isOn() {
		return way != 0;
	}

	boolean isAboard() {
		return way == 2;
	}

	/** Each tick, on the server. */
	void tick() {
		if (way == 0 || way == 2) return;
		mob.setDeltaMovement(Vec3.ZERO);
		mob.resetFallDistance();
		Vec3 at = mob.position();
		if (way < 0) {
			double ground = Footing.at(mob.level(), at.x, at.y, at.z), next = at.y - MalekithRules.LIFT;
			boolean lands = !Double.isNaN(ground) && next <= ground;
			mob.setPos(at.x, lands ? ground : next, at.z);
			if (!lands && next > mob.level().getMinY()) return;
			way = 0;
			mob.setNoAi(false);
			return;
		}
		// Wherever they were, to the middle of the light by the time they are up.
		Vec3 to = belly(), left = to.subtract(at);
		if (left.y <= MalekithRules.LIFT) {
			way = 2;
			return;
		}
		double part = MalekithRules.LIFT / left.y;
		mob.setPos(at.x + left.x * part, at.y + MalekithRules.LIFT, at.z + left.z * part);
	}

	/** What they come out of. */
	static Vec3 belly() {
		return Vec3.atBottomCenterOf(Svartalfheim.FIELD).add(0, MalekithRules.BELLY, 0);
	}

	void save(ValueOutput output) {
		output.putInt("lift", way);
	}

	void read(ValueInput input) {
		way = input.getIntOr("lift", 0);
	}
}
