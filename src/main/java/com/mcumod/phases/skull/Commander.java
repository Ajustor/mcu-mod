package com.mcumod.phases.skull;

import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.skull.SkullAttachments.Order;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Those who fight beside a commander strike harder; when he gives an order, harder still, and whoever obeys him goes for the one he points at. */
final class Commander {

	private static final int AGAIN = 10;

	private Commander() {
	}

	/** Friends, whoever belongs to him, soldiers of his side and creatures that do his will. Never himself. */
	private static boolean leads(ServerPlayer commander, Entity other) {
		return other != commander && (Combat.isFriend(commander, other) || Sides.areComrades(other, commander) || other instanceof LivingEntity one && MindControl.obeys(one, commander));
	}

	private static boolean hears(ServerPlayer commander, Entity one) {
		return commander.isAlive() && !commander.isSpectator() && one.distanceTo(commander) <= SkullPathRules.heard(HeroPowers.rank(commander, SkullPath.VOICE));
	}

	private static Order order(ServerPlayer commander) {
		Order order = commander.getAttached(SkullAttachments.ORDER);
		return order == null || order.until() <= commander.level().getGameTime() ? null : order;
	}

	/** What the best commander around adds to a blow. Nothing between two that he leads, nor against himself. */
	static float led(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof LivingEntity striker) || striker == victim) return damage;
		float best = 0;
		for (ServerPlayer commander : level.players()) {
			if (commander == victim || HeroPowers.rank(commander, SkullPath.COMMANDER) == 0 || !hears(commander, striker) || !leads(commander, striker) || leads(commander, victim)) continue;
			best = SkullPathRules.best(best, SkullPathRules.lead(order(commander) != null));
		}
		return damage * (1 + best);
	}

	static void order(ServerPlayer commander, ServerLevel level) {
		LivingEntity target = TesseractArms.lookedAt(commander, SkullPathRules.ORDER_RANGE, 0.5, e -> !leads(commander, e));
		int lasts = SkullPathRules.order(HeroPowers.rank(commander, SkullPath.VOICE));
		commander.setAttached(SkullAttachments.ORDER, new Order(level.getGameTime() + lasts, target == null ? -1 : target.getId()));
		SkullFx.show(level, SkullFx.Kind.ORDER, commander, commander.position(), SkullPathRules.heard(HeroPowers.rank(commander, SkullPath.VOICE)));
		if (target == null) return;
		SkullFx.show(level, SkullFx.Kind.TARGET, target, target.position(), target.getBbHeight());
		target.addEffect(new MobEffectInstance(MobEffects.GLOWING, lasts, 0, false, false), commander);
		send(commander, level, target);
	}

	/** Whoever has no will but his, or his side's. */
	private static void send(ServerPlayer commander, ServerLevel level, LivingEntity target) {
		double reach = SkullPathRules.heard(HeroPowers.rank(commander, SkullPath.VOICE)) + 4;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, commander.getBoundingBox().inflate(reach), m -> m != target && m.isAlive() && leads(commander, m))) {
			if (mob.canAttack(target) && MindControl.mayAttack(mob, target)) MindControl.aim(mob, target);
		}
	}

	static void tick(ServerPlayer commander) {
		if (!commander.hasAttached(SkullAttachments.ORDER)) return;
		Order order = order(commander);
		if (order == null || HeroPowers.rank(commander, SkullPath.ORDER.path()) == 0) {
			commander.removeAttached(SkullAttachments.ORDER);
			return;
		}
		// They have targets of their own: reminded now and then.
		if (commander.tickCount % AGAIN == 0 && commander.level() instanceof ServerLevel level && level.getEntity(order.target()) instanceof LivingEntity target && target.isAlive()) send(commander, level, target);
	}

	/** Somebody falls: under an order, that gives heart to the whole group. Once each, whoever ordered it. */
	static void fell(LivingEntity victim, DamageSource source) {
		if (!(victim.level() instanceof ServerLevel level)) return;
		Set<ServerPlayer> group = new HashSet<>();
		for (ServerPlayer commander : level.players()) {
			Order order = order(commander);
			if (order == null || HeroPowers.rank(commander, SkullPath.SPOILS) == 0 || victim == commander || leads(commander, victim)) continue;
			Entity by = source.getEntity();
			boolean ours = by == commander || by != null && leads(commander, by) && hears(commander, by);
			if (!ours && victim.getId() != order.target()) continue;
			group.add(commander);
			for (ServerPlayer friend : level.players()) if (Combat.isFriend(commander, friend) && friend.isAlive() && hears(commander, friend)) group.add(friend);
		}
		for (ServerPlayer one : group) one.setAttached(McuAttachments.RESOURCES, one.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.STAMINA, SkullPathRules.SPOILS));
	}
}
