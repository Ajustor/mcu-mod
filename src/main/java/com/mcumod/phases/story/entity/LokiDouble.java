package com.mcumod.phases.story.entity;

import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.Stories;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What Loki shows of himself where he is not. In a fight it does as he does, harmlessly; elsewhere it comes to say a few words.
 * A reflection: its scepter is in its left hand, and it has no shadow. The first blow goes through, and it is gone.
 */
public class LokiDouble extends Trooper {

	private static final int LINES = 3, FIRST = 90, PAUSE = 75;

	private Loki master;
	private ServerPlayer visited;
	private int age, blows;
	private Vec3 aim = Vec3.ZERO;

	public LokiDouble(EntityType<? extends LokiDouble> type, Level level) {
		super(type, level);
		setLeftHanded(true);
		hold(Phase2Items.LOKI_SCEPTER);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1).add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	static LokiDouble of(ServerLevel level, Loki master, Vec3 at, LivingEntity facing) {
		LokiDouble one = place(level, at, facing);
		one.master = master;
		one.setTarget(facing);
		return one;
	}

	/** Comes to have a word with somebody. */
	public static LokiDouble visit(ServerLevel level, Vec3 at, ServerPlayer whom) {
		LokiDouble one = place(level, at, whom);
		one.visited = whom;
		one.shimmer(level);
		one.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.7f);
		return one;
	}

	private static LokiDouble place(ServerLevel level, Vec3 at, LivingEntity facing) {
		LokiDouble one = StoryEntities.LOKI_DOUBLE.create(level, EntitySpawnReason.MOB_SUMMONED);
		Vec3 way = facing.position().subtract(at);
		float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
		one.snapTo(at.x, at.y, at.z, yaw, 0);
		one.setYHeadRot(yaw);
		one.setYBodyRot(yaw);
		level.addFreshEntity(one);
		return one;
	}

	@Override
	public boolean isHydra() {
		return true;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		age++;
		if (visited != null) {
			visit();
			return;
		}
		LivingEntity target = master == null ? null : master.getTarget();
		if (target == null || !master.isAlive() || master.isRemoved()) {
			vanish();
			return;
		}
		int shown = master.action();
		if (shown != action()) {
			act(shown);
			blows = 0;
			if (shown == WIND_UP) aim = target.position();
			if (shown == LUNGE) aim = position().add(aim.subtract(position()).multiply(1, 0, 1).normalize().scale(8));
		}
		getLookControl().setLookAt(target, 60, 60);
		if (shown == LUNGE && ++blows < 9 && master.mayStand(position().add(aim.subtract(position()).multiply(1, 0, 1).normalize()))) {
			Vec3 way = aim.subtract(position()).multiply(1, 0, 1).normalize().scale(1.05);
			setDeltaMovement(way.x, getDeltaMovement().y, way.z);
		} else if (shown == NONE) StoryBoss.pace(this, target, true);
		else getNavigation().stop();
	}

	private void visit() {
		if (!visited.isAlive() || visited.isRemoved() || visited.level() != level() || age > FIRST + LINES * PAUSE) {
			vanish();
			return;
		}
		getLookControl().setLookAt(visited, 30, 30);
		if (age == FIRST) for (int i = 1; i <= LINES; i++) Stories.hear(visited, getDisplayName(), "story.mcu.loki.vision." + i);
	}

	/** Daggers that go through everything they meet. */
	void pretend(ServerLevel level) {
		if (getTarget() != null) Loki.fan(level, this, getTarget().getBoundingBox().getCenter(), 0);
	}

	private void shimmer(ServerLevel level) {
		level.sendParticles(new DustParticleOptions(Loki.GREEN, 1.6f), getX(), getY() + 1, getZ(), 30, 0.4, 0.9, 0.4, 0);
	}

	public void vanish() {
		if (isRemoved() || !(level() instanceof ServerLevel level)) return;
		shimmer(level);
		playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7f, 1.5f);
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) discard();
		if (isRemoved() || !(source.getEntity() instanceof LivingEntity by)) return false;
		vanish();
		if (master != null && master.isAlive()) master.mocked(by);
		return true;
	}

	/** Nobody strays into fire or falls: they are not there. */
	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
