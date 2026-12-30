package com.mcumod.client.fx;

import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.core.McuSounds;
import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.WebLine;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.phases.phase3.ability.WallCrawl;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Webs, and what the spider sense shows. */
public final class WebFx {

	private static final int WHITE = 0xE8EEF4;
	private static final int WARNING = 18;

	private WebFx() {
	}

	static void register() {
		CastFxHandler.add(SpiderAbilities.SHOT, (level, p) -> {
			Vec3 end = shoot(level, p, SpiderAbilities.SHOT_RANGE);
			splat(level, end);
			CastFxHandler.sound(level, p, McuSounds.WEB_SHOT, 1f, 1f);
			CastFxHandler.sound(level, p, SoundEvents.COBWEB_PLACE, 0.9f, 1.4f);
		});
		CastFxHandler.add(SpiderAbilities.PULL, (level, p) -> {
			splat(level, shoot(level, p, SpiderAbilities.PULL_RANGE));
			CastFxHandler.sound(level, p, McuSounds.WEB_SHOT, 1f, 1f);
			CastFxHandler.sound(level, p, SoundEvents.FISHING_BOBBER_RETRIEVE, 0.9f, 0.8f);
		});
		CastFxHandler.add(SpiderAbilities.SWING, (level, p) -> {
			CastFxHandler.sound(level, p, McuSounds.WEB_SHOT, 1f, 0.9f);
			CastFxHandler.sound(level, p, SoundEvents.LEAD_TIED, 0.8f, 1.3f);
		});
		CastFxHandler.add(SpiderTactics.KICK, (level, p) -> {
			// The line, cut, stays in the air behind him.
			Vec3 hand = p.position().add(0, p.getBbHeight(), 0), back = p.getLookAngle().multiply(-1, 0, -1);
			BeamRenderer.add(hand, hand.add(back.scale(2.5)).add(0, 3, 0), WHITE, 0.03f, 10);
			Vec3 side = p.getLookAngle().cross(new Vec3(0, 1, 0)).normalize().scale(0.45);
			for (int i = -1; i <= 1; i++) {
				Vec3 at = p.getBoundingBox().getCenter().add(side.scale(i));
				BeamRenderer.add(at.subtract(p.getLookAngle().scale(0.6)), at.subtract(p.getLookAngle().scale(2.4)), WHITE, 0.04f, 7);
			}
			CastFxHandler.sound(level, p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
			CastFxHandler.sound(level, p, McuSounds.WEB_SHOT, 0.6f, 0.7f);
		});
		CastFxHandler.add(SpiderTactics.TRAP, (level, p) -> {
			Vec3 end = Combat.lookEnd(p, 20);
			Vec3 side = p.getLookAngle().cross(new Vec3(0, 1, 0)).normalize();
			Vec3 hand = OwnWeapons.hand(p, ChannelFx.hand(p, 0.6));
			for (int i = -1; i <= 1; i += 2) BeamRenderer.add(hand, end.add(side.scale(i * 1.5)), WHITE, 0.035f, 8);
			CastFxHandler.sound(level, p, McuSounds.WEB_SHOT, 1f, 0.8f);
			CastFxHandler.sound(level, p, McuSounds.WEB_SHOT, 1f, 1.1f);
			CastFxHandler.sound(level, p, SoundEvents.LEAD_TIED, 0.8f, 0.8f);
		});
		CastFxHandler.add(SpiderAbilities.SENSE, (level, p) -> {
			InfraredScan.start(p);
			CastFxHandler.sound(level, p, McuSounds.SPIDER_SENSE, 1f, 1f);
		});
		HudElementRegistry.addLast(McuMod.id("spider_sense"), WebFx::hud);
	}

	private static Vec3 shoot(ClientLevel level, Player p, double range) {
		Vec3 end = Combat.lookEnd(p, range);
		List<LivingEntity> hit = Combat.alongBeam(p, end, 0.6);
		if (!hit.isEmpty()) end = hit.getFirst().getBoundingBox().getCenter();
		BeamRenderer.add(OwnWeapons.hand(p, ChannelFx.hand(p, 0.6)), end, WHITE, 0.035f, 8);
		return end;
	}

	private static void splat(ClientLevel level, Vec3 at) {
		for (int i = 0; i < 14; i++) {
			level.addParticle(ParticleTypes.ITEM_COBWEB, at.x, at.y, at.z, level.getRandom().nextGaussian() * 0.12, level.getRandom().nextGaussian() * 0.12, level.getRandom().nextGaussian() * 0.12);
		}
	}

	/** Every line somebody hangs from, for this frame. */
	static void draw(ClientLevel level, float partial, BeamRenderer.Pen pen) {
		String world = level.dimension().identifier().toString();
		Minecraft mc = Minecraft.getInstance();
		for (Player player : level.players()) {
			WebLine line = player.getAttached(McuAttachments.WEB_LINE);
			if (line == null || !line.world().equals(world)) continue;
			boolean own = player == mc.player && mc.options.getCameraType().isFirstPerson();
			// At the instant the bodies are drawn: a swing covers more than a block per tick.
			Vec3 moved = player.getPosition(own ? partial : BodyAnim.framePartial()).subtract(player.position());
			Vec3 from = own
					? OwnWeapons.hand(player, ChannelFx.hand(player, 0.5).add(moved))
					: held(player, line, moved);
			pen.beam(from, line.anchor(), WHITE, 0.03f);
		}
	}

	/** The hand at the end of a raised arm, or the feet: the body is in line with the web. */
	private static Vec3 held(Player player, WebLine line, Vec3 moved) {
		Vec3 hips = player.position().add(moved).add(0, BodyAnim.HIPS, 0);
		Vec3 along = line.anchor().subtract(hips).normalize();
		if (WallCrawl.isHeadDown(player)) return hips.add(along.scale(0.75));
		Vec3 right = Vec3.directionFromRotation(0f, player.yBodyRot).cross(new Vec3(0, 1, 0));
		return hips.add(along.scale(0.98)).add(right.subtract(along.scale(right.dot(along))).normalize().scale(0.33));
	}

	/** The waves around the head in the comics: at the top of the screen, for as long as a shiver. */
	private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !player.hasAttached(McuAttachments.DANGER)) return;
		float age = player.level().getGameTime() - player.getAttachedOrElse(McuAttachments.DANGER, 0L) + delta.getGameTimeDeltaPartialTick(false);
		if (age < 0 || age > WARNING) return;
		int colour = (int) (230 * (1 - age / WARNING)) << 24 | (SpiderAbilities.senses(player) ? 0xFFFFFF : 0xFF4A55);
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		for (int ray = 0; ray < 7; ray++) {
			double a = Math.toRadians(-160 + ray * 140 / 6.0);
			for (int i = 0; i < 26; i++) {
				double r = 46 + i + age * 0.8, wave = Math.sin(i * 0.75 + age * 1.2) * 2.6;
				int x = (int) (cx + Math.cos(a) * r - Math.sin(a) * wave), y = (int) (cy + Math.sin(a) * r + Math.cos(a) * wave);
				g.fill(x, y, x + 2, y + 2, colour);
			}
		}
	}
}
