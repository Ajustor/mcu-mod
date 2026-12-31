package com.mcumod.client.render.loki;

import com.mcumod.phases.loki.LokiAttachments;
import com.mcumod.phases.loki.LokiPathRules;
import com.mcumod.phases.loki.Ripple;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;

/** A double wavers when it comes and when it goes. In between nothing tells it from the one it was made of. */
public final class DoubleView {

	private static final RenderStateDataKey<Float> WHOLE = RenderStateDataKey.create(() -> "mcu:loki_whole");

	private DoubleView() {
	}

	public static void extract(Avatar entity, AvatarRenderState state, float partial) {
		Ripple ripple = entity.getAttached(LokiAttachments.RIPPLE);
		state.setData(WHOLE, ripple == null ? 1f : ripple.progress(entity.level().getGameTime() + partial));
		if (ripple == null || Minecraft.getInstance().getConnection() == null) return;
		// The game looks a face up again for every mannequin, and shows another one meanwhile.
		PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(entity.getProfile().partialProfile().id());
		if (info != null) state.skin = info.getSkin();
	}

	public static void waver(AvatarRenderState state, PoseStack pose) {
		float whole = state.getDataOrDefault(WHOLE, 1f);
		if (whole >= 1f) return;
		float[] size = LokiPathRules.ripple(whole);
		pose.scale(Math.max(0.001f, size[0]), size[1], Math.max(0.001f, size[0]));
	}
}
