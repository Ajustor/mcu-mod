package com.mcumod.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;

/**
 * A suit cut in two along its sides: what is in front hangs on hinges ({@link SuitModelLoader#loadOpen}). The mask goes
 * up, the chest opens like two doors, then the arms and the legs.
 */
final class OpenSuitModel extends HumanoidModel<HumanoidRenderState> {

	static final String VISOR = "visor", RIGHT = "right_door", LEFT = "left_door", DOOR = "door";
	private static final float WIDE = 1.95f;

	private final float legsFrom;

	/** @param boots they are the last to open */
	OpenSuitModel(ModelPart root, boolean boots) {
		super(root);
		this.legsFrom = boots ? 0.5f : 0.38f;
	}

	@Override
	public void setupAnim(HumanoidRenderState state) {
		super.setupAnim(state);
		float open = state.getDataOrDefault(McuRenderData.OPENING, 0f);
		float spread = Mth.clamp(open * 2f, 0f, 1f);
		rightArm.zRot += 0.3f * spread;
		leftArm.zRot -= 0.3f * spread;
		rightLeg.zRot += 0.07f * spread;
		leftLeg.zRot -= 0.07f * spread;
		head.getChild(VISOR).xRot = -1.8f * part(open, 0f);
		body.getChild(RIGHT).yRot = WIDE * part(open, 0.12f);
		body.getChild(LEFT).yRot = -WIDE * part(open, 0.12f);
		rightArm.getChild(DOOR).yRot = WIDE * part(open, 0.28f);
		leftArm.getChild(DOOR).yRot = -WIDE * part(open, 0.28f);
		rightLeg.getChild(DOOR).yRot = WIDE * part(open, legsFrom);
		leftLeg.getChild(DOOR).yRot = -WIDE * part(open, legsFrom);
	}

	/** Each takes half of the time, one after the other. */
	private static float part(float open, float from) {
		return (float) Mth.smoothstep(Mth.clamp((open - from) * 2f, 0f, 1f));
	}
}
