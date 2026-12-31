package com.mcumod.phases.phase3.morag;

import static com.mcumod.phases.phase3.morag.KorathRules.CHASE;
import static com.mcumod.phases.phase3.morag.KorathRules.CROUCH;
import static com.mcumod.phases.phase3.morag.KorathRules.DRAW;
import static com.mcumod.phases.phase3.morag.KorathRules.LEAP;
import static com.mcumod.phases.phase3.morag.KorathRules.OPEN;
import static com.mcumod.phases.phase3.morag.KorathRules.SLASH;
import static com.mcumod.phases.phase3.morag.KorathRules.SLING;

import com.mcumod.McuMod;
import com.mcumod.core.McuSounds;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.energy.EnergyShield;
import com.mcumod.core.energy.EnergyShields;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase3.entity.Barrel;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The hunter who came to Morag for the Orb. From afar he fires heavy bursts, the light on his barrel says when; then the rifle goes to his back and he
 * comes with two blades: three cuts, and a leap that leaves him on one knee. Half beaten, what is let into his skull lights up: he is faster, and for a few
 * seconds at a time something guards his back. When he comes and when he goes is up to the {@link KorathHunt}.
 */
public class Korath extends StoryBoss {

	private static final int LIGHT = 0x9BE8FF;
	private static final double SPEED = 0.3, FASTER = 0.345;
	private static final Barrel BARREL = new Barrel(15.4f, 3.45f, 1.03f);
	private static final EnergyShield.Kind GUARD = EnergyShield.Kind.back(KorathRules.SHIELD_HALF, 1.15f, 0x57C6F2, new EnergyReserve.Rules(KorathRules.SHIELD, 0.5f, 60, 0.6f));
	private static final EntityDataAccessor<Boolean> BLADES = SynchedEntityData.defineId(Korath.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(Korath.class, EntityDataSerializers.BOOLEAN);

	private final Set<UUID> fought = new HashSet<>();
	private boolean enlisted, waiting, helped;
	private int bursts, leaps, lit = -1;
	/** Of his leap: from where, to where, and how high. */
	private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
	private double arc;

	public Korath(EntityType<? extends Korath> type, Level level) {
		super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarColor.RED);
		Sakaaran.wades(this);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, KorathRules.HEALTH).add(Attributes.ARMOR, 7).add(Attributes.MOVEMENT_SPEED, SPEED).add(Attributes.ATTACK_DAMAGE, KorathRules.LAST_CUT)
				.add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.85).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BLADES, false);
		builder.define(LIT, false);
	}

	/** A blade in each hand and the rifle on his back, or the rifle in both and the blades at his hips. */
	public void draw(boolean blades) {
		entityData.set(BLADES, blades);
	}

	public boolean hasBlades() {
		return entityData.get(BLADES);
	}

	/** Whether what is let into his skull shines. */
	public boolean isLit() {
		return entityData.get(LIT);
	}

	// ------------------------------------------------------------------------------------------------ who he is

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
		if (other instanceof Korath || other instanceof Sakaaran) return MindControl.masterOf((LivingEntity) other) == null;
		return !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	@Override
	protected String alerts() {
		return "korath";
	}

	@Override
	protected int light() {
		return LIGHT;
	}

	@Override
	protected double healthFor(int players) {
		return KorathRules.health(players);
	}

	@Override
	protected int restNow() {
		return KorathRules.rest(second);
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < OPEN_AIR;
	}

	/** His grounds are the temple and the way to the ships: not further. */
	@Override
	protected boolean inArena(LivingEntity one) {
		return enlisted ? KorathRules.isInGrounds(one.getX(), one.getY(), one.getZ()) : super.inArena(one);
	}

	/** Nor does anything reach him from beyond them. */
	@Override
	protected boolean answers(Entity one) {
		return super.answers(one) && (!enlisted || KorathRules.isInGrounds(one.getX(), one.getY(), one.getZ()));
	}

	@Override
	protected int forgets() {
		return enlisted ? Integer.MAX_VALUE : super.forgets();
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	/** He does not float: {@link Sakaaran#wades}. */
	@Override
	protected void registerGoals() {
	}

	// ------------------------------------------------------------------------------------------------ of the hunt

	/** Of the hunt that goes on, and gone with it. He walks where it tells him until {@link #unleash}. */
	void enlist() {
		enlisted = true;
		march();
	}

	/** Goes where he is told, and fights nobody. */
	void march() {
		if (waiting) return;
		waiting = true;
		bar.setVisible(false);
		if (action() != NONE) end();
	}

	void unleash() {
		waiting = false;
		bar.setVisible(true);
		rest = 24;
		getNavigation().stop();
	}

	boolean isWaiting() {
		return waiting;
	}

	/** In one leap, for all to see, harming nobody: from where he cannot walk. */
	void vault(Vec3 at) {
		if (KorathRules.isWhole(action())) return;
		helped = true;
		to = at;
		takesOff();
	}

	@Override
	protected boolean waits(ServerLevel level) {
		if (!waiting) return false;
		setTarget(null);
		if (action() == LEAP) {
			clock++;
			fly(level);
		}
		return true;
	}

	// ------------------------------------------------------------------------------------------------ the fight

	/** Not in the middle of a gesture. */
	@Override
	protected boolean turns() {
		return super.turns() && !KorathRules.isWhole(action());
	}

	@Override
	protected void change(ServerLevel level) {
		light(true);
		if (!enlisted) return;
		KorathHunt.calls(level);
		for (ServerPlayer player : level.players()) if (KorathHunt.isFoe(player)) Stories.hear(player, getDisplayName(), "story.mcu.korath.half");
	}

	private void light(boolean on) {
		entityData.set(LIT, on);
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(on ? FASTER : SPEED);
	}

	/** Seen, he keeps his distance with the rifle; if not, he goes and looks for them, as far as his grounds go. */
	@Override
	protected void follow(ServerLevel level, LivingEntity target, boolean seen) {
		double away = distanceTo(target);
		if (!seen || away > 18) {
			if (tickCount % 8 == 0) approach(level, target, away > 18 ? 1.4 : 1.15);
			return;
		}
		getNavigation().stop();
		getMoveControl().strafe(away < 6 ? -0.6f : 0f, (tickCount / 50 & 1) == 0 ? 0.45f : -0.45f);
	}

	private void approach(ServerLevel level, LivingEntity target, double speed) {
		if (enlisted && (distanceTo(target) > 12 || !getSensing().hasLineOfSight(target))) KorathHunt.walk(level, this, target.position(), speed);
		else getNavigation().moveTo(target, speed);
	}

	@Override
	protected void strike(double away) {
		LivingEntity target = getTarget();
		if (target == null) return;
		Vec3 down = lands(target);
		int next = KorathRules.next(hasBlades(), before, away, target.getY() - getY(), down != null, bursts, leaps, second);
		if (next == CROUCH) {
			to = down;
			helped = false;
		}
		if (next == DRAW || next == SLING) {
			draw(next == DRAW);
			bursts = leaps = 0;
			playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1f, 0.8f);
		} else if (next == AIM) playSound(McuSounds.KORATH_CHARGE, 1.4f, second ? 1.2f : 1f);
		else if (next == CROUCH) playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.5f);
		begin(next);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case AIM -> burst(level, target);
			case DRAW, SLING -> {
				turnTo(target.position());
				if (clock == KorathRules.GESTURE * 2 / 3) playSound(hasBlades() ? SoundEvents.TRIDENT_RETURN : SoundEvents.CROSSBOW_LOADING_END.value(), 0.8f, 1.3f);
				if (clock >= KorathRules.GESTURE) then(3);
			}
			case CHASE -> chase(level, target);
			case SLASH -> cut(level, target);
			case CROUCH -> crouch(level, target);
			case LEAP -> fly(level);
			case OPEN -> {
				if (clock >= KorathRules.open(second)) then(6);
			}
			default -> end();
		}
	}

	/** Through with it, and soon at something else. */
	private void then(int ticks) {
		end();
		rest = ticks;
	}

	private void turnTo(Vec3 at) {
		Vec3 way = at.subtract(position());
		if (way.horizontalDistanceSqr() < 0.01) return;
		float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
	}

	// ------------------------------------------------------------------------------------------------ the rifle

	@Override
	public Vec3 muzzle() {
		return BARREL.end(position(), yBodyRot, yHeadRot, getXRot());
	}

	/** The barrel shines, brighter and brighter; then four shots, each at where one was a moment before. */
	private void burst(ServerLevel level, LivingEntity target) {
		if (clock == 1 || KorathRules.follows(clock, second)) aim = target.getBoundingBox().getCenter();
		turnTo(aim);
		Vec3 way = aim.subtract(getEyePosition());
		setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		getLookControl().setLookAt(aim.x, aim.y, aim.z, 90, 90);
		int aims = KorathRules.aims(second), shot = KorathRules.shot(clock, second);
		Vec3 mouth = muzzle();
		if (clock > 3 && clock < aims) {
			// Forced: it is a warning, whatever the particle setting.
			float grown = (float) clock / aims;
			level.sendParticles(new DustParticleOptions(LIGHT, 0.5f + 1.3f * grown), true, true, mouth.x, mouth.y, mouth.z, 1 + (int) (3 * grown), 0.04, 0.04, 0.04, 0);
			if (clock % 4 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, true, mouth.x, mouth.y, mouth.z, 3, 0.1, 0.1, 0.1, 0.15);
		}
		if (shot >= 0) {
			Vec3 eye = getEyePosition();
			if (level.clip(new ClipContext(eye, mouth, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) mouth = eye;
			EnergyBolt.fire(level, this, mouth, aim, 1.5, KorathRules.SHOT, 0, LIGHT).volley(1);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mouth.x, mouth.y, mouth.z, 8, 0.08, 0.08, 0.08, 0.3);
			playSound(McuSounds.KORATH_SHOT, 1.6f, 0.75f + random.nextFloat() * 0.08f);
		}
		if (clock < KorathRules.burst(second)) return;
		bursts++;
		end();
	}

	// ------------------------------------------------------------------------------------------------ the blades

	private boolean reaches(LivingEntity target) {
		return distanceTo(target) - target.getBbWidth() / 2 < KorathRules.REACH - 0.6 && Math.abs(target.getY() - getY()) < 2;
	}

	private void chase(ServerLevel level, LivingEntity target) {
		getLookControl().setLookAt(target, 40, 40);
		if (reaches(target)) {
			begin(SLASH);
			return;
		}
		if (clock % 5 == 1) approach(level, target, second ? 1.45 : 1.3);
		boolean leaps = clock > 24 && distanceTo(target) > 4 && lands(target) != null;
		if (clock < KorathRules.CHASES && !leaps) return;
		getNavigation().stop();
		then(1);
	}

	/** Three cuts, each a step further: the way is set a moment before each. */
	private void cut(ServerLevel level, LivingEntity target) {
		getNavigation().stop();
		for (int i = 0; i < KorathRules.CUTS.length; i++) {
			int at = KorathRules.CUTS[i];
			if (clock < at - 4 && (i == 0 || clock > KorathRules.CUTS[i - 1] + 2)) turnTo(target.position());
			Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
			if (clock >= at - 4 && clock < at && distanceTo(target) > 1.5) setDeltaMovement(ahead.x * 0.26, getDeltaMovement().y, ahead.z * 0.26);
			if (clock == at) blow(level, ahead, i == KorathRules.CUTS.length - 1);
		}
		if (clock >= KorathRules.CUTS_LAST) then(second ? 2 : 6);
	}

	private void blow(ServerLevel level, Vec3 ahead, boolean last) {
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, last ? 0.6f : 0.95f);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + ahead.x * 1.4, getY() + 1.1, getZ() + ahead.z * 1.4, 1, 0, 0, 0, 0);
		for (LivingEntity one : Combat.around(this, getBoundingBox().inflate(KorathRules.REACH, 0.6, KorathRules.REACH))) {
			Vec3 way = one.position().subtract(position()).multiply(1, 0, 1);
			if (!KorathRules.lands(way.length() - one.getBbWidth() / 2, way.normalize().dot(ahead))) continue;
			if (one.hurtServer(level, damageSources().mobAttack(this), last ? KorathRules.LAST_CUT : KorathRules.CUT)) Combat.knock(one, way, last ? 0.8 : 0.15, 0.12);
		}
	}

	/** Where he would come down on them, on the ground; null if he cannot get there through the air. */
	private Vec3 lands(LivingEntity target) {
		if (isInWater() || target.isInWater() || distanceTo(target) > KorathRules.LEAPS) return null;
		BlockPos under = target.blockPosition();
		for (int i = 0; i < 4 && level().getBlockState(under.below()).getCollisionShape(level(), under.below()).isEmpty(); i++) under = under.below();
		double floor = under.getY() - 1 + level().getBlockState(under.below()).getCollisionShape(level(), under.below()).max(Direction.Axis.Y);
		if (!Double.isFinite(floor) || Math.abs(floor - getY()) > 4) return null;
		Vec3 at = new Vec3(target.getX(), Math.max(floor, Math.min(target.getY(), under.getY() + 0.6)), target.getZ()), way = at.subtract(position()).multiply(1, 0, 1);
		at = at.subtract(way.normalize().scale(Math.min(0.7, way.length())));
		if (!fits(at)) return null;
		for (double high : new double[]{2.6, 1.5, 0.7}) {
			boolean free = true;
			// Each place he will be at, tick by tick: between two of them there may be the corner of a pillar.
			for (int i = 1; i < KorathRules.AIR && free; i++) free = fits(over(position(), at, i / (double) KorathRules.AIR, high));
			if (!free) continue;
			arc = high;
			return at;
		}
		return null;
	}

	private boolean fits(Vec3 at) {
		return level().noCollision(this, getDimensions(getPose()).makeBoundingBox(at.add(0, 0.05, 0)).deflate(0.1));
	}

	private static Vec3 over(Vec3 from, Vec3 to, double t, double high) {
		return from.lerp(to, t).add(0, 4 * t * (1 - t) * high, 0);
	}

	/** A ring on the ground where he will land: it follows them, then it does not any more. */
	private void crouch(ServerLevel level, LivingEntity target) {
		getNavigation().stop();
		int crouches = KorathRules.crouches(second);
		if (clock <= crouches - KorathRules.LEAP_SET) {
			Vec3 down = lands(target);
			if (down != null) to = down;
		}
		turnTo(to);
		if (clock % 2 == 0) ring(level);
		if (clock >= crouches) takesOff();
	}

	private void ring(ServerLevel level) {
		for (int i = 0; i < 26; i++) {
			double angle = Math.PI * i / 13;
			level.sendParticles(new DustParticleOptions(0xFF6A3C, 1.1f), true, true, to.x + Math.cos(angle) * KorathRules.LANDING, to.y + 0.15, to.z + Math.sin(angle) * KorathRules.LANDING, 1, 0, 0, 0, 0);
		}
	}

	private void takesOff() {
		from = position();
		if (helped) arc = 2;
		turnTo(to);
		begin(LEAP);
		playSound(SoundEvents.RAVAGER_STEP, 1.2f, 0.7f);
	}

	private void fly(ServerLevel level) {
		int air = helped ? KorathRules.AIR + 4 : KorathRules.AIR;
		double t = Math.min(1, clock / (double) air);
		Vec3 at = over(from, to, t, arc);
		setDeltaMovement(Vec3.ZERO);
		fallDistance = 0;
		// Something has come in between since he left: he comes down there.
		boolean stopped = !helped && !fits(at);
		if (!stopped) teleportTo(at.x, at.y, at.z);
		if (!helped && clock % 3 == 0) ring(level);
		if (clock < air && !stopped) return;
		if (helped) {
			helped = false;
			then(10);
			return;
		}
		pound(level);
		leaps++;
		begin(OPEN);
	}

	/** The ground around: whoever stands on it, not whoever is in the air. */
	private void pound(ServerLevel level) {
		playSound(SoundEvents.MACE_SMASH_GROUND, 1.4f, 0.8f);
		BlockState ground = level.getBlockState(BlockPos.containing(getX(), getY() - 0.2, getZ()));
		if (!ground.isAir()) for (int i = 0; i < 20; i++) {
			double angle = Math.PI * i / 10;
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX() + Math.cos(angle) * KorathRules.LANDING * 0.8, getY() + 0.1, getZ() + Math.sin(angle) * KorathRules.LANDING * 0.8, 5, 0.3, 0.1, 0.3, 0.1);
		}
		for (LivingEntity one : Combat.around(this, getBoundingBox().inflate(KorathRules.LANDING, 0.8, KorathRules.LANDING))) {
			Vec3 way = one.position().subtract(position());
			if (way.horizontalDistance() > KorathRules.LANDING + one.getBbWidth() / 2 || way.y > 1.4) continue;
			if (one.hurtServer(level, damageSources().mobAttack(this), KorathRules.LANDS)) Combat.knock(one, way, 0.7, 0.4);
		}
	}

	/** He goes nowhere without being seen on his way: no step through nothing for him. */
	@Override
	protected void leap(ServerLevel level, Vec3 to) {
	}

	// ------------------------------------------------------------------------------------------------ what he takes

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, action() == OPEN ? amount * KorathRules.EXPOSED : amount);
		if (hurt && waiting && enlisted && source.getEntity() instanceof Player) KorathHunt.struck(level);
		return hurt;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || isRemoved() || isDeadOrDying()) return;
		if (enlisted && tickCount % 20 == 1 && !KorathHunt.has(level, getUUID())) {
			discard();
			return;
		}
		if (tickCount % 10 == 0 && !waiting) for (ServerPlayer player : level.players()) {
			if (inArena(player) && Stories.takesPart(player) && !player.isCreative()) fought.add(player.getUUID());
		}
		if (!second || action() == AWAKEN) return;
		lit++;
		if (KorathRules.shielded(lit) && action() != OPEN && !waiting) EnergyShields.raise(this, GUARD);
		else EnergyShields.lower(this);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!isDeadOrDying() || !(level() instanceof ServerLevel level)) return;
		EnergyShields.lower(this);
		light(false);
		Alerts.around(level, position(), ARENA + 20, new Alert(Component.translatable("alert.mcu.korath_3"), Component.translatable("alert.mcu.korath_3.text"), Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 120));
		if (!enlisted) return;
		var won = level.getServer().getAdvancements().get(McuMod.id("korath"));
		// Whoever fought him, not only who struck last: those who fell on the way too. He comes once in a world, and no mission asks for him: it is worth something the first time.
		for (ServerPlayer player : List.copyOf(level.getServer().getPlayerList().getPlayers())) {
			if (!fought.contains(player.getUUID())) continue;
			if (won != null) player.getAdvancements().award(won, "done");
			HeroExperience.share(player, HeroExperience.BOSS);
			Stories.hear(player, getDisplayName(), "story.mcu.korath.falls");
		}
		KorathHunt.beaten(level);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public float getVoicePitch() {
		return 0.72f;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.putBoolean("waiting", waiting);
		output.putBoolean("blades", hasBlades());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		if (input.getBooleanOr("waiting", false)) march();
		draw(input.getBooleanOr("blades", false));
		light(second);
		if (second) lit = 0;
	}
}
