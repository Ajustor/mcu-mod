package com.mcumod.client.mixin;

import com.mcumod.client.render.McuRenderData;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import com.mcumod.client.render.SuitArmorRenderer;
import com.mcumod.core.progression.HeroPowers;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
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
		state.setData(McuRenderData.IRON_MAN, profile.ironMan());
		state.setData(McuRenderData.HULK, profile.transformed());
		if (profile.ironMan()) {
			ResourcePool pool = entity.getAttachedOrElse(McuAttachments.RESOURCES, null);
			state.setData(McuRenderData.ARC_RATIO, pool == null ? 1f : pool.ratio(ResourceType.ARC_ENERGY));
			state.setData(McuRenderData.HEAT_RATIO, pool == null ? 0f : pool.ratio(ResourceType.OVERHEAT));
		}
	}

	/** The Hulk has his own skin; the second skin layer of that texture is empty. */
	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/resources/Identifier;",
			at = @At("HEAD"), cancellable = true)
	private void mcu$hulkSkin(AvatarRenderState state, CallbackInfoReturnable<Identifier> cir) {
		if (Boolean.TRUE.equals(state.getData(McuRenderData.HULK))) cir.setReturnValue(McuRenderData.HULK_SKIN);
	}

	/** First person: Hulk's fist. */
	@ModifyVariable(method = "renderHand", at = @At("HEAD"), argsOnly = true)
	private Identifier mcu$hulkFist(Identifier skin) {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && HeroPowers.profile(player).transformed() ? McuRenderData.HULK_SKIN : skin;
	}

	/** First person: the gauntlet of the worn suit. */
	@Inject(method = "renderHand", at = @At("TAIL"))
	private void mcu$gauntlet(PoseStack pose, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm,
			boolean sleeve, CallbackInfo ci) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return;
		PlayerModel model = ((AvatarRenderer<?>) (Object) this).getModel();
		SuitArmorRenderer.renderHand(player.getItemBySlot(EquipmentSlot.CHEST), pose, collector, light, arm, arm == model.rightArm);
	}
}
