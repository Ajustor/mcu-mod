package com.mcumod.client.render.symbiote;

import com.mcumod.client.render.McuRenderData;
import com.mcumod.phases.symbiote.Strain;
import com.mcumod.phases.symbiote.Symbiote;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The symbiote over whoever it lives on, whatever they wear: it runs from the chest to the ends of the body, and back. */
public class SymbioteLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	/** How far it has spread, 0 to 1. */
	public static final RenderStateDataKey<Float> SPREAD = RenderStateDataKey.create(() -> "mcu:symbiote");
	private static final RenderStateDataKey<Strain> STRAIN = RenderStateDataKey.create(() -> "mcu:symbiote_strain");
	/** Of all the way, in a tick. */
	private static final float PACE = 1f / 20;
	/** Until then it runs over the body; from there on its flesh swells; and last its jaw closes on the face. */
	private static final float RUNS = 0.6f, SWELLS = 0.45f, CLOSES = 0.8f;

	private static final Map<Player, float[]> SPREADS = new WeakHashMap<>();
	/** In the order of {@link Strain#ALL}. */
	private static final Skin[] HANDS = new Skin[Strain.ALL.size()];

	private final Map<Strain, Skin> bodies = new HashMap<>();

	/** Wider over plates as long as they are there: nothing of them comes through. */
	private static final class Skin extends SymbioteBody<AvatarRenderState> {

		Skin(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(AvatarRenderState state) {
			super.setupAnim(state);
			float spread = state.getDataOrDefault(SPREAD, 0f);
			SymbioteGestures.Frame gesture = state.getDataOrDefault(SymbioteGestures.FRAME, SymbioteGestures.Frame.NONE);
			float closes = 1 - Mth.clamp((spread - CLOSES) / (1 - CLOSES), 0f, 1f);
			live(swell(spread), Math.max(closes, gesture.jaw()), gesture.blade(), 0, state.ageInTicks);
			if (!state.headEquipment.isEmpty()) widen(head, 1.16f, 1.08f);
			if (!state.chestEquipment.isEmpty()) {
				widen(body, 1.08f, 1.01f);
				widen(rightArm, 1.1f, 1.02f);
				widen(leftArm, 1.1f, 1.02f);
			}
			if (!state.legsEquipment.isEmpty()) {
				widen(rightLeg, 1.08f, 1.01f);
				widen(leftLeg, 1.08f, 1.01f);
			}
		}

		private static void widen(ModelPart part, float wide, float tall) {
			part.xScale *= wide;
			part.yScale *= tall;
			part.zScale *= wide;
		}
	}

	public SymbioteLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		for (Strain strain : Strain.ALL) {
			bodies.put(strain, new Skin(context.bakeLayer(SymbioteBody.layer(strain))));
			HANDS[Strain.ALL.indexOf(strain)] = new Skin(context.bakeLayer(SymbioteBody.layer(strain)));
		}
	}

	private static float swell(float spread) {
		return Mth.clamp((spread - SWELLS) / (1 - SWELLS), 0f, 1f);
	}

	public static void register() {
		Strain.ALL.forEach(SymbioteBody::register);
		SymbioteGestures.register();
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			for (Player player : level.players()) {
				boolean covers = Symbiote.form(player).isSeen();
				float[] spread = SPREADS.get(player);
				if (spread == null) {
					if (!covers) continue;
					SPREADS.put(player, spread = new float[2]);
				}
				spread[0] = spread[1];
				spread[1] = Mth.clamp(spread[1] + (covers ? PACE : -PACE), 0f, 1f);
				if (spread[0] == 0f && spread[1] == 0f) SPREADS.remove(player);
			}
		});
	}

	public static float spread(Player player, float partial) {
		float[] spread = SPREADS.get(player);
		return spread == null ? 0f : Mth.lerp(partial, spread[0], spread[1]);
	}

	/** Said of each figure before it is drawn. */
	public static void extract(Avatar one, AvatarRenderState state, float partial) {
		boolean there = one instanceof Player && !McuRenderData.isGhost(state);
		state.setData(SPREAD, there ? spread((Player) one, partial) : 0f);
		state.setData(STRAIN, there ? Symbiote.strain(one) : Strain.VENOM);
		state.setData(SymbioteGestures.FRAME, there ? SymbioteGestures.frame(one, partial) : SymbioteGestures.Frame.NONE);
	}

	/** Once all has been said of them: under a body that is whole, nothing of what they wear is to be drawn but what hangs from their back. */
	public static void hide(AvatarRenderState state) {
		SymbioteGestures.Frame gesture = state.getDataOrDefault(SymbioteGestures.FRAME, SymbioteGestures.Frame.NONE);
		if (gesture != SymbioteGestures.Frame.NONE && Math.max(Math.max(gesture.blade(), gesture.lash()), Math.max(gesture.shield(), gesture.devour())) > 0) state.rightHandItemState.clear(); // the hand does something else
		if (!isWhole(state)) return;
		state.headEquipment = state.legsEquipment = state.feetEquipment = ItemStack.EMPTY;
		if (!state.chestEquipment.has(DataComponents.GLIDER)) state.chestEquipment = ItemStack.EMPTY;
		state.heldOnHead.clear();
		state.wornHeadType = null;
		state.wornHeadProfile = null;
		state.headItem.clear();
		state.showHat = state.showJacket = state.showLeftSleeve = state.showRightSleeve = state.showLeftPants = state.showRightPants = false;
		state.setData(McuRenderData.IRON_MAN, false);
		state.setData(McuRenderData.REACTOR, 0);
		state.setData(McuRenderData.SUIT_REACTOR, null);
		state.setData(McuRenderData.MASK, false);
		state.setData(McuRenderData.GLASSES, false);
		state.setData(McuRenderData.HORNS, false);
		state.setData(McuRenderData.ANTLERS, false);
		state.setData(McuRenderData.TROPHY, null);
		state.setData(McuRenderData.PLATES, null);
		state.setData(McuRenderData.LIMBS, null);
		state.setData(McuRenderData.NANO_TOOL, null);
		state.setData(McuRenderData.NANO_BOOST, 0f);
		state.setData(McuRenderData.NANO_JETS, 0f);
	}

	/** Nothing of whoever is inside is seen any more. */
	public static boolean isWhole(AvatarRenderState state) {
		return !state.isInvisible && state.getDataOrDefault(SPREAD, 0f) >= 1f;
	}

	private static RenderType type(Strain strain, float spread) {
		return spread >= RUNS ? RenderTypes.entityCutout(SymbioteBody.texture(strain, "")) : RenderTypes.entityCutoutDissolve(SymbioteBody.texture(strain, ""), SymbioteBody.texture(strain, "_wave"));
	}

	private static int reach(float spread) {
		return spread >= RUNS ? 0xFFFFFFFF : Math.min(254, Math.round(255 * spread / RUNS)) << 24 | 0xFFFFFF;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		float spread = state.getDataOrDefault(SPREAD, 0f);
		if (state.isInvisible || spread <= 0f) return;
		Strain strain = state.getDataOrDefault(STRAIN, Strain.VENOM);
		collector.order(4).submitModel(bodies.get(strain), state, pose, type(strain, spread), light, LivingEntityRenderer.getOverlayCoords(state, 0f), reach(spread), null, state.outlineColor);
	}

	/** First person: around the arm already posed by the game. */
	public static void renderHand(Player player, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right, float partial) {
		float spread = spread(player, partial);
		Strain strain = Symbiote.strain(player);
		Skin hand = HANDS[Strain.ALL.indexOf(strain)];
		if (hand == null || spread <= 0f) return;
		SymbioteGestures.Frame gesture = SymbioteGestures.frame(player, partial);
		hand.live(swell(spread), 0, gesture.blade(), 0, player.tickCount + partial);
		hand.rightBlade.yRot = 1.1f; // its flat to their eyes, not its edge
		ModelPart sleeve = right ? hand.rightArm : hand.leftArm;
		sleeve.loadPose(arm.storePose());
		sleeve.xScale = sleeve.zScale = 0.8f; // so near the eyes, all of its flesh would hide half of what they see
		collector.order(4).submitModelPart(sleeve, pose, type(strain, spread), light, OverlayTexture.NO_OVERLAY, null, reach(spread), 0);
	}
}
