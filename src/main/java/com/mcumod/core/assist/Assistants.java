package com.mcumod.core.assist;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** Who has something before their eyes that shows things and listens: the closed helmet of a powered suit made in a workshop, or the glasses. In a base, its server listens too. Both sides. */
public final class Assistants {

	public static final TagKey<Item> SMART_GLASSES = TagKey.create(Registries.ITEM, McuMod.id("smart_glasses"));

	private Assistants() {
	}

	/** The helmet of a powered suit, closed, whatever the rest worn. That of the Mark I is only iron. */
	public static boolean helmetClosed(Player player) {
		return player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MarkSuitPieceItem worn && worn.suit().isPowered() && !worn.suit().crude()
				&& !player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
	}

	/** On the face in the hero equipment, or simply on the head. */
	public static boolean glasses(Player player) {
		return player.getItemBySlot(EquipmentSlot.HEAD).is(SMART_GLASSES) || Gear.get(player, GearSlot.FACE).is(SMART_GLASSES);
	}

	/** Either one, for somebody who is there at all. A mind in a synthetic body needs neither: it is plugged straight in. */
	public static boolean shows(Player player) {
		return player.isAlive() && !player.isSpectator() && (helmetClosed(player) || glasses(player) || SyntheticBody.is(player));
	}

	/** Somebody listens to them: what they have before their eyes, or the base they are in. */
	public static boolean available(Player player) {
		return shows(player) || player.isAlive() && !player.isSpectator() && JarvisBases.hears(player);
	}

	/** Whether what they say is also for their suits: always with their own equipment, but in the base of somebody else, only the owner is obeyed. */
	public static boolean commandsSuits(Player player) {
		return shows(player) || JarvisBases.commandsSuits(player);
	}
}
