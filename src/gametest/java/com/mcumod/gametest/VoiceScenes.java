package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.compat.voicechat.HelmetVoicesClient;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.AssistantScreen;
import com.mcumod.compat.voicechat.HelmetVoices;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.Arrays;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Voices out of a closed helmet, told apart by what the game knows of who speaks: a note is given instead of a voice, no
 * microphone and no sound. Also plays without Simple Voice Chat; with it (MCU_EXTRA_MODS), which {@link QuietVoiceChat} keeps
 * from starting, its setting is looked at too.
 */
final class VoiceScenes extends HeroScenes {

	private int frames;

	VoiceScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		McuMod.LOGGER.info("[check] note: Simple Voice Chat is {}", HelmetVoicesClient.PRESENT ? "there" : "not there");
		if (HelmetVoicesClient.PRESENT) check("it did not open the microphone", QuietVoiceChat.quiet());
		if (!HelmetVoicesClient.PRESENT) ctx.runOnClient(mc -> HelmetVoicesClient.register());
		ctx.runOnClient(mc -> ClientSettings.get().suitVoices = 100);

		wear(null);
		check("a bare head: as it is", until(false));
		wear(Phase3Suits.SPIDER_MAN);
		check("a mask of cloth: as it is", stays(false));
		wear(Phase1Suits.MARK_III);
		check("a closed helmet: changed", until(true));
		helmetKey();
		check("opened: as it is", until(false) && test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false)));
		helmetKey();
		check("closed again: changed", until(true));
		short[] suit = settled();
		for (SuitDefinition nanites : new SuitDefinition[]{Phase3Suits.MARK_50, Phase3Suits.IRON_SPIDER}) {
			wear(null);
			until(false);
			wear(nanites);
			check(nanites.id() + ": changed", until(true));
		}
		wear(null);
		until(false);
		wear(Phase2Suits.HULKBUSTER);
		check("the Hulkbuster: changed", until(true));
		check("and not like the others", !Arrays.equals(suit, settled()));
		short[] hulkbuster = settled();
		wear(null);
		check("bare again: as it is", until(false));
		server(p -> p.setAttached(McuAttachments.SYNTHETIC, com.mcumod.core.progression.SyntheticBody.VISION));
		ctx.waitFor(mc -> com.mcumod.core.progression.SyntheticBody.of(mc.player) == com.mcumod.core.progression.SyntheticBody.VISION, 200);
		ctx.waitTicks(2);
		check("in the body of Vision: as it is", !changed());
		server(p -> p.setAttached(McuAttachments.SYNTHETIC, com.mcumod.core.progression.SyntheticBody.ULTRON));
		check("in that of Ultron: changed, bare head or not", until(true));
		short[] ultron = settled();
		check("and like no helmet", !Arrays.equals(suit, ultron) && !Arrays.equals(hulkbuster, ultron));
		server(p -> p.removeAttached(McuAttachments.SYNTHETIC));
		check("back in one's own: as it is", until(false));
		wear(Phase2Suits.HULKBUSTER);
		check("the Hulkbuster again", until(true));
		ctx.runOnClient(mc -> ClientSettings.get().suitVoices = 0);
		check("turned off: as it is", until(false));
		ctx.runOnClient(mc -> ClientSettings.get().suitVoices = 100);
		check("and on again", until(true));
		if (HelmetVoicesClient.PRESENT) {
			setting();
			check("nor since", QuietVoiceChat.quiet());
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void wear(SuitDefinition suit) {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			p.setAttached(McuAttachments.HELMET_OPEN, false);
			if (suit != null) dress(p, suit);
		});
	}

	/** By what it does, whatever key it is on. */
	private void helmetKey() {
		ctx.getInput().pressKey(Keys.HELMET);
	}

	private static short[] note(int frame) {
		short[] note = new short[960];
		for (int i = 0; i < note.length; i++) note[i] = (short) (9000 * Math.sin(2 * Math.PI * 440 * (frame * 960 + i) / 48000));
		return note;
	}

	/** What becomes of the next piece of what the player says, as the voice chat would bring it. */
	private boolean changed() {
		UUID me = ctx.computeOnClient(mc -> mc.player.getUUID());
		short[] note = note(frames), before = note.clone();
		frames++;
		HelmetVoices.HERE.heard(me, me, note);
		return !Arrays.equals(before, note);
	}

	/** Waits for it, ten seconds at most. */
	private boolean until(boolean changed) {
		for (int i = 0; i < 200; i++) {
			if (changed() == changed) return true;
			ctx.waitTicks(1);
		}
		return false;
	}

	/** Once the server has dressed the player, and the game has seen it. */
	private boolean stays(boolean changed) {
		ctx.waitFor(mc -> !mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty(), 200);
		ctx.waitTicks(2);
		for (int i = 0; i < 5; i++) if (changed() != changed) return false;
		return true;
	}

	/** The same note from the start, as this helmet makes it. */
	private short[] settled() {
		UUID me = ctx.computeOnClient(mc -> mc.player.getUUID());
		HelmetVoices.HERE.heard(me, me, new short[0]);
		short[] note = null;
		for (int i = 0; i < 10; i++) HelmetVoices.HERE.heard(me, me, note = note(i));
		HelmetVoices.HERE.heard(me, me, new short[0]);
		return note;
	}

	private void setting() {
		for (String language : new String[]{"fr_fr", "en_us"}) {
			ctx.runOnClient(mc -> {
				ModLanguage.choose(language);
				mc.setScreenAndShow(new AssistantScreen(null));
			});
			ctx.waitFor(mc -> mc.gui.screen() instanceof AssistantScreen, 200);
			ctx.waitTicks(2);
			shot("voices_setting_" + language);
		}
		ctx.runOnClient(mc -> {
			mc.setScreenAndShow(null);
			ModLanguage.choose("");
		});
	}
}
