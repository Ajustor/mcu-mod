package com.mcumod.phases.phase3.morag;

import com.mcumod.core.McuSounds;
import com.mcumod.phases.phase3.entity.Barrel;
import com.mcumod.phases.phase3.entity.OutworldSoldier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** One of those Korath brings along: a shell, a light rifle, and one of three helmets. Of the {@link KorathHunt}, they go where it says, under water too. */
public class Sakaaran extends OutworldSoldier {

	/** How many helmets they have between them. */
	public static final int LOOKS = 3;
	private static final Rifle LIGHT = new Rifle(new Barrel(13.2f, 3.1f, 0.98f), 24, 44, 19, 1.05, KorathRules.SOLDIER_SHOT, 0x9BE8FF);
	/** How far they shoot at somebody, and for how long they go after whom they no longer see. */
	private static final double SEES = 26;
	private static final int FORGETS = 60;

	private boolean enlisted;
	private int unseen;
	/** Whom they were after a moment ago: to ask for the target asks whether one may have it, and that comes back here. */
	private LivingEntity after;

	public Sakaaran(EntityType<? extends Sakaaran> type, Level level) {
		super(type, level);
		xpReward = 6;
		wades(this);
	}

	/** On the ground whatever the sea does: one who floats is stuck under the first ceiling. */
	static void wades(Mob one) {
		if (one.level().isClientSide()) return;
		one.getGoalSelector().removeAllGoals(goal -> goal instanceof FloatGoal);
		one.getNavigation().setCanFloat(false);
		one.setPathfindingMalus(PathType.WATER, 0);
		one.setPathfindingMalus(PathType.WATER_BORDER, 0);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, KorathRules.SOLDIER).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.ATTACK_DAMAGE, KorathRules.SOLDIER_BLOW)
				.add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
	}

	/** Which of these helmets: like {@link #face}, nothing to save nor to send. */
	public int look() {
		return (int) Math.floorMod(getUUID().getLeastSignificantBits(), (long) LOOKS);
	}

	/** Of the hunt that goes on, and gone with it. */
	void enlist() {
		enlisted = true;
		goalSelector.removeAllGoals(goal -> goal instanceof WaterAvoidingRandomStrollGoal || goal instanceof MoveTowardsRestrictionGoal);
	}

	@Override
	protected Rifle rifle() {
		return LIGHT;
	}

	@Override
	protected float blow(boolean rifle) {
		return KorathRules.SOLDIER_BLOW;
	}

	@Override
	protected SoundEvent shot() {
		return McuSounds.KORATH_SHOT;
	}

	@Override
	protected boolean wants(LivingEntity one) {
		if (!enlisted || !(level() instanceof ServerLevel level)) return true;
		if (!KorathHunt.fights(level) || one instanceof ServerPlayer player && !KorathHunt.isFoe(player)) return false;
		return one == after ? unseen < FORGETS : distanceTo(one) < SEES && getSensing().hasLineOfSight(one);
	}

	@Override
	protected boolean isKin(Entity other) {
		return other instanceof Korath || other instanceof Sakaaran;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		LivingEntity target = after = getTarget();
		unseen = target == null || getSensing().hasLineOfSight(target) ? 0 : unseen + 1;
		if (enlisted && target != null && !wants(target)) setTarget(after = null);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && enlisted && source.getEntity() instanceof Player) KorathHunt.struck(level);
		return hurt;
	}

	@Override
	public void tick() {
		super.tick();
		if (enlisted && level() instanceof ServerLevel level && tickCount % 20 == 1 && !isDeadOrDying() && !KorathHunt.has(level, getUUID())) discard();
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (enlisted && isDeadOrDying() && level() instanceof ServerLevel level) KorathHunt.fell(level, getUUID());
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getBooleanOr("enlisted", false)) enlist();
	}
}
