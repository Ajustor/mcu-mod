package com.mcumod.phases.story.entity;

import com.mcumod.core.McuSounds;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.entity.Thrower;
import com.mcumod.phases.phase1.entity.ThrownShield;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.Post;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Steve Rogers. He comes to the outposts of whoever has beaten the Red Skull, asks for two things, and defends the place with his shield while he is there.
 */
public class CaptainRogers extends OutpostHero implements Thrower {

	/** What the missions call him. */
	public static final String ID = "captain_rogers";
	/** What brings him. */
	public static final String AFTER = "mcu:hydra/fortress";
	private static final int LINES = 4, THROWS = 70, LOST = 80;
	private static final float BLOW = 7, THROW = 8;

	/** Ticks since his shield left his hand, or -1. */
	private int away = -1;

	public CaptainRogers(EntityType<? extends CaptainRogers> type, Level level) {
		super(type, level);
		hold(Phase1Items.VIBRANIUM_SHIELD);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 160).add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.ATTACK_DAMAGE, BLOW).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(2, new Fight());
	}

	// ------------------------------------------------------------------------------------------------ a word with him

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
		if (Sides.side(player) == Side.HYDRA) Stories.hear(visitor, getDisplayName(), "story.mcu.captain_rogers.hydra");
		else if (!Stories.progress(visitor).isDone(AFTER)) Stories.hear(visitor, getDisplayName(), "story.mcu.captain_rogers.early");
		else {
			Stories.met(visitor, Post.SHIELD_OUTPOST.structure());
			Stories.talk(visitor, ID, getDisplayName(), LINES);
		}
		return InteractionResult.SUCCESS;
	}

	// ------------------------------------------------------------------------------------------------ his shield

	private boolean isArmed() {
		return away < 0;
	}

	@Override
	public void caught() {
		away = -1;
		hold(Phase1Items.VIBRANIUM_SHIELD);
		playSound(SoundEvents.TRIDENT_RETURN, 1f, 1.2f);
	}

	@Override
	public boolean mayStrike(Entity target) {
		return target instanceof LivingEntity one && canAttack(one) && (one == getTarget() || one instanceof Enemy);
	}

	private void hurl(ServerLevel level, LivingEntity target) {
		ItemStack shield = getMainHandItem().copy();
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		away = 0;
		ThrownShield thrown = new ThrownShield(level, this, shield);
		thrown.configure(THROW, 2);
		Vec3 way = target.getBoundingBox().getCenter().subtract(thrown.position());
		thrown.shoot(way.x, way.y, way.z, 1.5f, 0);
		level.addFreshEntity(thrown);
		playSound(SoundEvents.TRIDENT_THROW.value(), 1f, 1.1f);
	}

	/** Behind it, no shot reaches him. */
	@Override
	protected boolean stops(DamageSource source) {
		if (!isArmed() || action() == WIND_UP || !source.is(DamageTypeTags.IS_PROJECTILE) || source.getSourcePosition() == null) return false;
		return source.getSourcePosition().subtract(position()).multiply(1, 0, 1).normalize().dot(getViewVector(1f).multiply(1, 0, 1).normalize()) > 0.3;
	}

	@Override
	protected void stopped() {
		playSound(McuSounds.SHIELD_BOUNCE, 0.9f, 1.1f);
	}

	/** At arm's length with the edge of it, further by throwing it. */
	private final class Fight extends Goal {

		private int rest, windUp = -1;

		Fight() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return getTarget() != null && getTarget().isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			windUp = -1;
			act(NONE);
			getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null || !(level() instanceof ServerLevel level)) return;
			getLookControl().setLookAt(target, 40, 40);
			if (rest > 0) rest--;
			double far = distanceTo(target);
			if (windUp >= 0) {
				if (++windUp < 10) return;
				windUp = -1;
				rest = THROWS;
				act(NONE);
				if (isArmed()) hurl(level, target);
				return;
			}
			if (isArmed() && rest == 0 && far > 4.5 && far < 18 && getSensing().hasLineOfSight(target)) {
				windUp = 0;
				getNavigation().stop();
				act(WIND_UP);
				return;
			}
			if (far > 2.4) {
				if (tickCount % 6 == 0) getNavigation().moveTo(target, 1.15);
				return;
			}
			getNavigation().stop();
			if (tickCount % 14 != 0) return;
			swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
			if (target.hurtServer(level, damageSources().mobAttack(CaptainRogers.this), isArmed() ? BLOW : BLOW - 2)) Combat.knock(target, target.position().subtract(position()), 0.7, 0.25);
			if (isArmed()) playSound(McuSounds.SHIELD_BOUNCE, 0.6f, 1.2f);
		}
	}

	// ------------------------------------------------------------------------------------------------ at his post

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (away >= 0 && ++away > LOST) caught(); // stuck somewhere: he has another
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("away", away);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getIntOr("away", -1) >= 0) caught();
	}
}
