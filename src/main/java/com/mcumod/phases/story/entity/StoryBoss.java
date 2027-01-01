package com.mcumod.phases.story.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * The master of a place. One blow at a time, each of them announced; two phases; the more who fight him, the tougher he is; when
 * nobody is left he goes back to where he waited, healed. What he does is for each of them to say.
 */
public abstract class StoryBoss extends Trooper implements Enemy {

	protected static final double ARENA = 30;
	/** How far above or below the place where he belongs one is still in the fight, in the open: half of those who come fly. */
	protected static final double OPEN_AIR = 48;
	/** Ticks he takes to get up, or to change. */
	public static final int AWAKENS = 60;
	private static final int FORGETS = 200;

	protected final ServerBossEvent bar;
	private final BossEvent.BossBarColor angry;
	/** Of what he takes in a second. */
	private final SkullRules rules = new SkullRules();
	private final Set<UUID> fighters = new HashSet<>();
	private final Set<UUID> struck = new HashSet<>();
	/** Ticks into what he does, and of peace before the next. */
	protected int clock, rest = 30, before, sinceBlink;
	private int alone, stuck;
	protected boolean second;
	protected Vec3 aim = Vec3.ZERO;

	protected StoryBoss(EntityType<? extends StoryBoss> type, Level level, BossEvent.BossBarColor calm, BossEvent.BossBarColor angry) {
		super(type, level);
		this.angry = angry;
		bar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(), calm, BossEvent.BossBarOverlay.NOTCHED_10);
		xpReward = 400;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
	}

	@Override
	public boolean isHydra() {
		return true;
	}

	// ------------------------------------------------------------------------------------------------ whoever he is

	/** What his alerts are called: {@code alert.mcu.<name>_2} when he changes, {@code _3} when he falls. */
	protected abstract String alerts();

	/** The light he appears and disappears in. */
	protected abstract int light();

	protected abstract double healthFor(int players);

	protected abstract int restNow();

	/** Whether somebody that much higher or lower than where he belongs is within his reach. */
	protected abstract boolean isLevelWith(double higher);

	/** Whether he may go there by a leap through the air. */
	protected boolean mayStand(Vec3 at) {
		return true;
	}

	/** Goes on with what he began. */
	protected abstract void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target);

	/** What he will do next, announced at once. */
	protected abstract void strike(double away);

	protected void change(ServerLevel level) {
	}

	/** Whether he changes now. Twice at most in a fight, for those who have three ways to it. */
	protected boolean turns() {
		return !second && SkullRules.isSecondPhase(getHealth(), getMaxHealth());
	}

	/** Which of his ways of fighting he is at, for the alert that says so. */
	protected int stage() {
		return 2;
	}

	/** Ticks with nobody there before he goes. */
	protected int forgets() {
		return FORGETS;
	}

	/** Ticks from his change to its alert: the alert lies across the top of the screen, where there may be something to see first. */
	protected int warnsAfter() {
		return 0;
	}

	/** Whether he is somewhere else than in this body for now: then nothing else happens to it. */
	protected boolean absent(ServerLevel level) {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ the fight

	/** Gets up: untouchable for as long as it takes. */
	public void awaken() {
		begin(AWAKEN);
	}

	protected void begin(int action) {
		clock = 0;
		struck.clear();
		getNavigation().stop();
		act(action);
	}

	protected void end() {
		if (action() != AWAKEN) before = action();
		rest = restNow();
		act(NONE);
	}

	protected int fighters() {
		return fighters.size();
	}

	/** Whether his life is shown to those who see him. */
	public boolean hasFightBar() {
		return bar.isVisible();
	}

	/** Whether nothing has begun yet: he does something else than fight. */
	protected boolean waits(ServerLevel level) {
		return false;
	}

	@Override
	protected final void customServerAiStep(ServerLevel level) {
		if (waits(level)) return;
		super.customServerAiStep(level);
		List<ServerPlayer> here = level.players().stream().filter(p -> Stories.takesPart(p) && !p.isCreative() && inArena(p) && !Sides.areComrades(this, p)).toList();
		here.forEach(p -> fighters.add(p.getUUID()));
		// Whoever went over to him in the middle of it has nothing to win from his fall.
		for (ServerPlayer player : level.players()) if (Sides.areComrades(this, player)) fighters.remove(player.getUUID());
		toughen();
		bar.setProgress(getHealth() / getMaxHealth());
		clock++;
		sinceBlink++;
		if (absent(level)) return;
		if (action() == AWAKEN) {
			rise(level);
			return;
		}
		if (turns()) {
			enrage(level);
			return;
		}
		LivingEntity target = pick(here);
		if (target == null) {
			forget(level);
			return;
		}
		alone = 0;
		if (action() == NONE) stalk(level, target);
		else fight(level, here, target);
	}

	protected boolean inArena(LivingEntity one) {
		BlockPos home = hasHome() ? getHomePosition() : blockPosition();
		return Vec3.atCenterOf(home).subtract(one.position()).horizontalDistance() < ARENA && isLevelWith(one.getY() - home.getY());
	}

	/** Players first; else whoever strikes him, or the sleeping body he was shown. */
	private LivingEntity pick(List<ServerPlayer> players) {
		LivingEntity old = getTarget();
		if (action() != NONE && fits(old)) return old;
		if (old instanceof Player && fits(old) && rest > 1) return old;
		LivingEntity one = players.stream().filter(p -> fits(p) && isAfter(p)).findFirst().orElse(null);
		if (one == null) one = players.stream().filter(this::fits).min(Comparator.comparingDouble(p -> distanceToSqr(p) * (0.4 + random.nextDouble()))).orElse(null);
		if (one == null && fits(getLastHurtByMob())) one = getLastHurtByMob();
		if (one == null && fits(old)) one = old;
		setTarget(one);
		return one;
	}

	/** Somebody he goes for before whoever is nearest. */
	protected boolean isAfter(ServerPlayer player) {
		return false;
	}

	private boolean fits(LivingEntity one) {
		return one != null && one.isAlive() && inArena(one) && Combat.canHit(this, one) && (!(one instanceof Player p) || Stories.takesPart(p));
	}

	private void toughen() {
		double most = healthFor(fighters.size());
		if (getMaxHealth() >= most) return;
		float part = getHealth() / getMaxHealth();
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(most);
		setHealth((float) (most * part));
	}

	protected void cloud(ServerLevel level, Vec3 at, int count) {
		level.sendParticles(new DustParticleOptions(light(), 1.6f), at.x, at.y + 1, at.z, count, 0.4, 0.9, 0.4, 0);
	}

	private void rise(ServerLevel level) {
		if (clock % 5 == 0) cloud(level, position(), 16);
		if (clock == 1) playSound(SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1.5f, 0.6f);
		if (second && clock == warnsAfter()) warn(level);
		if (clock < AWAKENS) return;
		Combat.shockwave(this, damageSources().mobAttack(this), position(), 5, 1, 1.1, e -> { });
		playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 0.8f);
		end();
	}

	private void tell(ServerLevel level, String what, int colour, SoundEvent sound, int ticks) {
		String key = "alert.mcu." + alerts() + what;
		Alerts.around(level, position(), ARENA + 8, new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, sound, ticks));
	}

	private void enrage(ServerLevel level) {
		second = true;
		bar.setColor(angry);
		if (warnsAfter() == 0) warn(level);
		change(level);
		begin(AWAKEN);
	}

	private void warn(ServerLevel level) {
		tell(level, "_" + stage(), light(), SoundEvents.BEACON_ACTIVATE, 80);
	}

	private void forget(ServerLevel level) {
		if (action() != NONE) end();
		if (++alone < forgets()) return;
		// Nobody left: the next who comes finds him where he waited.
		cloud(level, position(), 40);
		for (UUID one : fighters) if (level.getServer().getPlayerList().getPlayer(one) instanceof ServerPlayer player) leaves(player);
		discard();
	}

	/** What is said to somebody he fought, when he goes for want of anybody there. */
	protected void leaves(ServerPlayer player) {
	}

	/** Whether he can do something about somebody who strikes him from there. */
	protected boolean answers(Entity one) {
		return one.distanceTo(this) <= ARENA + 4;
	}

	/** Between two attacks: neither too close nor too far, and never cornered for long. */
	private void stalk(ServerLevel level, LivingEntity target) {
		getLookControl().setLookAt(target, 30, 30);
		double away = distanceTo(target);
		boolean seen = getSensing().hasLineOfSight(target);
		stuck = seen ? 0 : stuck + 1;
		follow(level, target, seen);
		boolean lost = !inArena(this) || !mayStand(position()) && stuck > 20;
		if (stuck > 80 || lost || second && sinceBlink > 160 && away < 4) {
			blink(level, lost ? Vec3.atBottomCenterOf(getHomePosition()) : target.position());
			return;
		}
		if (--rest <= 0 && seen) strike(away);
	}

	/** Where he goes between two attacks. */
	protected void follow(ServerLevel level, LivingEntity target, boolean seen) {
		pace(this, target, seen);
	}

	/** Around somebody, at a distance. */
	static void pace(Trooper one, LivingEntity target, boolean seen) {
		double away = one.distanceTo(target);
		if (away > 9 || !seen) {
			if (one.tickCount % 8 == 0) one.getNavigation().moveTo(target, 1.1);
		} else {
			one.getNavigation().stop();
			one.getMoveControl().strafe(away < 4 ? -0.7f : 0.1f, (one.tickCount / 50 & 1) == 0 ? 0.5f : -0.5f);
		}
	}

	private void blink(ServerLevel level, Vec3 around) {
		sinceBlink = 0;
		stuck = 0;
		Vec3 to = null;
		for (int i = 0; i < 12 && (to == null || !mayStand(to)); i++) to = Garrison.spot(level, around, 5, 9, 12);
		if (to != null && mayStand(to)) leap(level, to);
	}

	protected void leap(ServerLevel level, Vec3 to) {
		cloud(level, position(), 30);
		teleportTo(to.x, to.y, to.z);
		cloud(level, to, 30);
		playSound(SoundEvents.ENDERMAN_TELEPORT, 1f, 0.8f);
	}

	protected void face(Vec3 at) {
		getLookControl().setLookAt(at.x, at.y, at.z, 60, 60);
	}

	/** Crouches, then rushes straight ahead: the way is set before he leaves. */
	protected void rush(ServerLevel level, LivingEntity target, int sign, float damage) {
		if (action() == WIND_UP) {
			if (clock <= sign - 5) aim = target.position();
			face(aim.add(0, 1.2, 0));
			if (clock < sign) return;
			act(LUNGE);
			clock = 0;
		}
		Vec3 way = aim.subtract(position()).multiply(1, 0, 1);
		if (clock == 0) aim = position().add(way.normalize().scale(Math.min(10, way.length() + 2)));
		else if (clock > 9 || way.length() < 0.8 || horizontalCollision && clock > 2 || !mayStand(position().add(way.normalize()))) {
			setDeltaMovement(0, getDeltaMovement().y, 0);
			end();
			return;
		}
		way = aim.subtract(position()).multiply(1, 0, 1).normalize().scale(1.05);
		setDeltaMovement(way.x, getDeltaMovement().y, way.z);
		for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(0.7, 0.2, 0.7))) {
			if (struck.add(e.getUUID()) && e.hurtServer(level, damageSources().mobAttack(this), damage)) Combat.knock(e, way, 0.9, 0.35);
		}
	}

	// ------------------------------------------------------------------------------------------------ what he takes

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		if (action() == AWAKEN) return false;
		// From where he cannot answer, nothing reaches him.
		if (source.getEntity() != null && !answers(source.getEntity())) return false;
		return super.hurtServer(level, source, amount);
	}

	@Override
	protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
		boolean wild = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		super.actuallyHurt(level, source, wild ? amount : rules.absorb(amount, fighters.size(), level.getGameTime()));
	}

	/** What it is worth to those who fought him. */
	protected final void honour(ServerLevel here) {
		String who = BuiltInRegistries.ENTITY_TYPE.getKey(getType()).toString();
		for (ServerPlayer player : List.copyOf(here.players())) if (hasFought(player)) HeroExperience.won(player, who, HeroExperience.BOSS);
	}

	protected final boolean hasFought(ServerPlayer player) {
		return fighters.contains(player.getUUID());
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && level() instanceof ServerLevel here) honour(here);
		if (!(level() instanceof ServerLevel level) || base() == null || !(level.getBlockEntity(base()) instanceof TransmitterBlockEntity radio)) return;
		tell(level, "_3", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 100);
		radio.won(level.players().stream().filter(p -> fighters.contains(p.getUUID())).toList());
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	/** Taken up where it was left, but not in the middle of a blow. */
	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		second = SkullRules.isSecondPhase(getHealth(), getMaxHealth());
		if (second) bar.setColor(angry);
	}
}
