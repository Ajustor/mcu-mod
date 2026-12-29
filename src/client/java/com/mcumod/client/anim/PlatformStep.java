package com.mcumod.client.anim;

import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.suit.PlatformRig;
import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.PlatformSequence.Phase;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Whoever stands between the arms of the suit-up platform: how they hold themselves, on its clock. */
public final class PlatformStep {

	/** Beats: the limbs are given back once the mask is shut, or once the legs are free. */
	private static final float FREE = PlatformRig.DONE + 8f, OFF = Load.LEGS.there;
	/** Ticks the view takes to turn to the entrance, and degrees a tick the body does. */
	private static final int LOOKS = 10;
	private static final float TURNS = 18f;
	/** How far down one looks then, to see the racks and what the arms do at the height of one's hands. */
	private static final float DOWN = 20f;

	private static final Set<SuitPlatformBlockEntity> ALL = new HashSet<>();

	private PlatformStep() {
	}

	public static void register() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof SuitPlatformBlockEntity platform) ALL.add(platform);
		});
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof SuitPlatformBlockEntity platform) ALL.remove(platform);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(ALL::clear));
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player player : level.players()) {
				SuitPlatformBlockEntity platform = of(player);
				if (platform != null && holds(platform)) hold(platform, player);
			}
		});
	}

	/** Those that are loaded. */
	public static Set<SuitPlatformBlockEntity> all() {
		return ALL;
	}

	/** The one at work around them, or null. */
	private static SuitPlatformBlockEntity of(Player player) {
		for (SuitPlatformBlockEntity platform : ALL) if (!platform.isRemoved() && platform.getLevel() == player.level() && platform.sequence().isRunning() && platform.wearer() == player) return platform;
		return null;
	}

	/** Their plates are seen shutting, or opening, on the platform. */
	public static boolean isHandled(Player player) {
		return of(player) != null;
	}

	private static boolean holds(SuitPlatformBlockEntity platform) {
		return platform.sequence().phase() != Phase.RETREATING && platform.sequence().holdsWearer();
	}

	/** One player, on one frame. @param held how far their arms and their head do as the platform wants */
	public record Frame(float t, float held) {

		/** Last word on the limbs, after everything else. */
		public void apply(HumanoidModel<?> model) {
			float legs = Mth.clamp((t - OFF) / 4f, 0f, 1f) * Mth.clamp((FREE - t) / 8f, 0f, 1f);
			for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) turn(leg, Math.max(held, legs), 0f);
			turn(model.rightArm, held, PlatformRig.armsOut(t));
			turn(model.leftArm, held, -PlatformRig.armsOut(t));
			// The helmet comes down on a head that looks ahead.
			turn(model.head, held * Mth.clamp((t - 100f) / 12f, 0f, 1f), 0f);
		}

		private static void turn(ModelPart part, float by, float out) {
			part.xRot = Mth.lerp(by, part.xRot, 0f);
			part.yRot = Mth.lerp(by, part.yRot, 0f);
			part.zRot = Mth.lerp(by, part.zRot, out);
		}
	}

	/** Null when no arm is around them. */
	public static Frame frame(Player player, float partial) {
		SuitPlatformBlockEntity platform = of(player);
		if (platform == null || platform.sequence().phase() == Phase.RETREATING) return null;
		float t = platform.sequence().beat(partial);
		float low = platform.sequence().phase() == Phase.ASSEMBLING ? t / 6f : (t - OFF) / 10f;
		float held = Mth.clamp(low, 0f, 1f) * Mth.clamp((FREE - t) / 8f, 0f, 1f);
		return held <= 0f ? null : new Frame(t, held);
	}

	/** Through one's own eyes: the hands leave the screen, for they are held aside. */
	public static float hidden(Player player, float partial) {
		Frame frame = frame(player, partial);
		return frame == null ? 0f : frame.held;
	}

	/** Everybody faces the entrance. One's own game also brings oneself to the middle, unless one wants to go, and turns the view that way once. */
	private static void hold(SuitPlatformBlockEntity platform, Player player) {
		float yaw = platform.facing().toYRot();
		player.yBodyRot += Mth.clamp(Mth.wrapDegrees(yaw - player.yBodyRot), -TURNS, TURNS);
		if (!(player instanceof LocalPlayer me)) return;
		int ticks = platform.sequence().ticks();
		if (ticks < LOOKS) {
			float part = 1f / (LOOKS - ticks);
			me.setYRot(me.getYRot() + part * Mth.wrapDegrees(yaw - me.getYRot()));
			me.setXRot(Mth.lerp(part, me.getXRot(), DOWN));
		}
		if (me.input.getMoveVector().lengthSquared() > 0f || me.input.keyPresses.jump() || !me.onGround()) return;
		Vec3 off = platform.middle().subtract(me.position()), speed = me.getDeltaMovement();
		me.setDeltaMovement(off.x * 0.3, speed.y, off.z * 0.3);
	}
}
