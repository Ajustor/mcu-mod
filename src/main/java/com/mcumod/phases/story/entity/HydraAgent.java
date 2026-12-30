package com.mcumod.phases.story.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The soldiers of HYDRA, armed by the Tesseract. Three trades, see {@link Rank}. */
public class HydraAgent extends Trooper implements Enemy {

	public enum Rank {
		/** Quick shots, one at a time. */
		RIFLEMAN(24, 4, 0.3),
		/** Slow, armoured, and what he fires bursts. Too close, he shoves one away. */
		HEAVY(50, 12, 0.23),
		/** A pistol, and a radio: whoever lets him use it has two more to fight. */
		OFFICER(30, 4, 0.31);

		final double health, armour, speed;

		Rank(double health, double armour, double speed) {
			this.health = health;
			this.armour = armour;
			this.speed = speed;
		}

		AttributeSupplier.Builder attributes() {
			return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ARMOR, armour).add(Attributes.MOVEMENT_SPEED, speed)
					.add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.KNOCKBACK_RESISTANCE, this == HEAVY ? 0.8 : 0);
		}
	}

	private static final int CALL = 45, CALL_AGAIN = 1200;
	/** How long he takes to raise the alarm, how far his rounds may take him, and how far he sees. */
	private static final int RAISE = 34, ROUNDS = 40, DARK = 6;
	private static final double IN_THE_LIGHT = 24, IN_THE_DARK = 12, IN_FRONT = 0.45;

	private final Rank rank;
	private int called, shove;
	/** One who keeps a place that has an alarm: he only sees what is in front of him, and says so before anything else. */
	private boolean watches;
	/** Where he walks, one after the other and again. */
	private List<BlockPos> rounds = List.of();
	/** Where the alarm sends him. */
	private BlockPos sent;

	public HydraAgent(EntityType<? extends HydraAgent> type, Level level, Rank rank) {
		super(type, level);
		this.rank = rank;
		this.xpReward = rank == Rank.RIFLEMAN ? 6 : 12;
		hold(weapon());
		if (!level.isClientSide()) think();
	}

	/** Not {@code registerGoals}: the rank is not known yet when that is called. Nothing of a subclass is either. */
	protected void think() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new RaiseGoal());
		if (rank == Rank.OFFICER) goalSelector.addGoal(1, new CallGoal());
		goalSelector.addGoal(2, switch (rank) {
			case RIFLEMAN -> new ShootGoal(this, AIM, 16, 30, 1.1, 20);
			case HEAVY -> new ShootGoal(this, CHARGE, 32, 55, 1.0, 16);
			case OFFICER -> new ShootGoal(this, AIM, 12, 24, 1.1, 16);
		});
		goalSelector.addGoal(3, new ComeGoal());
		goalSelector.addGoal(4, new RoundsGoal());
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7) {
			@Override
			public boolean canUse() {
				return rounds.isEmpty() && super.canUse();
			}
		});
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, Trooper.class).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, (one, level) -> !watches || notices(one)));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, ShieldAgent.class, true));
	}

	/** @param rounds none for those who stay where they are */
	public void watches(List<BlockPos> rounds) {
		this.watches = true;
		this.rounds = List.copyOf(rounds);
		// He is at home all along his way.
		if (!rounds.isEmpty()) setHomeTo(rounds.getFirst(), ROUNDS);
	}

	public List<BlockPos> rounds() {
		return rounds;
	}

	/** Somebody was seen there. */
	public void comes(BlockPos where) {
		sent = where;
	}

	/** Near enough, in front of him, and not hidden by the night. Whoever crouches is seen from half as far. */
	public boolean notices(LivingEntity one) {
		double away = distanceTo(one);
		if (away < (one.isCrouching() ? 1.6 : 3)) return true;
		TransmitterBlockEntity radio = radio();
		boolean warned = radio != null && radio.alarm().isOn();
		double far = level().getMaxLocalRawBrightness(one.blockPosition()) < DARK ? IN_THE_DARK : IN_THE_LIGHT;
		if (away > (one.isCrouching() ? far / 2 : far) * (warned ? 1.4 : 1)) return false;
		Vec3 to = one.position().subtract(position()).multiply(1, 0, 1).normalize(), look = Vec3.directionFromRotation(0, getYHeadRot());
		return to.dot(look) > (warned ? 0 : IN_FRONT);
	}

	private TransmitterBlockEntity radio() {
		return base() != null && level().isLoaded(base()) && level().getBlockEntity(base()) instanceof TransmitterBlockEntity radio ? radio : null;
	}

	public Rank rank() {
		return rank;
	}

	private Item weapon() {
		return switch (rank) {
			case RIFLEMAN -> StoryItems.HYDRA_RIFLE;
			case HEAVY -> StoryItems.HYDRA_CANNON;
			case OFFICER -> StoryItems.HYDRA_PISTOL;
		};
	}

	@Override
	public boolean isHydra() {
		return true;
	}

	@Override
	public Side side() {
		return Side.HYDRA;
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (!(level() instanceof ServerLevel level)) return;
		float spread = rank == Rank.HEAVY ? 0.2f : 0.35f;
		at = at.add((random.nextFloat() - 0.5) * spread, (random.nextFloat() - 0.5) * spread, (random.nextFloat() - 0.5) * spread);
		switch (rank) {
			case RIFLEMAN -> EnergyBolt.fire(level, this, muzzle(), at, 1.5, 5, 0, EnergyBolt.TESSERACT);
			case HEAVY -> EnergyBolt.fire(level, this, muzzle(), at, 0.95, 8, 2.4f, EnergyBolt.TESSERACT);
			case OFFICER -> EnergyBolt.fire(level, this, muzzle(), at, 1.4, 4, 0, EnergyBolt.TESSERACT);
		}
		level.playSound(null, blockPosition(), rank == Rank.HEAVY ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.SHULKER_SHOOT, getSoundSource(),
				rank == Rank.HEAVY ? 0.5f : 0.8f, rank == Rank.HEAVY ? 1.8f : 1.7f);
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
	}

	@Override
	public void act(int action) {
		if (action != action() && !level().isClientSide() && (action == AIM || action == CHARGE)) {
			playSound(action == AIM ? SoundEvents.CROSSBOW_LOADING_MIDDLE.value() : SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.6f, action == AIM ? 1.8f : 1.5f);
		}
		super.act(action);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (rank != Rank.HEAVY || --shove > 0 || !(getTarget() instanceof LivingEntity near) || distanceTo(near) > 2.6 || !Combat.canHit(this, near)) return;
		shove = 40;
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 0.7f);
		if (near.hurtServer(level, damageSources().mobAttack(this), 5f)) Combat.knock(near, near.position().subtract(position()), 1.1, 0.3);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (!watches) return;
		output.putBoolean("watches", true);
		output.store("rounds", BlockPos.CODEC.listOf(), rounds);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getBooleanOr("watches", false)) watches(input.read("rounds", BlockPos.CODEC.listOf()).orElse(List.of()));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && action() == RADIO) act(NONE); // cut off: he will try again, but not at once
		return hurt;
	}

	/** The first thing he does when he sees somebody, long enough to be stopped: then nobody else knows. */
	private final class RaiseGoal extends Goal {
		private int left, again;

		RaiseGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return watches && tickCount >= again && getTarget() instanceof Player player && getSensing().hasLineOfSight(player) && radio() != null && radio().alarm().canRing();
		}

		@Override
		public boolean canContinueToUse() {
			return left > 0 && action() == RADIO;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			left = RAISE;
			again = tickCount + RAISE * 3;
			getNavigation().stop();
			act(RADIO);
			playSound(SoundEvents.VILLAGER_NO, 0.8f, 0.6f);
		}

		@Override
		public void stop() {
			if (action() == RADIO) act(NONE);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target != null) getLookControl().setLookAt(target, 30, 30);
			if (--left != 0 || !(target instanceof Player player) || radio() == null) return;
			radio().alarm().raise((ServerLevel) level(), player);
		}
	}

	/** Where somebody was last seen, whatever he was doing. */
	private final class ComeGoal extends Goal {
		private int left;

		ComeGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return sent != null && getTarget() == null && !blockPosition().closerThan(sent, 3) && random.nextInt(5) == 0 && getNavigation().moveTo(sent.getX() + 0.5, sent.getY(), sent.getZ() + 0.5, 1.1);
		}

		@Override
		public void start() {
			left = 200;
		}

		@Override
		public boolean canContinueToUse() {
			return --left > 0 && getTarget() == null && !getNavigation().isDone();
		}

		@Override
		public void stop() {
			sent = null;
		}
	}

	/** From one point to the next, with a look around at each. Not when nobody is there to be looked for. */
	private final class RoundsGoal extends Goal {
		private static final double AWAKE = 56;
		private int next, pause;

		RoundsGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			if (rounds.isEmpty() || getTarget() != null || --pause > 0 || level().players().stream().noneMatch(player -> player.distanceToSqr(HydraAgent.this) < AWAKE * AWAKE)) return false;
			BlockPos to = rounds.get(next % rounds.size());
			pause = 10;
			if (getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 0.75)) return true;
			// No way there: the next one, a little later. Someone shut in would look for his way without end.
			pause = 20;
			next = (next + 1) % rounds.size();
			return false;
		}

		@Override
		public boolean canContinueToUse() {
			return getTarget() == null && !getNavigation().isDone();
		}

		@Override
		public void stop() {
			if (getTarget() != null) return;
			// His way may have been taken from him while he was on it.
			next = rounds.isEmpty() ? 0 : (next + 1) % rounds.size();
			pause = 12 + random.nextInt(20);
		}
	}

	/** Stands still, a hand to the ear, long enough to be stopped. */
	private final class CallGoal extends Goal {
		private int left;

		CallGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return getTarget() != null && tickCount >= called && distanceTo(getTarget()) < 24 && (!watches || radio() == null || !radio().alarm().canRing());
		}

		@Override
		public boolean canContinueToUse() {
			return left > 0 && action() == RADIO;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			left = CALL;
			called = tickCount + 240;
			getNavigation().stop();
			act(RADIO);
		}

		@Override
		public void stop() {
			if (action() == RADIO) act(NONE);
		}

		@Override
		public void tick() {
			if (getTarget() != null) getLookControl().setLookAt(getTarget(), 30, 30);
			if (left % 9 == 0) {
				playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.7f, left % 18 == 0 ? 1.6f : 1.3f);
				((ServerLevel) level()).sendParticles(ParticleTypes.NOTE, getX(), getEyeY() + 0.7, getZ(), 1, 0.1, 0.1, 0.1, 0);
			}
			if (--left != 0) return; // once only: a goal may tick again before it is stopped
			called = tickCount + CALL_AGAIN;
			if (getTarget() != null) Garrison.reinforce((ServerLevel) level(), HydraAgent.this, getTarget(), 2);
		}
	}
}
