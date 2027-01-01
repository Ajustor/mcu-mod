package com.mcumod.phases.phase2.gear;

import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Hero equipment slots, on top of the armour ones. The order is the save format: only add at the end. */
public enum GearSlot {

	NECK, REACTOR, WRISTS, FINGER, BADGE, HANDS, BELT_1, BELT_2, BACK, FACE, TEMPLE;

	/** Everything that fits; the first one is drawn in the empty slot. */
	public List<Item> items() {
		return switch (this) {
			case NECK -> List.of(Phase2Items.EYE_OF_AGAMOTTO, Phase2Items.EYE_EMPTY);
			case REACTOR -> Phase1Items.reactors();
			case WRISTS -> List.of(Phase2Items.MARK_7_BRACELETS, Phase3Items.WEB_SHOOTERS);
			case FINGER -> List.of(Phase2Items.SLING_RING);
			case BADGE -> List.of(Phase2Items.SHIELD_BADGE);
			case HANDS -> List.of(Phase2Items.WIDOW_BITE);
			case BELT_1 -> List.of(Phase2Items.GRAPPLE_GUN, Phase2Items.ICER, Phase2Items.MARK_5_CASE, Phase2Items.VERONICA_BEACON, Phase3Items.NANO_HOUSING, Phase3Items.MARK_85_HOUSING);
			case BELT_2 -> List.of(Phase2Items.VERONICA_BEACON, Phase2Items.MARK_5_CASE, Phase2Items.GRAPPLE_GUN, Phase2Items.ICER, Phase3Items.NANO_HOUSING, Phase3Items.MARK_85_HOUSING);
			case TEMPLE -> List.of(Phase2Items.NEURAL_LINK);
			case BACK -> List.of(Phase1Items.piece(Phase2Suits.CLOAK, SuitPiece.CHEST), com.mcumod.phases.octopus.OctopusItems.ARMS, com.mcumod.phases.falcon.FalconItems.WINGS, com.mcumod.phases.hawkeye.HawkeyeItems.QUIVER);
			case FACE -> java.util.stream.Stream.concat(java.util.stream.Stream.of(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET), Phase1Items.piece(Phase3Suits.SPACE_MASK, SuitPiece.HELMET),
					Phase1Items.piece(Phase3Suits.LOKI, SuitPiece.HELMET), Phase1Items.piece(Phase3Suits.HELA, SuitPiece.HELMET)),
					com.mcumod.phases.rival.Trophies.items().stream()).toList();
		};
	}

	public boolean accepts(ItemStack stack) {
		return items().stream().anyMatch(stack::is);
	}

	public Component title() {
		String name = this == BELT_2 ? "belt_1" : name().toLowerCase(Locale.ROOT);
		return Component.translatable("gear.mcu." + name);
	}
}
