package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.CasePose.Frame;
import com.mcumod.client.render.CasePlates.Look;
import com.mcumod.client.render.CasePlates.Quad;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.CaseRig.Plate;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The Mark V suitcase becoming the armour on somebody, or the armour the suitcase: the {@link CasePlates}, on the limbs of its owner. */
public class CaseLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	private static final Identifier SUIT = McuMod.id("textures/entity/suit/mark5.png"), CASE = McuMod.id("textures/item/mark5_case.png");
	private static final RenderType LAMPS = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/suit/mark5_emissive.png"));

	private static CasePlates plates;

	public CaseLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		Frame frame = state.getData(McuRenderData.SUITCASE);
		if (frame == null || state.isInvisible) return;
		draw(frame, plate -> true, limb -> CasePose.limb(getParentModel(), limb, frame), McuRenderData.isGhost(state), pose, collector, light);
	}

	/** Cut out of the models the first time one unfolds. */
	private static CasePlates plates() {
		if (plates == null) plates = new CasePlates();
		return plates;
	}

	/** @param limbs where each of them is, in pixels */
	static void draw(Frame frame, Predicate<Plate> which, Function<Limb, Matrix4f> limbs, boolean ghost, PoseStack pose, SubmitNodeCollector collector, int light) {
		List<Quad> suit = new ArrayList<>(), foil = new ArrayList<>(), wood = new ArrayList<>(), lamps = new ArrayList<>(), eyes = new ArrayList<>();
		plates().draw(frame.t, plate -> (plate.piece == null || frame.pieces.contains(plate.piece)) && which.test(plate), limbs, (look, piece, quads, at) ->
				(look == Look.CASE ? wood : look == Look.SUIT ? frame.foil.contains(piece) ? foil : suit : piece == SuitPiece.HELMET ? eyes : lamps).addAll(placed(quads, at)));
		if (ghost) {
			submit(suit, RenderTypes.entityTranslucent(SUIT), pose, collector, light, McuRenderData.GLASS);
			submit(foil, RenderTypes.entityTranslucent(SUIT), pose, collector, light, McuRenderData.GLASS);
			submit(wood, RenderTypes.entityTranslucent(CASE), pose, collector, light, McuRenderData.GLASS);
			return;
		}
		submit(suit, RenderTypes.entityCutout(SUIT), pose, collector, light, -1);
		submit(foil, RenderTypes.armorCutoutNoCullGlint(SUIT), pose, collector, light, -1);
		submit(wood, RenderTypes.entityCutout(CASE), pose, collector, light, -1);
		submit(lamps, LAMPS, pose, collector.order(1), LightCoordsUtil.FULL_BRIGHT, -1);
		submit(eyes, LAMPS, pose, collector.order(1), LightCoordsUtil.FULL_BRIGHT, Math.round(255 * CaseSequence.eyes(frame.t)) << 24 | 0xFFFFFF);
	}

	/** Where they are at this instant: what is submitted is only drawn later. */
	static List<Quad> placed(List<Quad> quads, Matrix4f at) {
		List<Quad> all = new ArrayList<>(quads.size());
		for (Quad quad : quads) {
			float[][] corners = new float[quad.at().length][];
			for (int i = 0; i < corners.length; i++) {
				float[] v = quad.at()[i];
				Vector3f p = at.transformPosition(new Vector3f(v[0], v[1], v[2]));
				corners[i] = new float[]{p.x, p.y, p.z, v[3], v[4]};
			}
			all.add(new Quad(corners, at.transformDirection(new Vector3f(quad.normal()))));
		}
		return all;
	}

	static void submit(List<Quad> quads, RenderType type, PoseStack pose, OrderedSubmitNodeCollector collector, int light, int argb) {
		if (quads.isEmpty() || argb >>> 24 == 0) return;
		collector.submitCustomGeometry(pose, type, (last, vc) -> {
			for (Quad quad : quads) {
				// Cut into any number of corners: two triangles of the fan at a time.
				int n = quad.at().length;
				for (int i = 1; i + 1 < n; i += 2) for (int corner : new int[]{0, i, i + 1, Math.min(i + 2, n - 1)}) vertex(last, vc, quad.at()[corner], quad.normal(), light, argb);
			}
		});
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float[] v, Vector3f n, int light, int argb) {
		vc.addVertex(pose, v[0] / 16f, v[1] / 16f, v[2] / 16f).setColor(argb).setUv(v[3], v[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
	}
}
