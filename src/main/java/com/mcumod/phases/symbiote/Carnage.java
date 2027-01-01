package com.mcumod.phases.symbiote;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The child of a symbiote that was fed too much. Quick, heals on what he strikes, and as afraid of fire and bells as the one he comes from. */
public class Carnage extends StoryBoss {

	private static final int CLAWS = 14, SPIKES = 24, CHARGE = 18, LASH = 20, STUNNED = 70;
	/** Ticks that arm takes to get there, see {@link SymbioteFx.Kind#LASH}. */
	private static final int GROWS = 4;
	private int stunned;

	public Carnage(EntityType<? extends Carnage> type, Level level) {
		super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarColor.RED);
	}

	static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 260).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.38).add(Attributes.ATTACK_DAMAGE, 8)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1).add(Attributes.SCALE, 1.15);
	}

	@Override
	protected boolean isStranger() {
		return true;
	}

	@Override
	protected String alerts() {
		return "carnage";
	}

	@Override
	protected int light() {
		return 0xC81E24;
	}

	@Override
	protected double healthFor(int players) {
		return 260 * (1 + 0.5 * Math.max(0, players - 1));
	}

	@Override
	protected int restNow() {
		return second ? 12 : 22;
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < OPEN_AIR;
	}

	@Override
	protected boolean waits(ServerLevel level) {
		if (stunned == 0) return false;
		getNavigation().stop();
		if (--stunned == 0) act(NONE);
		return stunned > 0;
	}

	/** A bell stops him for a moment: whatever he had begun is lost. */
	void stun() {
		if (action() == AWAKEN || stunned > 0) return;
		stunned = STUNNED;
		rest = restNow();
		act(DAZED);
		if (level() instanceof ServerLevel here) SymbioteFx.show(here, SymbioteFx.Kind.LET_GO, this, 6);
		playSound(SoundEvents.RAVAGER_STUNNED, 1.2f, 1.3f);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return super.hurtServer(level, source, amount * SymbioteRules.weakness(source.is(DamageTypeTags.IS_FIRE), source.is(DamageTypes.SONIC_BOOM)));
	}

	@Override
	protected void strike(double away) {
		if (away < 4.2) begin(before != BURST && random.nextInt(3) == 0 ? BURST : THROW);
		else if (away > 7 && before != VOLLEY) begin(VOLLEY);
		else begin(WIND_UP);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case THROW -> claws(level, target);
			case BURST -> spikes(level);
			case VOLLEY -> lash(level, target);
			case WIND_UP, LUNGE -> rush(level, target, CHARGE, 9);
			default -> end();
		}
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && level() instanceof ServerLevel here) for (ServerPlayer player : here.players()) if (hasFought(player)) Symbiote.honour(player, "carnage");
	}

	private void sight(LivingEntity target, int sign) {
		getNavigation().stop();
		if (clock < sign - 5) aim = target.position();
		face(aim.add(0, 1.2, 0));
	}

	/** What he tears off somebody mends him. */
	private void wound(ServerLevel level, LivingEntity one, float damage, double push) {
		if (!one.hurtServer(level, damageSources().mobAttack(this), damage)) return;
		Combat.knock(one, one.position().subtract(position()), push, 0.3);
		heal(damage * 0.5f);
	}

	private void claws(ServerLevel level, LivingEntity target) {
		sight(target, CLAWS);
		boolean again = second && clock == CLAWS + 8;
		if (clock != CLAWS && !again) {
			if (clock > CLAWS + 8) end();
			return;
		}
		swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.7f);
		for (LivingEntity one : Combat.inCone(this, 4.4, 60)) wound(level, one, 8, 0.5);
		if (!second) end();
	}

	/** Out of all of his body. */
	private void spikes(ServerLevel level) {
		getNavigation().stop();
		if (clock % 4 == 0) cloud(level, position(), 10);
		if (clock < SPIKES) return;
		playSound(SoundEvents.TRIDENT_THROW.value(), 1.3f, 0.5f);
		double reach = second ? 6.5 : 5.5;
		Vec3 middle = getBoundingBox().getCenter();
		SymbioteFx.show(level, SymbioteFx.Kind.SPIKES, this, null, middle, middle.add(reach, 0, 0), 14);
		for (LivingEntity one : Combat.inRadius(this, position(), reach)) wound(level, one, 9, 1);
		end();
	}

	/** An arm that grows out to somebody far away and pulls them in. */
	private void lash(ServerLevel level, LivingEntity target) {
		sight(target, LASH);
		Vec3 from = position().add(0, 1.4, 0), to = aim.add(0, 1, 0), way = to.subtract(from);
		if (clock == LASH - GROWS) SymbioteFx.show(level, SymbioteFx.Kind.LASH, this, null, from, to, GROWS + 6); // where they stood: one may step aside
		if (clock < LASH) return;
		playSound(SoundEvents.FISHING_BOBBER_THROW, 1.3f, 0.4f);
		if (target.position().distanceTo(aim) < 1.6 && hasLineOfSight(target) && target.hurtServer(level, damageSources().mobAttack(this), 6)) {
			Combat.knock(target, position().subtract(target.position()), Math.min(1.8, way.length() * 0.16), 0.35);
		}
		end();
	}
}
