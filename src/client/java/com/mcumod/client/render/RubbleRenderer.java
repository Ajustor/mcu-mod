package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;

/** A piece of stone tumbling through the air: what Ultron lifts out of the street, what the Hulk throws. */
public final class RubbleRenderer<T extends Entity> extends EntityRenderer<T, RubbleRenderer.State> {

	private static final RenderType RUBBLE = RenderTypes.entityCutout(McuMod.id("textures/entity/ultron/rubble.png"));
	/** How the size goes with the age, in ticks. */
	public interface Growth {
		float at(float age);
	}

	private final float size;
	private final Growth growth;

	public static final class State extends EntityRenderState {
		float yaw;
	}

	public RubbleRenderer(EntityRendererProvider.Context context, float size) {
		this(context, size, age -> 1);
	}

	/** One that changes size, up to {@code size}. */
	public RubbleRenderer(EntityRendererProvider.Context context, float size, Growth growth) {
		super(context);
		this.size = size;
		this.growth = growth;
		shadowRadius = 0.5f * size;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(T one, float partialTick) {
		return super.getBoundingBoxForCulling(one, partialTick).inflate(size / 2);
	}

	@Override
	public void extractRenderState(T one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.yaw = one.getId() * 47 % 360;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		float size = this.size * growth.at(state.ageInTicks);
		pose.pushPose();
		pose.translate(0f, Math.max(0.45f, 0.35f * size), 0f);
		pose.rotateDegrees(Axis.YP, state.yaw + state.ageInTicks * 4);
		pose.rotateDegrees(Axis.XP, state.yaw * 2 + state.ageInTicks * 5);
		pose.scale(size, size, size);
		out.submitCustomGeometry(pose, RUBBLE, (p, vc) -> {
			GeometryUtil.box(p, vc, -0.5f, -0.3f, -0.4f, 0.5f, 0.3f, 0.4f, 0xFFFFFFFF, state.lightCoords);
			GeometryUtil.box(p, vc, -0.2f, -0.42f, -0.5f, 0.4f, 0.2f, 0.15f, 0xFFD8D2C4, state.lightCoords);
		});
		pose.popPose();
		super.submit(state, pose, out, camera);
	}
}
