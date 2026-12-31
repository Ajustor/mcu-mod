package com.mcumod.phases.rival;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.winter.WinterRules;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Karl Mordo, for the mystic arts: he walks on air, shuts portals and breaks shields. */
public class Mordo extends Rival {

	private static final int STAFF = 13, BOLT = 16, APART = 6, SHUT = 20;
	/** How high above whoever he fights he never goes, and from where the air holds him. */
	private static final double CLIMBS = 2.5, OPENS = 14;

	public Mordo(EntityType<? extends Mordo> type, Level world) {
		super(type, world, RivalKind.MORDO);
	}

	@Override
	protected void strike(double away) {
		if (before != BURST && getTarget() instanceof ServerPlayer player && SlingPortal.exitsNear(player, OPENS).size() + SlingPortal.exitsNear(player, OPENS).size() > 0) begin(BURST);
		else if (away < 3.4) begin(THROW);
		else if (away > 5 || rest < -40) begin(VOLLEY);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		walkOnAir(level, target);
		switch (action()) {
			case THROW -> staff(level, target);
			case VOLLEY -> bolts(level, target);
			case BURST -> shut(level, here);
			default -> end();
		}
	}

	@Override
	protected void follow(ServerLevel level, LivingEntity target, boolean seen) {
		if (!walkOnAir(level, target)) super.follow(level, target, seen);
	}

	/** The Vaulting Boots: a step on nothing at each step, as high as whoever he fights. @return whether he is up there */
	private boolean walkOnAir(ServerLevel level, LivingEntity target) {
		double higher = target.getY() - getY();
		boolean up = higher > CLIMBS || isNoGravity() && (!onGround() || higher > 0.5) && target.getY() - level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, blockPosition().getX(), blockPosition().getZ()) > 1.5;
		setNoGravity(up);
		if (!up) return false;
		getNavigation().stop();
		Vec3 to = target.position().add(0, 0.3, 0).subtract(position());
		double away = to.horizontalDistance();
		Vec3 flat = to.multiply(1, 0, 1).normalize().scale(away > 6 ? 0.32 : away < 3 ? -0.1 : 0.12);
		setDeltaMovement(getDeltaMovement().scale(0.6).add(flat.scale(0.4)).add(0, Math.clamp(higher * 0.06, -0.2, 0.22), 0));
		fallDistance = 0;
		if (tickCount % 6 == 0) {
			level.sendParticles(ParticleTypes.WAX_OFF, getX(), getY(), getZ(), 7, 0.25, 0.02, 0.25, 0);
			playSound(SoundEvents.AMETHYST_BLOCK_STEP, 0.7f, 1.3f);
		}
		return true;
	}

	/** The Staff of the Living Tribunal: no shield is one, of wood nor of light. */
	private void staff(ServerLevel level, LivingEntity target) {
		sight(target, STAFF);
		if (clock < STAFF) return;
		swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.TRIDENT_HIT, 1f, 0.8f);
		for (LivingEntity one : Combat.inCone(this, 4.4, 60)) {
			WinterRules.breakGuard(one);
			if (one.hurtServer(level, damageSources().mobAttack(this), blow(8))) Combat.knock(one, one.position().subtract(position()), 0.9, 0.35);
			level.sendParticles(ParticleTypes.ENCHANTED_HIT, one.getX(), one.getY() + 1, one.getZ(), 12, 0.3, 0.5, 0.3, 0.2);
		}
		end();
	}

	private void bolts(ServerLevel level, LivingEntity target) {
		int shot = clock - BOLT;
		if (shot < 0 || shot % APART == 1) aim = target.getBoundingBox().getCenter();
		face(aim);
		if (shot < 0 || shot % APART != APART - 1) return;
		swing(shot / APART % 2 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
		EnergyBolt.fire(level, this, getEyePosition().add(getLookAngle().scale(0.8)), aim, 1.7, blow(5), 0, RivalKind.MORDO.light()).volley(1);
		playSound(SoundEvents.EVOKER_CAST_SPELL, 0.8f, 1.4f);
		if (shot / APART + 1 >= (second ? 5 : 3)) end();
	}

	/** "The bill comes due": every door they opened around him closes. */
	private void shut(ServerLevel level, List<ServerPlayer> here) {
		getNavigation().stop();
		if (clock % 4 == 0) level.sendParticles(ParticleTypes.WAX_OFF, getX(), getY() + 1.4, getZ(), 12, 0.7, 0.7, 0.7, 0);
		if (clock < SHUT) return;
		for (ServerPlayer player : here) SlingPortal.closeNear(player, OPENS);
		playSound(SoundEvents.BEACON_DEACTIVATE, 1f, 1.4f);
		Combat.shockwave(this, damageSources().mobAttack(this), position(), 4, blow(3), 0.9, one -> { });
		end();
	}
}
