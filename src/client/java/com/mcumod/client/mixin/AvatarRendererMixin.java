package com.mcumod.client.mixin;

import com.mcumod.client.render.HulkLayer;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.NanoHoles;
import com.mcumod.client.render.SynthezoidRenderer;
import com.mcumod.client.render.UltronBody;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.astral.AstralState;
import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.phase2.synth.SynthAbilities;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.dimension.Ghosts;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import com.mcumod.client.render.SuitArmorRenderer;
import com.mcumod.phases.stark.SuitReactor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.CaseStep;
import com.mcumod.client.anim.PlatformStep;
import com.mcumod.client.anim.HammerSpinView;
import com.mcumod.client.anim.OwnSight;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.PodStep;
import com.mcumod.phases.hela.HelaModule;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mojang.math.Axis;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import java.util.List;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Copies synced MCU attachments into the player render state, for {@code ArcReactorLayer}. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("TAIL"))
	private void mcu$extractHeroData(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		HeroProfile profile = entity.getAttachedOrElse(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
		state.setData(McuRenderData.IRON_MAN, profile.ironMan() && !(entity instanceof Player left && Astral.is(left)));
		float bulk = entity instanceof Player player ? BodyAnim.bulk(player, partialTick) : profile.transformed() ? 1f : 0f;
		state.setData(McuRenderData.BULK, bulk);
		state.setData(McuRenderData.HULK, bulk >= HulkLayer.SKIN);
		if (bulk > 0f && bulk < 1f) state.scale = 1f + HulkAbilities.SIZE * bulk; // smoother than what the server tells each tick
		state.setData(McuRenderData.GHOST, Ghosts.isGhost(entity) || entity instanceof Player weightless && SynthAbilities.isWeightless(weightless));
		state.setData(McuRenderData.SYNTHETIC, entity instanceof Player masked && Disguise.of(masked) != null ? SyntheticBody.HUMAN : SyntheticBody.of(entity));
		state.setData(McuRenderData.SYNTH_LOOK, SynthezoidRenderer.look(entity));
		state.setData(McuRenderData.INFINITE, com.mcumod.client.render.InfiniteBody.of(entity));
		boolean astral = entity instanceof Player spirit && Astral.is(spirit);
		state.setData(McuRenderData.SYNTH_STONES, astral ? 0 : com.mcumod.client.render.StonesLayer.seen(entity));
		state.setData(McuRenderData.ASTRAL, astral);
		// One's own body, seen from outside: outlined in gold, through any wall.
		LocalPlayer self = Minecraft.getInstance().player;
		if (self != null && self.getAttached(McuAttachments.ASTRAL) instanceof AstralState out && out.body().equals(entity.getUUID())) state.outlineColor = McuRenderData.HALO;
		if (astral && entity != self && (self == null || !Astral.sees(self))) {
			state.isInvisibleToPlayer = true; // should one be told of it all the same
			state.outlineColor = 0;
			state.nameTag = null;
		} else if (astral) {
			state.isInvisibleToPlayer = false;
			// Whole, where the game only draws the head of a spectator; what it wears stayed on the body.
			state.setData(McuRenderData.GHOST, true);
			state.isSpectator = false;
			state.outlineColor = McuRenderData.HALO;
			state.headEquipment = state.chestEquipment = state.legsEquipment = state.feetEquipment = ItemStack.EMPTY;
			state.rightHandItemState.clear();
			state.leftHandItemState.clear();
		}
		if (self != null && entity.getVehicle() == self) state.nameTag = null; // on one's own shoulder: the name would fill half of the view
		state.setData(McuRenderData.KINETIC, entity.getAttachedOrElse(McuAttachments.KINETIC_GLOW, 0) / 10f);
		state.setData(McuRenderData.MASK, entity.getAttachedOrElse(McuAttachments.MASKED, false));
		state.setData(McuRenderData.GLASSES, entity.getAttachedOrElse(McuAttachments.SPECTACLED, false) && !astral);
		state.setData(McuRenderData.HORNS, entity.getAttachedOrElse(McuAttachments.HORNED, false) && !astral);
		state.setData(McuRenderData.TROPHY, astral ? null : entity.getAttached(com.mcumod.phases.rival.Trophies.WORN));
		state.setData(McuRenderData.ANTLERS, entity.getAttachedOrElse(HelaModule.ANTLERED, false) && !astral);
		state.setData(McuRenderData.CLOAK, entity.getAttachedOrElse(McuAttachments.CLOAKED, false) && !astral);
		state.setData(McuRenderData.BODY, entity instanceof Player player && !player.isSpectator() ? BodyAnim.extract(player, partialTick) : null);
		state.setData(McuRenderData.HAMMER_SPIN, entity instanceof Player player ? HammerSpinView.frame(player, partialTick) : null);
		float pulled = BodyAnim.pullOf(state, HumanoidArm.RIGHT) + BodyAnim.pullOf(state, HumanoidArm.LEFT);
		if (pulled > 0f) state.capeLean = Math.max(0f, state.capeLean - 2f * Math.max(0f, BodyAnim.leanOf(state)) * pulled); // half of it, and the body lies already
		state.setData(McuRenderData.NANO, entity instanceof Player player ? BodyAnim.nano(player, partialTick) : null);
		state.setData(McuRenderData.NANO_COVER, entity instanceof Player player ? com.mcumod.client.anim.MatterView.covers(player, partialTick) : null);
		state.setData(McuRenderData.NANO_STIRS, state.getData(McuRenderData.NANO_COVER) == null ? null : com.mcumod.client.anim.MatterView.stirs((Player) entity, partialTick));
		state.setData(McuRenderData.REACTOR_TAPS, entity instanceof Player player ? BodyAnim.taps(player, partialTick) : -1f);
		state.setData(McuRenderData.NANO_TOOL, entity instanceof Player player ? BodyAnim.tool(player, partialTick) : null);
		state.setData(McuRenderData.LIMBS, entity instanceof Player player && !astral && !player.isSpectator() ? com.mcumod.client.anim.SuitLimbs.extract(player, partialTick) : null);
		state.setData(McuRenderData.NANO_BOOST, entity instanceof Player player ? BodyAnim.thrusters(player, partialTick) : 0f);
		state.setData(McuRenderData.NANO_JETS, entity instanceof Player player ? BodyAnim.jets(player, partialTick) : 0f);
		if (state.getData(McuRenderData.NANO_TOOL) != null) state.rightHandItemState.clear(); // the hand has become the weapon
		state.setData(McuRenderData.HELMET, entity instanceof Player player ? BodyAnim.helmet(player, partialTick) : 1f);
		if (entity instanceof Player player) NanoHoles.bare(player, state);
		boolean seen = entity instanceof Player player && !astral && !player.isSpectator();
		com.mcumod.client.render.symbiote.SymbioteLayer.extract(entity, state, partialTick);
		com.mcumod.client.render.skull.RedFaceLayer.extract(entity, state, seen || !(entity instanceof Player));
		com.mcumod.client.render.winter.MetalArmLayer.extract(entity, state, seen || !(entity instanceof Player));
		state.setData(McuRenderData.PLATES, seen ? BodyAnim.plates((Player) entity, partialTick) : null);
		state.setData(McuRenderData.FRAME, entity instanceof Player player ? Hulkbuster.missing(player) : 1f);
		state.setData(McuRenderData.LEAVING, seen ? BodyAnim.leaving((Player) entity, partialTick) : List.of()); // never null: a default only stands in for what was not set
		state.setData(McuRenderData.PLATFORM, seen ? PlatformStep.frame((Player) entity, partialTick) : null);
		state.setData(McuRenderData.RING, seen ? com.mcumod.client.anim.RingStep.frame((Player) entity, partialTick) : null);
		if (state.getData(McuRenderData.PLATFORM) != null) state.isCrouching = false; // they stand straight between the arms
		CasePose.Frame suitcase = seen ? CaseStep.frame((Player) entity, partialTick) : null;
		state.setData(McuRenderData.SUITCASE, suitcase);
		if (suitcase != null) {
			suitcase.strip(state);
		} else if (entity instanceof Player player) { // the case is what they wear
			if (CaseStep.isWorn(player, player.getItemHeldByArm(HumanoidArm.RIGHT))) state.rightHandItemState.clear();
			if (CaseStep.isWorn(player, player.getItemHeldByArm(HumanoidArm.LEFT))) state.leftHandItemState.clear();
		}
		boolean holds = seen && suitcase == null && state.getData(McuRenderData.NANO_TOOL) == null && !state.isUsingItem && !state.isFallFlying && !state.hasPose(Pose.SLEEPING);
		state.setData(McuRenderData.GUN, holds ? BodyAnim.gun((Player) entity, partialTick, (1f - state.swimAmount) * (1f - Mth.sin(state.swingAnimation * Mth.PI))) : null);
		PodPose.Frame pod = seen ? PodStep.frame((Player) entity, partialTick) : null;
		state.setData(McuRenderData.POD, pod);
		if (pod != null) pod.strip(state);
		com.mcumod.client.render.HawkeyeClient.show(seen ? (Player) entity : null, state);
		com.mcumod.client.render.falcon.WingsView.show(seen || !(entity instanceof Player) ? entity : null, state, partialTick);
		com.mcumod.client.render.octopus.ArmsView.show(seen || !(entity instanceof Player) ? entity : null, state, partialTick);
		state.setData(McuRenderData.REACTOR, entity.getAttachedOrElse(McuAttachments.ARC_REACTOR, 0));
		state.setData(McuRenderData.SUIT_REACTOR, astral ? null : SuitReactor.get(entity.getItemBySlot(EquipmentSlot.CHEST)));
		boolean powered = entity instanceof Player player && HeroPowers.has(player, HeroProfile.IRON_MAN);
		ResourcePool pool = powered ? entity.getAttachedOrElse(McuAttachments.RESOURCES, null) : null;
		state.setData(McuRenderData.ARC_RATIO, !powered ? null : pool == null ? (Float) 1f : (Float) pool.ratio(ResourceType.ARC_ENERGY));
		state.setData(McuRenderData.HEAT_RATIO, !powered ? null : pool == null ? (Float) 0f : (Float) pool.ratio(ResourceType.OVERHEAT));
		com.mcumod.client.render.symbiote.SymbioteLayer.hide(state);
	}

	/** Leans into the flight, around the waist. */
	@Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
			at = @At("TAIL"))
	private void mcu$lean(AvatarRenderState state, PoseStack pose, float bodyRot, float scale, CallbackInfo ci) {
		float lean = PodPose.lean(state), roll = PodPose.roll(state);
		if (Math.abs(lean) < 0.1f && Math.abs(roll) < 0.1f) return;
		pose.translate(0f, 0.9f, 0f);
		pose.rotateDegrees(Axis.ZP, -roll); // positive: the right shoulder drops
		pose.rotateDegrees(Axis.XP, -lean);
		pose.translate(0f, -0.9f, 0f);
	}

	/** First person: a shot pushes the arm back. The caller restores the pose afterwards. */
	@Inject(method = "renderHand", at = @At("HEAD"))
	private void mcu$recoil(PoseStack pose, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm,
			boolean sleeve, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		float kick = OwnWeapons.kick(mc.player, arm == ((AvatarRenderer<?>) (Object) this).getModel().rightArm, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
		if (kick != 0f) pose.translate(0f, -OwnSight.KICK * kick, 0f);
	}

	/** The Hulk has his own skin; the second skin layer of that texture is empty. */
	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/resources/Identifier;",
			at = @At("HEAD"), cancellable = true)
	private void mcu$hulkSkin(AvatarRenderState state, CallbackInfoReturnable<Identifier> cir) {
		if (Boolean.TRUE.equals(state.getData(McuRenderData.HULK))) cir.setReturnValue(McuRenderData.HULK_SKIN);
		else if (state.getDataOrDefault(McuRenderData.SYNTHETIC, 0) != 0) cir.setReturnValue(SynthezoidRenderer.skin(state.getData(McuRenderData.SYNTHETIC), state));
	}

	/** First person: Hulk's fist. */
	@ModifyVariable(method = "renderHand", at = @At("HEAD"), argsOnly = true)
	private Identifier mcu$hulkFist(Identifier skin) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && mcu$hasHisArms(player)) return UltronBody.NO_SKIN;
		if (player != null && SyntheticBody.is(player) && Disguise.of(player) == null) return SynthezoidRenderer.skin(SyntheticBody.of(player), SynthezoidRenderer.look(player));
		return player != null && mcu$isGreen(player) ? McuRenderData.HULK_SKIN : skin;
	}

	/** First person: nothing of the skin in front of what is seen in the holes of a gauntlet. */
	@ModifyVariable(method = "renderHand", at = @At("HEAD"), argsOnly = true)
	private boolean mcu$bareArm(boolean sleeve, PoseStack pose, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm, boolean same) {
		return sleeve && (Minecraft.getInstance().player == null || !NanoHoles.onArm(Minecraft.getInstance().player, arm == ((AvatarRenderer<?>) (Object) this).getModel().rightArm));
	}

	/** Those of a sculpted body, unless something covers them. */
	@Unique
	private static boolean mcu$hasHisArms(LocalPlayer player) {
		return (SyntheticBody.of(player) == SyntheticBody.ULTRON || com.mcumod.client.render.OutfitBody.hasArms(player) || com.mcumod.client.render.InfiniteBody.hasArms(player)) && player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
	}

	@Unique
	private static boolean mcu$isGreen(LocalPlayer player) {
		return BodyAnim.bulk(player, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)) >= HulkLayer.SKIN;
	}

	/** First person: the gauntlet of the worn suit. */
	@Inject(method = "renderHand", at = @At("TAIL"))
	private void mcu$gauntlet(PoseStack pose, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm,
			boolean sleeve, CallbackInfo ci) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return;
		PlayerModel model = ((AvatarRenderer<?>) (Object) this).getModel();
		if (mcu$hasHisArms(player)) {
			if (SyntheticBody.of(player) == SyntheticBody.ULTRON) UltronBody.renderHand(pose, collector, light, arm, arm == model.rightArm);
			else if (com.mcumod.client.render.InfiniteBody.hasArms(player)) com.mcumod.client.render.InfiniteBody.renderHand(player, pose, collector, light, arm, arm == model.rightArm);
			else com.mcumod.client.render.OutfitBody.renderHand(player, pose, collector, light, arm, arm == model.rightArm);
		}
		if (mcu$isGreen(player)) HulkLayer.renderHand(pose, collector, light, arm, arm == model.rightArm);
		com.mcumod.client.render.winter.MetalArmLayer.renderHand(player, pose, collector, light, arm, arm == model.rightArm);
		SuitArmorRenderer.renderHand(player, pose, collector, light, arm, arm == model.rightArm, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
		com.mcumod.client.render.symbiote.SymbioteLayer.renderHand(player, pose, collector, light, arm, arm == model.rightArm, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
		OwnWeapons.drawn(pose, arm, arm == model.rightArm, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
	}
}
