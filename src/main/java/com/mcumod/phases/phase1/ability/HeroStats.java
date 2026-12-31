package com.mcumod.phases.phase1.ability;

import com.mcumod.McuMod;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.phases.stark.platform.SuitRingBlockEntity;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Bodies changed by science: attribute bonuses derived from the hero profile. Modifiers are transient (never saved)
 * and recomputed from the profile, so removing the mod or losing a power leaves nothing behind.
 */
public final class HeroStats {

	private static final Identifier SOLDIER = McuMod.id("super_soldier");
	private static final Identifier SYNTHETIC = McuMod.id("synthetic_body");
	private static final Identifier HULK = McuMod.id("hulk");
	private static final Identifier TEMPER = McuMod.id("hulk_temper");
	private static final Identifier RAMPART = McuMod.id("rampart");
	private static final Identifier ASGARD = McuMod.id("asgardian_might");

	private HeroStats() {
	}

	public static void update(ServerPlayer player) {
		boolean hulk = HulkAbilities.isHulk(player);
		boolean soldier = HeroPowers.has(player, SoldierAbilities.PATH) && !hulk;
		set(player, Attributes.MOVEMENT_SPEED, SOLDIER, soldier, 0.2, Operation.ADD_MULTIPLIED_BASE);
		set(player, Attributes.ATTACK_DAMAGE, SOLDIER, soldier, 3, Operation.ADD_VALUE);
		set(player, Attributes.JUMP_STRENGTH, SOLDIER, soldier, 0.1, Operation.ADD_VALUE);
		set(player, Attributes.SAFE_FALL_DISTANCE, SOLDIER, soldier, 6, Operation.ADD_VALUE);
		set(player, Attributes.MAX_HEALTH, SOLDIER, soldier, 4, Operation.ADD_VALUE);

		set(player, Attributes.MOVEMENT_SPEED, RAMPART, ShieldGuard.isUp(player) && HeroPowers.rank(player, SoldierTactics.RAMPART) > 0, -0.1, Operation.ADD_MULTIPLIED_TOTAL);
		int vigour = HeroPowers.rank(player, SoldierTactics.VIGOUR);
		set(player, Attributes.MAX_HEALTH, RAMPART, vigour > 0, 2 * vigour, Operation.ADD_VALUE);

		int might = ThorAbilities.wields(player) ? HeroPowers.rank(player, "asgardian_might") : 0;
		set(player, Attributes.MAX_HEALTH, ASGARD, might > 0, 4 * might, Operation.ADD_VALUE);
		set(player, Attributes.KNOCKBACK_RESISTANCE, ASGARD, might > 0, 0.25 * might, Operation.ADD_VALUE);

		ThorTactics.update(player);
		AgentTactics.update(player);
		size(player);
		set(player, Attributes.MAX_HEALTH, HULK, hulk, 30, Operation.ADD_VALUE);
		set(player, Attributes.ARMOR, HULK, hulk, 14, Operation.ADD_VALUE);
		set(player, Attributes.ATTACK_DAMAGE, HULK, hulk, 9, Operation.ADD_VALUE);
		float temper = Math.round(HulkAbilities.temper(player) * 20) / 20f; // by steps: rage never stands still
		set(player, Attributes.ATTACK_DAMAGE, TEMPER, temper != 0f, temper, Operation.ADD_MULTIPLIED_TOTAL);
		set(player, Attributes.ATTACK_KNOCKBACK, HULK, hulk, 1.5, Operation.ADD_VALUE);
		set(player, Attributes.KNOCKBACK_RESISTANCE, HULK, hulk, 1, Operation.ADD_VALUE);
		set(player, Attributes.MOVEMENT_SPEED, HULK, hulk, 0.3, Operation.ADD_MULTIPLIED_BASE);
		set(player, Attributes.STEP_HEIGHT, HULK, hulk, 0.6, Operation.ADD_VALUE);
		set(player, Attributes.BLOCK_BREAK_SPEED, HULK, hulk, 6, Operation.ADD_VALUE);
		set(player, Attributes.ENTITY_INTERACTION_RANGE, HULK, hulk, 1, Operation.ADD_VALUE);
		boolean synthetic = SyntheticBody.is(player);
		set(player, Attributes.MAX_HEALTH, SYNTHETIC, synthetic, 30, Operation.ADD_VALUE);
		set(player, Attributes.ARMOR, SYNTHETIC, synthetic, 16, Operation.ADD_VALUE);
		set(player, Attributes.ATTACK_DAMAGE, SYNTHETIC, synthetic, 7, Operation.ADD_VALUE);
		set(player, Attributes.KNOCKBACK_RESISTANCE, SYNTHETIC, synthetic, 0.7, Operation.ADD_VALUE);
		SuitFists.update(player);
		SuitRingBlockEntity.lookAfter(player);
		if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
	}

	/** Little by little while the Hulk comes or goes. */
	static void size(ServerPlayer player) {
		float size = HulkAbilities.size(player);
		set(player, Attributes.SCALE, HULK, size > 0, size, Operation.ADD_VALUE);
	}

	/** One bonus, on or off. Also for the bodies of later phases. */
	public static void set(LivingEntity player, Holder<Attribute> attribute, Identifier id, boolean on, double amount, Operation op) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) return;
		AttributeModifier current = instance.getModifier(id);
		if (!on) {
			if (current != null) instance.removeModifier(id);
		} else if (current == null || current.amount() != amount) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
		}
	}
}
