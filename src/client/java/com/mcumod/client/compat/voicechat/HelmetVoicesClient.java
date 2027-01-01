package com.mcumod.client.compat.voicechat;

import com.mcumod.client.config.ClientSettings;
import com.mcumod.compat.voicechat.Helmet;
import com.mcumod.compat.voicechat.HelmetVoices;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/** Tells {@link HelmetVoices} who wears a closed helmet, as everybody sees it. Of use only along with Simple Voice Chat. */
public final class HelmetVoicesClient {

	public static final boolean PRESENT = FabricLoader.getInstance().isModLoaded("voicechat");

	private HelmetVoicesClient() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(HelmetVoicesClient::look);
	}

	private static void look(Minecraft mc) {
		Map<UUID, Helmet> worn = new HashMap<>();
		if (mc.level != null) for (Player player : mc.level.players()) {
			Helmet helmet = closed(player);
			if (helmet != null) worn.put(player.getUUID(), helmet);
		}
		HelmetVoices.HERE.wear(worn, ClientSettings.get().suitVoices);
	}

	/** Null if there is none, if it is open, or if it is but a mask or a bowl of glass. In the body of Ultron, one speaks with his voice. */
	public static Helmet closed(Player player) {
		if (SyntheticBody.of(player) == SyntheticBody.ULTRON) return Helmet.ULTRON;
		if (!(player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MarkSuitPieceItem worn)) return null;
		// Not run by a reactor, but nanites all the same.
		boolean spider = worn.suit() == Phase3Suits.IRON_SPIDER && !player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
		if (!spider && !Assistants.helmetClosed(player)) return null;
		return worn.suit() == Phase2Suits.HULKBUSTER ? Helmet.HULKBUSTER : Helmet.SUIT;
	}
}
