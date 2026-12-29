package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.CaseStep;
import com.mcumod.client.anim.MatterView;
import com.mcumod.client.anim.SuitLimbs;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.GantrySequence;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.SuitReactor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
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
import org.joml.Vector3f;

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
	/** Cut along its hinges, for as long as anything of it moves; made the first time that is needed. */
	private final Map<EquipmentSlot, OpenSuitModel> opened = new EnumMap<>(EquipmentSlot.class);
	/** What is seen inside. */
	private final OpenSuitModel lining;
	/** It opens to let somebody in, see {@code PlateSequence}; and it is far bigger than them. */
	private final boolean plated, wide;
	/** Made of nanites: dissolves instead of closing piece by piece, and its arm changes. */
	private static final ModelLayerLocation BOOSTER = new ModelLayerLocation(McuMod.id("suit_nano_booster"), "body");
	private final Nano nano, boosterLook;
	private final HumanoidModel<HumanoidRenderState> booster;
	/** The same nanites where there are not enough of them left; null for the other suits. */
	private final MatterLook worn;
	/** For each of its models, what is drawn instead where they are missing. */
	private final Map<HumanoidModel<HumanoidRenderState>, Holed> holed = new java.util.IdentityHashMap<>();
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
			worn = MatterLook.of(context.getResourceManager(), suitId, new MatterLook.Source(texture, nanoTexture(suitId, "emissive"), nanoTexture(suitId, "circuits"),
					nanoTexture(suitId, "circuits_lit"), nanoTexture(suitId, "swarm"), nanoTexture(suitId, "mask"), nanoTexture(suitId, "holes"), nanoTexture(suitId, "rim"), SWARMS));
			models.forEach((slot, model) -> holed.put(model, new Holed(context, layer(suitId, slot))));
			parts.forEach((part, model) -> holed.put(model, new Holed(context, layer(suitId, part))));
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
			worn = null;
			booster = null;
			boosterLook = null;
			plain = null;
			plainLayers = null;
		}
		this.wide = isWide(suit);
		plated = suit.equipMode().isPlated();
		lining = new OpenSuitModel(SuitCut.lining(context.bakeLayer(LINING), wide), true);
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
		if (suit.equipMode() == SuitEquipMode.NANOTECH) {
			for (SuitModelLoader.Depth depth : SuitModelLoader.Depth.values()) {
				for (SuitPiece piece : suit.pieces()) {
					EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
					ModelLayerRegistry.registerModelLayer(at(layer(suit.id(), slot), depth), () -> SuitModelLoader.load(suit.id(), slot.getName(), depth));
				}
				for (SuitPart part : CHEST_PARTS) ModelLayerRegistry.registerModelLayer(at(layer(suit.id(), part), depth), () -> SuitModelLoader.loadPart(suit.id(), part, depth));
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

	private static ModelLayerLocation at(ModelLayerLocation whole, SuitModelLoader.Depth depth) {
		return new ModelLayerLocation(whole.model(), whole.layer() + "_" + depth.name().toLowerCase(java.util.Locale.ROOT));
	}

	/** The same piece where nanites are missing: what covers the limbs, with holes of its own on each of them, and what is under it. */
	private record Holed(HumanoidModel<HumanoidRenderState> over, HumanoidModel<HumanoidRenderState> under) {

		Holed(EntityRendererProvider.Context context, ModelLayerLocation whole) {
			this(new HumanoidModel<>(context.bakeLayer(at(whole, SuitModelLoader.Depth.OVER))), new HumanoidModel<>(context.bakeLayer(at(whole, SuitModelLoader.Depth.UNDER))));
		}
	}

	private static final List<SuitPart> CHEST_PARTS = List.of(SuitPart.TORSO, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE);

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

	private static final ModelLayerLocation LINING = new ModelLayerLocation(McuMod.id("suit_lining"), "main");
	private static final Identifier LINING_TEXTURE = McuMod.id("textures/entity/suit_lining.png");

	/** Radians a tick: how fast the nanites come and go along the edge of a hole. */
	private static final float SWARMS = 0.45f;

	private static Identifier nanoTexture(String suitId, String which) {
		return McuMod.id("textures/entity/suit/" + suitId + "_" + which + ".png");
	}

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

	/** That weapon if this suit makes it: one that is put on right after another may still have, for a few ticks, what the other one held. */
	private BodyAnim.Tool own(BodyAnim.Tool tool) {
		return tool != null && tools.containsKey(tool.weapon()) ? tool : null;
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

	/** The same where part of them is missing. A suit without a hole never comes here. */
	private void flowWorn(HumanoidModel<HumanoidRenderState> model, float part, float cover, float stirs, PoseStack pose, SubmitNodeCollector collector,
			HumanoidRenderState state, int light, HumanoidModel<HumanoidRenderState> wearer) {
		Holed both = holed.get(model);
		worn.draw(body(both.over, pose, collector, state, wearer), body(both.under, pose, collector, state, wearer), part, cover, stirs, state.ageInTicks, light, state.outlineColor);
	}

	private static MatterLook.Shape body(HumanoidModel<HumanoidRenderState> model, PoseStack pose, SubmitNodeCollector collector, HumanoidRenderState state, HumanoidModel<HumanoidRenderState> wearer) {
		return (order, type, light, colour, outline) -> ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector.order(order), pose, type, light, OverlayTexture.NO_OVERLAY, colour, null, outline);
	}

	private void flowWornHand(HumanoidModel<HumanoidRenderState> model, float part, float cover, float stirs, float ticks, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right) {
		Holed both = holed.get(model);
		worn.draw(hand(both.over, pose, collector, arm, right), hand(both.under, pose, collector, arm, right), part, cover, stirs, ticks, light, 0);
	}

	private static MatterLook.Shape hand(HumanoidModel<HumanoidRenderState> model, PoseStack pose, SubmitNodeCollector collector, ModelPart arm, boolean right) {
		ModelPart sleeve = right ? model.rightArm : model.leftArm;
		sleeve.loadPose(arm.storePose());
		return (order, type, light, colour, outline) -> collector.order(order).submitModelPart(sleeve, pose, type, light, OverlayTexture.NO_OVERLAY, null, colour);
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
		ModelLayerRegistry.registerModelLayer(LINING, SuitModelLoader::loadLining);
	}

	private OpenSuitModel opened(EquipmentSlot slot) {
		HumanoidModel<HumanoidRenderState> closed = models.get(slot);
		if (closed == null) return null;
		return opened.computeIfAbsent(slot, s -> new OpenSuitModel(SuitCut.open(closed.root(), s == EquipmentSlot.FEET, wide), false));
	}

	/** Far bigger than whoever is in it. */
	private static boolean isWide(SuitDefinition suit) {
		return suit.equipMode() == SuitEquipMode.ORBITAL;
	}

	private static ModelLayerLocation layer(String suitId, SuitPart part) {
		return new ModelLayerLocation(McuMod.id("suit_" + suitId), "chest_" + part.id());
	}

	/** What is seen inside a suit that is open. */
	static final RenderType LINED = RenderTypes.entityCutout(LINING_TEXTURE);

	/** What that suit is drawn with, or null if it has no model. */
	static RenderType shell(String suitId) {
		return CURRENT.containsKey(suitId) ? RenderTypes.entityCutout(CURRENT.get(suitId).texture) : null;
	}

	static RenderType lamps(String suitId) {
		return CURRENT.containsKey(suitId) ? CURRENT.get(suitId).emissive : null;
	}

	private static SuitArmorRenderer of(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece ? CURRENT.get(piece.suit().id()) : null;
	}

	/** Gauntlet over the first-person arm, worn or about to be. {@code arm} is the vanilla arm, already posed. */
	public static void renderHand(LocalPlayer me, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right, float partial) {
		for (FlyingSuitPiece piece : me.level().getEntitiesOfClass(FlyingSuitPiece.class, me.getBoundingBox().inflate(2), p -> p.wearerId() == me.getId())) {
			SuitArmorRenderer suit = of(piece.getItem());
			if (suit == null || !suit.plated || piece.since(partial) < -REACH) continue;
			SuitPlates plates = SuitPlates.shut(false);
			for (SuitPart part : piece.parts()) {
				plates.at(part, piece.since(partial));
				plates.coming()[part.ordinal()] = piece.since(partial);
			}
			suit.sleeves(piece.getItem(), plates, piece.parts(), pose, collector, light, arm, right);
		}
		ItemStack chest = CaseStep.sleeves(me, me.getItemBySlot(EquipmentSlot.CHEST), partial);
		SuitArmorRenderer suit = of(chest);
		if (suit == null) return;
		if (suit.nano != null) {
			ItemStack below = NanoSuit.below(chest);
			SuitArmorRenderer other = of(below);
			for (SuitPart part : right ? List.of(SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE) : List.of(SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE)) {
				float covered = SuitParts.of(chest).contains(part) ? BodyAnim.nano(me, part, partial) : 0f;
				float left = suit.worn == null ? 1f : MatterView.cover(me, part, partial);
				if (covered > 0f && left < 1f) suit.flowWornHand(suit.parts.get(part), covered, left, MatterView.stirs(me, part, partial), me.tickCount + partial, pose, collector, light, arm, right);
				else if (covered > 0f) flowHand(suit.nano, suit.parts.get(part), covered, pose, collector, light, arm, right);
				if (other != null && covered < 1f && SuitParts.of(below).contains(part)) other.hand(other.parts.get(part), pose, collector, light, arm, right, 1f);
			}
			BodyAnim.Tool tool = right ? suit.own(BodyAnim.tool(me, partial)) : null;
			if (right) SuitLimbsLayer.renderHand(SuitLimbs.extract(me, partial), pose, collector, light, arm);
			if (tool != null && suit.tools.containsKey(tool.weapon())) flowHand(suit.toolLooks.get(tool.weapon()), suit.tools.get(tool.weapon()), tool.grown(), pose, collector, light, arm, true);
			return;
		}
		SuitPlates plates = !suit.plated ? null : BodyAnim.plates(me, partial);
		Set<SuitPart> parts = SuitParts.of(chest), moving = moving(parts, plates);
		if (suit.wide && !moving.isEmpty()) moving = parts;
		if (!moving.isEmpty()) suit.sleeves(chest, plates, moving, pose, collector, light, arm, right);
		if (SuitParts.isShare(chest) || !moving.isEmpty() && !suit.wide) {
			for (SuitPart part : parts) {
				if (part != SuitPart.TORSO && !moving.contains(part)) suit.hand(suit.parts.get(part), pose, collector, light, arm, right, 1f);
			}
		} else if (moving.isEmpty()) {
			suit.hand(suit.models.get(EquipmentSlot.CHEST), pose, collector, light, arm, right, BodyAnim.frame(me, partial).closed(SuitPart.TORSO));
		}
	}

	/** What the nanites make beside the body and not on the arm, through one's own eyes. @param pose that of the body, in front of the camera */
	static void renderOwn(LocalPlayer me, BodyAnim.Tool tool, PoseStack pose, SubmitNodeCollector collector, int light) {
		SuitArmorRenderer suit = of(me.getItemBySlot(EquipmentSlot.CHEST));
		if (suit == null || suit.own(tool) == null) return;
		ModelPart floats = suit.tools.get(tool.weapon()).body;
		Nano look = suit.toolLooks.get(tool.weapon());
		floats.resetPose();
		if (tool.grown() >= 1f) {
			collector.submitModelPart(floats, pose, look.solid, light, OverlayTexture.NO_OVERLAY, null);
			collector.order(1).submitModelPart(floats, pose, look.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
			return;
		}
		collector.submitModelPart(floats, pose, look.swarm, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, Nano.reach(tool.grown()));
		collector.order(1).submitModelPart(floats, pose, look.metal, light, OverlayTexture.NO_OVERLAY, null, Nano.reach(tool.grown() * 1.12f - 0.12f));
	}

	/** Ticks a sleeve takes to slide along the arm in first person, from out of the screen. */
	public static final float REACH = 7f;

	/** The same with its plates open: along the arm, then they shut on it. */
	private void sleeves(ItemStack stack, SuitPlates plates, Set<SuitPart> parts, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right) {
		OpenSuitModel open = opened(EquipmentSlot.CHEST);
		for (SuitPart part : right ? List.of(SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE) : List.of(SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE)) {
			if (open == null || !parts.contains(part)) continue;
			float left = Mth.clamp(-plates.coming()[part.ordinal()] / REACH, 0f, 1f);
			if (left >= 1f) continue;
			pose.pushPose();
			arm.translateAndRotate(pose);
			pose.translate(0f, -1.1f * left * left, 0f);
			OpenSuitModel.Opening how = OpenSuitModel.Opening.onHand(Set.of(part), plates.open());
			plated(open, how, plates, null, pose, collector, stack, light, 0);
			pose.popPose();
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
		collector.submitModelPart(sleeve, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, null);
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
		ArcReactor reactor = slot == EquipmentSlot.CHEST ? SuitReactor.get(stack) : null;
		if (reactor == null) return;
		pose.pushPose();
		pose.scale(-1f, -1f, 1f);
		pose.translate(0f, -1.501f, 0f);
		ArcReactorLayer.onSuit(pose, collector, light, 0, reactor, 0f, ArcReactorLayer.pulseColor(0f, 1f, 0f));
		pose.popPose();
	}

	/** A piece on its way from the gantry's rack to the wearer, plate by plate. Origin: the middle of the platform. */
	static void renderPlates(ItemStack stack, SuitPiece piece, float part, ArmorGantryRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		SuitArmorRenderer suit = of(stack);
		if (suit == null || suit.models.get(ArmorGantryBlockEntity.slotOf(piece)) == null) return;
		float[] l = state.limbs;
		suit.plates(GantryArms.Limb.HEAD, false, l[0], l[1], 0f, piece, part, state, pose, collector);
		suit.plates(GantryArms.Limb.BODY, false, 0f, 0f, 0f, piece, part, state, pose, collector);
		suit.plates(GantryArms.Limb.ARMS, false, l[2], l[3], l[4], piece, part, state, pose, collector);
		suit.plates(GantryArms.Limb.ARMS, true, l[5], l[6], l[7], piece, part, state, pose, collector);
		suit.plates(GantryArms.Limb.LEGS, false, 0f, 0f, l[8], piece, part, state, pose, collector);
		suit.plates(GantryArms.Limb.LEGS, true, 0f, 0f, -l[8], piece, part, state, pose, collector);
	}

	/** One limb of it: the shell opens on its hinges as it leaves the rack, then shuts on the body, and the plates it carries fan out from it. */
	private void plates(GantryArms.Limb which, boolean left, float xRot, float yRot, float zRot, SuitPiece piece, float part,
			ArmorGantryRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		int trip = GantryArms.tripOf(piece.ordinal(), which), count = 0;
		ModelPart closed = OpenSuitModel.limb(models.get(ArmorGantryBlockEntity.slotOf(piece)), which, left);
		while (closed.hasChild("box" + count)) count++;
		if (trip < 0 || count == 0) return;
		float fitted = GantryArms.fitted(piece.ordinal(), trip, part) * (1f - state.giveUp), loose = smooth(fitted / 0.55f);
		float first = loose * GantryArms.door(piece.ordinal(), trip, part, false), last = loose * GantryArms.door(piece.ordinal(), trip, part, true);
		pose.pushPose();
		pose.translate(state.wearer.x * fitted, state.wearer.y * fitted, Mth.lerp(fitted, GantryArms.RACK_Z, state.wearer.z));
		pose.rotateDegrees(Axis.YP, Mth.wrapDegrees(state.wearerYaw) * fitted);
		float size = Mth.lerp(fitted, 1f, state.wearerSize);
		pose.scale(-size, -size, size);
		pose.translate(0f, -1.501f, 0f);
		PartPose joint = closed.getInitialPose(); // the part itself keeps the pose of whoever was drawn last
		pose.translate(joint.x() / 16f, joint.y() / 16f, joint.z() / 16f);
		pose.rotate(new Quaternionf().rotationZYX(zRot * fitted, yRot * fitted, xRot * fitted));
		boolean blind = state.ownEyes && which == GantryArms.Limb.HEAD;
		// Out while it is open. Once it is on, whoever wears it has them flicker, see BodyAnim.
		float lamps = state.phase == GantrySequence.Phase.ASSEMBLING && fitted >= 1f ? 0f : Math.max(1f - 4f * fitted, (part - 0.9f) * 10f);
		int lit = veins ? 0 : Math.round(255 * Mth.clamp(lamps, 0f, 1f)), side = which != GantryArms.Limb.ARMS ? 0 : left ? 1 : -1, all = count;
		OpenSuitModel.eachGroup(opened(ArmorGantryBlockEntity.slotOf(piece)).held(piece, which, left, first, last), pose, (group, visor) -> {
			for (int i = 0; i < all; i++) {
				if (!group.hasChild("box" + i)) continue;
				float shut = GantryArms.shut(piece.ordinal(), trip, part, i, all), open = fitted * (1f - shut) * (state.ownEyes ? 0.4f : 1f);
				// Through the wearer's eyes, the face plates come down but nothing stays in front of them.
				if (blind && (i == 0 || fitted < 1f || (visor ? last <= 0f : shut >= 1f))) continue;
				ModelPart box = group.getChild("box" + i);
				pose.pushPose();
				PartPose at = box.getInitialPose(), hinge = group.getInitialPose();
				float x = at.x() / 16f, y = at.y() / 16f, z = at.z() / 16f, outX = x + (hinge.x() - side) / 16f, outZ = z + hinge.z() / 16f, far = (float) Math.sqrt(outX * outX + outZ * outZ);
				if (open > 0f && far > 0.04f) { // straight out of the body, turned like a shutter
					pose.translate(outX / far * 0.3f * open, (i % 3 - 1) * 0.07f * open, outZ / far * 0.3f * open);
					pose.rotateAround(new Quaternionf().rotationAxis(0.9f * open, outZ / far, 0f, -outX / far), x, y, z);
				}
				float hot = shut > 0f && fitted >= 1f ? Mth.clamp(1.6f - 1.6f * GantryArms.shut(piece.ordinal(), trip, part - 0.09f, i, all), 0f, 1f) : 0f;
				int overlay = hot > 0f ? flash(hot * 0.8f) : OverlayTexture.NO_OVERLAY;
				collector.submitModelPart(box, pose, RenderTypes.entityCutout(texture), state.lightCoords, overlay, null);
				if (lit > 0) collector.order(1).submitModelPart(box, pose, emissive, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, lit << 24 | 0xFFFFFF);
				pose.popPose();
			}
		});
		if (first > 0f && !blind || last > 0f && !blind) OpenSuitModel.eachGroup(lining.held(piece, which, left, first, last), pose, (group, visor) -> {
			for (int i = 0; group.hasChild("box" + i) || i < 4; i++) if (group.hasChild("box" + i)) collector.submitModelPart(group.getChild("box" + i), pose, RenderTypes.entityCutout(LINING_TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
		});
		pose.popPose();
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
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
		if (models.get(slot) == null) return;
		pose.pushPose();
		grow(pose, stack, state);
		draw(pose, collector, stack, state, slot, light, wearer);
		if (slot == EquipmentSlot.CHEST) reactor(plates(state), pose, collector, stack, state, light, wearer);
		pose.popPose();
	}

	/** How its plates are open just then, or null when they are not. */
	private SuitPlates plates(HumanoidRenderState state) {
		float opening = state.getDataOrDefault(McuRenderData.OPENING, 0f);
		if (!plated || McuRenderData.isGhost(state)) return null;
		return opening > 0f ? SuitPlates.standing(opening).with(state.getData(McuRenderData.PLATES)) : state.getData(McuRenderData.PLATES);
	}

	/** Its own, if it has one: whoever wears it if anybody does, wherever it stands or flies. Out when its lamps are. */
	private static void reactor(SuitPlates plates, PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, int light, HumanoidModel<HumanoidRenderState> wearer) {
		ArcReactor reactor = SuitReactor.get(stack);
		int torso = SuitPart.TORSO.ordinal();
		// Neither half through a portal, nor on its way round whoever puts it on.
		if (reactor == null || McuRenderData.isGhost(state) || state.getData(McuRenderData.SLIT) != null || plates != null && plates.coming()[torso] < 0f) return;
		int argb = ArcReactorLayer.colour(state);
		if (plates != null) argb = Math.round((argb >>> 24) * plates.lamps()[torso]) << 24 | argb & 0xFFFFFF;
		wearer.setupAnim(state);
		pose.pushPose();
		wearer.body.translateAndRotate(pose);
		ArcReactorLayer.onSuit(pose, collector, light, state.outlineColor, reactor, plates == null ? 0f : plates.open()[Plate.LEFT_DOOR.ordinal()], argb);
		pose.popPose();
	}

	/** The Hulkbuster has its own size from the first piece on, around somebody who has not grown yet. */
	static void grow(PoseStack pose, ItemStack stack, HumanoidRenderState state) {
		float size = Hulkbuster.size(stack, null) > 1f ? state.getDataOrDefault(McuRenderData.FRAME, 1f) : 1f;
		if (size == 1f) return;
		pose.translate(0f, 1.501f, 0f);
		pose.scale(size, size, size);
		pose.translate(0f, -1.501f, 0f);
	}

	private void draw(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state,
			EquipmentSlot slot, int light, HumanoidModel<HumanoidRenderState> wearer) {
		HumanoidModel<HumanoidRenderState> model = models.get(slot);
		SuitPlates plates = plates(state);
		if (plates == null && plated && state.getData(McuRenderData.SLIT) != null) plates = SuitPlates.shut(true);
		if (plates != null) {
			Set<SuitPart> parts = partsIn(stack, slot), moving = state.getData(McuRenderData.SLIT) != null ? parts : moving(parts, plates);
			if (wide && !moving.isEmpty()) moving = parts;
			if (!moving.isEmpty()) {
				plated(plates, moving, pose, collector, stack, state, slot, light, wearer);
				for (SuitPart part : parts) if (!moving.contains(part)) piece(this.parts.get(part), 1f, pose, collector, stack, state, light, wearer);
				return;
			}
		}
		float helmet = slot == EquipmentSlot.HEAD && !plated ? state.getDataOrDefault(McuRenderData.HELMET, 1f) : 1f;
		if (helmet < 1f) {
			if (helmet <= 0f) return;
			// Folds back into the collar.
			pose.pushPose();
			pose.translate(0f, 0f, 0.2f);
			pose.rotateDegrees(Axis.XP, -70f * (1f - helmet));
			pose.scale(helmet, helmet, helmet);
			pose.translate(0f, 0f, -0.2f);
			if (nano != null && !McuRenderData.isGhost(state)) made(model, 1f, SuitPart.HELMET, pose, collector, stack, state, slot, light, wearer);
			else piece(model, 1f, pose, collector, stack, state, light, wearer);
			pose.popPose();
			return;
		}
		if (nano != null && !McuRenderData.isGhost(state)) {
			nanites(pose, collector, stack, state, slot, light, wearer);
			return;
		}
		// Not armorCutoutNoCull: it is nudged towards the camera and would hide the glow pass (same geometry).
		BodyAnim.Frame body = state.getData(McuRenderData.BODY);
		if (slot == EquipmentSlot.CHEST && !parts.isEmpty() && SuitParts.isShare(stack)) {
			for (SuitPart part : SuitParts.of(stack)) piece(parts.get(part), body == null ? 1f : body.closed(part), pose, collector, stack, state, light, wearer);
			return;
		}
		piece(model, body == null ? 1f : body.closed(partsIn(stack, slot).iterator().next()), pose, collector, stack, state, light, wearer);
	}

	/** What there is of a suit in that slot. */
	private static Set<SuitPart> partsIn(ItemStack stack, EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> Set.of(SuitPart.HELMET);
			case LEGS -> Set.of(SuitPart.LEGS);
			case FEET -> Set.of(SuitPart.BOOTS);
			default -> SuitParts.of(stack);
		};
	}

	private static Set<SuitPart> moving(Set<SuitPart> parts, SuitPlates plates) {
		Set<SuitPart> moving = EnumSet.noneOf(SuitPart.class);
		if (plates != null) for (SuitPart part : parts) if (plates.moves(part)) moving.add(part);
		return moving;
	}

	/** With its plates as they are at that instant, itself where it is for somebody who puts it on by hand. */
	private void plated(SuitPlates plates, Set<SuitPart> parts, PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state,
			EquipmentSlot slot, int light, HumanoidModel<HumanoidRenderState> wearer) {
		// Those that come round from behind each have their own way; the others are where the body is.
		Map<Float, Set<SuitPart>> together = new HashMap<>();
		for (SuitPart part : parts) together.computeIfAbsent(plates.coming()[part.ordinal()], t -> EnumSet.noneOf(SuitPart.class)).add(part);
		together.forEach((coming, some) -> {
			Slit slit = state.getData(McuRenderData.SLIT);
			pose.pushPose();
			if (coming < 0f) {
				SuitPart one = some.iterator().next();
				if (coming < SuitStow.OUT) slit = SuitStow.slit(one, pose);
				Vector3f aside = SuitStow.aside(one, coming);
				pose.translate(aside.x, aside.y, aside.z);
			}
			if (coming > -PlateSequence.COMES) {
				plated(opened(slot), new OpenSuitModel.Opening(wearer, state, some, plates.open(), null, plates.spread(), plates.toes(), plates.shins()), plates, slit, pose, collector, stack, light, state.outlineColor);
			}
			pose.popPose();
		});
	}

	private void plated(OpenSuitModel model, OpenSuitModel.Opening how, SuitPlates plates, Slit slit, PoseStack pose, SubmitNodeCollector collector, ItemStack stack, int light, int outline) {
		submit(model, how, slit, pose, collector, stack.hasFoil() ? RenderTypes.armorCutoutNoCullGlint(texture) : RenderTypes.entityCutout(texture), light, -1, outline);
		submit(lining, how, slit, pose, collector, RenderTypes.entityCutout(LINING_TEXTURE), light, -1, 0);
		if (veins) return;
		// The lamps of each part have their own time.
		Map<Integer, Set<SuitPart>> lit = new HashMap<>();
		for (SuitPart part : how.parts()) {
			int alpha = Math.round(255 * plates.lamps()[part.ordinal()]);
			if (alpha > 0) lit.computeIfAbsent(alpha, a -> EnumSet.noneOf(SuitPart.class)).add(part);
		}
		lit.forEach((alpha, some) -> submit(model, how.of(some), slit, pose, collector.order(1), emissive, LightCoordsUtil.FULL_BRIGHT, alpha << 24 | 0xFFFFFF, 0));
	}

	private static void submit(OpenSuitModel model, OpenSuitModel.Opening how, Slit slit, PoseStack pose, OrderedSubmitNodeCollector collector, RenderType type, int light, int colour, int outline) {
		if (slit == null) {
			collector.submitModel(model, how, pose, type, light, OverlayTexture.NO_OVERLAY, colour, null, outline);
			return;
		}
		collector.submitCustomGeometry(pose, type, (at, vc) -> {
			model.setupAnim(how);
			PoseStack stack = new PoseStack();
			stack.last().set(at);
			model.renderToBuffer(stack, slit.over(vc), light, OverlayTexture.NO_OVERLAY, colour);
		});
	}

	/** Pieces that were just taken off by hand: they let go of the body, and go round it out of sight. */
	static void renderLeaving(HumanoidRenderState state, PoseStack pose, SubmitNodeCollector collector, int light, HumanoidModel<HumanoidRenderState> wearer) {
		for (BodyAnim.Leaving piece : state.getDataOrDefault(McuRenderData.LEAVING, List.of())) {
			SuitArmorRenderer suit = of(piece.stack());
			if (suit == null || !suit.plated) continue;
			pose.pushPose();
			grow(pose, piece.stack(), state);
			suit.plated(piece.plates(), partsIn(piece.stack(), piece.slot()), pose, collector, piece.stack(), state, piece.slot(), light, wearer);
			if (piece.slot() == EquipmentSlot.CHEST) reactor(piece.plates(), pose, collector, piece.stack(), state, light, wearer);
			pose.popPose();
		}
	}

	/** How much of that part there are nanites for. */
	private float left(HumanoidRenderState state, SuitPart part) {
		float[] left = worn == null ? null : state.getData(McuRenderData.NANO_COVER);
		return left == null ? 1f : left[part.ordinal()];
	}

	/** How much the edges of that part stir. */
	private static float stirs(HumanoidRenderState state, SuitPart part) {
		float[] stirs = state.getData(McuRenderData.NANO_STIRS);
		return stirs == null ? 0f : stirs[part.ordinal()];
	}

	/** The parts of a suit of nanites that are there, and what it was put on over wherever it is not. */
	private void nanites(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
			HumanoidModel<HumanoidRenderState> wearer) {
		float[] all = state.getData(McuRenderData.NANO);
		BodyAnim.Tool tool = slot == EquipmentSlot.CHEST ? own(state.getData(McuRenderData.NANO_TOOL)) : null;
		// What another suit has just made may still be out when this one takes its place.
		if (tool != null && tools.containsKey(tool.weapon())) flow(toolLooks.get(tool.weapon()), tools.get(tool.weapon()), tool.grown(), pose, collector, state, light, wearer);
		float thrust = slot == EquipmentSlot.CHEST ? state.getDataOrDefault(McuRenderData.NANO_BOOST, 0f) : 0f;
		if (thrust > 0f && booster != null) flow(boosterLook, booster, thrust, pose, collector, state, light, wearer);
		EnumMap<SuitPart, Float> covered = new EnumMap<>(SuitPart.class);
		for (SuitPart part : SuitPart.values()) {
			if (ArmorGantryBlockEntity.slotOf(part.piece()) == slot) covered.put(part, !SuitParts.of(stack).contains(part) ? 0f : all == null ? 1f : all[part.ordinal()]);
		}
		boolean even = covered.values().stream().distinct().count() == 1;
		if (even && covered.keySet().stream().map(part -> List.of(left(state, part), stirs(state, part))).distinct().count() == 1) {
			made(models.get(slot), covered.values().iterator().next(), covered.keySet().iterator().next(), pose, collector, stack, state, slot, light, wearer);
		} else {
			covered.forEach((part, reach) -> {
				if (reach > 0f) made(parts.get(part), reach, part, pose, collector, stack, state, slot, light, wearer);
			});
		}
		ItemStack below = NanoSuit.below(stack);
		SuitArmorRenderer other = of(below);
		// Not seen through the holes: a costume is as thick as the nanites, and would stick out of them all over.
		if (below.isEmpty() || even && covered.values().iterator().next() >= 1f) return;
		if (other == null) {
			plain(below, covered, pose, collector, state, slot, light);
		} else if (even && !SuitParts.isShare(below) || other.parts.isEmpty()) {
			other.piece(other.models.get(slot), 1f, pose, collector, below, state, light, wearer);
		} else {
			for (SuitPart part : SuitParts.of(below)) {
				if (covered.get(part) < 1f) other.piece(other.parts.get(part), 1f, pose, collector, below, state, light, wearer);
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

	private void made(HumanoidModel<HumanoidRenderState> model, float reach, SuitPart part, PoseStack pose, SubmitNodeCollector collector, ItemStack stack,
			HumanoidRenderState state, EquipmentSlot slot, int light, HumanoidModel<HumanoidRenderState> wearer) {
		float left = left(state, part);
		if (left < 1f) flowWorn(model, reach, left, stirs(state, part), pose, collector, state, light, wearer);
		else if (reach < 1f || !stack.hasFoil()) flow(nano, model, reach, pose, collector, state, light, wearer);
		else piece(model, 1f, pose, collector, stack, state, light, wearer);
	}

	/** Shut. @param closed how far the nanites of a suit that has some to spread have gone; the others do not look at it */
	private void piece(HumanoidModel<HumanoidRenderState> model, float closed, PoseStack pose, SubmitNodeCollector collector, ItemStack stack,
			HumanoidRenderState state, int light, HumanoidModel<HumanoidRenderState> wearer) {
		if (model == null) return;
		if (spread != null && closed < 1f && !McuRenderData.isGhost(state)) {
			flow(spread, model, closed, pose, collector, state, light, wearer);
			return;
		}
		if (McuRenderData.isGhost(state)) { // see-through, like whoever wears it
			ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector, pose, RenderTypes.entityTranslucentCull(texture),
					light, OverlayTexture.NO_OVERLAY, McuRenderData.GLASS, null, 0);
			return;
		}
		RenderType solid = stack.hasFoil() ? RenderTypes.armorCutoutNoCullGlint(texture) : RenderTypes.entityCutout(texture);
		ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector, pose, solid, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		int lit = veins ? lit(state.getDataOrDefault(McuRenderData.KINETIC, 0f)) : -1;
		if (lit != 0) ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector.order(1), pose, emissive, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, lit, null, 0);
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
}
