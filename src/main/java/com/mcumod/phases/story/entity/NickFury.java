package com.mcumod.phases.story.entity;

import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.side.Vows;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Post;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The director of S.H.I.E.L.D. He waits in his outposts, or turns up when one pages him, and tells what must be done. */
public class NickFury extends Trooper {

	/** What the missions call him. */
	public static final String ID = "nick_fury";
	private static final int STAYS = 2400, NEAR = 40;

	/** Paged: gone again after that long. 0 for those who stay. */
	private int leaves;

	public NickFury(EntityType<? extends NickFury> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 14f, 1f));
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	public Side side() {
		return Side.SHIELD;
	}

	/** Turns up behind that player. @return why not, or null */
	public static String page(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!level.getEntities(StoryEntities.NICK_FURY, e -> e.isAlive() && e.distanceTo(player) < NEAR).isEmpty()) return "message.mcu.fury_here";
		Vec3 back = Vec3.directionFromRotation(0, player.getYRot()).scale(-5);
		Vec3 spot = Garrison.spot(level, player.position().add(back), 0, 4, 40);
		if (spot == null) spot = Garrison.spot(level, player.position(), 2, 8, 60);
		if (spot == null) return "message.mcu.fury_nowhere";
		NickFury fury = new NickFury(StoryEntities.NICK_FURY, level);
		Vec3 to = player.position().subtract(spot);
		float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		fury.snapTo(spot.x, spot.y, spot.z, yaw, 0);
		fury.setYHeadRot(yaw);
		fury.setYBodyRot(yaw);
		fury.leaves = STAYS;
		level.addFreshEntity(fury);
		return null;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (leaves == 0 || --leaves > 0) return;
		if (level.hasNearbyAlivePlayer(getX(), getY(), getZ(), 6)) {
			leaves = 100; // not in the middle of a talk
			return;
		}
		level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.01);
		discard();
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (Sides.side(player) == Side.HYDRA) {
			if (player instanceof ServerPlayer spy) Stories.hear(spy, getDisplayName(), "story.mcu.nick_fury.hydra");
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer visitor) {
			Stories.met(visitor, Post.SHIELD_OUTPOST.structure());
			if (Vows.isBack(visitor)) Stories.hear(visitor, getDisplayName(), "story.mcu.nick_fury.back");
			Stories.talk(visitor, ID, getDisplayName());
			Contracts.met(visitor, ID);
			Stories.lend(visitor, getDisplayName());
			if (leaves > 0) leaves = Math.max(leaves, 600);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, amount);
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("leaves", leaves);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		leaves = input.getIntOr("leaves", 0);
	}

}
