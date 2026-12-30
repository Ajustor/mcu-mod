package com.mcumod.phases.phase2.entity;

import com.mcumod.phases.story.entity.Trooper;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody who learns at Kamar-Taj. By day they draw circles of sparks in front of a dummy, and half of them fail; at night, or in the rain,
 * they go in. They harm nobody, and turn away whatever comes at them.
 */
public class Apprentice extends Trooper {

	public static final int LOOKS = 3, LINES = 4;
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Apprentice.class, EntityDataSerializers.INT);
	/** Raising the hand, drawing, and how long the circle holds. */
	private static final int RAISE = 14, DRAW = 40, HOLD = 24;
	private static final double SEEN = 40, RADIUS = 0.85;

	private BlockPos spot = BlockPos.ZERO, dummy = BlockPos.ZERO, inside = BlockPos.ZERO;

	public Apprentice(EntityType<? extends Apprentice> type, Level level) {
		super(type, level);
		getNavigation().setCanOpenDoors(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 48);
	}

	/**
	 * @param look  which of them, for the clothes
	 * @param spot  where they stand to train
	 * @param dummy what they aim at
	 */
	public void trains(int look, BlockPos spot, BlockPos dummy, BlockPos inside) {
		entityData.set(LOOK, look % LOOKS);
		this.spot = spot;
		this.dummy = dummy;
		this.inside = inside;
		setHomeTo(spot, 2);
	}

	public int look() {
		return entityData.get(LOOK);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LOOK, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new Walk());
		goalSelector.addGoal(3, new Train());
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	private boolean isOut() {
		return level().isBrightOutside() && !level().isRainingAt(spot);
	}

	/** To the court or back in, by the hour. */
	private final class Walk extends Goal {
		Walk() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		private BlockPos where() {
			return isOut() ? spot : inside;
		}

		@Override
		public boolean canUse() {
			return !blockPosition().closerThan(where(), 1.6) && random.nextInt(20) == 0 && go();
		}

		private boolean go() {
			BlockPos to = where();
			setHomeTo(to, 2);
			return getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 0.8);
		}

		@Override
		public boolean canContinueToUse() {
			return !getNavigation().isDone();
		}
	}

	private final class Train extends Goal {
		private int clock;
		private boolean fails;

		Train() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			// Nothing to show when nobody looks.
			return isOut() && random.nextInt(30) == 0 && blockPosition().closerThan(spot, 2) && level().getNearestPlayer(Apprentice.this, SEEN) != null;
		}

		@Override
		public boolean canContinueToUse() {
			return clock < RAISE + DRAW + HOLD && isOut();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			clock = 0;
			fails = random.nextInt(5) < 2;
			getNavigation().stop();
		}

		@Override
		public void stop() {
			act(NONE);
		}

		@Override
		public void tick() {
			getLookControl().setLookAt(dummy.getX() + 0.5, dummy.getY() + 0.5, dummy.getZ() + 0.5);
			if (!(level() instanceof ServerLevel level)) return;
			clock++;
			if (clock == 4) act(SWAY);
			if (clock < RAISE) return;
			Vec3 to = Vec3.atCenterOf(dummy).subtract(getEyePosition()).multiply(1, 0, 1).normalize(), at = getEyePosition().add(to.scale(1.3)).add(0, -0.2, 0), side = new Vec3(-to.z, 0, to.x);
			int drawn = clock - RAISE;
			if (drawn < DRAW) {
				// Two sparks chase each other, and leave what they drew behind them.
				for (int i = 0; i < 2; i++) spark(level, at, side, drawn * Math.PI * 2 / DRAW * 2 + i * Math.PI, true);
				if (drawn % 10 == 0) playSound(SoundEvents.FIRE_AMBIENT, 0.35f, 1.7f);
				if (!fails || drawn < DRAW * 2 / 3) return;
				level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0.02);
				playSound(SoundEvents.FIRE_EXTINGUISH, 0.35f, 1.6f);
				clock = RAISE + DRAW + HOLD;
				return;
			}
			for (int i = 0; i < 6; i++) spark(level, at, side, (i + random.nextDouble()) * Math.PI / 3, i == 0);
			if (drawn == DRAW) playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.8f);
		}

		private void spark(ServerLevel level, Vec3 at, Vec3 side, double angle, boolean flame) {
			Vec3 p = at.add(side.scale(Math.cos(angle) * RADIUS)).add(0, Math.sin(angle) * RADIUS, 0);
			level.sendParticles(ParticleTypes.WAX_ON, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
			if (flame) level.sendParticles(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, 1, 0, 0, 0, 0.005);
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (player instanceof ServerPlayer visitor) {
			visitor.sendOverlayMessage(Component.translatable("message.mcu.apprentice." + random.nextInt(LINES)));
			getLookControl().setLookAt(visitor);
		}
		return InteractionResult.SUCCESS;
	}

	/** A shield of sparks, there before the blow. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		if (source.getSourcePosition() != null) {
			Vec3 to = source.getSourcePosition().subtract(position()).multiply(1, 0, 1).normalize(), at = getEyePosition().add(to.scale(0.8)).add(0, -0.4, 0), side = new Vec3(-to.z, 0, to.x);
			for (int i = 0; i < 24; i++) {
				double angle = i * Math.PI / 12, r = i % 2 == 0 ? 0.6 : 0.35;
				level.sendParticles(ParticleTypes.WAX_ON, at.x + side.x * Math.cos(angle) * r, at.y + Math.sin(angle) * r, at.z + side.z * Math.cos(angle) * r, 1, 0, 0, 0, 0);
			}
			playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1f, 0.7f);
		}
		return false;
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("look", look());
		output.store("spot", BlockPos.CODEC, spot);
		output.store("dummy", BlockPos.CODEC, dummy);
		output.store("inside", BlockPos.CODEC, inside);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		entityData.set(LOOK, input.getIntOr("look", 0));
		spot = input.read("spot", BlockPos.CODEC).orElse(blockPosition());
		dummy = input.read("dummy", BlockPos.CODEC).orElse(blockPosition());
		inside = input.read("inside", BlockPos.CODEC).orElse(blockPosition());
	}
}
