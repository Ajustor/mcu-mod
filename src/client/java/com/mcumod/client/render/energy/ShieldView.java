package com.mcumod.client.render.energy;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.RenderPipelinesInvoker;
import com.mcumod.client.mixin.RenderTypeInvoker;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.core.energy.EnergyShield;
import com.mcumod.core.energy.EnergyShields;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The shields of energy people carry (shader {@code core/energy_shield}): a curved pane in front of them, or a bubble around. */
final class ShieldView {

	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
			.withLocation(McuMod.id("pipeline/energy_shield"))
			.withVertexShader(McuMod.id("core/energy_shield"))
			.withFragmentShader(McuMod.id("core/energy_shield"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.GLOBALS)
			.withVertexBinding(0, DefaultVertexFormat.ENTITY)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
			.withCull(false)
			.build();
	private static final RenderType TYPE = RenderTypeInvoker.mcu$create("mcu_energy_shield", RenderSetup.builder(PIPELINE).createRenderSetup());
	/** How far in front of its carrier a pane stands. */
	private static final double AHEAD = 0.95;

	private record Blow(Vec3 at, double time) {
	}

	private static final Map<Entity, Blow> BLOWS = new WeakHashMap<>();

	private ShieldView() {
	}

	static void register() {
		RenderPipelinesInvoker.mcu$register(PIPELINE);
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || LivePortals.isDrawing()) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			for (Entity entity : mc.level.entitiesForRendering()) {
				if (!(entity instanceof LivingEntity carrier)) continue;
				EnergyShield shield = carrier.getAttached(EnergyShields.SHIELD);
				if (shield == null) continue;
				float open = shield.open(mc.level.getGameTime() + (double) partial);
				if (open <= 0 || carrier.isInvisible()) continue;
				submit(context.submitNodeCollector(), context.poseStack(), context.levelState().cameraRenderState.pos, carrier, shield, open, partial);
			}
		});
	}

	static void struck(Entity carrier, Vec3 at) {
		BLOWS.put(carrier, new Blow(at.subtract(carrier.position()), carrier.level().getGameTime()));
	}

	private static void submit(SubmitNodeCollector out, PoseStack pose, Vec3 eye, LivingEntity carrier, EnergyShield shield, float open, float partial) {
		EnergyShield.Kind kind = shield.kind();
		Vec3 feet = carrier.getPosition(partial);
		if (DomeVeil.hides(feet.x, feet.y, feet.z)) return;
		Vec3 middle = feet.add(0, carrier.getBbHeight() * (kind.isAround() ? 0.5 : 0.55), 0).subtract(eye);
		double now = carrier.level().getGameTime() + (double) partial;
		int left = (int) (240 * shield.reserve().left(kind.rules(), (long) now)), alpha = 255;
		float yaw = (EnergyShields.turned(carrier, partial) + (kind.behind() ? 180 : 0)) * Mth.DEG_TO_RAD;
		boolean around = kind.isAround();
		double radius = around ? kind.size() : AHEAD;
		// A pane is a little narrower than what it covers, so that it does not close on itself.
		double wide = around ? Math.PI : Math.toRadians(kind.halfAngle()) * 0.82, tall = around ? Math.PI / 2 : kind.size();
		Blow blow = BLOWS.get(carrier);
		int hitU = 0, hitV = 0, age = 4000;
		if (blow != null && now - blow.time < 30) {
			Vec3 to = blow.at.subtract(0, carrier.getBbHeight() * (around ? 0.5 : 0.55), 0);
			double turn = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-to.x, to.z) - yaw)) * Mth.DEG_TO_RAD;
			hitU = (int) (Math.clamp(turn, -wide, wide) * radius * 256);
			hitV = (int) ((around ? Math.asin(Math.clamp(to.y / Math.max(0.1, to.length()), -1, 1)) * radius : Math.clamp(to.y, -tall, tall)) * 256);
			age = (int) ((now - blow.time) / 20 * 16 * 4) / 4;
		}
		int u1 = hitU, v1 = hitV, ages = age, columns = around ? 28 : 14, rows = around ? 14 : 8, rgb = kind.colour();
		double grown = open * open * (3 - 2 * open);
		out.submitCustomGeometry(pose, TYPE, (p, vc) -> {
			for (int i = 0; i < columns; i++) for (int j = 0; j < rows; j++) {
				for (int corner = 0; corner < 4; corner++) {
					double a = (corner == 0 || corner == 3 ? i : i + 1) * 2.0 / columns - 1, b = (corner < 2 ? j : j + 1) * 2.0 / rows - 1;
					vertex(p, vc, middle, yaw, around, radius, a, b, wide * (around ? 1 : grown), tall * grown, rgb, alpha, u1, v1, ages, left);
				}
			}
		});
	}

	/** @param a across, @param b up, -1 to 1 */
	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 middle, float yaw, boolean around, double radius, double a, double b, double wide, double tall,
			int rgb, int alpha, int hitU, int hitV, int age, int left) {
		double turn = yaw + a * wide, x, y, z, nx, ny, nz, u = a * wide * radius, v, rim;
		if (around) {
			double up = b * tall;
			nx = -Math.sin(turn) * Math.cos(up);
			ny = Math.sin(up);
			nz = Math.cos(turn) * Math.cos(up);
			x = nx * radius;
			y = ny * radius;
			z = nz * radius;
			v = up * radius;
			u *= Math.cos(up);
			rim = 0;
		} else {
			// Corners cut: a shield, not a window. It leans back a little at the top.
			double cut = 1 - 0.30 * Math.pow(Math.abs(a), 3);
			v = b * tall * cut;
			nx = -Math.sin(turn);
			ny = 0;
			nz = Math.cos(turn);
			double away = radius - 0.10 * b * b;
			x = nx * away;
			y = v;
			z = nz * away;
			rim = Math.max(Math.abs(a), Math.abs(b));
		}
		vc.addVertex(pose, (float) (middle.x + x), (float) (middle.y + y), (float) (middle.z + z)).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) Math.max(1, alpha * (1 - rim * 0.98)))
				.setUv((float) u, (float) v).setUv1(hitU, hitV).setUv2(age, left).setNormal(pose, (float) nx, (float) ny, (float) nz);
	}
}
