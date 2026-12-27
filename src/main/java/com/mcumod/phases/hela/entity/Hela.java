package com.mcumod.phases.hela.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.phases.hela.HelaRewards;
import com.mcumod.phases.hela.InnerStorm;
import com.mcumod.phases.hela.KeptWeapons;
import com.mcumod.phases.hela.Ragnaroks;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.asgard.AsgardPlan;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Hela, in the throne room. Blades out of the ground under everybody, others in a fan from her hand, her sword when one comes close;
 * and what is thrown at her face she catches, keeps for a few seconds, and has to give back. Half way her antlers come out of her
 * hair, and her blades stand in walls with one way through each.
 */
public class Hela extends StoryBoss {

	public static final int SPIKES = 50, FAN = 51, SLASH = 52, WALLS = 53;
	private static final int BETWEEN = 15, STEPS = 9;
	private static final float SLAYS = 500;
	private static final EntityDataAccessor<Boolean> CROWNED = SynchedEntityData.defineId(Hela.class, EntityDataSerializers.BOOLEAN);
	/** The picture of what she caught, never the thing. */
	private static final EntityDataAccessor<ItemStack> CAUGHT = SynchedEntityData.defineId(Hela.class, EntityDataSerializers.ITEM_STACK);

	private boolean enlisted;
	private UUID robbed;
	private int holding, sinceCatch = HelaRules.CATCHES_AGAIN, walls;
	private final Set<UUID> fought = new HashSet<>();

