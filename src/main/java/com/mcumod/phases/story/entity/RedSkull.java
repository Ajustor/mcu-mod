package com.mcumod.phases.story.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Garrison;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Johann Schmidt, master of the fortress. Every blow is announced: a volley one runs across, a charge one steps out of, marks on
 * the ground to leave, and past half of his strength the Tesseract itself, a beam one goes behind a pillar for. A shield stops
 * all but the marks. The more who fight him, the tougher he is; when nobody is left, he goes back to his throne, healed.
 */
public class RedSkull extends StoryBoss {

	/** Client only: the light of his weapon, thin while it is only a threat. */
	public static BiConsumer<RedSkull, Boolean> beam = (skull, burning) -> { };
	public static final double REACH = 20;
	private static final int BLUE = EnergyBolt.TESSERACT;

	private final List<Vec3> marks = new ArrayList<>();

	public RedSkull(EntityType<? extends RedSkull> type, Level level) {
		super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarColor.BLUE);
		hold(StoryItems.SKULL_PISTOL);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, SkullRules.HEALTH).add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, SkullRules.LUNGE).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
	}

	@Override
	public Side side() {
		return Side.HYDRA;
	}

	@Override
	protected String alerts() {
		return "red_skull";
	}

	@Override
	protected int light() {
		return BLUE;
	}

	@Override
	protected double healthFor(int players) {
		return SkullRules.health(players);
	}

	@Override
	protected int restNow() {
		return SkullRules.rest(second);
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < 9;
	}

	@Override
	protected void begin(int action) {
		marks.clear();
		super.begin(action);
	}

	@Override
	protected void end() {
		marks.clear();
		super.end();
	}

	// ------------------------------------------------------------------------------------------------ the fight

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case VOLLEY -> volley(level, target);
			case WIND_UP, LUNGE -> rush(level, target, SkullRules.LUNGE_SIGN, SkullRules.LUNGE);
			case BURST -> burst(level, here, target);
			case BEAM -> burn(level, target);
			default -> end();
		}
	}

	@Override
	protected void change(ServerLevel level) {
		if (getTarget() != null) Garrison.reinforce(level, this, getTarget(), 2);
	}

	@Override
	protected void strike(double away) {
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
}
