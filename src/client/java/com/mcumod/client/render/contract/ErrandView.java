package com.mcumod.client.render.contract;

import com.mcumod.McuMod;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.contract.ContractEntities;
import com.mcumod.phases.contract.ContractPayload;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.contract.entity.Crate;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.side.Side;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** What contracts are about, as one sees it; and the click that lets go of it. */
public final class ErrandView {

	/** The button is still down. */
	private static boolean held;

	private ErrandView() {
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void register() {
		EntityRendererRegistry.register(ContractEntities.CRATE, CrateRenderer::new);
		EntityRendererRegistry.register(ContractEntities.BEACON, BeaconRenderer::new);
		ModelLayerRegistry.registerModelLayer(CaptiveRenderer.AGENT, () -> SuitModelLoader.loadFaces("captive_agent"));
		ModelLayerRegistry.registerModelLayer(CaptiveRenderer.CUFFS, CaptiveRenderer::cuffs);
		EntityRendererRegistry.register(ContractEntities.CAPTIVE_AGENT, context -> new CaptiveRenderer(context, Side.SHIELD));
		EntityRendererRegistry.register(ContractEntities.CAPTIVE_OFFICER, context -> new CaptiveRenderer(context, Side.HYDRA));
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer avatar) helper.register(new CrateLayer(avatar, context));
		});
		ClientTickEvents.END_CLIENT_TICK.register(ErrandView::click);
	}

	/** An empty hand that uses nothing is not told to the server. */
	private static void click(Minecraft client) {
		boolean down = client.options.keyUse.isDown(), pressed = down && !held;
		held = down;
		LocalPlayer player = client.player;
		if (!pressed || player == null || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || Crate.onBack(player) == null) return;
		Contracts.view(player).current().ifPresent(now -> ClientPlayNetworking.send(new ContractPayload(ContractPayload.Choice.DROP, now.contract())));
	}

	/** One of the models of tools/gen_contracts.py, with the mark of a side. */
	static ItemStack model(String name, Side side) {
		ItemStack model = new ItemStack(Phase2Items.MARK_5_CASE);
		model.set(DataComponents.ITEM_MODEL, McuMod.id(name + (side == Side.HYDRA ? "_hydra" : "_shield")));
		return model;
	}
}
