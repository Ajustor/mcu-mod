package com.mcumod.client.render.falcon;

import com.mcumod.client.fx.ThrusterFx;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.falcon.Falcon;
import com.mcumod.phases.falcon.FalconFlight;
import com.mcumod.phases.falcon.WingShield;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The wings of everybody around: a few numbers that glide towards what the moment asks for. */
public final class WingsView {

	static final RenderStateDataKey<Frame> WINGS = RenderStateDataKey.create(() -> "mcu:falcon_wings");

	/**
	 * @param open   from folded on the back, 0, to spread, 1
	 * @param shield how far they are in front instead
	 * @param push   how hard the engines burn
	 * @param bank   what one wing is higher than the other, in radians
	 * @param flex   how the tips give in the wind
	 * @param guns   the pistols are out
	 */
	public record Frame(float open, float shield, float push, float bank, float flex, float guns) {
	}

	private static final int JET = 0x7FDFFF;
	private static final Map<Player, WingsView> ALL = new WeakHashMap<>();

	private float open, openBefore, shield, shieldBefore, push, pushBefore, bank, bankBefore, guns, gunsBefore, yaw;
	/** Where the engines were a tick ago, null while they are off. */
	private Vec3[] trail;

	private WingsView() {
	}

	static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player player : level.players()) {
				if (FalconFlight.wears(player)) ALL.computeIfAbsent(player, p -> new WingsView()).tick(player);
				else ALL.remove(player);
			}
		});
	}

	private void tick(Player player) {
		openBefore = open;
		shieldBefore = shield;
		pushBefore = push;
		bankBefore = bank;
		gunsBefore = guns;
		boolean glides = FalconFlight.glides(player), pushed = glides && FalconFlight.isPushed(player);
		open = Mth.approach(open, glides ? 1 : 0, 0.16f);
		shield = Mth.approach(shield, WingShield.isUp(player) ? 1 : 0, 0.2f);
		push = Mth.approach(push, pushed ? 1 : 0, 0.12f);
		guns = Mth.approach(guns, player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(Falcon.GUNS.toString()) ? 1 : 0, 0.34f);
		float turned = Mth.wrapDegrees(player.getYRot() - yaw);
		yaw = player.getYRot();
		bank += ((glides ? Mth.clamp(turned * 0.05f, -0.45f, 0.45f) : 0) - bank) * 0.25f;
		if (pushed) burn(player);
		else trail = null;
	}

	/** Two lines of light behind the engines: at that pace flames would be scattered dots, and a wall for whoever follows. */
	private void burn(Player player) {
		ThrusterFx.roar(player, 0.8f, 1.35f);
		Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90).scale(0.17), at = player.position().add(0, 0.35, 0).subtract(player.getLookAngle().scale(0.7));
		Vec3[] now = {at.subtract(right), at.add(right)}, last = trail;
		trail = now;
		if (last == null) return;
		for (int i = 0; i < 2; i++) if (last[i].distanceToSqr(now[i]) < 36) BeamRenderer.add(last[i], now[i], JET, 0.025f, 5);
	}

	/** Null for whoever has none, or is not to be seen with them. */
	public static void show(LivingEntity one, net.minecraft.client.renderer.entity.state.AvatarRenderState state, float partial) {
		state.setData(WINGS, one instanceof Player player && !player.isSpectator() ? frame(player, partial) : null);
	}

	public static Frame frame(Player player, float partial) {
		WingsView view = ALL.get(player);
		if (view == null) return null;
		float flex = 0.05f * Mth.sin((player.tickCount + partial) * 0.35f);
		return new Frame(Mth.lerp(partial, view.openBefore, view.open), Mth.lerp(partial, view.shieldBefore, view.shield), Mth.lerp(partial, view.pushBefore, view.push),
				Mth.lerp(partial, view.bankBefore, view.bank), flex, Mth.lerp(partial, view.gunsBefore, view.guns));
	}
}
