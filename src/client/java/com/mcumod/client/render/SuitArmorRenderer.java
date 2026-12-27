package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.SuitLimbs;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.ItemLike;
import org.joml.Quaternionf;

/**
 * Draws a suit with its own 3D model instead of the flat vanilla armour texture, on anything humanoid (players,
 * mannequins, armour stands, zombies...). A second fullbright pass makes eyes and repulsors glow in the dark.
 */
public final class SuitArmorRenderer implements ArmorRenderer {

	/** Current renderer of each suit, rebuilt on every resource reload. */
	private static final Map<String, SuitArmorRenderer> CURRENT = new HashMap<>();

	private final Map<EquipmentSlot, HumanoidModel<HumanoidRenderState>> models = new EnumMap<>(EquipmentSlot.class);
	/** Parts of a chestplate that comes apart, or that the nanites may cover in part; empty for the other suits. */
	private final Map<SuitPart, HumanoidModel<HumanoidRenderState>> parts = new EnumMap<>(SuitPart.class);
	/** Cut open, for the suits one steps into; empty for the others. */
	private final Map<EquipmentSlot, OpenSuitModel> opened = new EnumMap<>(EquipmentSlot.class);
	private final OpenSuitModel lining;
	/** Made of nanites: dissolves instead of closing piece by piece, and its arm changes. */
	private static final ModelLayerLocation BOOSTER = new ModelLayerLocation(McuMod.id("suit_nano_booster"), "body");
	private final Nano nano, boosterLook;
	private final HumanoidModel<HumanoidRenderState> booster;
	/** Its pieces spread over the body one at a time when they are put on; null for the other suits. */
	private final Nano spread;
	private final Map<NanoSuit.Weapon, HumanoidModel<HumanoidRenderState>> tools = new EnumMap<>(NanoSuit.Weapon.class);
	private final Map<NanoSuit.Weapon, Nano> toolLooks = new EnumMap<>(NanoSuit.Weapon.class);
	/** Ordinary armour under the nanites, one model for each set of limbs left to see; null for the other suits. */
	private final Map<EquipmentSlot, HumanoidModel<HumanoidRenderState>[]> plain;
	private final EquipmentLayerRenderer plainLayers;
	private final Identifier texture;
	private final RenderType emissive;
	/** Its lamps are veins that light up with the energy kept (Black Panther), not eyes and repulsors always on. */
	private final boolean veins;

	private SuitArmorRenderer(SuitDefinition suit, EntityRendererProvider.Context context) {
		String suitId = suit.id();
		this.texture = McuMod.id("textures/entity/suit/" + suitId + ".png");
		this.emissive = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/suit/" + suitId + "_emissive.png"));
		this.spread = BodyAnim.spreads(suit) ? Nano.of(suitId) : null;
		this.veins = suit == Phase3Suits.BLACK_PANTHER;
		for (SuitPiece piece : suit.pieces()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			models.put(slot, new HumanoidModel<>(context.bakeLayer(layer(suitId, slot))));
		}
		if (isSliced(suit)) {
			for (SuitPart part : CHEST_PARTS) parts.put(part, new HumanoidModel<>(context.bakeLayer(layer(suitId, part))));
		}
		if (suit.equipMode() == SuitEquipMode.NANOTECH) {
			nano = Nano.of(suitId);
			plain = plain(context);
			plainLayers = context.getEquipmentRenderer();
			boolean armed = suit == Phase3Suits.MARK_50;
			if (armed) for (NanoSuit.Weapon weapon : NanoSuit.Weapon.values()) {
				tools.put(weapon, new HumanoidModel<>(context.bakeLayer(toolLayer(weapon))));
				toolLooks.put(weapon, Nano.of(weapon.id.path()));
			}
			booster = armed ? new HumanoidModel<>(context.bakeLayer(BOOSTER)) : null;
			boosterLook = armed ? Nano.of("nano_booster") : null;
		} else {
			nano = null;
			booster = null;
			boosterLook = null;
			plain = null;
			plainLayers = null;
		}
		if (opens(suit)) {
			for (SuitPiece piece : suit.pieces()) {
				EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
				opened.put(slot, new OpenSuitModel(context.bakeLayer(openLayer(suitId, slot)), slot == EquipmentSlot.FEET));
			}
			lining = new OpenSuitModel(context.bakeLayer(isWide(suit) ? WIDE_LINING : LINING), false);
		} else {
			lining = null;
		}
		CURRENT.put(suitId, this);
	}

