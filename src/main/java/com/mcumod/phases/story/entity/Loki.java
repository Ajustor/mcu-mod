package com.mcumod.phases.story.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Post;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Loki, on the terrace of his tower. Again and again he hides among doubles of himself, who do all he does and hurt nobody. They
 * are reflections: they cast no shadow and hold the scepter in the other hand. Strike the true one and they all go, and he with
 * his breath cut; strike a false one and he answers with his daggers. Past half of his strength he also reaches for the minds of
 * those who meet his eyes: one goes behind a pillar.
 */
public class Loki extends StoryBoss {

	public static final int GREEN = 0x3FD96B, GOLD = 0xE8C15A;

	private final List<LokiDouble> doubles = new ArrayList<>();
	private int split;

	public Loki(EntityType<? extends Loki> type, Level level) {
		super(type, level, BossEvent.BossBarColor.GREEN, BossEvent.BossBarColor.YELLOW);
		hold(Phase2Items.LOKI_SCEPTER);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, LokiRules.HEALTH).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.31)
				.add(Attributes.ATTACK_DAMAGE, LokiRules.STRIKE).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
	}

	@Override
	protected String alerts() {
		return "loki";
	}

	@Override
	protected int light() {
		return GREEN;
	}

	@Override
	protected double healthFor(int players) {
		return LokiRules.health(players);
	}

	@Override
	protected int restNow() {
		return LokiRules.rest(second);
	}

	/**
	 * From the terrace, and well above for those who fly. The last flight of stairs counts: his blows can throw somebody down there,
	 * and he waits for them to come up again.
	 */
	@Override
	protected boolean isLevelWith(double higher) {
		return higher > -7 && higher < 20;
	}

	@Override
	protected boolean mayStand(Vec3 at) {
		if (!hasHome()) return true;
		Vec3 home = Vec3.atBottomCenterOf(getHomePosition());
		double x = at.x - home.x, z = at.z - home.z;
		return LokiRules.holds(x, z) && !Post.isOverStairs(x, z) && Math.abs(at.y - home.y) < 3;
	}

	// ------------------------------------------------------------------------------------------------ the fight

	/** Whether there are still doubles of him about. */
	public boolean isSplit() {
		return !doubles.isEmpty();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() || doubles.isEmpty()) return;
		doubles.removeIf(LokiDouble::isRemoved);
		if (++split > LokiRules.SPLIT_LASTS && action() == NONE) dissolve();
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case THROW -> cast(level, target);
			case WIND_UP, LUNGE -> rush(level, target, LokiRules.STRIKE_SIGN, LokiRules.STRIKE);
			case SPLIT -> divide(level, target);
			case SWAY -> reach(level, here, target);
			case STAGGER -> {
				if (clock % 6 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getEyeY() + 0.4, getZ(), 4, 0.3, 0.1, 0.3, 0.05);
				if (clock >= LokiRules.STAGGERED) end();
			}
			default -> end();
		}
	}

	@Override
	protected void change(ServerLevel level) {
		dissolve();
	}

	@Override
	protected void strike(double away) {
		int next = LokiRules.choose(before, away, second, isSplit(), random.nextDouble());
		begin(next == LUNGE ? WIND_UP : next);
		switch (next) {
			case THROW -> playSound(SoundEvents.TRIDENT_RETURN, 1f, 1.5f);
			case LUNGE -> playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.8f);
			case SPLIT -> playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.4f, 1f);
			default -> {
				playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1.6f, 0.7f);
				if (level() instanceof ServerLevel level) for (ServerPlayer p : level.players()) {
					if (inArena(p)) p.sendOverlayMessage(Component.translatable("message.mcu.loki_sway"));
				}
			}
		}
	}

	/** Three daggers side by side: the hand is up for a second, and where they go is set a moment before. */
	private void cast(ServerLevel level, LivingEntity target) {
		if (clock <= LokiRules.THROW_SIGN - 4) aim = target.getBoundingBox().getCenter();
		face(aim);
		int again = second ? LokiRules.THROW_SIGN + 14 : LokiRules.THROW_SIGN;
		if (second && clock > LokiRules.THROW_SIGN && clock <= again - 4) aim = target.getBoundingBox().getCenter();
		if (clock == LokiRules.THROW_SIGN || clock == again) {
			fan(level, this, aim, LokiRules.DAGGER);
			for (LokiDouble one : doubles) one.pretend(level);
		}
		if (clock >= again) end();
	}

	/** @param damage 0 for those that are not there */
	static void fan(ServerLevel level, Trooper from, Vec3 at, float damage) {
		Vec3 way = at.subtract(from.muzzle());
		for (int i = -1; i <= 1; i++) {
			Vec3 to = way.yRot((float) Math.toRadians(i * LokiRules.FAN));
			LokiDagger.cast(level, from, from.muzzle(), from.muzzle().add(to), 1.15, damage);
		}
		from.playSound(SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.6f);
		from.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
	}

	/** In a flash there are several, all around: he is any one of them. */
	private void divide(ServerLevel level, LivingEntity target) {
		face(target.getEyePosition());
		if (clock % 3 == 0) cloud(level, position(), 10);
		if (clock < LokiRules.SPLIT_SIGN) return;
		dissolve();
		split = 0;
		Vec3 home = hasHome() ? Vec3.atBottomCenterOf(getHomePosition()) : position();
		int count = LokiRules.doubles(second, fighters());
		double[][] ring = LokiRules.ring(target.getX() - home.x, target.getZ() - home.z, count + 1, 6.5, random.nextDouble() * Math.PI);
		List<Vec3> places = new ArrayList<>();
		for (double[] at : ring) {
			Vec3 spot = stand(level, new Vec3(home.x + at[0], home.y, home.z + at[1]));
			if (spot != null && isFree(spot, places, target)) places.add(spot);
		}
		// Those there was no room for on the circle: anywhere else on the terrace.
		for (int i = 0; i < 60 && places.size() <= count; i++) {
			Vec3 at = new Vec3(home.x + (random.nextDouble() * 2 - 1) * LokiRules.EDGE, home.y, home.z + (random.nextDouble() * 2 - 1) * LokiRules.EDGE);
			if (isFree(at, places, target) && at.equals(stand(level, at))) places.add(at);
		}
		if (places.size() > 1) {
			int mine = random.nextInt(places.size());
			for (int i = 0; i < places.size(); i++) if (i != mine) doubles.add(LokiDouble.of(level, this, places.get(i), target));
			leap(level, places.get(mine));
			lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
			for (Vec3 at : places) cloud(level, at, 30);
		}
		end();
	}

	/** Neither on top of another nor on top of whoever looks for him. */
	private static boolean isFree(Vec3 at, List<Vec3> taken, LivingEntity target) {
		return at.distanceTo(target.position()) > 3 && taken.stream().noneMatch(p -> p.distanceTo(at) < 2);
	}

	private Vec3 stand(ServerLevel level, Vec3 at) {
		AABB body = new AABB(at.x - 0.4, at.y, at.z - 0.4, at.x + 0.4, at.y + 2, at.z + 0.4);
		if (mayStand(at) && level.noCollision(body) && level.getBlockState(BlockPos.containing(at).below()).isSolidRender()) return at;
		for (int i = 0; i < 6; i++) {
			Vec3 near = Garrison.spot(level, at, 1, 3.5, 6);
			if (near != null && mayStand(near)) return near;
		}
		return null;
	}

	/** Raises the scepter for all to see, then takes hold of whoever he can still look in the eyes. */
	private void reach(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		face(target.getEyePosition());
		Vec3 stone = getEyePosition().add(0, 0.9, 0);
		if (clock < LokiRules.SWAY_SIGN) {
			if (clock % 2 == 0) level.sendParticles(new DustParticleOptions(GOLD, 1.2f), true, true, stone.x, stone.y, stone.z, 4, 0.15, 0.15, 0.15, 0);
			// A thread of light to each of those he sees: it breaks as soon as one is behind something.
			if (clock % 4 == 0) for (ServerPlayer p : here) {
				if (!hasLineOfSight(p)) continue;
				Vec3 way = p.getEyePosition().subtract(stone);
				for (double at = 0.12; at < 0.9; at += 0.09) {
					Vec3 dot = stone.add(way.scale(at));
					level.sendParticles(new DustParticleOptions(EnergyBolt.TESSERACT, 0.7f), true, true, dot.x, dot.y, dot.z, 1, 0, 0, 0, 0);
				}
			}
			if (clock % 12 == 0) playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 1f, 0.6f + clock * 0.02f);
			return;
		}
		List<LivingEntity> seen = new ArrayList<>(here);
		if (!seen.contains(target)) seen.add(target);
		for (LivingEntity one : seen) {
			if (!hasLineOfSight(one) || !Combat.canHit(this, one)) continue;
			one.hurtServer(level, damageSources().indirectMagic(this, this), LokiRules.GRIP);
			one.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1), this);
			one.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2), this);
			Combat.knock(one, position().subtract(one.position()), 0.9, 0.2);
		}
		playSound(SoundEvents.EVOKER_CAST_SPELL, 1.4f, 0.7f);
		end();
	}

	// ------------------------------------------------------------------------------------------------ told apart

	/** Somebody struck a double: they hear from him, with the same warning as ever. */
	void mocked(LivingEntity by) {
		playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 1.2f);
		if (action() != NONE || by == null || !inArena(by)) return;
		setTarget(by);
		begin(THROW);
	}

	private void dissolve() {
		doubles.forEach(LokiDouble::vanish);
		doubles.clear();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && isAlive() && isSplit() && source.getEntity() instanceof LivingEntity) {
			dissolve();
			begin(STAGGER);
			playSound(SoundEvents.ILLUSIONER_HURT, 1.4f, 0.8f);
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		dissolve();
		super.die(source);
	}

	@Override
	public void remove(RemovalReason reason) {
		dissolve();
		super.remove(reason);
	}
}
