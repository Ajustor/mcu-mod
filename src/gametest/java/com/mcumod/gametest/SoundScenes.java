package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.McuSounds;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.Phase1Suits;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;

/** The sounds that last: one loop as long as one flies, a beam that stops with the channel. Needs a sound card: {@code ALSOFT_DRIVERS=null} makes a mute one. */
class SoundScenes extends HeroScenes {

	SoundScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		for (SoundEvent sound : McuSounds.all()) {
			check(sound.location() + " is loaded", ctx.computeOnClient(mc -> {
				var known = mc.getSoundManager().getSoundEvent(sound.location());
				return known != null && known.getSound(mc.level.getRandom()) != SoundManager.EMPTY_SOUND && known.getSubtitle() != null;
			}));
		}
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			dress(p, Phase1Suits.MARK_VII);
		});
		view(CameraType.THIRD_PERSON_BACK, 180, 2);
		ctx.waitTicks(20);
		tap(Keys.HELMET, 5);
		check("the helmet is heard", Silence.count(McuSounds.HELMET) == 1);

		int before = Silence.count(McuSounds.THRUSTERS);
		server(p -> {
			p.teleportTo(p.getX(), y + 12, p.getZ());
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		ctx.waitTicks(80);
		check("the thrusters burn", soon(60, () -> active(McuSounds.THRUSTERS) == 1));
		check("with a single loop (" + (Silence.count(McuSounds.THRUSTERS) - before) + ")", Silence.count(McuSounds.THRUSTERS) - before == 1);
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			p.teleportTo(p.getX(), y, p.getZ());
		});
		ctx.waitTicks(30);
		check("and go quiet on the ground", soon(60, () -> active(McuSounds.THRUSTERS) == 0));

		refill();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(55);
		soon(40, () -> Silence.count(McuSounds.UNIBEAM) >= 2 && active(McuSounds.UNIBEAM) >= 1);
		int takes = Silence.count(McuSounds.UNIBEAM);
		check("the unibeam is heard (" + takes + " takes)", takes >= 2 && active(McuSounds.UNIBEAM) >= 1);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		ctx.waitTicks(25);
		check("and stops with the channel", soon(40, () -> active(McuSounds.UNIBEAM) == 0 && test(p -> !p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).isActive())));
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private long active(SoundEvent sound) {
		return ctx.computeOnClient(mc -> {
			long n = 0;
			for (SoundInstance heard : Silence.heard(sound)) if (mc.getSoundManager().isActive(heard)) n++;
			return n;
		});
	}
}
