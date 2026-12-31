package com.mcumod.client.render.octopus;

import com.mcumod.client.anim.CaseStep;
import com.mcumod.client.anim.PlatformStep;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.PodStep;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.phases.octopus.ArmBody;
import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmClaw;
import com.mcumod.phases.octopus.ArmMode;
import com.mcumod.phases.octopus.ArmMotion;
import com.mcumod.phases.octopus.ArmOrder;
import com.mcumod.phases.octopus.ArmPose;
import com.mcumod.phases.octopus.ArmTask;
import com.mcumod.phases.octopus.ArmsLift;
import com.mcumod.phases.octopus.ArmsState;
import com.mcumod.phases.octopus.BodyFrame;
import com.mcumod.phases.octopus.OctopusArms;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The arms of everybody around, doubles of players too, moved once a tick from what is seen of their wearer and from what they were told ({@link OctopusArms#STATE}). */
public final class ArmsView {

	/** In the render state of a player: their arms, or null. */
	static final RenderStateDataKey<ArmsFrame> ARMS = RenderStateDataKey.create(() -> "mcu:octopus_arms");

	/** Blocks: further, they are not moved. */
	private static final double SEEN = 96;
	/** Ticks between two looks at how much room there is, and blocks it takes over the head and behind the back. */
	private static final int LOOKS = 10;
	private static final double OVER = 1.25, BEHIND = 1.5;
	/** As many pictures as may be drawn of one player at a time: the world, a mirror, a screen. */
	private static final int PICTURES = 6;
	private static final Map<LivingEntity, Seen> ALL = new WeakHashMap<>();

	static final class Seen {
		final ArmMotion motion;
		final ArmBody body = new ArmBody();
		HarnessFit fit = HarnessFit.BARE;
		private final ArmTask[] tasks = new ArmTask[ArmChain.ARMS];
		private final ArmsFrame[] frames = new ArmsFrame[PICTURES];
		private final BodyFrame at = new BodyFrame();
		private final ArmPose pose = new ArmPose();
		private final Vector3f socket = new Vector3f();
		private int next;
		private float space = 1f;
		/** How much of each arm is where it really is, for one's own eyes. */
		final float[] real = new float[ArmChain.ARMS], realBefore = new float[ArmChain.ARMS];

		Seen(int seed) {
			motion = new ArmMotion(seed);
		}
	}

	private ArmsView() {
	}

	static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player player : level.players()) tick(level, player);
			for (Entity entity : level.entitiesForRendering()) if (entity instanceof Mannequin one) tick(level, one);
		});
	}

	/** Null for whoever has none. */
	static Seen of(Player player) {
		return ALL.get(player);
	}

	public static boolean isWorn(Entity entity) {
		return entity instanceof LivingEntity && entity.hasAttached(OctopusArms.STATE);
	}

	/** How far out of the body they may be, in blocks: up to where the longest of them would be if it were straight. */
	public static double reach(Entity entity) {
		if (!(entity instanceof LivingEntity player) || !isWorn(player)) return 0;
		Seen seen = ALL.get(player);
		return (seen == null ? ArmChain.LENGTH : seen.motion.longest() + ArmClaw.reach(0f)) * BodyFrame.PIXEL * player.getScale();
	}

	// ------------------------------------------------------------------------------------------------ once a tick

	private static void tick(ClientLevel level, LivingEntity player) {
		ArmsState state = player.getAttached(OctopusArms.STATE);
		Entity eyes = Minecraft.getInstance().getCameraEntity();
		if (state == null || eyes != null && eyes.distanceToSqr(player) > SEEN * SEEN) {
			ALL.remove(player);
			return;
		}
		Seen seen = ALL.computeIfAbsent(player, p -> new Seen(p.getUUID().hashCode()));
		ArmBody body = seen.body;
		body.x = player.getX();
		body.y = player.getY();
		body.z = player.getZ();
		body.yaw = player.yBodyRot;
		body.scale = player.getScale();
		body.crouches = player.isCrouching() && !isLifted(player);
		body.ground = (player.onGround() || player.isPassenger()) && !player.isVisuallySwimming() && !player.isSleeping();
		body.stride = player.walkAnimation.position();
		body.powered = state.powered();
		body.length = state.length();
		body.stow = state.stow();
		seen.fit = HarnessFit.of(player.getItemBySlot(EquipmentSlot.CHEST));
		body.depth = seen.fit.depth();
		if ((level.getGameTime() + player.getId()) % LOOKS == 0) seen.space = room(level, player);
		// Between the arms of a machine that puts a suit on them, they are in the way.
		boolean dressed = player instanceof Player one && (PlatformStep.frame(one, 1f) != null || com.mcumod.client.anim.RingStep.frame(one, 1f) != null || CaseStep.frame(one, 1f) != null || PodStep.frame(one, 1f) != null);
		body.room += ((dressed ? 0f : seen.space) - body.room) * 0.12f;
		for (int i = 0; i < ArmChain.ARMS; i++) seen.tasks[i] = task(level, state.arm(i));
		seen.motion.tick(body, seen.tasks, level.getGameTime());
		for (int i = 0; i < ArmChain.ARMS; i++) {
			seen.realBefore[i] = seen.real[i];
			seen.real[i] = Mth.clamp(seen.real[i] + (seen.motion.isPlaced(i) ? 0.25f : -0.12f), 0f, 1f);
		}
	}

	private static boolean isLifted(LivingEntity one) {
		return one instanceof Player player && ArmsLift.isLifted(player);
	}

	private static ArmTask task(ClientLevel level, ArmOrder order) {
		if (!order.mode().aims) return new ArmTask(order.mode(), 0, 0, 0, 0, 0, 0, 0);
		Vec3 at = order.at(), out = order.normal();
		Entity whom = order.entity() == ArmOrder.NOBODY ? null : level.getEntity(order.entity());
		if (whom != null) at = whom.getBoundingBox().getCenter();
		return new ArmTask(order.mode(), at.x, at.y, at.z, (float) out.x, (float) out.y, (float) out.z, order.since());
	}

	/** Under a low ceiling, or with a wall behind them, they keep them close. */
	private static float room(ClientLevel level, LivingEntity player) {
		float scale = player.getScale();
		Vec3 head = player.position().add(0, player.getBbHeight(), 0), back = player.position().add(0, 1.25 * scale, 0), behind = Vec3.directionFromRotation(0f, player.yBodyRot).scale(-BEHIND * scale);
		return Math.min(share(level, player, head, new Vec3(0, OVER * scale, 0)), share(level, player, back, behind));
	}

	private static float share(ClientLevel level, LivingEntity player, Vec3 from, Vec3 way) {
		HitResult hit = level.clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.MISS ? 1f : (float) Mth.clamp((hit.getLocation().distanceTo(from) / way.length() - 0.35) / 0.6, 0, 1);
	}

	// ------------------------------------------------------------------------------------------------ once a picture

	/** @param player null for whoever is not to be seen with them @param state already filled in: where it is drawn, and how it is turned */
	public static void show(LivingEntity player, AvatarRenderState state, float partial) {
		if (isLifted(player)) { // the claws walk: the legs hang
			state.walkAnimationSpeed = 0f;
			state.isCrouching = false;
		}
		state.setData(ARMS, player == null ? null : extract(player, state, partial));
	}

	private static ArmsFrame extract(LivingEntity player, AvatarRenderState state, float partial) {
		Seen seen = player.hasAttached(OctopusArms.STATE) ? ALL.get(player) : null;
		if (seen == null) return null;
		state.showCape = false; // the plate is where it hangs from
		seen.body.lies = Mth.DEG_TO_RAD * Math.max(PodPose.lean(state), 90f * state.swimAmount);
		int i = seen.next++ % PICTURES;
		ArmsFrame frame = seen.frames[i] == null ? seen.frames[i] = new ArmsFrame() : seen.frames[i];
		frame.fit = seen.fit;
		seen.at.set(state.x, state.y, state.z, state.bodyRot, state.scale, state.isCrouching);
		float time = ArmMotion.time(player.level().getGameTime(), partial), floor = seen.motion.floor(partial);
		for (int arm = 0; arm < ArmChain.ARMS; arm++) {
			ArmPose pose = seen.motion.pose(arm, partial, seen.at, seen.pose);
			frame.chains[arm].solve(ArmChain.socket(arm, seen.fit.depth(), seen.socket), pose, time, seen.motion.own(arm), floor, ArmChain.Around.BODY);
			frame.hand(arm, pose);
		}
		return frame;
	}

	/** How much of them is out of the harness, for tests. */
	public static float out(Player player) {
		Seen seen = ALL.get(player);
		return seen == null ? Float.NaN : seen.motion.out(1f);
	}

	/** Whether that claw is on what it holds, for tests. */
	public static boolean isPlanted(Player player, int arm) {
		Seen seen = ALL.get(player);
		return seen != null && seen.motion.isPlanted(arm);
	}

	/** Where its palm is in the world, as last drawn with that body, for tests. */
	public static Vec3 palm(Player player, int arm) {
		Seen seen = ALL.get(player);
		if (seen == null) return null;
		BodyFrame at = new BodyFrame().set(player.getX(), player.getY(), player.getZ(), player.yBodyRot, player.getScale(), player.isCrouching());
		ArmPose pose = seen.motion.pose(arm, 1f, at, new ArmPose());
		ArmChain chain = new ArmChain().solve(ArmChain.socket(arm, seen.fit.depth(), new Vector3f()), pose, ArmMotion.time(player.level().getGameTime(), 0f), seen.motion.own(arm), seen.motion.floor(1f), ArmChain.Around.BODY);
		var world = at.toWorld(chain.palm(new Vector3f()), new org.joml.Vector3d());
		return new Vec3(world.x, world.y, world.z);
	}
}
