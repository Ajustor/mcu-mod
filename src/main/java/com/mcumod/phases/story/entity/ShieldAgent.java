package com.mcumod.phases.story.entity;

import com.mcumod.phases.story.item.StoryItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.phys.Vec3;

/** Agents of S.H.I.E.L.D.: they shoot whatever is hostile, HYDRA first, and never a player. */
public class ShieldAgent extends Trooper {

	private static final int LINES = 4;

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
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, HydraAgent.class, true));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, true, (e, level) -> e instanceof Enemy));
	}

	@Override
	public boolean isHydra() {
		return false;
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
		if (player instanceof ServerPlayer visitor) visitor.sendOverlayMessage(Component.translatable("message.mcu.shield_agent." + random.nextInt(LINES)));
		return InteractionResult.SUCCESS;
	}
}
