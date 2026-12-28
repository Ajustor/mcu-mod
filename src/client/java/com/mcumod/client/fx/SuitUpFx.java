package com.mcumod.client.fx;

import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.suit.SuitPiece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** A suit closing around somebody, piece after piece. */
public final class SuitUpFx {

	private static final int REACTOR = 0x5FE6FF;

	private SuitUpFx() {
	}

	private static Vec3 place(Player player, SuitPiece piece) {
		return player.position().add(0, player.getBbHeight() * switch (piece) {
			case HELMET -> 0.9;
			case CHEST -> 0.65;
			case LEGS -> 0.35;
			case BOOTS -> 0.08;
		}, 0);
	}

	public static void clamp(ClientLevel level, Player player, SuitPiece piece) {
		clamp(level, player, place(player, piece));
	}

	public static void clamp(ClientLevel level, Player player, Vec3 at) {
		DynamicLights.flash(at, 11, 5);
		if (inOwnEyes(player, at)) return;
		burst(level, at, 12, player.getScale() * 0.4);
		for (int i = 0; i < 3; i++) level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, level.getRandom().nextGaussian() * 0.05, 0.03, level.getRandom().nextGaussian() * 0.05);
	}

	/** Sparks there would hide everything. */
	private static boolean inOwnEyes(Player player, Vec3 at) {
		Minecraft minecraft = Minecraft.getInstance();
		return player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson() && at.distanceTo(player.getEyePosition()) < 0.7 * player.getScale();
	}

	/** One plate shuts. */
	public static void click(ClientLevel level, Player player, Vec3 at) {
		if (!inOwnEyes(player, at)) burst(level, at, 4, player.getScale() * 0.3);
		level.playLocalSound(at.x, at.y, at.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.3f, 1.7f + 0.3f * level.getRandom().nextFloat(), false);
	}

	public static void release(ClientLevel level, Player player, SuitPiece piece) {
		release(level, player, place(player, piece));
	}

	public static void release(ClientLevel level, Player player, Vec3 at) {
		burst(level, at, 6, player.getScale() * 0.4);
	}

	/** Every piece is on: the reactor feeds them all. */
	public static void complete(ClientLevel level, Player player) {
		Vec3 chest = place(player, SuitPiece.CHEST);
		BeamRenderer.glow(chest, REACTOR, 1.3f * player.getScale(), 8);
		if (!inOwnEyes(player, player.getEyePosition())) CastFxHandler.ring(level, player, ParticleTypes.ELECTRIC_SPARK, 28, 0.35);
		DynamicLights.flash(chest, 14, 10);
		CastFxHandler.sound(level, player, SoundEvents.BEACON_ACTIVATE, 0.7f, 1.8f);
	}

	private static void burst(ClientLevel level, Vec3 at, int count, double spread) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < count; i++) {
			Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.4, random.nextGaussian()).normalize();
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x + out.x * spread, at.y + out.y * spread, at.z + out.z * spread, out.x * 0.35, out.y * 0.35, out.z * 0.35);
		}
	}
}
