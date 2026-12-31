package com.mcumod.phases.phase3.entity;

import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.entity.Trooper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Those of Morag and the Dark Elves: a side of their own, neither HYDRA nor S.H.I.E.L.D. They walk about, aim ({@link Trooper#AIM}) and strike when told to:
 * whom, and what it does, is up to whoever extends them.
 */
public abstract class Outworlder extends Trooper implements Enemy {

	/** Besides what {@link Trooper} knows: one blow with what they have in hand. */
	public static final int STRIKE = 100;
	/** When it lands, and when they are back where they were. */
	public static final int STRIKE_SIGN = 12, STRIKE_LASTS = 26;

	protected Outworlder(EntityType<? extends Outworlder> type, Level level) {
		super(type, level);
		if (level.isClientSide()) return;
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
	}

	/** Of the same army. */
	protected abstract boolean isKin(Entity other);

	@Override
	public final boolean isHydra() {
		return false;
	}

	@Override
	protected final boolean isStranger() {
		return true;
	}

	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		if (isKin(other)) return MindControl.masterOf(this) == null && MindControl.masterOf((LivingEntity) other) == null;
		return !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}
}
