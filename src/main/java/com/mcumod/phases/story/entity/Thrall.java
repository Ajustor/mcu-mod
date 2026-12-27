package com.mcumod.phases.story.entity;

import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.item.StoryItems;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** An agent of S.H.I.E.L.D. whom the scepter touched: blue eyes, and Loki's will. No blow kills them: it brings them back. */
public class Thrall extends Trooper implements Enemy {

	/** What the missions call one who was brought back. */
	public static final String FREED = "mcu:freed_agent";
	private static final int COMES_TO = 50;
	private static final double SHARED = 48;

	private int dazed;

	public Thrall(EntityType<? extends Thrall> type, Level level) {
		super(type, level);
		xpReward = 0;
		hold(StoryItems.SHIELD_PISTOL);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 28).add(Attributes.ARMOR, 5).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 26);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new ShootGoal(this, AIM, 16, 28, 1.1, 18));
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, Trooper.class).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, ShieldAgent.class, true));
	}

	/** Not of HYDRA, but on that side of the fight. */
	@Override
	public boolean isHydra() {
		return true;
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (!(level() instanceof ServerLevel level)) return;
		at = at.add((random.nextFloat() - 0.5) * 0.35, (random.nextFloat() - 0.5) * 0.35, (random.nextFloat() - 0.5) * 0.35);
		EnergyBolt.fire(level, this, muzzle(), at, 1.6, 4, 0, EnergyBolt.SHIELD);
		level.playSound(null, blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, getSoundSource(), 0.6f, 1.4f);
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
	}

	@Override
	protected boolean isImmobile() {
		return super.isImmobile() || dazed > 0;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (dazed > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, source, amount);
	}

	@Override
	public void die(DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
			super.die(source);
			return;
		}
		setHealth(1);
		if (dazed > 0) return;
		dazed = COMES_TO;
		setTarget(null);
		getNavigation().stop();
		act(DAZED);
		level.sendParticles(new DustParticleOptions(EnergyBolt.TESSERACT, 1.3f), getX(), getEyeY(), getZ(), 24, 0.25, 0.25, 0.25, 0);
		playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.2f, 0.7f);
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (Stories.takesPart(player) && player.distanceTo(this) < SHARED) Stories.used(player, FREED);
		}
	}

	/** Not a goal: whoever is dazed has none. */
	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || dazed == 0 || !isAlive()) return;
		if (action() != DAZED) act(DAZED);
		if (--dazed > 0) return;
		ShieldAgent agent = ShieldAgent.freed(level, this);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getEyeY(), getZ(), 8, 0.4, 0.3, 0.4, 0);
		agent.thank();
		discard();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("dazed", dazed);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		dazed = input.getIntOr("dazed", 0);
	}
}
