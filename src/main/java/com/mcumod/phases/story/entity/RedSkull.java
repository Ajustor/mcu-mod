package com.mcumod.phases.story.entity;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * Johann Schmidt, master of the fortress. Every blow is announced: a volley one runs across, a charge one steps out of, marks on
 * the ground to leave, and past half of his strength the Tesseract itself, a beam one goes behind a pillar for. A shield stops
 * all but the marks. The more who fight him, the tougher he is; when nobody is left, he goes back to his throne, healed.
 */
public class RedSkull extends Trooper implements Enemy {

	/** Client only: the light of his weapon, thin while it is only a threat. */
	public static BiConsumer<RedSkull, Boolean> beam = (skull, burning) -> { };
	public static final double REACH = 20;
	private static final int AWAKENS = 60, FORGETS = 200;
	private static final double ARENA = 30;
	private static final int BLUE = EnergyBolt.TESSERACT;

	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
	private final SkullRules rules = new SkullRules();
	private final Set<UUID> fighters = new HashSet<>();
	private final List<Vec3> marks = new ArrayList<>();
	private final Set<UUID> struck = new HashSet<>();
	/** Ticks into what he does, and of peace before the next. */
	private int clock, rest = 30, before, alone, sinceBlink, stuck;
	private boolean second;
	private Vec3 aim = Vec3.ZERO;

