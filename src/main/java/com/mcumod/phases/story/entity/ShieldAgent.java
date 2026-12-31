package com.mcumod.phases.story.entity;

import java.util.UUID;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.item.StoryItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Agents of S.H.I.E.L.D.: they shoot whatever is hostile, HYDRA first, and no player who is not of HYDRA. Those who guard a place of theirs let everybody
 * in as well, but answer whoever hits them, for as long as it lasts.
 */
public class ShieldAgent extends Trooper {

	private static final int LINES = 4, STAYS = 1200, GUARD_LINES = 5, GRUDGE = 400, CHASE = 24;

	/** One who was brought back: goes home after that long. 0 for those who stay. */
	private int leaves;
	private boolean guard;
	/** The one who struck them, as long as they answer. */
	private LivingEntity answered;
	/** The player who called for help, or null: gone with them. */
	private UUID caller;

	public ShieldAgent(EntityType<? extends ShieldAgent> type, Level level) {
		super(type, level);
		hold(StoryItems.SHIELD_PISTOL);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 36).add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new ShootGoal(this, AIM, 12, 22, 1.1, 18));
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class));
		targetSelector.addGoal(1, new Answer());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, HydraAgent.class, true));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, true, (e, level) -> e instanceof Enemy));
	}

	/** Stands there, and comes back there. */
	public void guards(BlockPos post, int radius) {
		guard = true;
		setHomeTo(post, radius);
	}

	/** Only the player who hit them, only them, and not for ever nor to the end of the world. Their target is not asked for: whether it may be one is asked here. */
	private boolean minds(LivingEntity by) {
		return guard && by instanceof Player player && !Sides.areComrades(this, player) && (by == getLastHurtByMob() || by == answered) && tickCount - getLastHurtByMobTimestamp() < GRUDGE && by.blockPosition().closerThan(getHomePosition(), CHASE);
	}

	private final class Answer extends HurtByTargetGoal {
		Answer() {
			super(ShieldAgent.this);
		}

		@Override
		public boolean canUse() {
			return minds(getLastHurtByMob()) && super.canUse();
		}

		@Override
		public void start() {
			answered = getLastHurtByMob();
			super.start();
		}

		@Override
		public boolean canContinueToUse() {
			return minds(getTarget()) && super.canContinueToUse();
		}

		@Override
		public void stop() {
			super.stop();
			answered = null;
			setLastHurtByMob(null);
		}
	}

	/** In the place of somebody who has just come to. */
	static ShieldAgent freed(ServerLevel level, Trooper from) {
		ShieldAgent agent = new ShieldAgent(StoryEntities.SHIELD_AGENT, level);
		agent.looksLike(from);
		agent.snapTo(from.getX(), from.getY(), from.getZ(), from.getYRot(), 0);
		agent.setYHeadRot(from.getYHeadRot());
		agent.setYBodyRot(from.yBodyRot);
		agent.setHomeTo(from.blockPosition(), 6);
		agent.leaves = STAYS;
		level.addFreshEntity(agent);
		return agent;
	}

	/** Out of the smoke, next to whoever asked. One at a time. */
	public static void called(ServerLevel level, ServerPlayer by, int ticks) {
		for (ShieldAgent old : level.getEntities(StoryEntities.SHIELD_AGENT, a -> by.getUUID().equals(a.caller))) old.leave(level);
		ShieldAgent agent = new ShieldAgent(StoryEntities.SHIELD_AGENT, level);
		Vec3 aside = Vec3.directionFromRotation(0, by.getYRot() + 90).scale(1.5);
		agent.snapTo(by.getX() + aside.x, by.getY(), by.getZ() + aside.z, by.getYRot(), 0);
		if (!level.noCollision(agent)) agent.snapTo(by.getX(), by.getY(), by.getZ(), by.getYRot(), 0);
		agent.caller = by.getUUID();
		agent.leaves = ticks;
		level.addFreshEntity(agent);
	}

	private void leave(ServerLevel level) {
		level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.01);
		discard();
	}

	/** Only passing through: never found again where the player was when the game stopped. */
	@Override
	public boolean shouldBeSaved() {
		return caller == null && super.shouldBeSaved();
	}

	/** A word to those around. */
	void thank() {
		Component line = Component.translatable("message.mcu.freed_agent." + random.nextInt(LINES));
		if (level() instanceof ServerLevel level) for (ServerPlayer player : level.players()) if (player.distanceTo(this) < 14) player.sendOverlayMessage(line);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (caller != null) {
			if (!(level.getEntity(caller) instanceof ServerPlayer by)) {
				leave(level);
				return;
			}
			if (tickCount % 20 == 0) setHomeTo(by.blockPosition(), 8);
		}
		if (leaves == 0 || --leaves > 0) return;
		leave(level);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("leaves", leaves);
		output.putBoolean("guard", guard);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		leaves = input.getIntOr("leaves", 0);
		guard = input.getBooleanOr("guard", false);
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	public Side side() {
		return Side.SHIELD;
	}

	/** A player called this one: their comrades are not to be shot for them, whichever side they are on. */
	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		if (super.considersEntityAsAlly(other)) return true;
		return caller != null && MindControl.masterOf(this) == null && level().getPlayerByUUID(caller) instanceof Player by && Sides.areComrades(other, by);
	}

	/** Of the players, only those their side is after, and whoever struck one who guards a place; none for those who came to help one. */
	@Override
	public boolean canAttack(LivingEntity target) {
		if (target instanceof Player player && MindControl.masterOf(this) == null && (caller != null || !Sides.areFoes(this, player) && !minds(player))) return false;
		return super.canAttack(target);
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (!(level() instanceof ServerLevel level)) return;
		EnergyBolt.fire(level, this, muzzle(), at, 1.9, 5, 0, EnergyBolt.SHIELD);
		level.playSound(null, blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, getSoundSource(), 0.6f, 1.5f);
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || getTarget() != null) return super.mobInteract(player, hand);
		if (player instanceof ServerPlayer visitor) visitor.sendOverlayMessage(Component.translatable(guard ? "message.mcu.camp_agent." + random.nextInt(GUARD_LINES) : "message.mcu.shield_agent." + random.nextInt(LINES)));
		return InteractionResult.SUCCESS;
	}
}
