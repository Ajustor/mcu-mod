package com.mcumod.phases.outriders.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.Besieger;
import com.mcumod.core.energy.EnergySphere;
import com.mcumod.phases.outriders.Assault;
import com.mcumod.phases.outriders.Assaults;
import com.mcumod.phases.outriders.OutriderRules;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.wakanda.entity.Wakandan;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** What the two who lead them have in common: they come in the last wave, fight before and behind the open section, and go with it. */
public abstract class Lieutenant extends StoryBoss implements Besieger {

	/** From one place to another through the air, at any time: the others vanish instead. */
	public static final int JUMP = 98;
	protected static final int JUMPS = 16;
	/** From the gate: the city up to the plaza, and the land up to the ships. */
	private static final double GROUNDS = 58;

	private boolean enlisted;
	protected Vec3 from = Vec3.ZERO, to = Vec3.ZERO;

	protected Lieutenant(EntityType<? extends Lieutenant> type, Level level, BossEvent.BossBarColor calm) {
		super(type, level, calm, BossEvent.BossBarColor.RED);
	}

	public void enlist() {
		enlisted = true;
	}

	@Override
	public boolean isCounted() {
		return enlisted;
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
		return Horde.spares(other) || !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	private Assault siege() {
		return enlisted && level() instanceof ServerLevel level ? Assaults.now(level) : null;
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < OPEN_AIR;
	}

	@Override
	protected boolean inArena(LivingEntity one) {
		Assault siege = siege();
		if (siege == null) return super.inArena(one);
		Vec3 gate = siege.at(0, 72);
		return Math.hypot(one.getX() - gate.x, one.getZ() - gate.z) < GROUNDS && isLevelWith(one.getY() - gate.y);
	}

	/** On the same side of the dome, unless that is in front of the way in. */
	@Override
	protected boolean mayStand(Vec3 at) {
		Assault siege = siege();
		if (siege == null) return true;
		EnergySphere dome = siege.sphere();
		return dome.holds(at) == dome.holds(position()) || Math.abs(at.x - siege.at(0, 0).x) < OutriderRules.GAP - 2 && Math.abs(getX() - siege.at(0, 0).x) < OutriderRules.GAP - 2;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!(source.getEntity() instanceof Wakandan)) return super.hurtServer(level, source, amount);
		float felt = OutriderNumbers.guards(amount, getHealth(), getMaxHealth());
		return felt > 0 && super.hurtServer(level, source, felt);
	}

	/** Through the air, from where they left to where they said. */
	protected void fly(ServerLevel level, int lasts, double high) {
		double t = Math.min(1, clock / (double) lasts);
		Vec3 at = from.lerp(to, t).add(0, 9 * t * (1 - t) * high, 0);
		setDeltaMovement(Vec3.ZERO);
		fallDistance = 0;
		if (level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at).deflate(0.15)) || t >= 1) teleportTo(at.x, at.y, at.z);
	}

	@Override
	protected void leap(ServerLevel level, Vec3 to) {
		from = position();
		this.to = to;
		face(to);
		begin(JUMP);
		playSound(SoundEvents.RAVAGER_STEP, 1.2f, 0.7f);
	}

	protected void jump(ServerLevel level) {
		fly(level, JUMPS, 0.6);
		if (clock >= JUMPS) end();
	}

	protected void turnTo(Vec3 at) {
		float yaw = (float) Math.toDegrees(Math.atan2(getX() - at.x, at.z - getZ()));
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		face(at);
	}

	protected void ring(ServerLevel level, Vec3 at, double radius) {
		int count = (int) (radius * 9);
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2 * i / count;
			level.sendParticles(new DustParticleOptions(light(), 1.3f), true, true, at.x + Math.cos(angle) * radius, at.y + 0.15, at.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
		}
	}

	/** The ground around: it throws up whoever stands on it, not those who are in the air. */
	protected void pound(ServerLevel level, Vec3 at, double radius, float damage) {
		for (LivingEntity e : Horde.foes(this, net.minecraft.world.phys.AABB.ofSize(at, radius * 2, 5, radius * 2))) {
			double away = e.position().subtract(at).horizontalDistance();
			if (away > radius + e.getBbWidth() / 2 || e.getY() > at.y + 1.4) continue;
			if (Horde.hurt(level, this, e, (float) (damage * (1 - 0.35 * away / radius)))) Combat.knock(e, e.position().subtract(at), 0.45, 0.55);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel level && enlisted && tickCount % 20 == 1 && !isDeadOrDying() && !Assaults.isEnlisted(level, getUUID())) discard();
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && enlisted && level() instanceof ServerLevel level) Assaults.beaten(level, this);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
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
