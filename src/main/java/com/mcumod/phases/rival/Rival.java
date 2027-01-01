package com.mcumod.phases.rival;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody who comes back for one player. He leaves twice before he is beaten, a little harder each time against what hurt him most. Others may help; the story is
 * that of whom he came for.
 */
public abstract class Rival extends StoryBoss {

	private final RivalKind kind;
	private final double base;
	private UUID prey;
	private int meeting = RivalRules.REVENGE, revenges, level = 10;
	private Map<String, Float> marks = Map.of();
	private final Map<String, Float> taken = new HashMap<>();
	/** Ticks left before he is gone, on the run or on his knees. */
	private int leaving;
	private boolean fell;

	protected Rival(EntityType<? extends Rival> type, Level world, RivalKind kind) {
		super(type, world, BossEvent.BossBarColor.WHITE, BossEvent.BossBarColor.RED);
		this.kind = kind;
		base = getAttributeBaseValue(Attributes.MAX_HEALTH);
		xpReward = 200;
	}

	static AttributeSupplier.Builder attributes(double health, double armor, double speed) {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ARMOR, armor).add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ATTACK_DAMAGE, 8)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1);
	}

	public RivalKind kind() {
		return kind;
	}

	/** Whom he comes for, and what they have behind them. Before he is in the world. */
	void comesFor(ServerPlayer player, Rivalry past, int level) {
		prey = player.getUUID();
		meeting = past.meeting();
		revenges = past.revenges();
		marks = past.marks();
		this.level = level;
		double most = healthFor(1);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(most);
		setHealth((float) most);
	}

	/** The one he came for, three quarters of the time: a friend may help, and draws him away for a moment only. */
	@Override
	protected boolean isAfter(ServerPlayer player) {
		return player.getUUID().equals(prey) && RivalRules.minds(tickCount);
	}

	public UUID prey() {
		return prey;
	}

	public int meeting() {
		return meeting;
	}

	/** Whether he has had enough, one way or the other. */
	public boolean isLeaving() {
		return leaving > 0;
	}

	@Override
	protected boolean isStranger() {
		return true;
	}

	@Override
	protected String alerts() {
		return kind.id();
	}

	@Override
	protected int light() {
		return kind.light();
	}

	@Override
	protected double healthFor(int players) {
		return RivalRules.health(base, level, revenges, players);
	}

	/** His blows, for that hero. */
	protected float blow(float written) {
		return written * RivalRules.strength(level, revenges);
	}

	@Override
	protected int restNow() {
		return second ? 16 : 26;
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < OPEN_AIR;
	}

	/** In dust: nobody disappears before one's eyes. */
	@Override
	protected void leap(ServerLevel level, Vec3 to) {
		dust(level);
		teleportTo(to.x, to.y, to.z);
		dust(level);
	}

	protected void dust(ServerLevel level) {
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.9, getZ(), 24, 0.4, 0.7, 0.4, 0.02);
		cloud(level, position(), 24);
		playSound(SoundEvents.FIRE_EXTINGUISH, 0.6f, 0.6f);
	}

	// ------------------------------------------------------------------------------------------------ he leaves

	@Override
	protected boolean waits(ServerLevel level) {
		if (leaving == 0) return false;
		getNavigation().stop();
		if (--leaving > 0) return true;
		dust(level);
		discard();
		return true;
	}

	/** Backwards, then gone. */
	private void flee(ServerLevel level) {
		if (leaving > 0) return;
		leaving = RivalRules.LEAVES;
		bar.setVisible(false);
		setHealth(Math.max(1, getHealth()));
		act(STAGGER);
		ServerPlayer player = prey(level);
		if (player != null) {
			Combat.knock(this, position().subtract(player.position()), 0.9, 0.45);
			Rivals.fled(player, this, taken);
		}
	}

	private ServerPlayer prey(ServerLevel level) {
		return prey == null ? null : level.getServer().getPlayerList().getPlayer(prey);
	}

	@Override
	protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
		float before = getHealth();
		super.actuallyHurt(level, source, amount);
		taken.merge(family(source), Math.max(0, before - getHealth()), Float::sum);
		if (RivalRules.flees(meeting) > 0 && getHealth() <= getMaxHealth() * RivalRules.flees(meeting)) flee(level);
	}

	/** What a blow is one of: the same power hurts the same way. */
	static String family(DamageSource source) {
		Entity direct = source.getDirectEntity();
		if (direct == null || direct == source.getEntity()) return source.typeHolder().getRegisteredName();
		return EntityType.getKey(direct.getType()).toString();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		if (leaving > 0) return false;
		return super.hurtServer(level, source, amount * RivalRules.left(marks, family(source)));
	}

	/** He does not: he runs away, or is beaten, on his knees, and leaves. */
	@Override
	public void die(DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
			super.die(source);
			return;
		}
		if (fell || leaving > 0 && RivalRules.flees(meeting) > 0) return;
		setHealth(1);
		if (RivalRules.flees(meeting) > 0) {
			flee(level);
			return;
		}
		fell = true;
		leaving = RivalRules.KNEELS;
		bar.setVisible(false);
		setDeltaMovement(Vec3.ZERO);
		setNoGravity(false);
		act(KNEEL);
		honour(level);
		Alerts.around(level, position(), ARENA + 8, new Alert(Component.translatable("alert.mcu." + kind.id() + "_3"), Component.translatable("alert.mcu." + kind.id() + "_3.text"), Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 100));
		ServerPlayer player = prey(level);
		if (player != null) Rivals.beaten(player, this, taken);
	}

	@Override
	protected void leaves(ServerPlayer player) {
		if (player.getUUID().equals(prey)) player.sendOverlayMessage(Component.translatable("message.mcu.rival.gone", getDisplayName()));
	}

	@Override
	public boolean isPushable() {
		return leaving == 0 && super.isPushable();
	}

	// ------------------------------------------------------------------------------------------------ what several of them do

	/** Walks up to somebody instead of circling. */
	protected void closeIn(LivingEntity target, double pace) {
		if (distanceTo(target) < 2.2 + getBbWidth()) getNavigation().stop();
		else if (tickCount % 4 == 0) getNavigation().moveTo(target, pace);
	}

	@Override
	protected void follow(ServerLevel level, LivingEntity target, boolean seen) {
		if (rest > 10) super.follow(level, target, seen);
		else closeIn(target, 1.25);
	}

	/** Looks at somebody until just before the blow, so that it can be dodged. */
	protected void sight(LivingEntity target, int sign) {
		getNavigation().stop();
		if (clock < sign - 5) aim = target.position();
		face(aim.add(0, 1.2, 0));
	}

	/** Those in front of him, struck and pushed away. */
	protected List<LivingEntity> strike(ServerLevel level, double reach, double half, float damage, double push) {
		List<LivingEntity> hit = Combat.inCone(this, reach, half);
		for (LivingEntity one : hit) if (one.hurtServer(level, damageSources().mobAttack(this), blow(damage))) Combat.knock(one, one.position().subtract(position()), push, 0.35);
		return hit;
	}
}
