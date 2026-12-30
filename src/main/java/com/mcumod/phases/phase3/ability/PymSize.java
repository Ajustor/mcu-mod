package com.mcumod.phases.phase3.ability;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.ability.HeroStats;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Bodies made smaller or larger by Pym particles: the suit's wearer, and whoever a disc hits. The size wanted is kept with
 * the player (someone small in a hole must come back small), the rest is recomputed. Nobody grows into a wall.
 */
public final class PymSize {

	public static final int SMALL = -1, NORMAL = 0, GIANT = 1;
	public static final double SMALL_SCALE = 0.125, GIANT_SCALE = 5;
	/** How long a giant lasts, and how much longer per rank. */
	private static final int GIANT_TICKS = 500, GIANT_RANK = 100;

	private static final Identifier SIZE = McuMod.id("pym_size"), BODY = McuMod.id("pym_body"), DISC = McuMod.id("pym_disc"), RECOIL = McuMod.id("pym_recoil");
	private static final Map<ServerPlayer, Integer> GIANT_FOR = new WeakHashMap<>();
	/** Highest fall of a giant still in the air. */
	private static final Map<ServerPlayer, Double> FALLING = new WeakHashMap<>();
	/** Whoever a disc hit: the size it gives, and until when. */
	private static final Map<LivingEntity, Hit> HITS = new HashMap<>();

	private record Hit(double scale, long until) {
	}

	private PymSize() {
	}

	/** Size asked for. */
	public static int of(LivingEntity entity) {
		return entity.getAttachedOrElse(McuAttachments.PYM_SIZE, NORMAL);
	}

	public static boolean isSmall(LivingEntity entity) {
		return of(entity) == SMALL;
	}

	public static boolean isGiant(LivingEntity entity) {
		return of(entity) == GIANT;
	}

	private static double scale(int size) {
		return size == SMALL ? SMALL_SCALE : size == GIANT ? GIANT_SCALE : 1;
	}

	private static double current(LivingEntity entity, Identifier id) {
		AttributeInstance scale = entity.getAttribute(Attributes.SCALE);
		AttributeModifier modifier = scale == null ? null : scale.getModifier(id);
		return modifier == null ? 1 : 1 + modifier.amount();
	}

	/** Changes size if there is room for it, stepping aside when a wall is in the way. */
	public static boolean ask(ServerPlayer player, int size) {
		double ratio = scale(size) / current(player, SIZE);
		if (ratio > 1) {
			Vec3 at = room(player, ratio);
			if (at == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_room"));
				return false;
			}
			if (at.distanceToSqr(player.position()) > 1.0e-6) player.teleportTo(at.x, at.y, at.z);
		}
		int from = of(player);
		player.setAttached(McuAttachments.PYM_SIZE, size);
		if (size == GIANT) GIANT_FOR.put(player, 0);
		AntTactics.resized(player, from, size);
		return true;
	}

	/** Small at once, then back to the size wanted within a few ticks, by {@link #update}. */
	static void dip(ServerPlayer player) {
		set(player, SIZE, SMALL_SCALE);
	}