	/** Registers the 3D model of a full suit (needs {@code suit_models/<id>.json} and its two textures). */
	public static void register(SuitDefinition suit) {
		for (SuitPiece piece : suit.pieces()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			ModelLayerRegistry.registerModelLayer(layer(suit.id(), slot), () -> SuitModelLoader.load(suit.id(), slot.getName()));
		}
		if (isSliced(suit)) {
			for (SuitPart part : CHEST_PARTS) ModelLayerRegistry.registerModelLayer(layer(suit.id(), part), () -> SuitModelLoader.loadPart(suit.id(), part));
		}
		if (opens(suit)) {
			for (SuitPiece piece : suit.pieces()) {
				EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
				ModelLayerRegistry.registerModelLayer(openLayer(suit.id(), slot), () -> SuitModelLoader.loadOpen(suit.id(), slot.getName(), isWide(suit)));
			}
		}
		if (suit == Phase3Suits.MARK_50) {
			for (NanoSuit.Weapon weapon : NanoSuit.Weapon.values()) ModelLayerRegistry.registerModelLayer(toolLayer(weapon), () -> SuitModelLoader.loadTool(weapon.id.path()));
			ModelLayerRegistry.registerModelLayer(BOOSTER, () -> SuitModelLoader.loadTool("nano_booster"));
		}
		ArmorRenderer.register(context -> new SuitArmorRenderer(suit, context),
				Phase1Items.SUITS.get(suit.id()).values().toArray(ItemLike[]::new));
	}

	private static ModelLayerLocation layer(String suitId, EquipmentSlot slot) {
		return new ModelLayerLocation(McuMod.id("suit_" + suitId), slot.getName());
	}

	private static final List<SuitPart> CHEST_PARTS = List.of(SuitPart.TORSO, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE);

	private static boolean comesApart(SuitDefinition suit) {
		return suit.equipMode() == SuitEquipMode.MODULAR_ASSEMBLY;
	}

	/** Drawn part by part, itself or under a suit of nanites. */
	private static boolean isSliced(SuitDefinition suit) {
		return suit.pieces().contains(SuitPiece.CHEST) && !isWide(suit);
	}

