package com.mcumod.client.render.symbiote;

import com.mcumod.client.OldWorld;
import com.mcumod.client.render.GeometryUtil;
import com.mcumod.phases.symbiote.Carnage;
import com.mcumod.phases.symbiote.Strain;
import com.mcumod.phases.symbiote.Symbiote;
import com.mcumod.phases.symbiote.SymbioteFx;
import com.mcumod.phases.symbiote.SymbiotePowers;
import com.mcumod.phases.symbiote.Tendril;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What grows out of a symbiote for a moment: an arm that reaches far, blades, spikes, a shield. And how its body moves meanwhile. */
public final class SymbioteGestures {

	/** What the body does, each from 0 to 1. @param cut how far the blade has gone across */
	public record Frame(float claws, float blade, float cut, float lash, float spikes, float devour, float shield) {
		static final Frame NONE = new Frame(0, 0, 0, 0, 0, 0, 0);

		float jaw() {
			return Math.max(Math.max(Math.max(0.55f * claws, 0.85f * blade), Math.max(0.6f * lash, spikes)), Math.max(devour, 0.25f * shield));
		}
	}

	public static final RenderStateDataKey<Frame> FRAME = RenderStateDataKey.create(() -> "mcu:symbiote_gesture");
	/** Ticks an arm takes to get there, and to come back. */
	private static final float GOES = 4, COMES = 6;
	private static final int THORNS = 26, WIDE = 12, HIGH = 7;

	private static final class Act {
		final SymbioteFx fx;
		final double start;
		final Tendril arm = new Tendril();
		/** When it lets go. */
		double ends;
		Vec3 to;

		Act(SymbioteFx fx, double start) {
			this.fx = fx;
			this.start = start;
			ends = start + fx.ticks();
			to = fx.to();
		}

		boolean isOver(double now) {
			return now >= ends + (fx.kind() == SymbioteFx.Kind.LASH ? COMES : 0) || now < start - 2;
		}

		/** Comes, stays, goes: in so many ticks. */
		float out(double now, float in, float back) {
			return (float) Math.clamp(Math.min((now - start) / in, (ends - now) / back), 0, 1);
		}

		float reach(double now) {
			double gone = Math.min((now - start) / GOES, 1);
			return (float) Math.clamp(now <= ends ? gone : gone * (1 - (now - ends) / COMES), 0, 1);
		}
	}

	private static final List<Act> ACTS = new ArrayList<>();
	private static final Map<Player, float[]> SHIELDS = new WeakHashMap<>();

	private SymbioteGestures() {
	}

