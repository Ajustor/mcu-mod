package com.mcumod.phases.phase1.ability;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import java.util.Collection;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** A bare fist hits harder in a suit of Iron Man, as long as its reactor gives something. */
public final class SuitFists {

	private static final Identifier FIST = McuMod.id("suit_fist");
	/** What it adds: in the first suits, in those that came after. */
	static final double FIRST = 4, LATER = 6;
	private static final double PUSH = 0.5;

	private SuitFists() {
	}

	/** @param parts what there is of its torso and arms */
	static double strength(SuitDefinition suit, Collection<SuitPart> parts, boolean bare, boolean powered) {
		if (!bare || !powered || !suit.isPowered() || !parts.contains(SuitPart.TORSO)) return 0;
		if (!parts.contains(SuitPart.RIGHT_ARM) && !parts.contains(SuitPart.RIGHT_GLOVE)) return 0;
		return Phase1Suits.FIRST_SIX.contains(suit) ? FIRST : LATER;
	}

	/** Two strengths never add up: the greater one counts. */
	static double beyond(double fist, double other) {
		return Math.max(0, fist - other);
	}

	static void update(ServerPlayer player) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		double fist = !(chest.getItem() instanceof MarkSuitPieceItem worn) ? 0 : strength(worn.suit(), Set.copyOf(SuitParts.of(chest)), player.getMainHandItem().isEmpty(),
				player.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY) > 0);
		double more = beyond(fist, others(player.getAttribute(Attributes.ATTACK_DAMAGE)));
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, FIST, more > 0, more, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ATTACK_KNOCKBACK, FIST, more > 0 && fist > FIRST, PUSH, Operation.ADD_VALUE);
	}

	/** What the greatest of their other powers adds. */
	private static double others(AttributeInstance damage) {
		return damage == null ? 0 : damage.getModifiers().stream().filter(one -> one.operation() == Operation.ADD_VALUE && one.id().getNamespace().equals(McuMod.MOD_ID) && !one.id().equals(FIST))
				.mapToDouble(AttributeModifier::amount).max().orElse(0);
	}
}