	public Hela(EntityType<? extends Hela> type, Level level) {
		super(type, level, BossEvent.BossBarColor.GREEN, BossEvent.BossBarColor.GREEN);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, HelaRules.HEALTH).add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, HelaRules.SWORD).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.95).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(CROWNED, false);
		builder.define(CAUGHT, ItemStack.EMPTY);
	}

	/** Whether her antlers are out. */
	public boolean isCrowned() {
		return entityData.get(CROWNED);
	}

	/** What her left hand shows. */
	public ItemStack caught() {
		return entityData.get(CAUGHT);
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
		return "hela";
	}

	@Override
	protected int light() {
		return HelaBlade.GREEN;
	}

	@Override
	protected double healthFor(int players) {
		return HelaRules.health(HelaRules.HEALTH, players);
	}

	@Override
	protected int restNow() {
		return HelaRules.rest(second);
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < 14;
	}

	/** The hall of the palace is hers, from wall to wall, and nothing else. */
	private boolean holdsHall() {
		return enlisted && Asgard.isAsgard(level());
	}

	@Override
	protected boolean inArena(LivingEntity one) {
		return holdsHall() ? Ragnaroks.isInHall(one) : super.inArena(one);
	}

	/** Between the columns, and not up on the throne. */
	@Override
	protected boolean mayStand(Vec3 at) {
		return !holdsHall() || Math.abs(at.x) < 11.5 && at.z < AsgardPlan.HALL_FRONT - 3 && at.z > AsgardPlan.HALL_BACK + 8 && Math.abs(at.y - AsgardPlan.GROUND) < 2.5;
	}

	// ------------------------------------------------------------------------------------------------ the fight

	@Override
	protected void strike(double away) {
		int next = HelaRules.choose(before, away, second, walls > 0, random.nextDouble());
		begin(next);
		playSound(sign(next), 1.3f, next == FAN ? 1.3f : next == WALLS ? 0.5f : 0.8f);
	}

	private static SoundEvent sign(int attack) {
		return switch (attack) {
			case SPIKES -> SoundEvents.EVOKER_PREPARE_ATTACK;
			case FAN -> SoundEvents.TRIDENT_RIPTIDE_1.value();
			case WALLS -> SoundEvents.WARDEN_SONIC_CHARGE;
			case SLASH -> SoundEvents.ARMOR_EQUIP_CHAIN.value();
			default -> SoundEvents.TRIDENT_RIPTIDE_2.value();
		};
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case SPIKES -> spikes(level, here, target);
			case FAN -> fan(level, target);
			case SLASH -> slash(level, target);
			case WIND_UP, LUNGE -> rush(level, target, HelaRules.SWORD_SIGN, HelaRules.SWORD);
			case WALLS -> walls(level, target);
			default -> end();
		}
	}

	/** Under everybody at once, and around them. Once her antlers are out, a second time where they went. */
	private void spikes(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		face(target.getEyePosition());
		if (clock == 1 || second && clock == 1 + BETWEEN) {
			if (here.isEmpty() || !(target instanceof Player)) spikes(level, target);
			here.forEach(p -> spikes(level, p));
		}
		if (clock >= HelaRules.SPIKE_SIGN + (second ? BETWEEN : 0) + 6) end();
	}

	private void spikes(ServerLevel level, LivingEntity under) {
		spike(level, under.getX(), under.getY(), under.getZ(), 1.25f);
		double turn = random.nextDouble() * Math.PI * 2;
		int around = second ? 4 : 3;
		for (int i = 0; i < around; i++) {
			double angle = turn + i * Math.PI * 2 / around, far = 2.6 + random.nextDouble();
			spike(level, under.getX() + Math.cos(angle) * far, under.getY(), under.getZ() + Math.sin(angle) * far, 0.9f);
		}
	}

	private void spike(ServerLevel level, double x, double y, double z, float size) {
		Vec3 at = HelaBlade.floor(level, x, y, z);
		if (at != null) HelaBlade.raise(level, this, at, HelaRules.SPIKE_SIGN, HelaRules.SPIKE_LASTS, size, HelaRules.SPIKE, null);
	}

	/** The way each will go is drawn in the air; for the last moments it no longer follows. */
	private void fan(ServerLevel level, LivingEntity target) {
		if (clock <= HelaRules.FAN_SIGN - HelaRules.FAN_SET) aim = target.getBoundingBox().getCenter();
		face(aim);
		Vec3 from = position().add(0, 1.35, 0), way = aim.subtract(from).normalize();
		double[] turns = HelaRules.fan(HelaRules.blades(second), HelaRules.FAN);
		if (clock < HelaRules.FAN_SIGN) {
			if (clock % 4 == 0) for (double turn : turns) {
				Vec3 one = way.yRot((float) Math.toRadians(turn));
				for (int i = 2; i <= STEPS; i++) {
					Vec3 at = from.add(one.scale(i * 1.3));
					level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, clock > HelaRules.FAN_SIGN - HelaRules.FAN_SET ? 1f : 0.6f), true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
				}
			}
			return;
		}
		if (clock == HelaRules.FAN_SIGN) {
			for (double turn : turns) {
				Vec3 one = way.yRot((float) Math.toRadians(turn));
				FlyingBlade.cast(level, this, from.add(one.scale(0.8)), one, 1.15, HelaRules.THROWN);
			}
			playSound(SoundEvents.TRIDENT_THROW.value(), 1.3f, 0.7f);
		}
		if (clock > HelaRules.FAN_SIGN + 8) end();
	}

	/** The guards of the palace fall first, each to blades of their own that harm nobody else: from there on it is between her and the others. */
	private void sweep(ServerLevel level) {
		for (Asgardian guard : level.getEntities(Phase3Entities.ASGARDIAN, a -> a.isAlive() && a.role() == Asgardian.Role.GUARD && Ragnaroks.isInHall(a))) {
			Vec3 at = HelaBlade.floor(level, guard.getX(), guard.getY(), guard.getZ());
			if (at != null) HelaBlade.raise(level, this, at, 3, 40, 1.2f, SLAYS, null).forGuards();
		}
	}

	/** All around her: a step back is enough. */
	private void slash(ServerLevel level, LivingEntity target) {
		if (clock < HelaRules.SLASH_SIGN - 5) face(target.getEyePosition());
		if (clock < HelaRules.SLASH_SIGN && clock % 3 == 0) for (int i = 0; i < 20; i++) {
			double angle = Math.PI * i / 10;
			level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, 0.9f), true, true, getX() + Math.cos(angle) * HelaRules.SLASHES, getY() + 0.15, getZ() + Math.sin(angle) * HelaRules.SLASHES, 1, 0, 0, 0, 0);
		}
		if (clock == HelaRules.SLASH_SIGN) {
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.6f);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX(), getY() + 1.1, getZ(), 8, 1.6, 0.1, 1.6, 0);
			for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(HelaRules.SLASHES, 0.5, HelaRules.SLASHES))) {
				if (e.position().subtract(position()).horizontalDistance() > HelaRules.SLASHES) continue;
				if (e.hurtServer(level, damageSources().mobAttack(this), HelaRules.SLASH)) Combat.knock(e, e.position().subtract(position()), 0.7, 0.25);
			}
		}
		if (clock > HelaRules.SLASH_SIGN + 10) end();
	}

	/** Three rows of them between her and the others, from wall to wall: one way through each, never in front of the last. */
	private void walls(ServerLevel level, LivingEntity target) {
		// Back in front of the throne first, or there would be no room for them.
		if (clock == 1 && holdsHall() && getZ() > AsgardPlan.HALL_BACK + 17) leap(level, new Vec3(0.5, AsgardPlan.GROUND, AsgardPlan.HALL_BACK + 13));
		face(target.getEyePosition());
		if (clock == 6) {
			boolean hall = holdsHall();
			Vec3 to = target.position().subtract(position());
			boolean along = hall || Math.abs(to.z) >= Math.abs(to.x);
			double sign = Math.signum(along ? to.z : to.x);
			if (sign == 0) sign = 1;
			Vec3 way = along ? new Vec3(0, 0, sign) : new Vec3(sign, 0, 0);
			double middle = hall ? 0.5 : along ? getX() : getZ();
			double[] gaps = HelaRules.gaps((along ? target.getX() : target.getZ()) - middle, random.nextDouble(), random.nextDouble());
			for (int row = 0; row < gaps.length; row++) {
				Vec3 at = position().add(way.scale(4 + row * 4.5));
				for (double side : HelaRules.wall(gaps[row])) {
					Vec3 floor = along ? HelaBlade.floor(level, middle + side, getY(), at.z) : HelaBlade.floor(level, at.x, getY(), middle + side);
					if (floor == null || hall && (floor.z > AsgardPlan.HALL_FRONT || floor.z < AsgardPlan.HALL_BACK + 4)) continue;
					HelaBlade.raise(level, this, floor, HelaRules.WALL_SIGN, HelaRules.WALL_LASTS, 1.05f, HelaRules.WALL, way);
				}
			}
			walls = HelaRules.WALL_SIGN + HelaRules.WALL_LASTS + 60;
		}
		if (clock % 6 == 0) cloud(level, position(), 8);
		if (clock >= HelaRules.WALL_SIGN + 6) end();
	}

	/** Her antlers first. */
	@Override
	protected int warnsAfter() {
		return 36;
	}

	@Override
	protected void change(ServerLevel level) {
		letGo();
		entityData.set(CROWNED, true);
	}

	// ------------------------------------------------------------------------------------------------ what she catches

	/** Whether something of theirs is in her hand. */
	public boolean keepsFrom(ServerPlayer player) {
		return holding > 0 && player.getUUID().equals(robbed);
	}

	private void letGo() {
		holding = 0;
		robbed = null;
		if (!caught().isEmpty()) entityData.set(CAUGHT, ItemStack.EMPTY);
	}

	/** Thrown at her face, one at a time, and not too often: from behind, or right after another, it goes through. */
	private boolean catches(ServerLevel level, ReturningWeapon weapon) {
		if (holding > 0 || sinceCatch < HelaRules.CATCHES_AGAIN || weapon.isReturning() || action() == LUNGE) return false;
		Vec3 from = weapon.getOwner() == null ? weapon.position() : weapon.getOwner().position();
		Vec3 way = from.subtract(position()).multiply(1, 0, 1).normalize();
		if (way.dot(Vec3.directionFromRotation(0, yHeadRot)) < 0.2) return false;
		ItemStack picture = weapon.getItem().copy();
		UUID owner = weapon.getOwner() == null ? null : weapon.getOwner().getUUID();
		robbed = owner;
		holding = HelaRules.HOLDS;
		if (!KeptWeapons.take(this, weapon)) {
			letGo();
			return false;
		}
		sinceCatch = 0;
		entityData.set(CAUGHT, picture);
		level.sendParticles(ParticleTypes.CRIT, weapon.getX(), weapon.getY(), weapon.getZ(), 16, 0.2, 0.2, 0.2, 0.3);
		playSound(SoundEvents.MACE_SMASH_GROUND, 1.3f, 0.6f);
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getDirectEntity() instanceof ReturningWeapon weapon && isAlive() && action() != AWAKEN && catches(level, weapon)) return false;
		// From outside the hall, where she cannot answer, nothing reaches her.
		if (holdsHall() && source.getEntity() instanceof Player player && !Ragnaroks.isInHall(player)) return false;
		// The guards of Asgard stand by those who fight her, and do not do it for them.
		return super.hurtServer(level, source, source.getEntity() instanceof Asgardian ? amount * 0.1f : amount);
	}

	// ------------------------------------------------------------------------------------------------ the rest of her

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || isRemoved()) return;
		if (walls > 0) walls--;
		if (holding > 0 && --holding == 0) letGo();
		else if (holding == 0) sinceCatch++;
		if (tickCount % 80 == 36 && holdsHall() && !isDeadOrDying()) sweep(level);
		if (tickCount % 10 == 0) for (ServerPlayer player : level.players()) {
			if (!inArena(player) || !Stories.takesPart(player) || player.isCreative()) continue;
			fought.add(player.getUUID());
			if (action() != AWAKEN && (second || keepsFrom(player))) InnerStorm.near(this, player);
		}
		if (enlisted && tickCount % 20 == 1 && !isDeadOrDying() && !Ragnaroks.isEnlisted(level, getUUID())) discard();
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!isDeadOrDying() || !(level() instanceof ServerLevel level)) return;
		letGo();
		cloud(level, position(), 60);
		for (HelaBlade blade : level.getEntitiesOfClass(HelaBlade.class, getBoundingBox().inflate(40, 10, 40), b -> b.isOf(this))) blade.discard();
		// Whoever fought her, not only who struck last: those who fell on the way and came back too.
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) if (fought.contains(player.getUUID())) HelaRewards.give(player);
		if (enlisted) Ragnaroks.beaten(level, getUUID());
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_ATTACK_CRIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WITHER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.8f;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.putBoolean("crowned", isCrowned());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		entityData.set(CROWNED, input.getBooleanOr("crowned", false));
		if (isCrowned()) second = true;
	}
}