	static void register() {
		OldWorld.forget(() -> {
			ACTS.clear();
			SHIELDS.clear();
		});
		ClientPlayNetworking.registerGlobalReceiver(SymbioteFx.TYPE, (fx, context) -> {
			ClientLevel level = context.client().level;
			if (level == null) return;
			double now = level.getGameTime();
			if (fx.kind() == SymbioteFx.Kind.LET_GO) {
				for (Act act : ACTS) if (act.fx.entity() == fx.entity() && act.fx.kind() == SymbioteFx.Kind.LASH) act.ends = Math.min(act.ends, Math.max(now, act.start + GOES));
				return;
			}
			ACTS.removeIf(act -> act.fx.entity() == fx.entity() && act.fx.kind() == fx.kind());
			ACTS.add(new Act(fx, now));
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			ACTS.removeIf(act -> act.isOver(level.getGameTime()) || level.getEntity(act.fx.entity()) == null);
			for (Player player : level.players()) {
				boolean up = SymbiotePowers.shields(player);
				float[] shield = SHIELDS.get(player);
				if (shield == null) {
					if (!up) continue;
					SHIELDS.put(player, shield = new float[2]);
				}
				shield[0] = shield[1];
				shield[1] = Mth.clamp(shield[1] + (up ? 0.25f : -0.2f), 0f, 1f);
				if (shield[0] == 0 && shield[1] == 0) SHIELDS.remove(player);
			}
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || ACTS.isEmpty() && SHIELDS.isEmpty()) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			draw(mc.level, context.submitNodeCollector(), context.poseStack(), context.levelState().cameraRenderState.pos, partial);
		});
	}

	/** What that one does now. */
	static Frame frame(Entity one, float partial) {
		float shield = one instanceof Player player && SHIELDS.get(player) instanceof float[] s ? Mth.lerp(partial, s[0], s[1]) : 0, claws = 0, blade = 0, cut = 0, lash = 0, spikes = 0, devour = 0;
		double now = one.level().getGameTime() + partial;
		boolean any = shield > 0;
		for (Act act : ACTS) {
			if (act.fx.entity() != one.getId() || act.isOver(now)) continue;
			any = true;
			switch (act.fx.kind()) {
				case CLAW -> claws = act.out(now, 1, 3);
				case BLADE -> {
					blade = act.out(now, 2, 3);
					cut = (float) Math.clamp((now - act.start - 1) / 5, 0, 1);
				}
				case LASH -> lash = Math.min(1, act.reach(now) * 1.5f);
				case SPIKES -> spikes = act.out(now, 3, 8);
				case DEVOUR -> devour = act.out(now, 3, 5);
				default -> { }
			}
		}
		return any ? new Frame(claws, blade, cut, lash, spikes, devour, shield) : Frame.NONE;
	}

	/** On whatever is drawn of that body, whoever is inside as well. */
	public static void pose(HumanoidModel<?> model, HumanoidRenderState state) {
		Frame f = state.getDataOrDefault(FRAME, Frame.NONE);
		if (f == Frame.NONE) return;
		float up = model.head.xRot, turn = model.head.yRot;
		arm(model.rightArm, f.blade, -1.45f + up * 0.6f, Mth.lerp(f.cut, 1.0f, -1.0f), 0);
		arm(model.rightArm, f.lash, -Mth.HALF_PI + up, turn, 0);
		arm(model.rightArm, f.shield, -1.35f, -0.35f, 0);
		arm(model.leftArm, f.shield, -1.35f, 0.35f, 0);
		arm(model.rightArm, f.spikes, 0.25f, 0, 1.15f);
		arm(model.leftArm, f.spikes, 0.25f, 0, -1.15f);
		arm(model.rightArm, f.devour, -1.2f + up, 0.25f, 0);
		arm(model.leftArm, f.devour, -1.2f + up, -0.25f, 0);
		model.head.xRot = Mth.lerp(f.spikes, model.head.xRot, -0.55f);
		model.head.z -= 2.5f * f.devour;
		model.head.y += 0.8f * f.devour;
	}

	private static void arm(ModelPart arm, float weight, float x, float y, float z) {
		if (weight <= 0) return;
		arm.xRot = Mth.lerp(weight, arm.xRot, x);
		arm.yRot = Mth.lerp(weight, arm.yRot, y);
		arm.zRot = Mth.lerp(weight, arm.zRot, z);
	}

	static boolean own(Entity one) {
		Minecraft mc = Minecraft.getInstance();
		return one == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
	}

	private static Strain strain(Entity one) {
		return one instanceof Carnage ? Strain.CARNAGE : one instanceof Player player ? Symbiote.strain(player) : Strain.VENOM;
	}

	/** At the end of the right arm, held out. */
	private static Vec3 hand(Entity one, float partial, Vec3 look) {
		Vec3 right = new Vec3(-look.z, 0, look.x);
		right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
		double size = one.getBbHeight() / 1.8;
		if (own(one)) return one.getEyePosition(partial).add(look.scale(0.7)).add(right.scale(0.42)).add(0, -0.36, 0);
		return one.getPosition(partial).add(0, 1.32 * size, 0).add(right.scale(0.36 * size)).add(look.scale(0.72 * size));
	}

	private static void draw(ClientLevel level, SubmitNodeCollector out, PoseStack pose, Vec3 camera, float partial) {
		double now = level.getGameTime() + partial;
		for (Act act : ACTS) {
			Entity one = level.getEntity(act.fx.entity());
			if (one == null || act.isOver(now)) continue;
			if (act.fx.kind() == SymbioteFx.Kind.LASH) {
				Entity other = act.fx.other() < 0 ? null : level.getEntity(act.fx.other());
				if (other != null) act.to = other.getPosition(partial).add(0, other.getBbHeight() * 0.55, 0);
				Vec3 look = one.getViewVector(partial), from = hand(one, partial, look);
				act.arm.shape(from.subtract(camera).toVector3f(), look.toVector3f(), act.to.subtract(camera).toVector3f(), act.reach(now), (float) (now - act.start), one.getId());
				tendril(pose, out, light(level, from), strain(one), act.arm, own(one) ? 0.07f : 0.12f);
			} else if (act.fx.kind() == SymbioteFx.Kind.SPIKES) {
				Vec3 middle = one.getPosition(partial).add(0, one.getBbHeight() * 0.55, 0);
				spikes(pose, out, light(level, middle), strain(one), middle.subtract(camera), act.out(now, 3, 8), (float) act.fx.to().distanceTo(act.fx.from()), one.getId(), own(one) ? one.getViewVector(partial) : null);
			}
		}
		for (Map.Entry<Player, float[]> entry : SHIELDS.entrySet()) {
			Player player = entry.getKey();
			if (player.level() == level && !player.isRemoved()) shield(pose, out, player, camera, Mth.lerp(partial, entry.getValue()[0], entry.getValue()[1]), partial, now);
		}
	}

	private static int light(ClientLevel level, Vec3 at) {
		return LightCoordsUtil.getLightCoords(level, BlockPos.containing(at));
	}

	/** @param thick half its width where it grows; its shape is where the pose is */
	static void tendril(PoseStack pose, SubmitNodeCollector out, int light, Strain strain, Tendril arm, float thick) {
		float[] j = arm.joints;
		int last = 3 * Tendril.LINKS;
		if (Math.abs(j[0] - j[last]) + Math.abs(j[1] - j[last + 1]) + Math.abs(j[2] - j[last + 2]) < 0.02f) return;
		out.submitCustomGeometry(pose, RenderTypes.entityCutout(SymbioteBody.texture(strain, "_flesh")), (p, vc) -> {
			Vec3 from = new Vec3(j[0], j[1], j[2]), way = Vec3.ZERO;
			for (int i = 1; i <= Tendril.LINKS; i++) {
				Vec3 to = new Vec3(j[3 * i], j[3 * i + 1], j[3 * i + 2]);
				way = to.subtract(from);
				if (way.lengthSqr() < 1e-8) continue;
				// A little into the next: no gap where it bends.
				GeometryUtil.beam(p, vc, from, to.add(way.scale(0.12)), thick * arm.thick[i - 1], thick * arm.thick[i] * 1.04, 0xFFFFFFFF, light);
				from = to;
			}
			if (way.lengthSqr() < 1e-8) return;
			Vec3 ahead = way.normalize(), side = ahead.cross(Math.abs(ahead.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
			for (int i = 0; i < 3; i++) { // it holds on with these
				double a = i * Math.PI * 2 / 3;
				Vec3 away = side.scale(Math.cos(a)).add(up.scale(Math.sin(a))), knee = from.add(away.scale(1.5 * thick)).add(ahead.scale(1.2 * thick));
				GeometryUtil.beam(p, vc, from, knee, thick * 0.3, thick * 0.24, 0xFFFFFFFF, light);
				GeometryUtil.beam(p, vc, knee, from.add(away.scale(0.7 * thick)).add(ahead.scale(3 * thick)), thick * 0.24, thick * 0.03, 0xFFFFFFFF, light);
			}
		});
	}

	/** Out of the whole body, none down into the ground. @param out 0 to 1; @param look where they look who see it with their own eyes, or null: those before them start further away */
	static void spikes(PoseStack pose, SubmitNodeCollector collector, int light, Strain strain, Vec3 middle, float out, float reach, int seed, Vec3 look) {
		if (out <= 0.01f) return;
		collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SymbioteBody.texture(strain, "_flesh")), (p, vc) -> {
			for (int i = 0; i < THORNS; i++) {
				double y = 0.92 - 1.25 * (i + 0.5) / THORNS, flat = Math.sqrt(1 - y * y), a = i * 2.39996 + seed;
				Vec3 way = new Vec3(Math.cos(a) * flat, y, Math.sin(a) * flat);
				double length = out * reach * (0.72 + 0.28 * Math.abs(Math.sin(i * 12.9 + seed)));
				if (look != null && way.dot(look) > 0.9) continue;
				double wide = look == null ? 1 : 0.5, from = look == null ? 0.25 : 0.7;
				Vec3 root = middle.add(way.x * from, look == null ? way.y * 0.6 : way.y * 0.6 - 0.25, way.z * from), bend = new Vec3(Math.sin(i * 3.1), Math.cos(i * 2.3), Math.sin(i * 1.7)).scale(0.07 * length);
				Vec3 half = root.add(way.scale(length * 0.5)).add(bend);
				GeometryUtil.beam(p, vc, root, half, 0.11 * wide, 0.065 * wide, 0xFFFFFFFF, light);
				GeometryUtil.beam(p, vc, half, root.add(way.scale(length)), 0.065 * wide, 0.004, 0xFFFFFFFF, light);
			}
		});
	}

	/** A sheet of it that bulges in front of them, uneven at its edges. One sees over it with one's own eyes. */
	private static void shield(PoseStack pose, SubmitNodeCollector out, Player player, Vec3 camera, float up, float partial, double now) {
		if (up <= 0.01f) return;
		Vec3 foot = player.getPosition(partial), seen = foot.subtract(camera);
		boolean own = own(player);
		double yaw = Math.toRadians(player.getViewYRot(partial)), size = player.getBbHeight() / 1.8, top = (own ? 1.22 : 1.95) * size, low = 0.12 * size;
		int light = light((ClientLevel) player.level(), foot.add(0, 1, 0));
		Vec3[][] outer = new Vec3[WIDE + 1][HIGH + 1], inner = new Vec3[WIDE + 1][HIGH + 1];
		double middle = (top + low) / 2;
		for (int i = 0; i <= WIDE; i++) {
			double s = 2.0 * i / WIDE - 1, turn = yaw + Math.toRadians(64) * s * up, tall = up * (1 - 0.32 * s * s + 0.09 * Math.sin(i * 2.7) + 0.02 * Math.sin(now * 0.2 + i));
			for (int k = 0; k <= HIGH; k++) {
				double v = 2.0 * k / HIGH - 1, far = (0.98 + 0.22 * (1 - v * v) - 0.1 * s * s + 0.025 * Math.sin(i * 1.7 + k * 2.3 + now * 0.16)) * size;
				double h = middle + v * tall * (top - low) / 2;
				Vec3 way = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
				outer[i][k] = seen.add(way.x * far, h, way.z * far);
				inner[i][k] = seen.add(way.x * (far - 0.09), h, way.z * (far - 0.09));
			}
		}
		out.submitCustomGeometry(pose, RenderTypes.entityCutout(SymbioteBody.texture(Symbiote.strain(player), "_flesh")), (p, vc) -> {
			for (int i = 0; i < WIDE; i++) for (int k = 0; k < HIGH; k++) {
				float u = i % 4 / 4f, v = (HIGH - 1 - k) % 4 / 4f;
				quad(p, vc, outer[i][k], outer[i][k + 1], outer[i + 1][k + 1], outer[i + 1][k], u, v, light);
				quad(p, vc, inner[i + 1][k], inner[i + 1][k + 1], inner[i][k + 1], inner[i][k], u, v, light);
				if (k == 0) quad(p, vc, inner[i][0], outer[i][0], outer[i + 1][0], inner[i + 1][0], u, v, light);
				if (k == HIGH - 1) quad(p, vc, outer[i][HIGH], inner[i][HIGH], inner[i + 1][HIGH], outer[i + 1][HIGH], u, v, light);
				if (i == 0) quad(p, vc, inner[0][k], inner[0][k + 1], outer[0][k + 1], outer[0][k], u, v, light);
				if (i == WIDE - 1) quad(p, vc, outer[WIDE][k], outer[WIDE][k + 1], inner[WIDE][k + 1], inner[WIDE][k], u, v, light);
			}
		});
	}

	/** Seen from both sides: a fold of it may turn its back. */
	private static void quad(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u, float v, int light) {
		Vec3 n = b.subtract(a).cross(d.subtract(a));
		if (n.lengthSqr() < 1e-12) return;
		n = n.normalize();
		float s = 0.25f;
		vertex(pose, vc, a, u, v + s, n, light);
		vertex(pose, vc, b, u, v, n, light);
		vertex(pose, vc, c, u + s, v, n, light);
		vertex(pose, vc, d, u + s, v + s, n, light);
		vertex(pose, vc, d, u + s, v + s, n, light);
		vertex(pose, vc, c, u + s, v, n, light);
		vertex(pose, vc, b, u, v, n, light);
		vertex(pose, vc, a, u, v + s, n, light);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 at, float u, float v, Vec3 normal, int light) {
		vc.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
	}

	/** For a body that has some of its own, in its model: the units of a model, and up is down. @param drawn which way something draws them, or null */
	static void wave(Tendril arm, ModelPart root, float length, float time, int seed, Vector3f drawn) {
		Vector3f from = new Vector3f(root.x / 16, root.y / 16, root.z / 16), way = new Vector3f(from.x * 2.2f, -0.75f, from.z * 2.2f).normalize();
		if (drawn != null) way.lerp(drawn, 0.75f).normalize();
		float sway = 0.35f * Mth.sin(time * 0.09f + seed * 1.9f), nod = 0.3f * Mth.cos(time * 0.07f + seed * 2.7f);
		arm.shape(from, way, new Vector3f(from).add((way.x + sway) * length, way.y * length, (way.z + nod) * length), 1, time, seed);
	}
}
