package com.mcumod.phases.dormammu.entity;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.dormammu.DormammuItems;
import com.mcumod.phases.invasion.entity.Flight;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Garrison;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * He stole the pages, and waits in the mirror. Rows of blades that come out of the ground, a fold of the ground itself, a rush with a
 * blade in each hand; once he is half beaten, more of each, and his own come to help. With him falls what keeps the way to the dark shut.
 */
public class Kaecilius extends StoryBoss {

	public static final int BLADES = 53, FOLD = 54, CALL = 55;
	private static final int LIGHT = 0xB48CFF;

	public Kaecilius(EntityType<? extends Kaecilius> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarColor.PURPLE);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, KaeciliusRules.HEALTH).add(Attributes.ARMOR, 5).add(Attributes.MOVEMENT_SPEED, 0.33)
				.add(Attributes.ATTACK_DAMAGE, KaeciliusRules.RUSH).add(Attributes.FOLLOW_RANGE, 36).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.STEP_HEIGHT, 1.1);
	}

	/** Comes to meet whoever is there, unless he already does. */
	public static boolean meet(ServerLevel level, Vec3 around) {
		if (!level.getEntitiesOfClass(Kaecilius.class, new AABB(around, around).inflate(64), LivingEntity::isAlive).isEmpty()) return false;
		Vec3 at = Garrison.spot(level, around, 7, 12, 60);
		Kaecilius one = at == null ? null : DormammuEntities.KAECILIUS.create(level, EntitySpawnReason.EVENT);
		if (one == null) return false;
		one.snapTo(at.x, at.y, at.z, Flight.yaw(around.subtract(at)), 0);
		one.setYHeadRot(one.getYRot());
		one.setYBodyRot(one.getYRot());
		one.setHomeTo(BlockPos.containing(around), 16);
		one.awaken();
		level.addFreshEntity(one);
		one.tell("alert.mcu.kaecilius", Alert.HOSTILE, SoundEvents.EVOKER_PREPARE_SUMMON, 120);
		return true;
	}

	private void tell(String key, int colour, SoundEvent sound, int ticks) {
		if (level() instanceof ServerLevel level) Alerts.around(level, position(), ARENA + 14, new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, sound, ticks));
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	protected boolean isStranger() {
		return true;
	}

	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		if (Zealot.isOne(other)) return MindControl.masterOf((LivingEntity) other) == null;
		return !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	@Override
	protected String alerts() {
		return "kaecilius";
	}

	@Override
	protected int light() {
		return LIGHT;
	}

	@Override
	protected double healthFor(int players) {
		return KaeciliusRules.health(players);
	}

	@Override
	protected int restNow() {
		return KaeciliusRules.rest(second);
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < OPEN_AIR;
	}

	// ------------------------------------------------------------------------------------------------ the fight

	@Override
	protected void strike(double away) {
		double over = getTarget() == null ? 0 : getTarget().getY() - getY();
		int company = level().getEntitiesOfClass(Zealot.class, getBoundingBox().inflate(32), LivingEntity::isAlive).size();
		int next = KaeciliusRules.choose(before, away, over, second, company, random.nextDouble());
		begin(next);
		playSound(switch (next) {
			case BLADES -> SoundEvents.AMETHYST_BLOCK_RESONATE;
			case FOLD -> SoundEvents.EVOKER_PREPARE_ATTACK;
			case CALL -> SoundEvents.EVOKER_PREPARE_SUMMON;
			case THROW -> SoundEvents.AMETHYST_BLOCK_RESONATE;
			default -> SoundEvents.ILLUSIONER_PREPARE_BLINDNESS;
		}, 1.4f, next == FOLD ? 0.6f : 1f);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case BLADES -> blades(level, target);
			case FOLD -> fold(level, target);
			case WIND_UP, LUNGE -> rush(level, target, KaeciliusRules.RUSH_SIGN, KaeciliusRules.RUSH);
			case CALL -> call(level, target);
			case THROW -> hurl(level, target);
			default -> end();
		}
	}

	private float towards(LivingEntity target) {
		return Flight.yaw(target.position().subtract(position()));
	}

	/** They are set the moment he raises his hands: between two rows one is safe. */
	private void blades(ServerLevel level, LivingEntity target) {
		if (clock == 1) {
			aim = target.position();
			float middle = towards(target);
			for (int i = 0; i < KaeciliusRules.rows(second); i++) BladeRow.draw(level, this, position(), middle + KaeciliusRules.fan(i, second), KaeciliusRules.BLADES_SIGN);
		}
		face(aim.add(0, 1.4, 0));
		if (clock >= KaeciliusRules.BLADES_SIGN + 12) end();
	}

	private void fold(ServerLevel level, LivingEntity target) {
		if (clock == 1) {
			aim = target.position();
			GroundFold.lift(level, this, position(), towards(target));
		}
		// The second one comes across, when the first has gone by.
		if (second && clock == 24) GroundFold.lift(level, this, position(), towards(target));
		face(aim.add(0, 1, 0));
		if (clock >= KaeciliusRules.FOLD_SIGN + (second ? 34 : 14)) end();
	}

	/** The same splinter as his adepts, seen coming as theirs is. */
	private void hurl(ServerLevel level, LivingEntity target) {
		if (clock <= Zealot.THROW_SIGN - 4) aim = target.getBoundingBox().getCenter();
		face(aim);
		if (clock < Zealot.THROW_SIGN) return;
		Zealot.splinter(level, this, aim);
		end();
	}

	private void call(ServerLevel level, LivingEntity target) {
		face(target.getEyePosition());
		if (clock % 5 == 0) cloud(level, position(), 10);
		if (clock < KaeciliusRules.CALL_SIGN) return;
		for (int i = 0; i < KaeciliusRules.calls(fighters()); i++) {
			Vec3 at = Garrison.spot(level, position(), 3, 8, 30);
			Zealot one = at == null ? null : (i % 2 == 0 ? DormammuEntities.ZEALOT : DormammuEntities.ADEPT).create(level, EntitySpawnReason.EVENT);
			if (one == null) break;
			one.snapTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
			one.follow(getUUID());
			one.station(null, hasHome() ? getHomePosition() : blockPosition(), 16);
			one.stepOut();
			one.setTarget(target);
			level.addFreshEntity(one);
		}
		end();
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	/** Everybody who was there gets the pages he had, and the dark opens where he stood. */
	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!isDeadOrDying() || !(level() instanceof ServerLevel level)) return;
		tell("alert.mcu.kaecilius_3", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 140);
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (!Stories.takesPart(player) || player.distanceTo(this) > ARENA + 14) continue;
			if (!player.getInventory().contains(stack -> stack.is(DormammuItems.PAGES))) DormammuItems.give(player, new ItemStack(DormammuItems.PAGES));
		}
		DarkRift.beaten(level, position());
		DarkRift.open(level, position(), DarkRift.Kind.DARK, DarkRift.LONG);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ILLUSIONER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ILLUSIONER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.75f;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}
}
