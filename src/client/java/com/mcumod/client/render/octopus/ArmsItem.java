package com.mcumod.client.render.octopus;

import com.mcumod.phases.octopus.ArmBody;
import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmMode;
import com.mcumod.phases.octopus.ArmPose;
import com.mcumod.phases.octopus.ArmPoses;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The arms as a thing one holds or drops: rolled up around their harness, as they are on somebody who crouches, and out. */
public final class ArmsItem implements NoDataSpecialModelRenderer {

	/** Of a block, for the whole of it to fit in one. */
	private static final float SIZE = 1 / 30f;
	/** Its middle, in pixels from where the neck would be. */
	private static final float DOWN = 5.6f, BACK = 3.4f;
	private static ArmsFrame folded;

	private static ArmsFrame folded() {
		if (folded != null) return folded;
		ArmsFrame frame = new ArmsFrame();
		ArmPose pose = new ArmPose();
		for (int arm = 0; arm < ArmChain.ARMS; arm++) {
			new ArmPoses().at(arm, new ArmBody(), ArmMode.FOLD, 0f, 0, 0f, 0f, 0f, pose);
			pose.glow = 0f;
			frame.chains[arm].solve(ArmChain.socket(arm, HarnessFit.BARE.depth(), new Vector3f()), pose, 0f, 0f, ArmBody.NO_FLOOR, ArmChain.Around.BODY);
			frame.hand(arm, pose);
		}
		return folded = frame;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, int overlay, boolean foil, int outline) {
		pose.pushPose();
		pose.translate(0.5f, 0.5f, 0.5f);
		pose.scale(-SIZE, -SIZE, SIZE);
		pose.translate(0f, -DOWN, -BACK);
		ArmsMesh.get().submit(folded(), pose, out, light, overlay);
		pose.popPose();
	}

	@Override
	public void getExtents(Consumer<Vector3fc> out) {
		for (int i = 0; i < 8; i++) out.accept(new Vector3f(i & 1, i >> 1 & 1, i >> 2 & 1).mul(0.96f, 0.96f, 0.4f).add(0.02f, 0.02f, 0.3f));
	}

	public record Unbaked() implements NoDataSpecialModelRenderer.Unbaked {

		public static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

		@Override
		public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext context) {
			return new ArmsItem();
		}

		@Override
		public MapCodec<Unbaked> type() {
			return CODEC;
		}
	}
}
