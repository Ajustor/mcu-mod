package com.mcumod.phases.story.entity;

import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.world.Hosts;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A hero who stays at an outpost and defends it. Nobody they fight for can hurt them; whoever does get the better of them sees them fall back, for a few days.
 */
public abstract class OutpostHero extends Trooper {

	private static final int DEFENDS = 18, CALM = 100;
	private int calm;

	protected OutpostHero(EntityType<? extends OutpostHero> type, Level level) {
		super(type, level);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 14f, 1f));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, HydraAgent.class, true));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, (one, level) -> one instanceof Enemy && defends(one)));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (one, level) -> one instanceof Player player && Sides.areFoes(this, player) && defends(one)));
	}

	/** In blocks around his post. */
	protected int reach() {
		return DEFENDS;
	}

	/** Only what comes to the place he is in: he does not go looking for a fight. */
	protected boolean defends(LivingEntity one) {
		return !hasHome() || one.blockPosition().closerThan(getHomePosition(), reach());
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	public Side side() {
		return Side.SHIELD;
	}

	/** Whom he may hurt: players of the other side alone. */
	@Override
	public boolean canAttack(LivingEntity target) {
		return super.canAttack(target) && (!(target instanceof Player player) || Sides.areFoes(this, player));
	}

	/** Whether something of theirs is between them and that blow. */
	protected boolean stops(DamageSource source) {
		return false;
	}

	protected void stopped() {
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (tickCount % 20 == 0 && !Hosts.knows(level, this)) {
			leave(level);
			return;
		}
		calm = getTarget() == null ? calm + 1 : 0;
		if (getTarget() != null && !defends(getTarget())) setTarget(null);
		if (calm < 20) return;
		if (calm > CALM && tickCount % 20 == 0) heal(4);
		if (!hasHome()) return;
		Vec3 post = Vec3.atBottomCenterOf(getHomePosition());
		if (position().distanceTo(post) > 1.4 && tickCount % 10 == 0) getNavigation().moveTo(post.x, post.y, post.z, 0.9);
	}

	private void leave(ServerLevel level) {
		level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 20, 0.3, 0.7, 0.3, 0.02);
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		Entity by = source.getEntity();
		if (by == null || by instanceof Player player && !Sides.areFoes(this, player)) return false;
		if (stops(source)) {
			stopped();
			return false;
		}
		return super.hurtServer(level, source, amount);
	}

	/** He never does: he falls back, and somebody will see him again in a few days. */
	@Override
	public void die(DamageSource source) {
		if (!(level() instanceof ServerLevel level) || isRemoved()) return;
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) Hosts.beaten(level, this);
		leave(level);
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return super.canBeSeenAsEnemy() && calm < CALM;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	/** Another would come to his outpost. */
	@Override
	public boolean canUsePortal(boolean passenger) {
		return false;
	}
}
