package com.mcumod.phases.phase2.ability;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.SuitParts;
import net.minecraft.world.item.ItemStack;
import com.mcumod.phases.phase2.item.Phase2Suits;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;

/** The Mark 44: a frame the size of the Hulk, and the piston fist that goes with it. */
public final class Hulkbuster {

	public static final AbilityId JACKHAMMER = AbilityId.mcu("jackhammer");
	public static final double REACH = 6;
	/** Ticks between two blows. */
	public static final int RHYTHM = 5;
	/** Ten blows on someone with their back to a wall take about half their hearts, like a full salvo of missiles. */
	private static final float AGAINST_PLAYERS = 0.15f;
	private static final Identifier FRAME = McuMod.id("hulkbuster");

	private Hulkbuster() {
	}

	/** Every piece of that suit is on. */
	public static boolean wearsAll(Player player, SuitDefinition suit) {
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (!worn.is(Phase1Items.piece(suit, piece)) || SuitParts.isShare(worn)) return false;
		}
		return true;
	}

	/** The body only grows once the frame is complete. */
	public static void update(ServerPlayer player) {
		boolean on = wearsAll(player, Phase2Suits.HULKBUSTER);
		HeroStats.set(player, Attributes.SCALE, FRAME, on, 0.65, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.MAX_HEALTH, FRAME, on, 20, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, FRAME, on, 9, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ATTACK_KNOCKBACK, FRAME, on, 1.5, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.KNOCKBACK_RESISTANCE, FRAME, on, 1, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, FRAME, on, -0.1, Operation.ADD_MULTIPLIED_BASE);
		HeroStats.set(player, Attributes.STEP_HEIGHT, FRAME, on, 0.6, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ENTITY_INTERACTION_RANGE, FRAME, on, 1.5, Operation.ADD_VALUE);
	}

	/** Held: one blow after another, each hand in turn. */
	static final class Jackhammer extends PlayerAbility.Channeled {
		Jackhammer() {
			super(JACKHAMMER, IronManAbilities.PATH, cost(60f, 6f, 120), cost(4f, 0.8f, 0), 0, 50);
		}

		private static AbilityCost cost(float energy, float heat, int cooldown) {
			return new AbilityCost(ResourceType.ARC_ENERGY, energy, heat, cooldown);
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, IronManAbilities.PATH) && wearsAll(player, Phase2Suits.HULKBUSTER);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % RHYTHM != 1) return true;
			player.swing(tick / RHYTHM % 2 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
			float damage = HeroPowers.damage(player, IronManAbilities.PATH, 5f);
			for (LivingEntity e : Combat.inCone(player, REACH, 40)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), e instanceof Player ? damage * AGAINST_PLAYERS : damage);
				Combat.knock(e, player.getLookAngle(), 0.12, 0.02);
			}
			return true;
		}
	}
}
