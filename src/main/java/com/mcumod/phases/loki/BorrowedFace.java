package com.mcumod.phases.loki;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.entity.Trooper;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** The look of an enemy: its own kind takes one for one of theirs, until one strikes. Everybody sees the same thing. */
public final class BorrowedFace {

	private static final double RANGE = 24, NEAR = 32;
	/** Those who can see nothing for a moment, and until when: a mind of the game knows no blindness. */
	private static final Map<Mob, Long> BLIND = new WeakHashMap<>();

	private BorrowedFace() {
	}

	public static Face of(LivingEntity player) {
		return player instanceof Player ? player.getAttached(LokiAttachments.FACE) : null;
	}

	/** Whom one looks at, if one can pass for them: something that fights, with a mind that can be fooled. Never a boss, a player or a pet. */
	static Mob aimed(ServerPlayer player) {
		LivingEntity first = Combat.alongBeam(player, Combat.lookEnd(player, RANGE), 0.4).stream().findFirst().orElse(null);
		return first instanceof Mob mob && isKind(mob) ? mob : null;
	}

	private static boolean isKind(Mob mob) {
		return (mob instanceof Enemy || mob instanceof Trooper) && !mob.is(MindControl.STRONG_MINDS) && !Combat.isMassive(mob) && !(mob instanceof OwnableEntity pet && pet.getOwnerReference() != null);
	}

	static void take(ServerPlayer player, ServerLevel level, Mob from, int ticks) {
		String side = from instanceof Trooper trooper && trooper.side() != Side.FREE ? trooper.side().id() : "";
		long now = level.getGameTime();
		player.setAttached(LokiAttachments.FACE, new Face(BuiltInRegistries.ENTITY_TYPE.getKey(from.getType()), from.getMainHandItem().copy(), side, now, now + ticks));
		LokiFx.show(level, LokiFx.Kind.COMES, player.position(), Math.max(player.getBbHeight(), from.getBbHeight()));
		level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, 0.8f, 0.8f);
		for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(NEAR), m -> m.getTarget() == player)) if (isFooled(mob, player)) mob.setTarget(null);
		player.sendOverlayMessage(Component.translatable("message.mcu.loki_face", from.getType().getDescription()));
	}

	/** One is oneself again. */
	static void drop(ServerPlayer player) {
		if (of(player) == null) return;
		player.removeAttached(LokiAttachments.FACE);
		LokiFx.show(player.level(), LokiFx.Kind.COMES, player.position(), player.getBbHeight());
		player.level().playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.7f, 1.3f);
	}

	static void tick(ServerPlayer player) {
		Face face = of(player);
		if (face != null && player.level().getGameTime() >= face.until()) drop(player);
	}

	/** Whether that creature takes that player for one of its own. */
	static boolean isFooled(LivingEntity one, LivingEntity player) {
		Face face = of(player);
		if (face == null || one.is(MindControl.STRONG_MINDS)) return false;
		return BuiltInRegistries.ENTITY_TYPE.getKey(one.getType()).equals(face.type()) || !face.side().isEmpty() && one instanceof Trooper trooper && trooper.side().id().equals(face.side());
	}

	/** Whether that player goes for a soldier of that side. */
	public static boolean passes(Player player, Side side) {
		return of(player) instanceof Face face && face.side().equals(side.id());
	}

	static void blind(Mob mob, long until) {
		BLIND.put(mob, until);
		mob.setTarget(null);
	}

	/** Asked whenever a creature considers a target: see {@code LokiMobMixin}. */
	public static boolean mayAttack(LivingEntity one, LivingEntity target) {
		if (target == null || one.level().isClientSide()) return true;
		if (!BLIND.isEmpty() && one instanceof Mob mob) {
			Long until = BLIND.get(mob);
			if (until != null && one.level().getGameTime() < until) return false;
			if (until != null) BLIND.remove(mob);
		}
		return !isFooled(one, target);
	}

	static void clear() {
		BLIND.clear();
	}
}
