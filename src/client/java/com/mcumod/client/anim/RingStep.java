package com.mcumod.client.anim;

import com.mcumod.client.OldWorld;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.SuitRingRenderer;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.RingRig;
import com.mcumod.core.suit.RingWalk.Way;
import com.mcumod.phases.stark.platform.SuitRingBlockEntity;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Whoever walks with the ring around them: how they hold themselves, by how far they are, and the noise and the sparks of it. */
public final class RingStep {

	private static final float TURNS = 18f;
	/** Of the way to the line in the middle, each tick. */
	private static final double PULL = 0.12;

	private static final Set<SuitRingBlockEntity> ALL = new HashSet<>();

	private RingStep() {
	}

	public static void register() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof SuitRingBlockEntity ring) ALL.add(ring);
		});
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof SuitRingBlockEntity ring) ALL.remove(ring);
		});
		OldWorld.forget(ALL::clear);
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (SuitRingBlockEntity ring : ALL) {
				if (ring.getLevel() != level || ring.isRemoved() || !ring.isBusy() || !(ring.wearer() instanceof Player player)) continue;
				hold(ring, player);
				noise(level, ring);
			}
		});
	}

	/** Those that are loaded. */
	public static Set<SuitRingBlockEntity> all() {
		return ALL;
	}

	private static SuitRingBlockEntity of(Player player) {
		for (SuitRingBlockEntity ring : ALL) if (!ring.isRemoved() && ring.getLevel() == player.level() && ring.isBusy() && ring.wearer() == player) return ring;
		return null;
	}

	/** Their plates are seen shutting, or opening, in the ring. */
	static boolean isHandled(Player player) {
		return of(player) != null;
	}

	/** One player, on one frame. */
	public record Frame(float t) {

		/** Last word on the limbs, after everything else. */
		public void apply(HumanoidModel<?> model) {
			float legs = RingRig.legs(t), arms = RingRig.arms(t);
			turn(model.rightLeg, legs, RingRig.stride(1, t), 0f);
			turn(model.leftLeg, legs, RingRig.stride(-1, t), 0f);
			turn(model.rightArm, arms, 0f, RingRig.armsOut(t));
			turn(model.leftArm, arms, 0f, -RingRig.armsOut(t));
			// The helmet comes down on a head that looks ahead.
			turn(model.head, RingRig.head(t), 0f, 0f);
		}

		private static void turn(ModelPart part, float by, float swing, float out) {
			part.xRot = Mth.lerp(by, part.xRot, swing);
			part.yRot = Mth.lerp(by, part.yRot, 0f);
			part.zRot = Mth.lerp(by, part.zRot, out);
		}
	}

	/** Null when no ring is around them. */
	public static Frame frame(Player player, float partial) {
		SuitRingBlockEntity ring = of(player);
		return ring == null ? null : new Frame(ring.beat(partial));
	}

	/** Through one's own eyes: the hands leave the screen while they are held aside. */
	static float hidden(Player player, float partial) {
		Frame frame = frame(player, partial);
		return frame == null ? 0f : RingRig.arms(frame.t);
	}

	/** Everybody faces the way they go. One's own game also brings oneself to the line in the middle. */
	private static void hold(SuitRingBlockEntity ring, Player player) {
		player.yBodyRot += Mth.clamp(Mth.wrapDegrees(ring.heading() - player.yBodyRot), -TURNS, TURNS);
		if (!(player instanceof LocalPlayer me) || !me.onGround()) return;
		Vec3 aside = ring.across(), speed = me.getDeltaMovement();
		if (Math.abs(goes(me).dot(aside)) > 0.6) return; // they want to go
		me.setDeltaMovement(speed.add(aside.scale(-PULL * ring.fromLine(me))));
	}

	/** The way their keys take them. */
	private static Vec3 goes(LocalPlayer me) {
		Vec2 keys = me.input.getMoveVector();
		return new Vec3(keys.x, 0, keys.y).yRot(-me.getYRot() * Mth.DEG_TO_RAD);
	}

	private static void noise(ClientLevel level, SuitRingBlockEntity ring) {
		float now = ring.beat(1f), before = ring.beat(0f), from = Math.min(now, before), to = Math.max(now, before);
		if (from == to) return;
		for (Load load : Load.values()) {
			if (passes(RingRig.FILM.taken(load), from, to)) sound(level, SuitRingRenderer.inWorld(ring, load.middle()), SoundEvents.PISTON_EXTEND, 0.35f, 1.7f);
			if (passes(RingRig.FILM.there(load), from, to)) sound(level, SuitRingRenderer.inWorld(ring, load.middle()), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.7f, 1.1f);
			if (!passes(RingRig.FILM.shut(load), from, to)) continue;
			Vec3 middle = SuitRingRenderer.inWorld(ring, load.middle());
			sound(level, middle, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.35f, ring.walk().way() == Way.ON ? 1.7f : 1.3f);
			DynamicLights.flash(middle, 9, 4);
			Minecraft minecraft = Minecraft.getInstance();
			if (ring.wearer() == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) continue; // it would hide everything
			RandomSource random = level.getRandom();
			for (int side = -1; side <= 1; side += 2) {
				Vec3 at = SuitRingRenderer.inWorld(ring, load.middle().add(side * 0.25f, 0f, 0f, new Vector3f()));
				for (int i = 0; i < 4; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, random.nextGaussian() * 0.15, 0.1 + random.nextDouble() * 0.15, random.nextGaussian() * 0.15);
			}
		}
	}

	private static boolean passes(float moment, float from, float to) {
		return from < moment && moment <= to;
	}

	private static void sound(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
	}
}