	/** Where this body would fit once so many times larger, as near as possible. Null if nowhere. */
	private static Vec3 room(LivingEntity entity, double ratio) {
		double width = entity.getBbWidth() * ratio, aside = (width - entity.getBbWidth()) / 2 + 0.01;
		Vec3 best = null;
		for (double up : new double[]{0.001, 0.5, 1}) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
			Vec3 at = entity.position().add(x * aside / 2, up == 0.001 ? 0 : up, z * aside / 2);
			if (best != null && best.distanceToSqr(entity.position()) <= at.distanceToSqr(entity.position())) continue;
			if (entity.level().noCollision(entity, box(entity, at, ratio))) best = at;
		}
		return best;
	}

	private static AABB box(LivingEntity entity, Vec3 feet, double ratio) {
		double half = entity.getBbWidth() * ratio / 2 - 1.0e-3;
		return new AABB(feet.x - half, feet.y + 1.0e-3, feet.z - half, feet.x + half, feet.y + entity.getBbHeight() * ratio - 1.0e-3, feet.z + half);
	}

	/** One step towards a size. Stops where there is no room. */
	private static void step(LivingEntity entity, Identifier id, double goal, double pace) {
		double now = current(entity, id);
		if (Math.abs(now - goal) < 1.0e-4) return;
		double next = goal > now ? Math.min(goal, now * pace) : Math.max(goal, now / pace);
		if (next > now && room(entity, next / now) == null) return;
		set(entity, id, next);
	}

	private static void set(LivingEntity entity, Identifier id, double scale) {
		AttributeInstance attribute = entity.getAttribute(Attributes.SCALE);
		if (attribute == null) return;
		if (Math.abs(scale - 1) < 1.0e-4) attribute.removeModifier(id);
		else attribute.addOrUpdateTransientModifier(new AttributeModifier(id, scale - 1, Operation.ADD_MULTIPLIED_TOTAL));
	}

	/** Back in the world as one left it, before the walls around notice. */
	public static void joined(ServerPlayer player) {
		if (isSmall(player)) set(player, SIZE, SMALL_SCALE);
		else if (isGiant(player)) player.setAttached(McuAttachments.PYM_SIZE, NORMAL);
	}

	/** Every tick. */
	static void update(ServerPlayer player) {
		int size = of(player);
		// The suit of the Wasp makes nobody a giant, not even one who changes suits up there.
		if (size != NORMAL && !AntAbilities.able(player) || size == GIANT && !AntAbilities.suited(player)) {
			player.setAttached(McuAttachments.PYM_SIZE, NORMAL);
			size = NORMAL;
		}
		if (size == GIANT) {
			int since = GIANT_FOR.merge(player, 1, Integer::sum);
			if (since > (GIANT_TICKS + GIANT_RANK * com.mcumod.core.progression.HeroPowers.rank(player, AntAbilities.ENDURANCE)) * AntTactics.lasts(player)) {
				// Too long at that size wears one out.
				player.setAttached(McuAttachments.PYM_SIZE, NORMAL);
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 1, false, false, true));
				player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0, false, false, true));
				size = NORMAL;
			}
		}
		step(player, SIZE, AntTactics.isPassing(player) ? SMALL_SCALE : scale(size), size == GIANT || current(player, SIZE) > 1 ? 1.16 : 1.42);
		body(player, size);
		if (size == GIANT) stomp(player);
		else FALLING.remove(player);
		if (size == SMALL && player.tickCount % 10 == 0) lost(player);
	}

	/** What the game does not derive from the size by itself. */
	private static void body(ServerPlayer player, int size) {
		boolean small = size == SMALL, giant = size == GIANT;
		// A grown man's strength on a needle's point.
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, BODY, size != NORMAL, small ? 4 : 11, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, BODY, size != NORMAL, small ? AntTactics.quick(player) - 0.3 : AntTactics.strides(player), Operation.ADD_MULTIPLIED_BASE);
		double recoil = AntTactics.recoil(player);
		HeroStats.set(player, Attributes.ATTACK_KNOCKBACK, RECOIL, recoil > 0, recoil, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.FALL_DAMAGE_MULTIPLIER, BODY, size != NORMAL, -1, Operation.ADD_MULTIPLIED_TOTAL);
		HeroStats.set(player, Attributes.JUMP_STRENGTH, BODY, giant, 0.3, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.STEP_HEIGHT, BODY, giant, 1.9, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ENTITY_INTERACTION_RANGE, BODY, giant, 8, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.BLOCK_INTERACTION_RANGE, BODY, giant, 8, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.KNOCKBACK_RESISTANCE, BODY, giant, 1, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ATTACK_KNOCKBACK, BODY, giant, 2, Operation.ADD_VALUE);
		// The same share of a larger life: growing neither heals nor hurts.
		float before = player.getMaxHealth(), share = player.getHealth() / before;
		HeroStats.set(player, Attributes.MAX_HEALTH, BODY, giant, 20, Operation.ADD_VALUE);
		if (player.getMaxHealth() != before && player.isAlive()) player.setHealth(Math.min(1f, share) * player.getMaxHealth());
	}

	private static void stomp(ServerPlayer player) {
		if (!player.onGround()) {
			FALLING.merge(player, player.fallDistance, Math::max);
			return;
		}
		Double fallen = FALLING.remove(player);
		if (fallen != null && fallen > 1.2) AntAbilities.stomp(player, Math.min(1, fallen / 5));
	}

	/** Those who hunted the player lose sight of something that small. */
	private static void lost(ServerPlayer player) {
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(40), m -> m.getTarget() == player)) {
			if (mob.distanceTo(player) > 5) mob.setTarget(null);
		}
	}

	/** A disc: another size for a while, with the strength that goes with it. */
	public static void hit(LivingEntity target, double scale, int ticks) {
		HITS.put(target, new Hit(scale, target.level().getGameTime() + ticks));
	}

	static void updateHits() {
		for (Map.Entry<LivingEntity, Hit> entry : List.copyOf(HITS.entrySet())) {
			LivingEntity target = entry.getKey();
			Hit hit = entry.getValue();
			boolean over = target.level().getGameTime() >= hit.until || !target.isAlive();
			step(target, DISC, over ? 1 : hit.scale, 1.3);
			boolean small = hit.scale < 1;
			strength(target, over, small ? -0.7 : 0.6, small ? -0.4 : 0.1);
			if (target.isRemoved() || over && (!target.isAlive() || current(target, DISC) == 1)) HITS.remove(target);
		}
	}

	private static void strength(LivingEntity target, boolean over, double damage, double speed) {
		HeroStats.set(target, Attributes.ATTACK_DAMAGE, DISC, !over, damage, Operation.ADD_MULTIPLIED_TOTAL);
		HeroStats.set(target, Attributes.MOVEMENT_SPEED, DISC, !over, speed, Operation.ADD_MULTIPLIED_TOTAL);
	}

	/** Server stopped: nothing of its world may stay behind. */
	static void clear() {
		HITS.clear();
	}
}
