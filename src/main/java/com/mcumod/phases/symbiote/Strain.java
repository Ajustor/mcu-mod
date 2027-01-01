package com.mcumod.phases.symbiote;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import java.util.List;
import java.util.Map;

/**
 * A kind of symbiote: what it looks like and what it can do. Its body and skin are found under its name (tools/symbiote_bodies.py). No Minecraft types.
 *
 * @param id     saved and sent
 * @param colour of its flesh, 0xRRGGBB
 * @param shine  where light catches it
 * @param powers what each key does while it is out; empty for one nobody carries
 */
public record Strain(String id, int colour, int shine, Map<ActionSlot, AbilityId> powers) {

	public static final Strain VENOM = new Strain("venom", 0x0A0B10, 0x4A5268, Map.of(
			ActionSlot.PRIMARY, AbilityId.mcu("symbiote_claws"), ActionSlot.SECONDARY, AbilityId.mcu("symbiote_lash"), ActionSlot.UTILITY, AbilityId.mcu("symbiote_shield"),
			ActionSlot.ULTIMATE, AbilityId.mcu("symbiote_spikes"), ActionSlot.SLOT_5, AbilityId.mcu("symbiote_devour")));
	public static final Strain CARNAGE = new Strain("carnage", 0x60080E, 0xD62C28, Map.of());

	private static final List<Strain> ALL = List.of(VENOM, CARNAGE);

	/** Venom for a name nobody knows any more. */
	public static Strain byId(String id) {
		return ALL.stream().filter(one -> one.id.equals(id)).findFirst().orElse(VENOM);
	}
}
