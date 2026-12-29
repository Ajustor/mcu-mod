package com.mcumod.gametest;

import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.ActionSlot;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

import java.util.Arrays;

/**
 * What a scene presses: what a key does, never the key itself, for players put them where they like. Whatever is on it when it is pressed, a key
 * or a button of the mouse, is what goes down. Only what the game or the mod reads as such is pressed as a key: Escape, Enter and the digits of a panel.
 */
final class Keys {

	private static final Options GAME = Minecraft.getInstance().options;
	static final KeyMapping PRIMARY = McuKeyMappings.key(ActionSlot.PRIMARY), SECONDARY = McuKeyMappings.key(ActionSlot.SECONDARY), UTILITY = McuKeyMappings.key(ActionSlot.UTILITY),
			ULTIMATE = McuKeyMappings.key(ActionSlot.ULTIMATE), SLOT_5 = McuKeyMappings.key(ActionSlot.SLOT_5), SLOT_6 = McuKeyMappings.key(ActionSlot.SLOT_6),
			SLOT_7 = McuKeyMappings.key(ActionSlot.SLOT_7), SLOT_8 = McuKeyMappings.key(ActionSlot.SLOT_8);
	static final KeyMapping SKILLS = McuKeyMappings.skillsKey(), GEAR = McuKeyMappings.gearKey(), HELMET = named("key.mcu.helmet"), JOURNAL = McuKeyMappings.journalKey();

	static final KeyMapping FORWARD = GAME.keyUp, BACK = GAME.keyDown, RIGHT = GAME.keyRight, JUMP = GAME.keyJump, SNEAK = GAME.keyShift, SPRINT = GAME.keySprint;
	static final KeyMapping ATTACK = GAME.keyAttack, USE = GAME.keyUse, INVENTORY = GAME.keyInventory, HIDE_HUD = GAME.keyToggleGui;

	private Keys() {
	}

	/** To be called by the client before anything is pressed: only there may the game be asked for its options. */
	static void find() {
	}

	private static KeyMapping named(String name) {
		return Arrays.stream(GAME.keyMappings).filter(key -> key.getName().equals(name)).findFirst().orElseThrow();
	}

	static KeyMapping of(ActionSlot slot) {
		return McuKeyMappings.key(slot);
	}

	/** A place of the hotbar. @param place 1 to 9 */
	static KeyMapping bar(int place) {
		return GAME.keyHotbarSlots[place - 1];
	}
}
