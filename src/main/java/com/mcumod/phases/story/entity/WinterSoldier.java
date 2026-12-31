package com.mcumod.phases.story.entity;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.winter.WinterNights;
import com.mcumod.phases.winter.WinterRules;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The ghost story of S.H.I.E.L.D.: seen from afar first, gone as soon as he is looked at; then he comes for good. The rifle from afar, the knife, and an arm
 * of metal that catches a shield and throws it back. He does not die: he kneels, and whoever beat him decides what becomes of him.
 */
public class WinterSoldier extends StoryBoss {

	private static final int RIFLE = 0xFFC46B, SMOKE = 0x3E4248, SIGN = 16, APART = 4, KNIFE_SIGN = 13, PUNCH_SIGN = 15, CATCHES = 160, CLOSES = 50;
	private static final float SHOT = 4.5f, KNIFE = 8, PUNCH = 9, BACK = 8;
	private static final double ARM = 3.4;

	/** Whom he watches from afar, or null; how long he has been seen, and how long he has been there. */
	private UUID watched;
	private int seen, there;
	/** Ticks he has left on his knees. */
	private int kneels;
	private long caught = -CATCHES;
	/** Whether the next blow is to be struck from close by. */
	private boolean closes;

	public WinterSoldier(EntityType<? extends WinterSoldier> type, Level level) {
		super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarColor.RED);
		hold(StoryItems.HYDRA_RIFLE);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, WinterRules.health(1)).add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.36)
				.add(Attributes.ATTACK_DAMAGE, KNIFE).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	protected String alerts() {
		return "winter_soldier";
	}

	@Override
	protected int light() {
		return SMOKE;
	}

	@Override
	protected double healthFor(int players) {
		return WinterRules.health(players);
	}

	@Override
	protected int restNow() {
		return second ? 16 : 26;
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < OPEN_AIR;
	}

	/** Out of smoke, not out of nowhere. */
	@Override
	protected void leap(ServerLevel level, Vec3 to) {
		smoke(level);
		teleportTo(to.x, to.y, to.z);
		smoke(level);
	}

	private void smoke(ServerLevel level) {
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.9, getZ(), 26, 0.4, 0.7, 0.4, 0.02);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.9, getZ(), 30, 0.4, 0.8, 0.4, 0.03);
		playSound(SoundEvents.FIRE_EXTINGUISH, 0.7f, 0.6f);
	}

	private void leave(ServerLevel level) {
		smoke(level);
		discard();
	}

	// ------------------------------------------------------------------------------------------------ from afar

	/** Stands there and looks at that one, no more. */
	public void watch(ServerPlayer player) {
		watched = player.getUUID();
		bar.setVisible(false);
	}

	/** Whether he only shows himself. */
	public boolean isWatching() {
		return watched != null;
	}

	public boolean isKneeling() {
		return kneels > 0;
	}

	/** Nobody said anything: he goes. */
	public void standUp() {
		if (kneels > 0) kneels = 1;
	}

	@Override
	protected boolean waits(ServerLevel level) {
		if (kneels > 0) {
			getNavigation().stop();
			if (kneels % 20 == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 2, getZ(), 2, 0.2, 0.1, 0.2, 0);
			if (--kneels == 0) {
				for (ServerPlayer player : level.players()) if (hasFought(player) && player.distanceTo(this) < ARENA) player.sendOverlayMessage(Component.translatable("message.mcu.winter_soldier.gone"));
				leave(level);
			}
			return true;
		}
		if (watched == null) return false;
		getNavigation().stop();
		if (!(level.getServer().getPlayerList().getPlayer(watched) instanceof ServerPlayer player) || player.level() != level || ++there > WinterRules.STAYS || !Stories.takesPart(player)) {
			leave(level);
			return true;
		}
		getLookControl().setLookAt(player, 60, 60);
		// What gives him away: moonlight on metal, and the bolt of a rifle.
		if (there % 14 == 0) level.sendParticles(player, ParticleTypes.END_ROD, true, true, getX(), getY() + 1.3, getZ(), 1, 0.1, 0.1, 0.1, 0);
		if (there % 70 == 10) level.playSound(null, getX(), getY(), getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), getSoundSource(), 3.5f, 0.7f);
		Vec3 to = getBoundingBox().getCenter().subtract(player.getEyePosition());
		boolean looked = to.normalize().dot(player.getLookAngle()) > WinterRules.LOOKED_AT && player.hasLineOfSight(this);
		seen = looked ? seen + 1 : Math.max(0, seen - 1);
		if (!WinterRules.goes(seen, to.length())) return true;
		leave(level);
		WinterNights.seen(player);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ the fight

	/** One time in two he walks up to whoever he fights, for the arm. */
	@Override
	protected void end() {
		super.end();
		closes = random.nextFloat() < (second ? 0.65f : 0.5f);
	}

	@Override
	protected void follow(ServerLevel level, LivingEntity target, boolean seen) {
		if (!closes || rest > 8) {
			super.follow(level, target, seen);
			return;
		}
		if (distanceTo(target) < 2.2) getNavigation().stop();
		else if (tickCount % 4 == 0) getNavigation().moveTo(target, 1.35);
	}

	@Override
	protected void strike(double away) {
		if (closes && away < 3) begin(THROW);
		else if (closes && rest > -CLOSES) return; // still on his way
		else if (away < 4.2) begin(random.nextInt(4) == 0 ? WIND_UP : THROW);
		else if (away < 10 && before != WIND_UP) begin(WIND_UP);
		else begin(VOLLEY);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case VOLLEY -> volley(level, target);
			case WIND_UP, LUNGE -> rush(level, target, KNIFE_SIGN, KNIFE);
			case THROW -> punch(level, target);
			default -> end();
		}
	}

	private void volley(ServerLevel level, LivingEntity target) {
		int shot = clock - SIGN;
		if (shot < 0 || shot % APART == 1) aim = target.getBoundingBox().getCenter();
		face(aim);
		if (shot < 0 || shot % APART != APART - 1) return;
		EnergyBolt.fire(level, this, muzzle(), aim, 2.2, SHOT, 0, RIFLE).volley(1);
		playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 1f, 1.5f);
		if (shot / APART + 1 >= (second ? 7 : 4)) end();
	}

	/** The arm of metal, straight ahead: no guard holds. */
	private void punch(ServerLevel level, LivingEntity target) {
		getNavigation().stop();
		if (clock < PUNCH_SIGN - 4) aim = target.position();
		face(aim.add(0, 1.2, 0));
		if (clock < PUNCH_SIGN) return;
		swing(InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.IRON_GOLEM_ATTACK, 1f, 0.8f);
		for (LivingEntity one : Combat.inCone(this, ARM, 50)) {
			WinterRules.breakGuard(one);
			if (one.hurtServer(level, damageSources().mobAttack(this), PUNCH)) Combat.knock(one, one.position().subtract(position()), 1.5, 0.4);
		}
		end();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		if (kneels > 0) return false;
		if (watched != null) { // shot at from afar: seen, then
			if (source.getEntity() instanceof ServerPlayer player && player.getUUID().equals(watched)) seen = WinterRules.SEEN;
			return false;
		}
		if (source.getDirectEntity() instanceof ReturningWeapon thrown && !thrown.isReturning() && action() != AWAKEN && level.getGameTime() - caught > CATCHES) {
			caught = level.getGameTime();
			swing(InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
			playSound(SoundEvents.ANVIL_LAND, 0.6f, 1.7f);
			thrown.sentBack(this, BACK);
			return false;
		}
		return super.hurtServer(level, source, amount);
	}

	/** He does not: on his knees, for as long as it takes to say something to him. */
	@Override
	public void die(DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
			super.die(source);
			return;
		}
		if (kneels > 0) return;
		setHealth(1);
		kneels = WinterRules.KNEELS;
		bar.setVisible(false);
		setDeltaMovement(Vec3.ZERO);
		act(KNEEL);
		honour(level);
		Alerts.around(level, position(), ARENA + 8, new Alert(Component.translatable("alert.mcu.winter_soldier_3"), Component.translatable("alert.mcu.winter_soldier_3.text"), Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 120));
		for (ServerPlayer player : List.copyOf(level.players())) if (hasFought(player) && player.distanceTo(this) < ARENA) WinterNights.beaten(player);
	}

	@Override
	protected void leaves(ServerPlayer player) {
		player.sendOverlayMessage(Component.translatable("message.mcu.winter_soldier.gone"));
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (kneels <= 0 || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
		if (!(player instanceof ServerPlayer visitor) || !(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(visitor) || !hasFought(visitor)) return InteractionResult.PASS;
		List<ServerPlayer> all = level.players().stream().filter(p -> hasFought(p) && p.distanceTo(this) < ARENA).toList();
		WinterNights.decided(visitor, all, this);
		leave(level);
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean isPushable() {
		return kneels <= 0 && watched == null && super.isPushable();
	}
}