	public RedSkull(EntityType<? extends RedSkull> type, Level level) {
		super(type, level);
		xpReward = 400;
		hold(StoryItems.SKULL_PISTOL);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, SkullRules.HEALTH).add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, SkullRules.LUNGE).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
	}

	@Override
	public boolean isHydra() {
		return true;
	}

	/** Gets up from his throne: untouchable for as long as it takes. */
	public void awaken() {
		begin(AWAKEN);
	}

	private void begin(int action) {
		clock = 0;
		marks.clear();
		struck.clear();
		getNavigation().stop();
		act(action);
	}

	private void end() {
		if (action() != AWAKEN) before = action();
		rest = SkullRules.rest(second);
		marks.clear();
		act(NONE);
	}

	// ------------------------------------------------------------------------------------------------ the fight

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		List<ServerPlayer> here = level.players().stream().filter(p -> Stories.takesPart(p) && !p.isCreative() && inArena(p)).toList();
		here.forEach(p -> fighters.add(p.getUUID()));
		toughen();
		bar.setProgress(getHealth() / getMaxHealth());
		clock++;
		sinceBlink++;
		if (action() == AWAKEN) {
			rise(level);
			return;
		}
		if (!second && SkullRules.isSecondPhase(getHealth(), getMaxHealth())) {
			enrage(level);
			return;
		}
		LivingEntity target = pick(here);
		if (target == null) {
			forget(level);
			return;
		}
		alone = 0;
		switch (action()) {
			case VOLLEY -> volley(level, target);
			case WIND_UP, LUNGE -> lunge(level, target);
			case BURST -> burst(level, here, target);
			case BEAM -> burn(level, target);
			default -> stalk(level, target);
		}
	}

	private boolean inArena(LivingEntity one) {
		BlockPos home = hasHome() ? getHomePosition() : blockPosition();
		return Vec3.atCenterOf(home).distanceTo(one.position()) < ARENA && Math.abs(home.getY() - one.getY()) < 9;
	}

	/** Players first; else whoever strikes him, or the sleeping body he was shown. */
	private LivingEntity pick(List<ServerPlayer> players) {
		LivingEntity old = getTarget();
		if (action() != NONE && fits(old)) return old;
		if (old instanceof Player && fits(old) && rest > 1) return old;
		LivingEntity one = players.stream().filter(this::fits).min(Comparator.comparingDouble(p -> distanceToSqr(p) * (0.4 + random.nextDouble()))).orElse(null);
		if (one == null && fits(getLastHurtByMob())) one = getLastHurtByMob();
		if (one == null && fits(old)) one = old;
		setTarget(one);
		return one;
	}

	private boolean fits(LivingEntity one) {
		return one != null && one.isAlive() && inArena(one) && Combat.canHit(this, one) && (!(one instanceof Player p) || Stories.takesPart(p));
	}

	private void toughen() {
		double most = SkullRules.health(fighters.size());
		if (getMaxHealth() >= most) return;
		float part = getHealth() / getMaxHealth();
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(most);
		setHealth((float) (most * part));
	}

	private void rise(ServerLevel level) {
		if (clock % 5 == 0) level.sendParticles(new DustParticleOptions(BLUE, 1.6f), getX(), getY() + 1, getZ(), 16, 0.6, 0.9, 0.6, 0);
		if (clock == 1) playSound(SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1.5f, 0.6f);
		if (clock < AWAKENS) return;
		Combat.shockwave(this, damageSources().mobAttack(this), position(), 5, 1, 1.1, e -> { });
		playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 0.8f);
		end();
	}

	private void enrage(ServerLevel level) {
		second = true;
		bar.setColor(BossEvent.BossBarColor.BLUE);
		Alerts.around(level, position(), ARENA + 8, new Alert(Component.translatable("alert.mcu.red_skull_2"), Component.translatable("alert.mcu.red_skull_2.text"),
				BLUE, SoundEvents.BEACON_ACTIVATE, 80));
		if (getTarget() != null) Garrison.reinforce(level, this, getTarget(), 2);
		begin(AWAKEN);
	}

	private void forget(ServerLevel level) {
		if (action() != NONE) end();
		if (++alone < FORGETS) return;
		// Nobody left: the next who comes finds him on his throne.
		level.sendParticles(new DustParticleOptions(BLUE, 1.6f), getX(), getY() + 1, getZ(), 40, 0.4, 0.9, 0.4, 0);
		discard();
	}

	/** Between two attacks: neither too close nor too far, and never cornered for long. */
	private void stalk(ServerLevel level, LivingEntity target) {
		getLookControl().setLookAt(target, 30, 30);
		double away = distanceTo(target);
		boolean seen = getSensing().hasLineOfSight(target);
		stuck = seen ? 0 : stuck + 1;
		if (away > 9 || !seen) {
			if (tickCount % 8 == 0) getNavigation().moveTo(target, 1.1);
		} else {
			getNavigation().stop();
			getMoveControl().strafe(away < 4 ? -0.7f : 0.1f, (tickCount / 50 & 1) == 0 ? 0.5f : -0.5f);
		}
		if (stuck > 80 || !inArena(this) || second && sinceBlink > 160 && away < 4) {
			blink(level, inArena(this) ? target.position() : Vec3.atBottomCenterOf(getHomePosition()));
			return;
		}
		if (--rest > 0 || !seen) return;
		int next = SkullRules.choose(before, away, second, random.nextDouble());
		begin(next == LUNGE ? WIND_UP : next);
		playSound(sign(next), 1.2f, next == BEAM ? 0.7f : 1.1f);
	}

	private static SoundEvent sign(int attack) {
		return switch (attack) {
			case VOLLEY -> SoundEvents.CROSSBOW_LOADING_MIDDLE.value();
			case LUNGE -> SoundEvents.PLAYER_ATTACK_SWEEP;
			case BURST -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
			default -> SoundEvents.WARDEN_SONIC_CHARGE;
		};
	}

	private void blink(ServerLevel level, Vec3 around) {
		sinceBlink = 0;
		stuck = 0;
		Vec3 to = Garrison.spot(level, around, 5, 9, 40);
		if (to == null) return;
		level.sendParticles(new DustParticleOptions(BLUE, 1.5f), getX(), getY() + 1, getZ(), 30, 0.3, 0.8, 0.3, 0);
		teleportTo(to.x, to.y, to.z);
		level.sendParticles(new DustParticleOptions(BLUE, 1.5f), to.x, to.y + 1, to.z, 30, 0.3, 0.8, 0.3, 0);
		playSound(SoundEvents.ENDERMAN_TELEPORT, 1f, 0.8f);
	}

	private void face(Vec3 at) {
		getLookControl().setLookAt(at.x, at.y, at.z, 60, 60);
	}

	/** Three bolts, each at where one was a moment before. */
	private void volley(ServerLevel level, LivingEntity target) {
		int shot = clock - SkullRules.VOLLEY_SIGN;
		int bolts = second ? 5 : 3;
		if (shot < 0 || shot % 6 == 2) aim = target.getBoundingBox().getCenter();
		face(aim);
		if (shot < 0 || shot % 6 != 5) return;
		EnergyBolt.fire(level, this, muzzle(), aim, 1.35, SkullRules.VOLLEY, 0, BLUE);
		playSound(SoundEvents.SHULKER_SHOOT, 1f, 1.3f);
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		if (shot / 6 + 1 >= bolts) end();
	}

	/** Crouches, then rushes straight ahead: the way is set before he leaves. */
	private void lunge(ServerLevel level, LivingEntity target) {
		if (action() == WIND_UP) {
			if (clock <= SkullRules.LUNGE_SIGN - 5) aim = target.position();
			face(aim.add(0, 1.2, 0));
			if (clock < SkullRules.LUNGE_SIGN) return;
			act(LUNGE);
			clock = 0;
		}
		Vec3 way = aim.subtract(position()).multiply(1, 0, 1);
		if (clock == 0) aim = position().add(way.normalize().scale(Math.min(10, way.length() + 2)));
		else if (clock > 9 || way.length() < 0.8 || horizontalCollision && clock > 2) {
			setDeltaMovement(0, getDeltaMovement().y, 0);
			end();
			return;
		}
		way = aim.subtract(position()).multiply(1, 0, 1).normalize().scale(1.05);
		setDeltaMovement(way.x, getDeltaMovement().y, way.z);
		for (LivingEntity e : Combat.around(this, getBoundingBox().inflate(0.7, 0.2, 0.7))) {
			if (struck.add(e.getUUID()) && e.hurtServer(level, damageSources().mobAttack(this), SkullRules.LUNGE)) Combat.knock(e, way, 0.9, 0.35);
		}
	}

	/** Circles on the ground, under everybody: they burst a second and a half later, wherever everybody is by then. */
	private void burst(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		if (clock == 1) {
			mark(target);
			here.stream().filter(p -> p != target).limit(4).forEach(this::mark);
		}
		if (second && clock == 12) mark(target);
		if (clock % 3 == 0) for (Vec3 mark : marks) {
			for (int i = 0; i < 20; i++) {
				double angle = Math.PI * i / 10;
				double x = mark.x + Math.cos(angle) * SkullRules.MARK, z = mark.z + Math.sin(angle) * SkullRules.MARK;
				// Forced: they are a warning, whatever the particle setting. The second one rises to the eyes, for whoever does not look down.
				level.sendParticles(new DustParticleOptions(BLUE, 1.3f), true, true, x, mark.y + 0.15, z, 1, 0, 0, 0, 0);
				level.sendParticles(new DustParticleOptions(BLUE, 0.9f), true, true, x, mark.y + 0.3 + 1.7 * clock / SkullRules.BURST_SIGN * random.nextDouble(), z, 1, 0, 0, 0, 0);
			}
		}
		if (clock == SkullRules.BURST_SIGN) {
			burst(level, second ? marks.subList(0, marks.size() - 1) : marks);
			if (!second) end();
		} else if (clock >= SkullRules.BURST_SIGN + 12) {
			burst(level, List.of(marks.getLast()));
			end();
		}
	}

	private void mark(LivingEntity under) {
		marks.add(under.position());
	}

	private void burst(ServerLevel level, List<Vec3> all) {
		Set<LivingEntity> hit = new HashSet<>();
		for (Vec3 mark : all) {
			level.sendParticles(ParticleTypes.EXPLOSION, mark.x, mark.y + 0.5, mark.z, 2, 0.5, 0.2, 0.5, 0);
			level.sendParticles(new DustParticleOptions(BLUE, 1.8f), mark.x, mark.y + 1, mark.z, 50, 0.9, 0.9, 0.9, 0);
			level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 0.8f, 1.5f);
			for (LivingEntity e : Combat.around(this, new net.minecraft.world.phys.AABB(mark, mark).inflate(SkullRules.MARK, 2.2, SkullRules.MARK))) {
				if (e.position().multiply(1, 0, 1).distanceTo(mark.multiply(1, 0, 1)) <= SkullRules.MARK) hit.add(e);
			}
		}
		// Once each, however many circles overlap.
		for (LivingEntity e : hit) if (e.hurtServer(level, damageSources().mobAttack(this), SkullRules.BURST)) Combat.knock(e, e.position().subtract(position()), 0.3, 0.45);
	}

	/** A ray that turns slower than one runs, and that walls stop. */
	private void burn(ServerLevel level, LivingEntity target) {
		Vec3 wanted = target.getBoundingBox().getCenter();
		if (clock == 1) aim = wanted;
		boolean burning = clock > SkullRules.BEAM_SIGN;
		if (!burning) {
			if (clock < SkullRules.BEAM_SIGN - 6) aim = wanted;
		} else {
			Vec3 gap = wanted.subtract(aim);
			aim = gap.length() < 0.19 ? wanted : aim.add(gap.normalize().scale(0.19));
		}
		Vec3 to = aim.subtract(getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
		face(aim);
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		setXRot(pitch);
		if (burning && clock % SkullRules.BEAM_EVERY == 0) {
			Vec3 end = Combat.lookEnd(this, REACH);
			for (LivingEntity e : Combat.alongBeam(this, end, 0.25)) Combat.burn(e, level, damageSources().mobAttack(this), SkullRules.BEAM);
			playSound(SoundEvents.BEACON_AMBIENT, 1.4f, 1.9f);
		}
		if (clock >= SkullRules.BEAM_SIGN + SkullRules.BEAM_LASTS) end();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && action() == BEAM && isAlive()) beam.accept(this, actionTime() > SkullRules.BEAM_SIGN);
	}

	// ------------------------------------------------------------------------------------------------ what he takes

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		if (action() == AWAKEN) return false;
		// From where he cannot answer, nothing reaches him.
		if (source.getEntity() != null && source.getEntity().distanceTo(this) > ARENA + 4) return false;
		return super.hurtServer(level, source, amount);
	}

	@Override
	protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
		boolean wild = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		super.actuallyHurt(level, source, wild ? amount : rules.absorb(amount, fighters.size(), level.getGameTime()));
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!(level() instanceof ServerLevel level) || base() == null || !(level.getBlockEntity(base()) instanceof TransmitterBlockEntity radio)) return;
		radio.won(level.players().stream().filter(p -> fighters.contains(p.getUUID())).toList());
		Alerts.around(level, position(), ARENA + 8, new Alert(Component.translatable("alert.mcu.red_skull_3"), Component.translatable("alert.mcu.red_skull_3.text"),
				Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 100));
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
		if (second) bar.setColor(BossEvent.BossBarColor.BLUE);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}
}
