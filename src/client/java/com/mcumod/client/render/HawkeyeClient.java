package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.client.render.octopus.HarnessFit;
import com.mcumod.phases.hawkeye.ArrowKind;
import com.mcumod.phases.hawkeye.HawkArrow;
import com.mcumod.phases.hawkeye.Hawkeye;
import com.mcumod.phases.hawkeye.HawkeyeItems;
import com.mcumod.phases.hawkeye.HawkeyeModule;
import com.mcumod.phases.phase2.gear.Gear;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The arrows of Hawkeye in the air, his quiver on a back, and the light on whoever the next arrow is for. */
public final class HawkeyeClient {

	private static final String QUIVER = "hawkeye_quiver";
	private static final int LOCK = 0xB06BFF;
	/** How far behind the middle of the body the quiver lies, in pixels; null without one. */
	private static final RenderStateDataKey<Float> BEHIND = RenderStateDataKey.create(() -> "mcu:hawkeye_quiver");
	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("limb_" + QUIVER), "quiver");
	/** The number of whoever the next arrow of this player is for, or -1: for tests. */
	public static int lock = -1;

	private HawkeyeClient() {
	}

	public static void register() {
		EntityRendererRegistry.register(HawkeyeModule.ARROW, Arrows::new);
		EntityRendererRegistry.register(HawkeyeModule.CLAY, context -> new ThrownItemRenderer<>(context, 2.2f, false));
		ModelLayerRegistry.registerModelLayer(LAYER, () -> SuitModelLoader.loadLimb(QUIVER, "quiver", false));
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new Back(avatar, context));
		});
		for (ArrowKind kind : ArrowKind.values()) CastFxHandler.add(kind.id, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.ARROW_SHOOT, 1f, kind == ArrowKind.PLAIN ? 1.25f : 1f));
		CastFxHandler.add(Hawkeye.VOLLEY, (level, p) -> {
			for (int i = 0; i < 3; i++) CastFxHandler.sound(level, p, SoundEvents.ARROW_SHOOT, 0.9f, 1f + i * 0.15f);
		});
		ClientTickEvents.END_CLIENT_TICK.register(HawkeyeClient::tick);
	}

	private static void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (minecraft.level != null && !minecraft.isPaused()) for (Entity one : minecraft.level.entitiesForRendering()) if (one instanceof HawkArrow arrow) trail(arrow);
		Entity locked = player == null || minecraft.isPaused() || !Hawkeye.isArcher(player) ? null : Hawkeye.next(player);
		lock = locked == null ? -1 : locked.getId();
		if (locked != null) BeamRenderer.glow(locked.getBoundingBox().getCenter().add(0, locked.getBbHeight() / 2 + 0.35, 0), LOCK, 0.22f, 2);
	}

	/** The way it came: at that pace nobody would see it turn. */
	private static void trail(HawkArrow arrow) {
		Vec3 from = new Vec3(arrow.xo, arrow.yo, arrow.zo), to = arrow.position();
		double way = from.distanceToSqr(to);
		if (arrow.tickCount < 2 || way < 0.01 || way > 64) return;
		int colour = switch (arrow.kind()) {
			case PLAIN -> LOCK;
			case EXPLOSIVE -> 0xFF8A3C;
			case SHOCK -> 0x7FE6FF;
			case NET -> 0xE8ECF2;
			case GRAPPLE -> 0xE0C48A;
			case PARASITE -> 0x7CFF6B;
		};
		BeamRenderer.add(from, to, colour, 0.06f, 10);
	}

	/** Null for whoever is not to be seen with it. */
	public static void show(Player player, AvatarRenderState state) {
		state.setData(BEHIND, player != null && !player.isSpectator() && Gear.wears(player, HawkeyeItems.QUIVER) ? HarnessFit.of(player.getItemBySlot(EquipmentSlot.CHEST)).back() : null);
	}

	private static final class Arrows extends ArrowRenderer<HawkArrow, ArrowRenderState> {
		private static final Identifier TEXTURE = McuMod.id("textures/entity/hawk_arrow.png");

		Arrows(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected Identifier getTextureLocation(ArrowRenderState state) {
			return TEXTURE;
		}

		@Override
		public ArrowRenderState createRenderState() {
			return new ArrowRenderState();
		}
	}

	private static final class Back extends RenderLayer<AvatarRenderState, PlayerModel> {
		private final ModelPart quiver;
		private final RenderType solid = RenderTypes.entityCutout(McuMod.id("textures/entity/suit/" + QUIVER + ".png"));

		Back(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
			super(parent);
			quiver = context.bakeLayer(LAYER);
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
			Float behind = state.getData(BEHIND);
			if (behind == null || state.isInvisible) return;
			pose.pushPose();
			getParentModel().body.translateAndRotate(pose);
			pose.translate(0, 0, (behind - HarnessFit.BARE.back()) / 16);
			collector.submitModelPart(quiver, pose, solid, light, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
		}
	}
}
