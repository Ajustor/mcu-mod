package com.mcumod.phases.hela.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.hela.Ragnaroks;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.asgard.AsgardPlan;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The wolf of Hela, as high as a horse and longer than two. He bites, leaps onto a ring, runs straight along the bridge until
 * something stops him, and his howl raises the dead. Half way he is the angrier for it.
 */
public class Fenris extends StoryBoss {

	public static final int BITE = 70, POUNCE = 71, LEAP = 72, RUN = 73, HOWL = 74, SPENT = 75, JUMP = 76;
	private static final int LEAPS = 15, RUNS = 34, SPENDS = 34, JUMPS = 16;
	public static final double LANDS = 3.2;
	private static final double RUNNING = 0.95;

	private boolean enlisted;
	private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
	private final Set<UUID> run = new HashSet<>();

	public Fenris(EntityType<? extends Fenris> type, Level level) {
		super(type, level, BossEvent.BossBarColor.GREEN, BossEvent.BossBarColor.RED);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, HelaRules.FENRIS).add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.ATTACK_DAMAGE, HelaRules.BITE).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.6);
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	protected boolean isStranger() {
		return true;
	}

	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		if (DeadOne.isOne(other)) return MindControl.masterOf((LivingEntity) other) == null;
		return !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	/** Of the Ragnarok of its level, and gone with it. */
	public void enlist() {
		enlisted = true;
	}

	@Override
	protected String alerts() {
		return "fenris";
	}

	@Override
	protected int light() {
		return HelaBlade.GREEN;
	}

	@Override
	protected double healthFor(int players) {
		return HelaRules.health(HelaRules.FENRIS, players);
	}

	@Override
	protected int restNow() {
		return second ? 16 : 28;
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < OPEN_AIR;
	}

	/** The bridge is long and narrow: all of it is his, and the observatory. */
	private boolean guardsBridge() {
		return enlisted && Asgard.isAsgard(level());
	}

	@Override
	protected boolean inArena(LivingEntity one) {
		if (!guardsBridge()) return super.inArena(one);
		return Math.abs(one.getX()) < 16 && one.getZ() > 62 && one.getZ() < AsgardPlan.OBSERVATORY_Z + 16 && one.getY() > AsgardPlan.GROUND - 4 && one.getY() < AsgardPlan.GROUND + OPEN_AIR;
	}

	@Override
	protected boolean mayStand(Vec3 at) {
		if (!guardsBridge()) return true;
		return at.y > AsgardPlan.GROUND - 1.5 && (Math.abs(at.x) < 3.6 && at.z > 62 || Math.hypot(at.x, at.z - AsgardPlan.OBSERVATORY_Z) < 11);
	}

	@Override
	protected void strike(double away) {
		int company = level().getEntitiesOfClass(DeadOne.class, getBoundingBox().inflate(28), LivingEntity::isAlive).size();
		int next = HelaRules.prowl(before, away, getTarget() == null ? 0 : getTarget().getY() - getY(), company, random.nextDouble());
		begin(next);
		playSound(switch (next) {
			case BITE -> SoundEvents.RAVAGER_ATTACK;
			case POUNCE -> SoundEvents.RAVAGER_STEP;
			case RUN -> SoundEvents.HOGLIN_ANGRY;
			default -> SoundEvents.RAVAGER_ROAR;
		}, 1.4f, next == HOWL ? 1.5f : 0.7f);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case BITE -> bite(level, target);
			case POUNCE, LEAP -> pounce(level, target);
			case RUN -> run(level, target);
			case HOWL -> howl(level, target);
			case SPENT -> {
				if (clock >= SPENDS) end();
			}
			case JUMP -> {
				fly(level, JUMPS, 0.35);
				if (clock >= JUMPS) end();
			}
			default -> end();
		}
	}

	private void bite(ServerLevel level, LivingEntity target) {
		if (clock < HelaRules.BITE_SIGN - 4) face(target.getEyePosition());
		if (clock == HelaRules.BITE_SIGN - 1) {
			Vec3 way = getViewVector(1f).multiply(1, 0, 1).normalize().scale(0.55);
			setDeltaMovement(way.x, 0.1, way.z);
		}
		if (clock == HelaRules.BITE_SIGN + 1) {
			playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1f, 0.6f);
			for (LivingEntity e : Combat.inCone(this, 4, 48)) if (e.hurtServer(level, damageSources().mobAttack(this), HelaRules.BITE)) Combat.knock(e, e.position().subtract(position()), 0.5, 0.2);
		}
		if (clock > HelaRules.BITE_SIGN + 12) end();
	}

	private void ring(ServerLevel level, Vec3 at, double radius, double rise) {
		for (int i = 0; i < 24; i++) {
			double angle = Math.PI * i / 12;
			level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, 1.3f), true, true, at.x + Math.cos(angle) * radius, at.y + 0.15 + (i % 3 == 0 ? rise * 1.6 : 0), at.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
		}
	}

	private void pounce(ServerLevel level, LivingEntity target) {
		if (action() == POUNCE) {
			if (clock <= HelaRules.POUNCE_SIGN - 9) aim = target.position();
			face(aim.add(0, 1, 0));
			if (clock % 3 == 0) ring(level, aim, LANDS, 1 - clock / (double) HelaRules.POUNCE_SIGN);
			if (clock < HelaRules.POUNCE_SIGN) return;
			from = position();
			to = mayStand(aim) ? aim : new Vec3(Math.clamp(aim.x, -3.4, 3.4), aim.y, aim.z);
			act(LEAP);
			clock = 0;
			playSound(SoundEvents.RAVAGER_ROAR, 1f, 1.2f);
			return;
		}
		if (clock % 3 == 0) ring(level, to, LANDS, 0);
		fly(level, LEAPS, 1);
		if (clock < LEAPS) return;
		Combat.shockwave(this, damageSources().mobAttack(this), position(), LANDS, HelaRules.POUNCE, 0.9, e -> { });
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 14, 1.6, 0.1, 1.6, 0.01);
		playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.1f, 0.8f);
		end();
	}

	/** Through the air, from where he left to where he said. */
	private void fly(ServerLevel level, int lasts, double high) {
		double t = Math.min(1, clock / (double) lasts);
		Vec3 at = from.lerp(to, t).add(0, 9 * t * (1 - t) * high, 0);
		setDeltaMovement(Vec3.ZERO);
		fallDistance = 0;
		if (level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at).deflate(0.15)) || t >= 1) teleportTo(at.x, at.y, at.z);
	}

	/** He does not vanish like the others: where they would appear, he jumps. */
	@Override
	protected void leap(ServerLevel level, Vec3 to) {
		from = position();
		this.to = to;
		face(to);
		begin(JUMP);
		playSound(SoundEvents.RAVAGER_STEP, 1.2f, 0.6f);
	}

	private void run(ServerLevel level, LivingEntity target) {
		int since = clock - HelaRules.RUN_SIGN;
		if (since < 0) {
			if (since < -8) aim = target.position();
			face(aim.add(0, 1, 0));
			// His claws on the ground, and where he will go.
			if (clock % 4 == 0) {
				Vec3 way = aim.subtract(position()).multiply(1, 0, 1).normalize();
				for (int i = 2; i < 24; i += 2) {
					Vec3 at = position().add(way.scale(i));
					level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, 1.2f), true, true, at.x, at.y + 0.15, at.z, 1, 0.25, 0, 0.25, 0);
				}
				playSound(SoundEvents.RAVAGER_STEP, 1f, 0.7f);
			}
			run.clear();
			return;
		}
		if (since == 0) {
			aim = aim.subtract(position()).multiply(1, 0, 1).normalize();
			playSound(SoundEvents.RAVAGER_ROAR, 1.2f, 1f);
		}
		float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		getLookControl().setLookAt(getX() + aim.x * 8, getEyeY(), getZ() + aim.z * 8, 360, 180);
		if (since > RUNS || horizontalCollision && since > 2 || !mayStand(position().add(aim.scale(1.6)))) {
			setDeltaMovement(0, getDeltaMovement().y, 0);
			clock = 0;
			act(SPENT); // out of breath: this is the moment
			if (horizontalCollision) playSound(SoundEvents.MACE_SMASH_GROUND, 1f, 0.7f);
			return;
		}
		setDeltaMovement(aim.x * RUNNING, getDeltaMovement().y, aim.z * RUNNING);
		for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(0.5, 0, 0.5))) {
			if (run.add(e.getUUID()) && e.hurtServer(level, damageSources().mobAttack(this), HelaRules.RUN)) Combat.knock(e, aim.yRot(e.getId() % 2 == 0 ? 1 : -1), 0.7, 0.35);
		}
	}

	private void howl(ServerLevel level, LivingEntity target) {
		if (clock % 5 == 0) level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, 1.6f), getX(), getY() + 2.6, getZ(), 12, 0.6, 0.4, 0.6, 0);
		if (clock == 6) playSound(SoundEvents.RAVAGER_ROAR, 1.8f, 1.7f);
		if (clock < HelaRules.HOWL_SIGN) return;
		Ragnaroks.call(level, this, target, second ? 3 : 2);
		end();
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel level && enlisted && tickCount % 20 == 1 && !isDeadOrDying() && !Ragnaroks.isEnlisted(level, getUUID())) discard();
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && enlisted && level() instanceof ServerLevel level) Ragnaroks.beaten(level, getUUID());
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.RAVAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.RAVAGER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.75f;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
	}
}