	@SuppressWarnings("unchecked")
	private static Map<EquipmentSlot, HumanoidModel<HumanoidRenderState>[]> plain(EntityRendererProvider.Context context) {
		Map<EquipmentSlot, HumanoidModel<HumanoidRenderState>[]> all = new EnumMap<>(EquipmentSlot.class);
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			HumanoidModel<HumanoidRenderState>[] sets = new HumanoidModel[slot == EquipmentSlot.CHEST ? 8 : 1];
			for (int i = 0; i < sets.length; i++) {
				sets[i] = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_ARMOR.get(slot)));
				if (slot != EquipmentSlot.CHEST) continue;
				sets[i].body.visible = (i & 1) != 0;
				sets[i].rightArm.visible = (i & 2) != 0;
				sets[i].leftArm.visible = (i & 4) != 0;
			}
			all.put(slot, sets);
		}
		return all;
	}

	private static final ModelLayerLocation LINING = new ModelLayerLocation(McuMod.id("suit_lining"), "main"), WIDE_LINING = new ModelLayerLocation(McuMod.id("suit_lining"), "wide");
	private static final Identifier LINING_TEXTURE = McuMod.id("textures/entity/suit_lining.png");

	/** One look of the nanites: the swarm running ahead, then the finished metal behind it. */
	private record Nano(RenderType swarm, RenderType metal, RenderType solid, RenderType glow) {

		static Nano of(String id) {
			Identifier texture = McuMod.id("textures/entity/suit/" + id + ".png"), mask = McuMod.id("textures/entity/suit/" + id + "_mask.png");
			return new Nano(RenderTypes.entityCutoutDissolve(McuMod.id("textures/entity/suit/" + id + "_swarm.png"), mask), RenderTypes.entityCutoutDissolve(texture, mask),
					RenderTypes.entityCutout(texture), RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/suit/" + id + "_emissive.png")));
		}

		/** The dissolve compares the opacity of the colour with the mask. */
		static int reach(float part) {
			return Math.round(255 * Math.clamp(part, 0f, 1f)) << 24 | 0xFFFFFF;
		}
	}

	private static ModelLayerLocation toolLayer(NanoSuit.Weapon weapon) {
		return new ModelLayerLocation(McuMod.id("suit_" + weapon.id.path()), "arm");
	}

	/** Swarm first, metal a little behind it, lamps once it is done. */
	private static void flow(Nano look, HumanoidModel<HumanoidRenderState> model, float part, PoseStack pose, SubmitNodeCollector collector,
			HumanoidRenderState state, int light, HumanoidModel<HumanoidRenderState> wearer) {
		if (part >= 1f) {
			ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector, pose, look.solid, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector.order(1), pose, look.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0);
			return;
		}
		ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector, pose, look.swarm, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Nano.reach(part), null, 0);
		ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector.order(1), pose, look.metal, light, OverlayTexture.NO_OVERLAY, Nano.reach(part * 1.12f - 0.12f), null, 0);
	}

	private static void flowHand(Nano look, HumanoidModel<HumanoidRenderState> model, float part, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right) {
		ModelPart sleeve = right ? model.rightArm : model.leftArm;
		sleeve.loadPose(arm.storePose());
		if (part >= 1f) {
			collector.submitModelPart(sleeve, pose, look.solid, light, OverlayTexture.NO_OVERLAY, null);
			collector.order(1).submitModelPart(sleeve, pose, look.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
			return;
		}
		collector.submitModelPart(sleeve, pose, look.swarm, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, Nano.reach(part));
		collector.order(1).submitModelPart(sleeve, pose, look.metal, light, OverlayTexture.NO_OVERLAY, null, Nano.reach(part * 1.12f - 0.12f));
	}

	/** Once, before any suit. */
	public static void registerLining() {
		ModelLayerRegistry.registerModelLayer(LINING, () -> SuitModelLoader.loadLining(false));
		ModelLayerRegistry.registerModelLayer(WIDE_LINING, () -> SuitModelLoader.loadLining(true));
	}

	/** It can stand empty: the Marks 43 and later, the Hulkbuster, and the Mark 42 under remote control. */
	private static boolean opens(SuitDefinition suit) {
		return suit.equipMode() == SuitEquipMode.WALK_IN || suit.equipMode() == SuitEquipMode.ORBITAL || comesApart(suit);
	}

	/** Far bigger than whoever is in it. */
	private static boolean isWide(SuitDefinition suit) {
		return suit.equipMode() == SuitEquipMode.ORBITAL;
	}

	private static ModelLayerLocation openLayer(String suitId, EquipmentSlot slot) {
		return new ModelLayerLocation(McuMod.id("suit_" + suitId), "open_" + slot.getName());
	}

	private static ModelLayerLocation layer(String suitId, SuitPart part) {
		return new ModelLayerLocation(McuMod.id("suit_" + suitId), "chest_" + part.id());
	}

	private static SuitArmorRenderer of(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece ? CURRENT.get(piece.suit().id()) : null;
	}

	/** Gauntlet over the first-person arm. {@code arm} is the vanilla arm, already posed. */
	public static void renderHand(ItemStack chest, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right, float closed) {
		SuitArmorRenderer suit = of(chest);
		if (suit == null) return;
		LocalPlayer me = Minecraft.getInstance().player;
		if (suit.nano != null && me != null) {
			float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
			ItemStack below = NanoSuit.below(chest);
			SuitArmorRenderer other = of(below);
			for (SuitPart part : right ? List.of(SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE) : List.of(SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE)) {
				float covered = SuitParts.of(chest).contains(part) ? BodyAnim.nano(me, part, partial) : 0f;
				if (covered > 0f) flowHand(suit.nano, suit.parts.get(part), covered, pose, collector, light, arm, right);
				if (covered < 1f && other != null && SuitParts.of(below).contains(part)) other.hand(other.parts.get(part), pose, collector, light, arm, right, 1f);
			}
			BodyAnim.Tool tool = right ? BodyAnim.tool(me, partial) : null;
			if (right) SuitLimbsLayer.renderHand(SuitLimbs.extract(me, partial), pose, collector, light, arm);
			if (tool != null) flowHand(suit.toolLooks.get(tool.weapon()), suit.tools.get(tool.weapon()), tool.grown(), pose, collector, light, arm, true);
			return;
		}
		if (SuitParts.isShare(chest)) {
			for (SuitPart part : SuitParts.of(chest)) {
				if (part != SuitPart.TORSO) suit.hand(suit.parts.get(part), pose, collector, light, arm, right, closed);
			}
		} else {
			suit.hand(suit.models.get(EquipmentSlot.CHEST), pose, collector, light, arm, right, closed);
		}
	}

	private void hand(HumanoidModel<HumanoidRenderState> model, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right, float closed) {
		if (model == null) return;
		if (spread != null && closed < 1f) {
			flowHand(spread, model, closed, pose, collector, light, arm, right);
			return;
		}
		ModelPart sleeve = right ? model.rightArm : model.leftArm;
		sleeve.loadPose(arm.storePose());
		int overlay = closed < 1f ? flash(1f - closed) : OverlayTexture.NO_OVERLAY;
		collector.submitModelPart(sleeve, pose, RenderTypes.entityCutout(texture), light, overlay, null);
		int lit = -1;
		if (veins) { // the hand on the screen is always one's own
			var me = Minecraft.getInstance().player;
			lit = lit(me == null ? 0f : me.getAttachedOrElse(McuAttachments.KINETIC_GLOW, 0) / 10f);
			if (lit == 0) return;
		}
		collector.order(1).submitModelPart(sleeve, pose, emissive, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, lit);
	}

	/** The Cloak of Levitation on somebody's back, their chest being free for something else. */
	static void renderCloak(HumanoidRenderState state, PoseStack pose, SubmitNodeCollector collector, int light) {
		SuitArmorRenderer cloak = CURRENT.get(com.mcumod.phases.phase2.item.Phase2Suits.CLOAK.id());
		if (cloak == null) return;
		pose.pushPose();
		if (!state.chestEquipment.isEmpty()) pose.scale(1.02f, 1f, 1.3f); // room for what is on the back: a pack, a clip
		collector.submitModel(cloak.models.get(EquipmentSlot.CHEST), state, pose, RenderTypes.entityCutout(cloak.texture), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}

	/** The mask or the glasses of the hero equipment, over a bare face. */
	static void renderFace(SuitDefinition what, HumanoidRenderState state, PoseStack pose, SubmitNodeCollector collector, int light) {
		SuitArmorRenderer mask = CURRENT.get(what.id());
		if (mask == null) return;
		HumanoidModel<HumanoidRenderState> model = mask.models.get(EquipmentSlot.HEAD);
		collector.submitModel(model, state, pose, RenderTypes.entityCutout(mask.texture), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		collector.order(1).submitModel(model, state, pose, mask.emissive, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
	}

	/** An empty suit piece standing upright, feet at the origin (gantry rack). */
	public static void renderEmpty(ItemStack stack, EquipmentSlot slot, PoseStack pose, SubmitNodeCollector collector, int light) {
		SuitArmorRenderer suit = of(stack);
		if (suit == null) return;
		if (slot == EquipmentSlot.CHEST && SuitParts.isShare(stack)) {
			for (SuitPart part : SuitParts.of(stack)) suit.empty(suit.parts.get(part), pose, collector, light);
		} else {
			suit.empty(suit.models.get(slot), pose, collector, light);
		}
	}

	/** A piece on its way from the gantry's rack to the wearer, plate by plate. Origin: the middle of the platform. */
	static void renderPlates(ItemStack stack, SuitPiece piece, float part, ArmorGantryRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		SuitArmorRenderer suit = of(stack);
		HumanoidModel<HumanoidRenderState> model = suit == null ? null : suit.models.get(ArmorGantryBlockEntity.slotOf(piece));
		if (model == null) return;
		float[] l = state.limbs;
		suit.plates(model.head, GantryArms.Limb.HEAD, 0, l[0], l[1], 0f, piece, part, state, pose, collector);
		suit.plates(model.body, GantryArms.Limb.BODY, 0, 0f, 0f, 0f, piece, part, state, pose, collector);
		suit.plates(model.rightArm, GantryArms.Limb.ARMS, -1, l[2], l[3], l[4], piece, part, state, pose, collector);
		suit.plates(model.leftArm, GantryArms.Limb.ARMS, 1, l[5], l[6], l[7], piece, part, state, pose, collector);
		suit.plates(model.rightLeg, GantryArms.Limb.LEGS, 0, 0f, 0f, l[8], piece, part, state, pose, collector);
		suit.plates(model.leftLeg, GantryArms.Limb.LEGS, 0, 0f, 0f, -l[8], piece, part, state, pose, collector);
	}

	/** @param side of the arm: its boxes are not centred on the shoulder */
	private void plates(ModelPart limb, GantryArms.Limb which, int side, float xRot, float yRot, float zRot, SuitPiece piece, float part,
			ArmorGantryRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		int trip = GantryArms.tripOf(piece.ordinal(), which), count = 0;
		while (limb.hasChild("box" + count)) count++;
		if (trip < 0 || count == 0) return;
		float fitted = GantryArms.fitted(piece.ordinal(), trip, part) * (1f - state.giveUp);
		pose.pushPose();
		pose.translate(state.wearer.x * fitted, state.wearer.y * fitted, Mth.lerp(fitted, GantryArms.RACK_Z, state.wearer.z));
		pose.rotateDegrees(Axis.YP, Mth.wrapDegrees(state.wearerYaw) * fitted);
		float size = Mth.lerp(fitted, 1f, state.wearerSize);
		pose.scale(-size, -size, size);
		pose.translate(0f, -1.501f, 0f);
		PartPose joint = limb.getInitialPose(); // the part itself keeps the pose of whoever was drawn last
		pose.translate(joint.x() / 16f, joint.y() / 16f, joint.z() / 16f);
		pose.rotate(new Quaternionf().rotationZYX(zRot * fitted, yRot * fitted, xRot * fitted));
		for (int i = 0; i < count; i++) {
			ModelPart box = limb.getChild("box" + i);
			float shut = GantryArms.shut(piece.ordinal(), trip, part, i, count), open = fitted * (1f - shut) * (state.ownEyes ? 0.4f : 1f);
			// Through the wearer's eyes, the face plates come down but nothing stays in front of them.
			if (state.ownEyes && which == GantryArms.Limb.HEAD && (i == 0 || fitted < 1f || shut >= 1f)) continue;
			pose.pushPose();
			if (open > 0f) {
				PartPose at = box.getInitialPose();
				float x = at.x() / 16f, y = at.y() / 16f, z = at.z() / 16f, outX = x - side / 16f, outZ = z, far = (float) Math.sqrt(outX * outX + outZ * outZ);
				if (far > 0.04f) { // straight out of the body, turned like a shutter
					pose.translate(outX / far * 0.3f * open, (i % 3 - 1) * 0.07f * open, outZ / far * 0.3f * open);
					pose.rotateAround(new Quaternionf().rotationAxis(0.9f * open, outZ / far, 0f, -outX / far), x, y, z);
				} else { // the shell
					pose.translate(x, y, z);
					float loose = 1f + 0.3f * open;
					pose.scale(loose, 1f, loose);
					pose.translate(-x, -y, -z);
				}
			}
			float hot = shut > 0f && fitted >= 1f ? Mth.clamp(1.6f - 1.6f * GantryArms.shut(piece.ordinal(), trip, part - 0.09f, i, count), 0f, 1f) : 0f;
			int overlay = hot > 0f ? flash(hot * 0.8f) : OverlayTexture.NO_OVERLAY;
			collector.submitModelPart(box, pose, RenderTypes.entityCutout(texture), state.lightCoords, overlay, null);
			if (!veins) collector.order(1).submitModelPart(box, pose, emissive, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
		}
		pose.popPose();
	}

	private void empty(HumanoidModel<HumanoidRenderState> model, PoseStack pose, SubmitNodeCollector collector, int light) {
		if (model == null) return;
		HumanoidRenderState still = new HumanoidRenderState();
		pose.pushPose();
		pose.scale(-1f, -1f, 1f);
		pose.translate(0f, -1.501f, 0f);
		collector.submitModel(model, still, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, 0);
		if (!veins) collector.order(1).submitModel(model, still, pose, emissive, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	@Override
	public void render(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state,
			EquipmentSlot slot, int light, HumanoidModel<HumanoidRenderState> wearer) {
		HumanoidModel<HumanoidRenderState> model = models.get(slot);
		if (model == null) return;
		if (state.getDataOrDefault(McuRenderData.OPENING, 0f) > 0f && opened.containsKey(slot)) {
			OpenSuitModel open = opened.get(slot);
			collector.submitModel(open, state, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			collector.order(1).submitModel(open, state, pose, emissive, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
			if (slot == EquipmentSlot.CHEST) collector.submitModel(lining, state, pose, RenderTypes.entityCutout(LINING_TEXTURE), light, OverlayTexture.NO_OVERLAY, 0);
			return;
		}
		float helmet = slot == EquipmentSlot.HEAD ? state.getDataOrDefault(McuRenderData.HELMET, 1f) : 1f;
		if (helmet < 1f) {
			if (helmet <= 0f) return;
			// Folds back into the collar.
			pose.pushPose();
			pose.translate(0f, 0f, 0.2f);
			pose.rotateDegrees(Axis.XP, -70f * (1f - helmet));
			pose.scale(helmet, helmet, helmet);
			pose.translate(0f, 0f, -0.2f);
			if (nano != null && !McuRenderData.isGhost(state)) made(model, 1f, pose, collector, stack, state, slot, light, wearer);
			else piece(model, 1f, pose, collector, stack, state, slot, light, wearer);
			pose.popPose();
			return;
		}
		if (nano != null && !McuRenderData.isGhost(state)) {
			nanites(pose, collector, stack, state, slot, light, wearer);
			return;
		}
		// Not armorCutoutNoCull: it is nudged towards the camera and would hide the glow pass (same geometry).
		BodyAnim.Frame body = state.getData(McuRenderData.BODY);
		if (slot == EquipmentSlot.CHEST && !parts.isEmpty() && (SuitParts.isShare(stack) || body != null && body.isClosingPartly())) {
			for (SuitPart part : SuitParts.of(stack)) {
				piece(parts.get(part), body == null ? 1f : body.closed(part), pose, collector, stack, state, slot, light, wearer);
			}
			return;
		}
		piece(model, body == null ? 1f : body.clamp()[pieceOf(slot).ordinal()], pose, collector, stack, state, slot, light, wearer);
	}

	/** The parts of a suit of nanites that are there, and what it was put on over wherever it is not. */
	private void nanites(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
			HumanoidModel<HumanoidRenderState> wearer) {
		float[] all = state.getData(McuRenderData.NANO);
		BodyAnim.Tool tool = slot == EquipmentSlot.CHEST ? state.getData(McuRenderData.NANO_TOOL) : null;
		if (tool != null) flow(toolLooks.get(tool.weapon()), tools.get(tool.weapon()), tool.grown(), pose, collector, state, light, wearer);
		float thrust = slot == EquipmentSlot.CHEST ? state.getDataOrDefault(McuRenderData.NANO_BOOST, 0f) : 0f;
		if (thrust > 0f) flow(boosterLook, booster, thrust, pose, collector, state, light, wearer);
		EnumMap<SuitPart, Float> covered = new EnumMap<>(SuitPart.class);
		for (SuitPart part : SuitPart.values()) {
			if (ArmorGantryBlockEntity.slotOf(part.piece()) == slot) covered.put(part, !SuitParts.of(stack).contains(part) ? 0f : all == null ? 1f : all[part.ordinal()]);
		}
		boolean even = covered.values().stream().distinct().count() == 1;
		if (even) made(models.get(slot), covered.values().iterator().next(), pose, collector, stack, state, slot, light, wearer);
		else covered.forEach((part, reach) -> {
			if (reach > 0f) made(parts.get(part), reach, pose, collector, stack, state, slot, light, wearer);
		});
		ItemStack below = NanoSuit.below(stack);
		if (below.isEmpty() || even && covered.values().iterator().next() >= 1f) return;
		SuitArmorRenderer other = of(below);
		if (other == null) {
			plain(below, covered, pose, collector, state, slot, light);
		} else if (even && !SuitParts.isShare(below) || other.parts.isEmpty()) {
			other.piece(other.models.get(slot), 1f, pose, collector, below, state, slot, light, wearer);
		} else {
			for (SuitPart part : SuitParts.of(below)) {
				if (covered.get(part) < 1f) other.piece(other.parts.get(part), 1f, pose, collector, below, state, slot, light, wearer);
			}
		}
	}

	/** Its sleeves are thicker than the nanites and all in one piece: gone as soon as any of the arm is covered. */
	private void plain(ItemStack below, Map<SuitPart, Float> covered, PoseStack pose, SubmitNodeCollector collector, HumanoidRenderState state, EquipmentSlot slot, int light) {
		Equippable worn = below.get(DataComponents.EQUIPPABLE);
		if (worn == null || worn.assetId().isEmpty() || worn.slot() != slot) return;
		int set = 0;
		if (slot == EquipmentSlot.CHEST) {
			if (covered.get(SuitPart.TORSO) < 0.5f) set |= 1;
			if (covered.get(SuitPart.RIGHT_ARM) < 0.5f && covered.get(SuitPart.RIGHT_GLOVE) < 0.5f) set |= 2;
			if (covered.get(SuitPart.LEFT_ARM) < 0.5f && covered.get(SuitPart.LEFT_GLOVE) < 0.5f) set |= 4;
			if (set == 0) return;
		} else if (covered.values().iterator().next() >= 0.5f) {
			return;
		}
		plainLayers.renderLayers(slot == EquipmentSlot.LEGS ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID,
				worn.assetId().get(), plain.get(slot)[set], state, below, pose, collector, light, state.outlineColor);
	}

	private void made(HumanoidModel<HumanoidRenderState> model, float reach, PoseStack pose, SubmitNodeCollector collector, ItemStack stack,
			HumanoidRenderState state, EquipmentSlot slot, int light, HumanoidModel<HumanoidRenderState> wearer) {
		if (reach < 1f || !stack.hasFoil()) flow(nano, model, reach, pose, collector, state, light, wearer);
		else piece(model, 1f, pose, collector, stack, state, slot, light, wearer);
	}

	private void piece(HumanoidModel<HumanoidRenderState> model, float closed, PoseStack pose, SubmitNodeCollector collector, ItemStack stack,
			HumanoidRenderState state, EquipmentSlot slot, int light, HumanoidModel<HumanoidRenderState> wearer) {
		if (model == null) return;
		if (spread != null && closed < 1f && !McuRenderData.isGhost(state)) {
			flow(spread, model, closed, pose, collector, state, light, wearer);
			return;
		}
		pose.pushPose();
		int overlay = OverlayTexture.NO_OVERLAY;
		if (closed < 1f) {
			// Too big at first, it closes on the body with a small rebound, white-hot then cooling down.
			float left = 1f - closed;
			float size = 1f + 0.55f * left * left - 0.05f * (float) Math.sin(closed * Math.PI);
			float middle = switch (slot) {
				case HEAD -> -0.25f;
				case CHEST -> 0.35f;
				case LEGS -> 0.9f;
				default -> 1.35f;
			};
			pose.translate(0f, middle, 0f);
			pose.scale(size, size, size);
			pose.translate(0f, -middle, 0f);
			overlay = flash(left);
		}
		if (McuRenderData.isGhost(state)) { // see-through, like whoever wears it
			ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector, pose, RenderTypes.entityTranslucentCull(texture),
					light, overlay, McuRenderData.GLASS, null, 0);
			pose.popPose();
			return;
		}
		RenderType solid = stack.hasFoil() ? RenderTypes.armorCutoutNoCullGlint(texture) : RenderTypes.entityCutout(texture);
		ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector, pose, solid,
				closed < 0.6f ? LightCoordsUtil.FULL_BRIGHT : light, overlay, state.outlineColor);
		int lit = veins ? lit(state.getDataOrDefault(McuRenderData.KINETIC, 0f)) : -1;
		if (lit == 0) {
			pose.popPose();
			return;
		}
		// Lamps flicker before they stay on.
		if (closed >= 1f || (int) (closed * 9) % 3 == 2) ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector.order(1), pose, emissive,
				LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, lit, null, 0);
		pose.popPose();
	}

	/** White, as opaque as the suit is charged; 0 when there is nothing to draw. */
	private static int lit(float charge) {
		if (charge <= 0f) return 0;
		float beat = 0.88f + 0.12f * (float) Math.sin(System.nanoTime() / 1.6e8);
		return Math.max(1, Math.round(255 * Math.min(1f, 0.25f + 0.75f * charge) * beat)) << 24 | 0xFFFFFF;
	}

	private static int flash(float strength) {
		return OverlayTexture.pack(OverlayTexture.u(strength * 0.9f), OverlayTexture.v(false));
	}

	private static SuitPiece pieceOf(EquipmentSlot slot) {
		for (SuitPiece piece : SuitPiece.values()) if (ArmorGantryBlockEntity.slotOf(piece) == slot) return piece;
		return SuitPiece.CHEST;
	}
}
