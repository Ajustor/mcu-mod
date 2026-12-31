package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.dormammu.entity.Footing;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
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
 * The lord of the Dark Elves, who keeps everybody off the Aether ({@link AetherWatch}). With his soldiers first, quick, and with what he throws: a dark
 * singularity that pulls. Then he takes the Aether out of the stone, and it shows: in his veins, in his eyes, around his arms. The stone is never his: as soon as
 * he falls or goes, it is on its altar again.
 */
public class Malekith extends StoryBoss {

	/** What he throws, and what the Aether is. */
	static final int DARK = 0x4B2A78, RED = InfinityStone.REALITY.color;
	private static final EntityDataAccessor<Boolean> AETHER = SynchedEntityData.defineId(Malekith.class, EntityDataSerializers.BOOLEAN);
	/** Into the time he takes to change: when what comes out of the stone reaches him. */
	private static final int TAKES = 44;

	private final Lift lift = new Lift(this);
	/** Of the watch: gone with it. */
	private boolean enlisted, withdraws;
	private int idle, sinceUpheaval;
	private final Set<UUID> fought = new HashSet<>();
	private final Map<Integer, Set<UUID>> hit = new HashMap<>();
	private Vec3 to;

	public Malekith(EntityType<? extends Malekith> type, Level level) {
		super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarColor.RED);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, MalekithRules.HEALTH).add(Attributes.ARMOR, MalekithRules.ARMOUR).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.ATTACK_DAMAGE, MalekithRules.CUT)
				.add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(AETHER, false);
	}

	/** Takes it in, or loses it. */
	public void setAether(boolean aether) {
		entityData.set(AETHER, aether);
	}

	public boolean hasAether() {
		return entityData.get(AETHER);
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
		return other instanceof DarkElf || other instanceof Malekith;
	}

	// ------------------------------------------------------------------------------------------------ with the watch

	Lift lift() {
		return lift;
	}

	/** Comes down from the ship. */
	void enlist() {
		enlisted = true;
		setHomeTo(Svartalfheim.FIELD, (int) MalekithRules.STANDS);
		lift.down();
	}

	/** Leaves what he was doing, and walks to where the ship takes him back. */
	void withdraw() {
		if (!withdraws) end();
		withdraws = true;
		setTarget(null);
		if (!lift.isOn() && tickCount % 10 == 0) getNavigation().moveTo(middle().x, middle().y, middle().z, 1.2);
	}

	// ------------------------------------------------------------------------------------------------ whoever he is

	@Override
	protected String alerts() {
		return "malekith";
	}

	@Override
	protected int light() {
		return hasAether() || action() == AWAKEN && second ? RED : DARK;
	}

	@Override
	protected double healthFor(int players) {
		return MalekithRules.health(players);
	}

	@Override
	protected int restNow() {
		return MalekithRules.rest(hasAether());
	}

	private Vec3 middle() {
		return hasHome() ? Vec3.atBottomCenterOf(getHomePosition()) : position();
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return higher > MalekithRules.BELOW && higher < MalekithRules.ABOVE;
	}

	@Override
	protected boolean inArena(LivingEntity one) {
		Vec3 off = one.position().subtract(middle());
		return off.horizontalDistance() < MalekithRules.ARENA && isLevelWith(off.y);
	}

	@Override
	protected boolean mayStand(Vec3 at) {
		Vec3 off = at.subtract(middle());
		return off.horizontalDistance() <= MalekithRules.STANDS && Math.abs(off.y) < 4;
	}

	/** It is not for him to say when he goes: {@link AetherWatch} does. One that was summoned stays. */
	@Override
	protected int forgets() {
		return Integer.MAX_VALUE;
	}

	@Override
	protected boolean absent(ServerLevel level) {
		return withdraws;
	}

	// ------------------------------------------------------------------------------------------------ the Aether

	@Override
	protected boolean turns() {
		return MalekithRules.draws(hasAether(), getHealth(), getMaxHealth());
	}

	@Override
	protected int warnsAfter() {
		return TAKES + 4;
	}

	/** His back to them all, his hands towards the stone. */
	@Override
	protected void change(ServerLevel level) {
		if (enlisted) AetherWatch.draw(level);
		// Not the first thing he does with it.
		sinceUpheaval = MalekithRules.UPHEAVAL_AGAIN - 240;
		playSound(SoundEvents.WARDEN_HEARTBEAT, 2f, 0.5f);
		playSound(SoundEvents.BEACON_POWER_SELECT, 1.6f, 0.5f);
	}

	private void take(ServerLevel level) {
		if (clock == TAKES) {
			setAether(true);
			playSound(SoundEvents.WARDEN_ROAR, 1.6f, 1.3f);
		}
		if (clock >= TAKES || clock % 2 != 0 || !enlisted) return;
		// The light between the two halves leans out to him.
		stream(level, AetherWatch.PILLAR, position().add(0, 1.4, 0), clock / (double) TAKES);
		turnTo(AetherWatch.PILLAR);
	}

	/** Part of the way from one to the other, in an arch: the head of it goes first, all of it follows. */
	static void stream(ServerLevel level, Vec3 from, Vec3 to, double part) {
		for (int i = 0; i < 26; i++) {
			double t = part * (1 - i / 26.0 * 0.7);
			Vec3 at = from.lerp(to, t).add(0, Math.sin(Math.PI * t) * 4, 0);
			level.sendParticles(new DustParticleOptions(RED, 2f), true, true, at.x, at.y, at.z, 1, 0.18, 0.18, 0.18, 0);
		}
	}

	private void turnTo(Vec3 at) {
		float yaw = (float) Math.toDegrees(Math.atan2(getX() - at.x, at.z - getZ()));
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	// ------------------------------------------------------------------------------------------------ what he does

	@Override
	protected void strike(double away) {
		LivingEntity target = getTarget();
		double ground = target == null ? getY() : Footing.at(level(), target.getX(), target.getY(), target.getZ());
		boolean high = target != null && (Double.isNaN(ground) || target.getY() - ground > 3);
		int next = MalekithRules.choose(before, away, high, hasAether(), sinceUpheaval, random.nextDouble());
		if (next == MalekithRules.BLINK && target != null) {
			to = beside(target);
			if (to == null) next = MalekithRules.WAVES;
		}
		start(next);
	}

	private void start(int next) {
		hit.clear();
		if (next == MalekithRules.UPHEAVAL) sinceUpheaval = 0;
		begin(next);
		SoundEvent sign = switch (next) {
			case MalekithRules.CUTS -> SoundEvents.ARMOR_EQUIP_NETHERITE.value();
			case MalekithRules.SINGULARITY, MalekithRules.BLINK -> SoundEvents.ILLUSIONER_CAST_SPELL;
			case MalekithRules.UPHEAVAL -> SoundEvents.WARDEN_SONIC_CHARGE;
			default -> SoundEvents.WARDEN_ATTACK_IMPACT;
		};
		playSound(sign, 1.6f, next == MalekithRules.UPHEAVAL ? 0.6f : 0.8f);
	}

	/** A few steps from them, on the field. */
	private Vec3 beside(LivingEntity target) {
		double angle = random.nextDouble() * Math.PI * 2;
		for (int i = 0; i < 8; i++, angle += Math.PI / 4) {
			Vec3 at = new Vec3(target.getX() + Math.cos(angle) * 4, middle().y, target.getZ() + Math.sin(angle) * 4);
			double ground = Footing.at(level(), at.x, at.y, at.z);
			if (!Double.isNaN(ground) && mayStand(new Vec3(at.x, ground, at.z)) && level().noCollision(this, getDimensions(getPose()).makeBoundingBox(at.x, ground, at.z))) return new Vec3(at.x, ground, at.z);
		}
		return null;
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case MalekithRules.CUTS -> cuts(level, target);
			case MalekithRules.SINGULARITY -> singularity(level, target);
			case MalekithRules.WAVES -> {
				face(target.getEyePosition());
				waves(level, clock - MalekithRules.WAVE_SIGN, 2);
				if (clock > MalekithRules.WAVE_SIGN + MalekithRules.rolling(2)) end();
			}
			case MalekithRules.LANCES -> lances(level, here, target);
			case MalekithRules.BLINK -> blink(level);
			case MalekithRules.UPHEAVAL -> upheaval(level);
			case DAZED -> {
				if (clock > MalekithRules.OPEN) end();
			}
			default -> end();
		}
	}

	private void blow(ServerLevel level, LivingEntity e, float damage, Vec3 way, double push, double lift) {
		if (e.hurtServer(level, damageSources().mobAttack(this), damage)) Combat.knock(e, way, push, lift);
	}

	/** One after the other, each with a step towards where they were a moment before: beside him, or behind, one is safe. */
	private void cuts(ServerLevel level, LivingEntity target) {
		if (clock > MalekithRules.cutting(hasAether())) {
			end();
			return;
		}
		int since = clock - MalekithRules.CUT_SIGN, row = Math.max(0, Mth.ceil(since / (double) MalekithRules.CUT_AGAIN)), left = MalekithRules.CUT_SIGN + row * MalekithRules.CUT_AGAIN - clock;
		if (row >= MalekithRules.cuts(hasAether())) return;
		if (left >= MalekithRules.CUT_SET) {
			aim = target.position();
			turnTo(aim);
			return;
		}
		Vec3 way = aim.subtract(position()).multiply(1, 0, 1);
		if (left > 0) {
			Vec3 step = way.length() < 1.6 ? Vec3.ZERO : way.normalize().scale(Math.min(1.0, (way.length() - 1.4) / left));
			if (!mayStand(position().add(step.scale(2)))) step = Vec3.ZERO;
			setDeltaMovement(step.x, getDeltaMovement().y, step.z);
			return;
		}
		setDeltaMovement(0, getDeltaMovement().y, 0);
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.7f + row * 0.1f);
		Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
		for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(MalekithRules.CUT_REACH, 0.5, MalekithRules.CUT_REACH))) {
			Vec3 off = e.position().subtract(position()).multiply(1, 0, 1);
			if (off.length() > MalekithRules.CUT_REACH || off.length() > 0.8 && off.normalize().dot(look) < Math.cos(Math.toRadians(MalekithRules.CUT_HALF))) continue;
			blow(level, e, MalekithRules.CUT, off, 0.35, 0.15);
		}
	}

	/** Where they are when he raises his hand; there a second later, wherever they went. */
	private void singularity(ServerLevel level, LivingEntity target) {
		if (clock == 1) {
			double ground = Footing.at(level, target.getX(), target.getY(), target.getZ());
			aim = new Vec3(target.getX(), Double.isNaN(ground) || target.getY() - ground > 3 ? target.getY() : ground, target.getZ());
			DarkSphere.pull(level, this, aim.add(0, 1.2, 0));
		}
		face(aim.add(0, 1.2, 0));
		if (clock > MalekithRules.SINGULARITY_SIGN + 14) end();
	}

	/** Rings of red along the ground, one jumps over them. */
	private void waves(ServerLevel level, int since, int count) {
		if (since < 0) {
			if (clock % 4 == 0) circle(level, position(), 1.6);
			return;
		}
		for (int i = 0; i < count; i++) {
			int now = since - i * MalekithRules.WAVE_APART;
			double far = MalekithRules.wave(now);
			if (far < 0) continue;
			if (now == 0) {
				hit.put(i, new HashSet<>());
				playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.1f, 1.3f);
				from[i] = position();
			}
			circle(level, from[i], far);
			for (LivingEntity e : Combat.around(this, net.minecraft.world.phys.AABB.ofSize(from[i], far * 2 + 2, 6, far * 2 + 2))) {
				Vec3 off = e.position().subtract(from[i]);
				double ground = Footing.at(level, e.getX(), e.getY(), e.getZ());
				if (Math.abs(off.horizontalDistance() - far) > MalekithRules.WAVE_THICK || Double.isNaN(ground) || e.getY() - ground > MalekithRules.WAVE_HIGH || !hit.computeIfAbsent(i, k -> new HashSet<>()).add(e.getUUID())) continue;
				blow(level, e, MalekithRules.WAVE, off, 0.6, 0.4);
			}
		}
	}

	private final Vec3[] from = {Vec3.ZERO, Vec3.ZERO, Vec3.ZERO};

	private void circle(ServerLevel level, Vec3 at, double wide) {
		int dots = (int) Math.max(12, wide * 6);
		for (int i = 0; i < dots; i++) {
			double angle = Math.PI * 2 * i / dots;
			level.sendParticles(new DustParticleOptions(RED, 1.4f), true, true, at.x + Math.cos(angle) * wide, at.y + 0.2, at.z + Math.sin(angle) * wide, 1, 0, 0.08, 0, 0);
		}
	}

	/** Out of the ground under each of them, twice: once where they are, once where they went. */
	private void lances(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		face(target.getEyePosition());
		int step = MalekithRules.LANCE_SIGN - 4;
		if (clock % step == 1 && clock / step < 2) for (LivingEntity e : here.isEmpty() ? List.of(target) : here) {
			lance(level, e.getX(), e.getZ());
			double angle = random.nextDouble() * Math.PI * 2;
			for (int i = 0; i < 2; i++) lance(level, e.getX() + Math.cos(angle + i * Math.PI) * 3.6, e.getZ() + Math.sin(angle + i * Math.PI) * 3.6);
		}
		if (clock > step + MalekithRules.LANCE_SIGN + 10) end();
	}

	private void lance(ServerLevel level, double x, double z) {
		double ground = Footing.at(level, x, middle().y, z);
		if (!Double.isNaN(ground)) DarkLance.raise(level, this, new Vec3(x, ground, z), MalekithRules.LANCE_SIGN);
	}

	/** Into dark matter here, out of it there. */
	private void blink(ServerLevel level) {
		if (to == null) {
			end();
			return;
		}
		if (clock == 1) {
			DarkSphere.pass(level, position());
			DarkSphere.pass(level, to);
			turnTo(to);
		}
		if (clock == MalekithRules.BLINK_SIGN) {
			teleportTo(to.x, to.y, to.z);
			playSound(SoundEvents.ENDERMAN_TELEPORT, 1.2f, 0.5f);
			if (getTarget() != null) turnTo(getTarget().position());
		}
		if (clock > MalekithRules.BLINK_SIGN + 8) {
			sinceBlink = 0;
			end();
		}
	}

	/** Never at once: whoever watches sees where he goes. */
	@Override
	protected void leap(ServerLevel level, Vec3 to) {
		this.to = to;
		start(MalekithRules.BLINK);
	}

	/** Everything at once around him, then he has to get his breath back. */
	private void upheaval(ServerLevel level) {
		if (clock == MalekithRules.UPHEAVAL_SIGN - MalekithRules.LANCE_SIGN) for (double[] at : MalekithRules.rings(random.nextDouble() * Math.PI)) {
			Vec3 there = position().add(at[0], 0, at[1]);
			lance(level, there.x, there.z);
		}
		waves(level, clock - MalekithRules.UPHEAVAL_SIGN, 3);
		if (clock <= MalekithRules.UPHEAVAL_SIGN + MalekithRules.rolling(3)) return;
		playSound(SoundEvents.WARDEN_TENDRIL_CLICKS, 2f, 0.5f);
		begin(DAZED);
	}

	// ------------------------------------------------------------------------------------------------ what he takes

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (lift.isOn()) return false;
			if (source.getEntity() instanceof LivingEntity by && by != this && !inArena(by)) return false;
		}
		return super.hurtServer(level, source, amount);
	}

	/** Nothing moves him but himself. */
	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || isRemoved()) return;
		if (isDeadOrDying()) {
			if (isNoAi()) setNoAi(false);
			return;
		}
		lift.tick();
		if (enlisted && tickCount % 20 == 1 && !AetherWatch.has(level, getUUID())) {
			discard();
			return;
		}
		if (isNoAi() || withdraws) return;
		sinceUpheaval++;
		if (action() == AWAKEN && second && !hasAether()) take(level);
		// Pulled, carried or fallen: he belongs on the field.
		if (tickCount % 5 == 0 && hasHome() && !mayStand(position()) && action() != MalekithRules.BLINK) {
			double[] at = MalekithRules.keep(getX() - middle().x, getZ() - middle().z);
			stopRiding();
			setDeltaMovement(Vec3.ZERO);
			leap(level, new Vec3(middle().x + at[0] * 0.9, middle().y, middle().z + at[1] * 0.9));
		}
		if (tickCount % 10 == 0) for (ServerPlayer player : level.players()) if (inArena(player) && Stories.takesPart(player) && !player.isCreative()) {
			fought.add(player.getUUID());
			idle = 0;
		}
		idle++;
		if (tickCount % 20 == 0) heal(MalekithRules.heals(idle, hasAether(), getHealth(), getMaxHealth()));
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!isDeadOrDying() || !(level() instanceof ServerLevel level)) return;
		cloud(level, position(), 60);
		List<ServerPlayer> winners = new ArrayList<>();
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) if (fought.contains(player.getUUID())) winners.add(player);
		setAether(false);
		if (enlisted) AetherWatch.beaten(level, this, winners);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WARDEN_DEATH;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("aether", hasAether());
		output.putBoolean("enlisted", enlisted);
		output.store("fought", UUIDUtil.CODEC.listOf(), List.copyOf(fought));
		lift.save(output);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setAether(input.getBooleanOr("aether", false));
		second = hasAether();
		bar.setColor(second ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.WHITE);
		enlisted = input.getBooleanOr("enlisted", false);
		input.read("fought", UUIDUtil.CODEC.listOf()).ifPresent(fought::addAll);
		lift.read(input);
	}
}
