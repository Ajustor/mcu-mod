package com.mcumod.phases.contract.entity;

import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.SideRules;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.ShootGoal;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.StoryItems;
import java.util.EnumSet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * One of one's own in the hands of the other side: sits with their hands bound, out of the fight. Once untied they go after whoever leads them, and
 * shoot back, badly. Not one of the agents nor of the soldiers of the bases: nobody there would think of shooting a prisoner.
 */
public class Captive extends Trooper {

	private static final EntityDataAccessor<Boolean> BOUND = SynchedEntityData.defineId(Captive.class, EntityDataSerializers.BOOLEAN);
	/** Ticks without a blow before they feel better. */
	private static final int CALM = 200;
	private static final float DAMAGE = 2;

	private final Side side;
	private LivingEntity leader;
	private int struck = -CALM;

	public Captive(EntityType<? extends Captive> type, Level level, Side side) {
		super(type, level);
		this.side = side;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 32);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BOUND, false);
	}

	@Override
	protected void registerGoals() {
		getNavigation().setCanOpenDoors(true);
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new FollowGoal(9, 5));
		goalSelector.addGoal(1, new OpenDoorGoal(this, true));
		goalSelector.addGoal(2, new ShootGoal(this, AIM, 18, 40, 1, 12));
		goalSelector.addGoal(3, new FollowGoal(4, 2.5));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Trooper.class, 10, true, false, (one, level) -> one instanceof Trooper other && SideRules.areFoes(side, other.side())
				&& distanceTo(other) < 14));
	}

	/** Sits there and does nothing. */
	public void bind() {
		entityData.set(BOUND, true);
		setNoAi(true);
	}

	public void free() {
		if (!isBound()) return;
		entityData.set(BOUND, false);
		setNoAi(false);
		hold(side == Side.HYDRA ? StoryItems.HYDRA_PISTOL : StoryItems.SHIELD_PISTOL);
	}

	public boolean isBound() {
		return entityData.get(BOUND);
	}

	/** Whoever they go after, or null to stay there. */
	public void lead(LivingEntity one) {
		leader = one;
	}

	@Override
	public boolean isHydra() {
		return side == Side.HYDRA;
	}

	@Override
	public Side side() {
		return side;
	}

	@Override
	public boolean isPushable() {
		return !isBound() && super.isPushable();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !isBound() && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isBound() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) struck = tickCount;
		return hurt;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (tickCount % 40 == 0 && tickCount - struck > CALM && getTarget() == null) heal(1);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isBound()) return super.mobInteract(player, hand);
		if (!(player instanceof ServerPlayer one)) return InteractionResult.SUCCESS;
		return Contracts.use(one, this) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (!(level() instanceof ServerLevel level)) return;
		Vec3 off = new Vec3(random.nextFloat() - 0.5, random.nextFloat() - 0.5, random.nextFloat() - 0.5);
		EnergyBolt.fire(level, this, muzzle(), at.add(off), 1.6, DAMAGE, 0, side == Side.HYDRA ? EnergyBolt.TESSERACT : EnergyBolt.SHIELD);
		level.playSound(null, blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, getSoundSource(), 0.5f, 1.6f);
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		entityData.set(BOUND, input.getBooleanOr("bound", false));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("bound", isBound());
	}

	/** Goes after whoever leads, from that far, until that close. */
	private final class FollowGoal extends Goal {
		private final double from, to;

		FollowGoal(double from, double to) {
			this.from = from;
			this.to = to;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		private boolean isLed(double beyond) {
			return leader != null && leader.isAlive() && leader.level() == level() && distanceTo(leader) > beyond;
		}

		@Override
		public boolean canUse() {
			return isLed(from);
		}

		@Override
		public boolean canContinueToUse() {
			return isLed(to);
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			getLookControl().setLookAt(leader, 10, getMaxHeadXRot());
			if (tickCount % 10 < 2) getNavigation().moveTo(leader, distanceTo(leader) > 14 ? 1.3 : 1.1);
		}
	}
}
