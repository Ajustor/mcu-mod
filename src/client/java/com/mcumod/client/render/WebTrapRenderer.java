package com.mcumod.client.render;

import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.phases.phase3.entity.WebTrap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The web between two walls: its threads leave the walls and meet, then the rings are woven, and all of it shivers when somebody runs into it. */
public class WebTrapRenderer extends EntityRenderer<WebTrap, WebTrapRenderer.State> {

	private static final int WHITE = 0xE8EEF4, SPOKES = 14;
	private static final float MEET = 6, WOVEN = 14, SHIVERS = 16;
	private static final float[] RINGS = {0.22f, 0.42f, 0.63f, 0.84f};

	public static final class State extends EntityRenderState {
		float yaw, width, shaken;
	}

	public WebTrapRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	/** Much wider than the box it is known by. */
	@Override
	protected AABB getBoundingBoxForCulling(WebTrap trap, float partialTick) {
		return super.getBoundingBoxForCulling(trap, partialTick).inflate(trap.width() / 2, WebTrap.HEIGHT, trap.width() / 2);
	}

	@Override
	public void extractRenderState(WebTrap trap, State state, float partialTick) {
		super.extractRenderState(trap, state, partialTick);
		state.yaw = trap.getYRot(partialTick);
		state.width = trap.width();
		state.shaken = trap.sinceShaken() + partialTick;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		float age = state.ageInTicks, high = (float) WebTrap.HEIGHT;
		float shiver = state.shaken < SHIVERS ? 0.22f * (1 - state.shaken / SHIVERS) * Mth.sin(state.shaken * 1.9f) : 0.012f * Mth.sin(age * 0.11f);
		Vec3 centre = new Vec3(0, high / 2, 0);
		List<Vec3> threads = new ArrayList<>();
		Vec3[] ends = new Vec3[SPOKES];
		for (int i = 0; i < SPOKES; i++) {
			double angle = Math.PI * 2 * (i + 0.5) / SPOKES, x = Math.cos(angle), y = Math.sin(angle);
			double reach = Math.min(state.width / 2 / Math.max(1.0e-3, Math.abs(x)), high / 2 / Math.max(1.0e-3, Math.abs(y))); // to the edge of a rectangle
			ends[i] = new Vec3(0, y * reach, x * reach);
			threads.add(centre.add(ends[i]));
			threads.add(centre.add(ends[i].scale(1 - Mth.clamp(age / MEET, 0f, 1f))).add(shiver, 0, 0));
		}
		for (int ring = 0; ring < RINGS.length; ring++) {
			float share = RINGS[RINGS.length - 1 - ring];
			if (age < MEET + (WOVEN - MEET) * ring / RINGS.length) break;
			double off = shiver * (1 - share);
			for (int i = 0; i < SPOKES; i++) {
				Vec3 a = centre.add(ends[i].scale(share)).add(off, 0, 0), b = centre.add(ends[(i + 1) % SPOKES].scale(share)).add(off, 0, 0);
				Vec3 sags = a.lerp(b, 0.5).lerp(centre, 0.06);
				threads.add(a);
				threads.add(sags);
				threads.add(sags);
				threads.add(b);
			}
		}
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, -state.yaw);
		BeamRenderer.threads(pose, out, threads, WHITE, 0.028f);
		pose.popPose();
		super.submit(state, pose, out, camera);
	}
}
