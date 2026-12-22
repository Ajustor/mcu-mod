package com.mcumod.client.input;

import com.mcumod.McuMod;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.ActivateSlotPayload;
import com.mcumod.core.network.ReleaseSlotPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

/**
 * One key per {@link ActionSlot}, plus the skill screen. Keys only send intent (pressed / released); the server
 * decides which ability that means. Defaults: R G V Z, then B N H J, and K for the skills (rebindable in Controls).
 */
public final class McuKeyMappings {

	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(McuMod.id("abilities"));
	private static final Map<ActionSlot, KeyMapping> KEYS = new EnumMap<>(ActionSlot.class);
	private static final Set<ActionSlot> HELD = EnumSet.noneOf(ActionSlot.class);
	private static KeyMapping skills;

	private McuKeyMappings() {
	}

	public static void register() {
		bind(ActionSlot.PRIMARY, InputConstants.KEY_R);
		bind(ActionSlot.SECONDARY, InputConstants.KEY_G);
		bind(ActionSlot.UTILITY, InputConstants.KEY_V);
		bind(ActionSlot.ULTIMATE, InputConstants.KEY_Z);
		bind(ActionSlot.SLOT_5, InputConstants.KEY_B);
		bind(ActionSlot.SLOT_6, InputConstants.KEY_N);
		bind(ActionSlot.SLOT_7, InputConstants.KEY_H);
		bind(ActionSlot.SLOT_8, InputConstants.KEY_J);
		skills = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mcu.skills", InputConstants.KEY_K, CATEGORY));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) {
				HELD.clear();
				return;
			}
			KEYS.forEach((slot, key) -> {
				while (key.consumeClick()) {
					ClientPlayNetworking.send(new ActivateSlotPayload(slot));
					HELD.add(slot);
				}
				if (!key.isDown() && HELD.remove(slot)) ClientPlayNetworking.send(new ReleaseSlotPayload(slot));
			});
			while (skills.consumeClick()) client.setScreenAndShow(new SkillScreen());
		});
	}

	public static KeyMapping key(ActionSlot slot) {
		return KEYS.get(slot);
	}

	public static KeyMapping skillsKey() {
		return skills;
	}

	private static void bind(ActionSlot slot, int key) {
		String name = "key.mcu." + slot.name().toLowerCase(java.util.Locale.ROOT);
		KEYS.put(slot, KeyMappingHelper.registerKeyMapping(new KeyMapping(name, key, CATEGORY)));
	}
}
