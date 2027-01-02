package com.mcumod.phases.thanos.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.thanos.ThanosRewards;
import com.mcumod.phases.dormammu.entity.Footing;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Thanos, home again. In his armour first, with his double blade; then bareheaded, with a gauntlet whose stones light up one at a
 * time, each with its power; at last he pulls the moon down, and tries to snap his fingers, which gives him his strength back unless
 * somebody strikes his hand. His stones are lent by another time: he never takes, drops nor leaves one.
 */
public class Thanos extends StoryBoss {

	/** Out of a hole of blue smoke, then a while to look at whoever came. */
	public static final int ARRIVE = 79, ARRIVES = 110;
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(Thanos.class, EntityDataSerializers.INT);
	/** Whether the blade is in his hand. */
	private static final EntityDataAccessor<Boolean> ARMED = SynchedEntityData.defineId(Thanos.class, EntityDataSerializers.BOOLEAN);

	private int arriving, sinceSnap = ThanosRules.SNAP_AGAIN - 160, blows;
	private float hurt;
	private final Set<UUID> fought = new HashSet<>();
	private final Set<UUID> hit = new HashSet<>();

	public Thanos(EntityType<? extends Thanos> type, Level level) {
		super(type, level, BossEvent.BossBarColor.PURPLE, BossEvent.BossBarColor.RED);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, ThanosRules.HEALTH).add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.ATTACK_DAMAGE, ThanosRules.SWEEPS).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, 1);
		builder.define(ARMED, true);
	}

	/** Comes, there. */
	public static Thanos arrive(ServerLevel level, BlockPos home, Vec3 at) {
		Thanos one = new Thanos(ThanosEntities.THANOS, level);
		one.setHomeTo(home, (int) ThanosRules.STANDS);
		one.arriving = ARRIVES;
		one.snapTo(at.x, at.y, at.z, 0, 0);
		level.addFreshEntity(one);
		one.act(ARRIVE);
		return one;
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	public boolean isArmed() {
		return entityData.get(ARMED);
	}

	/** Where he holds it. */
	Vec3 grip() {
		return position().add(0, 1.5, 0);
	}

	void caught() {
		entityData.set(ARMED, true);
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
		return other instanceof SoulDouble;
	}

	@Override
	protected String alerts() {
		return "thanos";
	}

	@Override
	protected int light() {
		return ThanosRules.light(action());
	}

	@Override
	protected double healthFor(int players) {
		return ThanosRules.health(players);
	}

	@Override
	protected int restNow() {
		return ThanosRules.rest(phase());
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return higher > -8 && higher < ThanosRules.ABOVE;
	}

	private Vec3 middle() {
		return hasHome() ? Vec3.atBottomCenterOf(getHomePosition()) : position();
	}

	@Override
	protected boolean inArena(LivingEntity one) {
		Vec3 off = one.position().subtract(middle());
		return off.horizontalDistance() < ThanosRules.ARENA && isLevelWith(off.y);
	}

	@Override
	protected boolean mayStand(Vec3 at) {
		Vec3 off = at.subtract(middle());
		return off.horizontalDistance() <= ThanosRules.STANDS && Math.abs(off.y) < 4;
	}

	// ------------------------------------------------------------------------------------------------ his three ways

	@Override
	protected boolean turns() {
		return ThanosRules.phase(getHealth(), getMaxHealth(), phase()) > phase();
	}

	@Override
	protected int stage() {
		return phase();
	}

	@Override
	protected int warnsAfter() {
		return 30;
	}

	@Override
	protected int forgets() {
		return ThanosRules.DESERTED;
	}

	@Override
	protected void change(ServerLevel level) {
		entityData.set(PHASE, ThanosRules.phase(getHealth(), getMaxHealth(), phase()));
	}

	@Override
	protected boolean absent(ServerLevel level) {
		if (arriving <= 0) return false;
		arriving--;
		if (arriving > ARRIVES - 50 && arriving % 2 == 0) level.sendParticles(new DustParticleOptions(light(), 2.2f), true, true, getX(), getY() + 1.6, getZ() - 0.9, 8, 1.1, 1.2, 0.15, 0);
		if (arriving == ARRIVES - 2) playSound(SoundEvents.PORTAL_TRAVEL, 0.7f, 1.4f);
		if (arriving == 0) end();
		return true;
	}

	@Override
	protected void strike(double away) {
		LivingEntity target = getTarget();
		double ground = target == null ? getY() : Footing.at(level(), target.getX(), target.getY(), target.getZ());
		boolean high = target != null && (Double.isNaN(ground) || target.getY() - ground > 3);
		int next = ThanosRules.mayBegin(phase(), sinceSnap) ? ThanosRules.SNAP : ThanosRules.choose(before, away, high, phase(), random.nextDouble());
		if (next == ThanosRules.SNAP) {
			sinceSnap = 0;
			blows = 0;
			hurt = 0;
		}
		hit.clear();
		begin(next);
		playSound(sign(next), 1.6f, next == ThanosRules.SNAP ? 0.5f : 0.7f);
	}

	private static SoundEvent sign(int attack) {
		return switch (attack) {
			case ThanosRules.SWEEP, ThanosRules.WHIRL -> SoundEvents.ARMOR_EQUIP_NETHERITE.value();
			case ThanosRules.HURL -> SoundEvents.TRIDENT_RIPTIDE_1.value();
			case ThanosRules.MOON -> SoundEvents.WARDEN_SONIC_CHARGE;
			case ThanosRules.SNAP -> SoundEvents.BEACON_ACTIVATE;
			default -> SoundEvents.BEACON_POWER_SELECT;
		};
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		shine(level);
		switch (action()) {
			case ThanosRules.SWEEP -> sweep(level, target);
			case ThanosRules.WHIRL -> whirl(level, target);
			case ThanosRules.HURL -> hurl(level, target);
			case ThanosRules.POWER -> power(level, target);
			case ThanosRules.SPACE -> space(level, target);
			case ThanosRules.REALITY -> reality(level, here, target);
			case ThanosRules.SOUL -> soul(level, target);
			case ThanosRules.MOON -> fall(level, here, target);
			case ThanosRules.SNAP -> snap(level, here);
			case DAZED -> {
				if (clock > 60) end();
			}
			default -> end();
		}
	}

	/** The hand that wears the stones, held up, in the colour of the one that wakes. */
	private void shine(ServerLevel level) {
		if (clock % 2 != 0 || action() < ThanosRules.POWER || action() > ThanosRules.SNAP || clock > ThanosRules.sign(action())) return;
		Vec3 look = Vec3.directionFromRotation(0, yBodyRot), at = position().add(look.scale(0.9)).add(look.z * 0.7, 2.6, -look.x * 0.7);
		level.sendParticles(new DustParticleOptions(light(), 1.2f), true, true, at.x, at.y, at.z, 3, 0.22, 0.22, 0.22, 0);
	}

	private void circle(ServerLevel level, Vec3 at, double wide, int colour) {
		int dots = (int) Math.max(12, wide * 7);
		for (int i = 0; i < dots; i++) {
			double angle = Math.PI * 2 * i / dots;
			level.sendParticles(new DustParticleOptions(colour, 1.1f), true, true, at.x + Math.cos(angle) * wide, at.y + 0.15, at.z + Math.sin(angle) * wide, 1, 0, 0, 0, 0);
		}
	}

	private void blow(ServerLevel level, LivingEntity e, float damage, Vec3 way, double push, double lift) {
		if (e.hurtServer(level, damageSources().mobAttack(this), damage)) Combat.knock(e, way, push, lift);
	}

	/** Wide, in front of him: behind him one is safe. */
	private void sweep(ServerLevel level, LivingEntity target) {
		if (clock < ThanosRules.SWEEP_SIGN - 6) face(target.getEyePosition());
		if (clock == ThanosRules.SWEEP_SIGN) {
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6f, 0.5f);
			Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
			for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(ThanosRules.SWEEP_REACH, 0.6, ThanosRules.SWEEP_REACH))) {
				Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
				if (to.length() > ThanosRules.SWEEP_REACH || to.length() > 0.8 && to.normalize().dot(look) < Math.cos(Math.toRadians(ThanosRules.SWEEP_HALF))) continue;
				blow(level, e, ThanosRules.SWEEPS, to, 0.9, 0.25);
			}
		}
		if (clock > ThanosRules.SWEEP_SIGN + 14) end();
	}

	private void whirl(ServerLevel level, LivingEntity target) {
		int since = clock - ThanosRules.WHIRL_SIGN;
		if (since < 0) {
			face(target.getEyePosition());
			if (clock % 4 == 0) circle(level, position(), ThanosRules.WHIRL_REACH, light());
			return;
		}
		if (since > 44) {
			getNavigation().stop();
			end();
			return;
		}
		if (since % 5 == 0) getNavigation().moveTo(target, 1.15);
		if (since % 11 != 0) return;
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3f, 0.7f);
		for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(ThanosRules.WHIRL_REACH, 0.4, ThanosRules.WHIRL_REACH))) {
			Vec3 to = e.position().subtract(position());
			if (to.horizontalDistance() <= ThanosRules.WHIRL_REACH) blow(level, e, ThanosRules.WHIRLS, to, 0.6, 0.2);
		}
	}

	/** Reaches whoever flies as well as the others. */
	private void hurl(ServerLevel level, LivingEntity target) {
		if (clock <= ThanosRules.HURL_SIGN - 7) aim = target.getBoundingBox().getCenter();
		face(aim);
		if (clock < ThanosRules.HURL_SIGN) return;
		if (clock == ThanosRules.HURL_SIGN) {
			Vec3 from = grip(), way = aim.subtract(from);
			entityData.set(ARMED, false);
			HurledBlade.hurl(level, this, from, from.add(way.normalize().scale(Math.min(40, way.length() + 6))));
			playSound(SoundEvents.TRIDENT_THROW.value(), 1.6f, 0.5f);
		} else if (isArmed() || clock > 130) {
			caught();
			end();
		}
	}

	/** A ring of light runs out along the ground: one jumps over it. */
	private void power(ServerLevel level, LivingEntity target) {
		face(target.getEyePosition());
		int since = clock - ThanosRules.POWER_SIGN;
		if (since < 0) {
			if (clock % 4 == 0) circle(level, position(), 1.6, light());
			return;
		}
		double far = 1.5 + since * 0.75;
		if (far > 19) {
			end();
			return;
		}
		if (since == 0) playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 1.2f);
		circle(level, position(), far, light());
		for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(far + 1, 3, far + 1))) {
			Vec3 to = e.position().subtract(position());
			double ground = Footing.at(level, e.getX(), e.getY(), e.getZ());
			if (Math.abs(to.horizontalDistance() - far) > 0.8 || Double.isNaN(ground) || e.getY() - ground > 0.7 || !hit.add(e.getUUID())) continue;
			blow(level, e, ThanosRules.WAVE, to, 0.7, 0.45);
		}
	}

	/** Gone, then there, where a circle has said. */
	private void space(ServerLevel level, LivingEntity target) {
		if (clock == 1) {
			double[] at = ThanosRules.keep(target.getX() - middle().x, target.getZ() - middle().z);
			aim = new Vec3(middle().x + at[0], middle().y, middle().z + at[1]);
		}
		if (clock % 4 == 0 && clock < ThanosRules.SPACE_SIGN) circle(level, aim, 3.4, light());
		if (clock == ThanosRules.SPACE_SIGN) {
			leap(level, aim);
			playSound(SoundEvents.MACE_SMASH_GROUND, 1.5f, 0.6f);
			for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(3.4, 1, 3.4))) {
				Vec3 to = e.position().subtract(position());
				if (to.horizontalDistance() <= 3.4) blow(level, e, ThanosRules.STEP, to, 0.8, 0.4);
			}
		}
		if (clock > ThanosRules.SPACE_SIGN + 14) end();
	}

	/** The ground under everybody turns into something else and bursts, one time after the other along their way. No block changes. */
	private void reality(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		face(target.getEyePosition());
		int step = clock % ThanosRules.REALITY_SIGN, round = clock / ThanosRules.REALITY_SIGN;
		if (step == 1 && round < 3) {
			marks.clear();
			for (LivingEntity e : here.isEmpty() ? List.of(target) : here) {
				double ground = Footing.at(level, e.getX(), e.getY(), e.getZ());
				marks.add(new Vec3(e.getX(), Double.isNaN(ground) ? middle().y : ground, e.getZ()));
			}
		}
		if (step % 4 == 2 && round < 3) for (Vec3 at : marks) circle(level, at, 1.7, light());
		if (step == 0 && round > 0) for (Vec3 at : marks) {
			level.sendParticles(new DustParticleOptions(light(), 2f), true, true, at.x, at.y + 3, at.z, 70, 0.6, 2.2, 0.6, 0);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, INSTEAD[random.nextInt(INSTEAD.length)].defaultBlockState()), true, true, at.x, at.y + 1.2, at.z, 90, 0.8, 1.2, 0.8, 0.1);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_BREAK, getSoundSource(), 1.6f, 0.5f);
			for (LivingEntity e : Combat.around(this, new net.minecraft.world.phys.AABB(at, at).inflate(1.7, 0, 1.7).expandTowards(0, 7, 0))) blow(level, e, ThanosRules.COLUMN, Vec3.ZERO, 0, 0.5);
		}
		if (clock > ThanosRules.REALITY_SIGN * 3) end();
	}

	/** What the dust of Titan becomes for a moment. */
	private static final Block[] INSTEAD = {Blocks.PINK_PETALS, Blocks.SLIME_BLOCK, Blocks.GLASS, Blocks.GOLD_BLOCK, Blocks.HONEY_BLOCK};
	private final List<Vec3> marks = new ArrayList<>();

	private void soul(ServerLevel level, LivingEntity target) {
		face(target.getEyePosition());
		if (clock == ThanosRules.SOUL_SIGN) for (int i = 0; i < 3; i++) {
			double angle = Math.toRadians(yBodyRot) + (i - 1) * 1.6;
			Vec3 at = position().add(Math.cos(angle) * 2.6, 0, Math.sin(angle) * 2.6);
			SoulDouble.cast(level, this, at, target);
		}
		if (clock > ThanosRules.SOUL_SIGN + 12) end();
	}

	/** One circle under each of them, others where chance puts them on the dial. */
	private void fall(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		face(target.getEyePosition());
		if (clock == 6) {
			int left = ThanosRules.rocks(here.size());
			for (LivingEntity e : here.isEmpty() ? List.of(target) : here) {
				rock(level, e.getX(), e.getZ(), 0);
				left--;
			}
			for (int i = 0; i < left; i++) {
				double angle = random.nextDouble() * Math.PI * 2, far = Math.sqrt(random.nextDouble()) * ThanosRules.STANDS;
				rock(level, middle().x + Math.cos(angle) * far, middle().z + Math.sin(angle) * far, random.nextInt(24));
			}
		}
		if (clock > ThanosRules.MOON_SIGN + 34) end();
	}

	private void rock(ServerLevel level, double x, double z, int later) {
		double ground = Footing.at(level, x, middle().y, z);
		if (!Double.isNaN(ground)) FallingMoon.call(level, this, new Vec3(x, ground, z), ThanosRules.MOON_SIGN + later, 0.8f + random.nextFloat() * 0.4f);
	}

	private void snap(ServerLevel level, List<ServerPlayer> here) {
		if (ThanosRules.isBroken(blows, hurt)) {
			playSound(SoundEvents.SHIELD_BREAK.value(), 1.6f, 0.6f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 3, getZ(), 40, 0.4, 0.4, 0.4, 0.4);
			begin(DAZED);
			return;
		}
		if (clock % 20 == 0) playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 2f, 0.5f + clock / 160f);
		if (clock % 5 == 0) circle(level, position(), 2 + 18 * (1 - clock / (double) ThanosRules.SNAP_LASTS), light());
		if (clock < ThanosRules.SNAP_LASTS) return;
		heal((float) (getMaxHealth() * ThanosRules.HEALS));
		com.mcumod.phases.multiverse.Rifts.snapped(level.getServer());
		playSound(SoundEvents.WARDEN_SONIC_BOOM, 2f, 0.5f);
		for (ServerPlayer player : here) {
			// Down, never out.
			float most = Math.min(ThanosRules.CLOSES, player.getHealth() - 1);
			if (most > 0) player.hurtServer(level, damageSources().mobAttack(this), most);
			Combat.knock(player, player.position().subtract(position()), 0.9, 0.3);
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 4, false, false));
		}
		end();
	}

	// ------------------------------------------------------------------------------------------------ what he takes

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean wild = source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
		if (!wild && arriving > 0) return false;
		if (!wild && source.getEntity() instanceof LivingEntity by && by != this && !inArena(by)) return false;
		boolean done = super.hurtServer(level, source, amount);
		if (done && action() == ThanosRules.SNAP && source.getEntity() instanceof Player) {
			blows++;
			hurt += amount;
		}
		return done;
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
		if (!(level() instanceof ServerLevel level) || isRemoved() || isDeadOrDying()) return;
		sinceSnap++;
		// Pulled, carried or fallen: he belongs on the square.
		if (tickCount % 5 == 0 && hasHome() && !mayStand(position())) {
			double[] at = ThanosRules.keep(getX() - middle().x, getZ() - middle().z);
			stopRiding();
			setDeltaMovement(Vec3.ZERO);
			leap(level, new Vec3(middle().x + at[0] * 0.9, middle().y, middle().z + at[1] * 0.9));
		}
		if (!isArmed() && action() != ThanosRules.HURL) caught();
		if (tickCount % 10 == 0) for (ServerPlayer player : level.players()) if (inArena(player) && Stories.takesPart(player) && !player.isCreative()) fought.add(player.getUUID());
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!isDeadOrDying() || !(level() instanceof ServerLevel level)) return;
		cloud(level, position(), 60);
		for (SoulDouble one : level.getEntitiesOfClass(SoulDouble.class, getBoundingBox().inflate(64), s -> true)) one.discard();
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) if (fought.contains(player.getUUID())) ThanosRewards.give(player);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.DEEPSLATE_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WITHER_DEATH;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("phase", phase());
		output.putInt("arriving", arriving);
		output.store("fought", UUIDUtil.CODEC.listOf(), List.copyOf(fought));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		entityData.set(PHASE, Math.clamp(input.getIntOr("phase", 1), 1, 3));
		second = phase() > 1;
		arriving = input.getIntOr("arriving", 0);
		if (arriving > 0) act(ARRIVE);
		input.read("fought", UUIDUtil.CODEC.listOf()).ifPresent(fought::addAll);
	}
}
