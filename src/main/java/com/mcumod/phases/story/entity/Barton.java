package com.mcumod.phases.story.entity;

import com.mcumod.phases.hawkeye.ArrowKind;
import com.mcumod.phases.hawkeye.Clay;
import com.mcumod.phases.hawkeye.HawkArrow;
import com.mcumod.phases.hawkeye.HawkeyeItems;
import com.mcumod.phases.hawkeye.HomingRules;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.Hosts;
import com.mcumod.phases.story.world.Post;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Clint Barton, on the roof of an outpost: he sees better from a distance. He throws targets in the air for whoever wants his bow, and never leaves his roof. */
public class Barton extends OutpostHero {

	/** What the missions call him. */
	public static final String ID = "clint_barton";
	/** What brings him. */
	public static final String AFTER = "mcu:hydra/signal";
	private static final String CLAYS = Goal.deed(Goal.Kind.USE, Clay.ID), LENT = "mcu:barton_bow";
	private static final int LINES = 4, EVERY = 70, NEAR = 24, AIMS = 14, RESTS = 26;
	private static final float SHOT = 8;
	private static final double RANGE = 34;

	public Barton(EntityType<? extends Barton> type, Level level) {
		super(type, level);
		hold(HawkeyeItems.BOW);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, 0.33)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, RANGE);
	}

	/** He sees far from up there. */
	@Override
	protected int reach() {
		return (int) RANGE;
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(2, new Shoot());
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
		if (Sides.side(player) == Side.HYDRA) Stories.hear(visitor, getDisplayName(), "story.mcu.clint_barton.hydra");
		else if (!Stories.progress(visitor).isDone(AFTER)) Stories.hear(visitor, getDisplayName(), "story.mcu.clint_barton.early");
		else {
			Stories.met(visitor, Post.SHIELD_OUTPOST.structure());
			Stories.talk(visitor, ID, getDisplayName(), LINES);
			if (Stories.seeks(visitor, CLAYS)) lend(visitor);
		}
		return InteractionResult.SUCCESS;
	}

	/** An ordinary bow, once, for whoever comes without any. */
	private static void lend(ServerPlayer player) {
		if (player.getInventory().contains(stack -> stack.getItem() instanceof ProjectileWeaponItem) || !Stories.giveOnce(player, LENT)) return;
		for (ItemStack stack : List.of(new ItemStack(Items.BOW), new ItemStack(Items.ARROW, 32))) if (!player.getInventory().add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (isRemoved()) return;
		if (tickCount % EVERY == 0 && getTarget() == null && level.players().stream().anyMatch(p -> p.distanceTo(this) < NEAR && Sides.side(p) != Side.HYDRA && Stories.seeks(p, CLAYS))) {
			swing(InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
			Clay.launch(level, this);
		}
		// Nobody climbs for him: pushed off his roof, he is back on it once nobody looks.
		if (hasHome() && tickCount % 20 == 0 && getY() < getHomePosition().getY() - 1.5) {
			Vec3 post = Vec3.atBottomCenterOf(getHomePosition());
			if (!Hosts.isSeen(level.players(), position()) && !Hosts.isSeen(level.players(), post)) teleportTo(post.x, post.y, post.z);
		}
	}

	/** From where he stands, whatever comes; his arrows look for it. */
	private final class Shoot extends net.minecraft.world.entity.ai.goal.Goal {

		private int aiming = -1, rest;

		Shoot() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return getTarget() != null && getTarget().isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			aiming = -1;
			act(NONE);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null || !(level() instanceof ServerLevel level)) return;
			getNavigation().stop();
			getLookControl().setLookAt(target, 40, 40);
			if (rest > 0) rest--;
			if (aiming < 0) {
				if (rest > 0 || distanceTo(target) > RANGE || !getSensing().hasLineOfSight(target)) return;
				aiming = 0;
				act(AIM);
			}
			if (++aiming < AIMS) return;
			aiming = -1;
			rest = RESTS;
			act(NONE);
			HawkArrow arrow = new HawkArrow(level, Barton.this, ArrowKind.PLAIN, target, SHOT);
			Vec3 way = target.getBoundingBox().getCenter().subtract(arrow.position());
			arrow.shoot(way.x, way.y, way.z, (float) HomingRules.SPEED, 0);
			level.addFreshEntity(arrow);
			playSound(SoundEvents.ARROW_SHOOT, 1f, 1.2f);
		}
	}
}
