package com.mcumod.client.input;

import com.mcumod.client.gui.SuitStonesScreen;
import com.mcumod.core.network.ToggleHelmetPayload;
import com.mcumod.client.gui.GearScreen;
import com.mcumod.client.gui.JournalScreen;
import com.mcumod.client.gui.SuitPartsScreen;
import com.mcumod.client.hud.StoneWheel;
import com.mcumod.client.hud.VisionWheel;
import com.mcumod.phases.phase2.synth.VisionStone;
import com.mcumod.client.hud.SuitWheel;
import com.mcumod.client.hud.Wheel;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mcumod.phases.phase2.ability.SuitCall;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.stark.ward.Lent;
import net.minecraft.world.entity.player.Player;
import com.mcumod.McuMod;
import com.mcumod.client.anim.SpiderMotion;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.ActivateSlotPayload;
import com.mcumod.core.network.ReleaseSlotPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

/**
 * One key per {@link ActionSlot} that is one ({@link ActionSlot#keys}), plus the skill screen. Keys only send intent (pressed / released); the server
 * decides which ability that means. Defaults: R G V Z B, K for the skills, I for the equipment and U for the helmet (rebindable in Controls).
 */
public final class McuKeyMappings {

	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(McuMod.id("abilities"));
	private static final Map<ActionSlot, KeyMapping> KEYS = new EnumMap<>(ActionSlot.class);
	private static final Set<ActionSlot> HELD = EnumSet.noneOf(ActionSlot.class);
	private static KeyMapping skills;
	private static KeyMapping gear;
	private static KeyMapping helmet;
	private static KeyMapping journal;

	private McuKeyMappings() {
	}

	public static void register() {
		bind(ActionSlot.PRIMARY, InputConstants.KEY_R);
		bind(ActionSlot.SECONDARY, InputConstants.KEY_G);
		bind(ActionSlot.UTILITY, InputConstants.KEY_V);
		bind(ActionSlot.ULTIMATE, InputConstants.KEY_Z);
		bind(ActionSlot.SLOT_5, InputConstants.KEY_B);
		bind(ActionSlot.SLOT_6, InputConstants.KEY_H);
		skills = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mcu.skills", InputConstants.KEY_K, CATEGORY));
		gear = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mcu.gear", InputConstants.KEY_I, CATEGORY));
		helmet = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mcu.helmet", InputConstants.KEY_U, CATEGORY));
		journal = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mcu.journal", InputConstants.KEY_Y, CATEGORY));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) {
				HELD.clear();
				Wheel.close();
				return;
			}
			KEYS.forEach((slot, key) -> {
				while (key.consumeClick()) {
					if (opensParts(client.player, slot)) {
						client.setScreenAndShow(SuitPartsScreen.of(client.player));
						continue;
					}
					if (opensStones(client.player, slot)) {
						client.setScreenAndShow(new SuitStonesScreen());
						continue;
					}
					if (opensWheel(client.player, slot)) {
						SuitWheel.press(slot);
						continue;
					}
					if (offers(client.player, slot, VisionStone.WHEEL)) {
						VisionWheel.press(slot);
						continue;
					}
					if (offers(client.player, slot, GauntletAbilities.NEXT_STONE)) {
						if (StoneWheel.isSnapping(client.player)) StoneWheel.stopSnapping();
						else StoneWheel.press(slot);
						continue;
					}
					ClientPlayNetworking.send(new ActivateSlotPayload(slot));
					HELD.add(slot);
				}
				Wheel.tick(client, slot, key.isDown());
				if (!key.isDown() && HELD.remove(slot)) {
					ClientPlayNetworking.send(new ReleaseSlotPayload(slot));
					if (offers(client.player, slot, SpiderAbilities.SWING)) SpiderMotion.letGo(client.player);
				}
			});
			while (skills.consumeClick()) client.setScreenAndShow(new SkillScreen());
			while (helmet.consumeClick()) ClientPlayNetworking.send(ToggleHelmetPayload.INSTANCE);
			while (gear.consumeClick()) GearScreen.open();
			while (journal.consumeClick()) client.setScreenAndShow(new JournalScreen());
		});
	}

	/** The suit call, crouching, with a Mark 42 or 50 around: one picks the parts instead. */
	private static boolean opensParts(Player player, ActionSlot slot) {
		if (!player.isShiftKeyDown() || Lent.wears(player) || HeroPowers.rank(player, SuitCall.ID.path()) == 0) return false;
		return offers(player, slot, SuitCall.ID) && SuitPartsScreen.of(player) != null;
	}

	/** The suit call, with nothing on: a tap calls one as ever, and one picks it when the key is held. */
	private static boolean opensWheel(Player player, ActionSlot slot) {
		return SuitWheel.isFor(player) && HeroPowers.rank(player, SuitCall.ID.path()) > 0 && offers(player, slot, SuitCall.ID);
	}

	/** The stones first, whether there are any or not: the gauntlet is made from there. Once made, the key unmakes it. */
	private static boolean opensStones(Player player, ActionSlot slot) {
		return offers(player, slot, NanoGauntlet.ID) && !NanoGauntlet.chest(player).isEmpty() && NanoGauntlet.worn(player).isEmpty();
	}

	private static boolean offers(Player player, ActionSlot slot, AbilityId ability) {
		return McuCore.INPUT_ROUTER.resolve(new PlayerCaster(player), slot).map(AbilityProvider.Grant::ability).filter(ability::equals).isPresent();
	}

	/** The key that does it for whoever crouches, if any. */
	public static Optional<KeyMapping> crouching(Player player, AbilityId ability) {
		PlayerCaster caster = new PlayerCaster(player);
		return ActionSlot.keys().stream().filter(slot -> McuCore.INPUT_ROUTER.crouching(caster, slot).or(() -> McuCore.INPUT_ROUTER.standing(caster, slot))
				.filter(grant -> grant.ability().equals(ability)).isPresent()).findFirst().map(KEYS::get);
	}

	public static KeyMapping key(ActionSlot slot) {
		if (!slot.isKey()) throw new IllegalArgumentException(slot + " is no key");
		return KEYS.get(slot);
	}

	public static KeyMapping skillsKey() {
		return skills;
	}

	public static KeyMapping journalKey() {
		return journal;
	}

	public static KeyMapping gearKey() {
		return gear;
	}

	private static void bind(ActionSlot slot, int key) {
		String name = "key.mcu." + slot.name().toLowerCase(java.util.Locale.ROOT);
		KEYS.put(slot, KeyMappingHelper.registerKeyMapping(new KeyMapping(name, key, CATEGORY)));
	}
}
