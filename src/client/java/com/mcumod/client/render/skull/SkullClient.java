package com.mcumod.client.render.skull;

import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.client.fx.ChannelFx;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.skull.SkullAttachments;
import com.mcumod.phases.skull.SkullPath;
import com.mcumod.phases.skull.TesseractArms;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What a super-soldier of the flawed serum shows, besides his face. */
public final class SkullClient {

	private SkullClient() {
	}

	public static void register() {
		SkullLight.register();
		ChannelFx.add(SkullPath.BEAM, SkullClient::ray);
		CastFxHandler.add(SkullPath.VOLLEY, (level, player) -> BeamRenderer.glow(TesseractArms.muzzle(player), SkullLight.BLUE, 0.4f, 6));
		CastFxHandler.add(SkullPath.ORDER, (level, player) -> level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.6f, 0.8f, false));
	}

	/** Light runs to the pistol, then out of it. */
	private static void ray(ClientLevel level, Player player, int tick) {
		Vec3 from = TesseractArms.muzzle(player);
		SkullAttachments.Ray ray = player.getAttached(SkullAttachments.RAY);
		if (tick <= 0 || ray == null) {
			for (int i = 0; i < 4; i++) {
				Vec3 off = new Vec3(level.getRandom().nextGaussian(), level.getRandom().nextGaussian(), level.getRandom().nextGaussian()).normalize().scale(0.6);
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, from.x + off.x, from.y + off.y, from.z + off.z, -off.x * 0.2, -off.y * 0.2, -off.z * 0.2);
			}
			BeamRenderer.glow(from, SkullLight.BLUE, 0.3f, 3);
			if (tick % 8 == 0) level.playLocalSound(from.x, from.y, from.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.5f, 1.8f, false);
			return;
		}
		Vec3 end = player.getEyePosition().add(ray.way().scale(ray.length()));
		BeamRenderer.add(from, end, SkullLight.BLUE, 0.24f, 3);
		BeamRenderer.glow(from, SkullLight.BLUE, 0.45f, 3);
		BeamRenderer.glow(end, SkullLight.BLUE, 0.9f, 3);
		if (tick % 2 == 0) SkullLight.sparks(level, end, 0.1, 5, 0.12);
		DynamicLights.flash(end, 12, 3);
		DynamicLights.flash(from, 9, 3);
	}

	/** Whether the charge of that player is one of the Tesseract: said of everybody by how they do it. */
	public static boolean surges(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).form() == 1;
	}

	/** Two rails of light, that stay a moment where he went. */
	public static void trail(ClientLevel level, Player player) {
		Vec3 before = new Vec3(player.xo, player.yo, player.zo), now = player.position(), way = now.subtract(before);
		if (way.lengthSqr() < 0.0025) return;
		Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize().scale(0.28);
		for (int m = -1; m <= 1; m += 2) BeamRenderer.add(before.add(side.scale(m)).add(0, 0.12, 0), now.add(side.scale(m)).add(0, 0.12, 0), SkullLight.BLUE, 0.13f, 16);
		BeamRenderer.add(before.add(0, 1, 0), now.add(0, 1, 0), SkullLight.BLUE, 0.3f, 7);
		for (int i = 0; i < 3; i++) level.addParticle(new DustParticleOptions(SkullLight.BLUE, 1f), player.getRandomX(0.6), player.getRandomY(), player.getRandomZ(0.6), 0, 0.02, 0);
		if (player.tickCount % 3 == 0) DynamicLights.flash(now.add(0, 1, 0), 11, 5);
	}
}
