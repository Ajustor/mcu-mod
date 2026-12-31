package com.mcumod.client.render.falcon;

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
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

	private static final Map<Player, WingsView> ALL = new WeakHashMap<>();

	private float open, openBefore, shield, shieldBefore, push, pushBefore, bank, bankBefore, guns, gunsBefore, yaw;

	private WingsView() {
	}

	static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player player : level.players()) {
				if (FalconFlight.wears(player)) ALL.computeIfAbsent(player, p -> new WingsView()).tick(level, player);
				else ALL.remove(player);
			}
		});
	}

	private void tick(ClientLevel level, Player player) {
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
		if (pushed) burn(level, player);
	}

	private static void burn(ClientLevel level, Player player) {
		Vec3 pace = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo), look = player.getLookAngle();
		Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90).scale(0.17), at = player.position().add(0, 0.4, 0).subtract(look.scale(0.5));
		for (int side = -1; side <= 1; side += 2) {
			Vec3 from = at.add(right.scale(side));
			level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, from.x, from.y, from.z, pace.x * 0.6 - look.x * 0.2, pace.y * 0.6 - look.y * 0.2, pace.z * 0.6 - look.z * 0.2);
			if (player.tickCount % 2 == 0) level.addParticle(ParticleTypes.CLOUD, from.x - look.x, from.y - look.y, from.z - look.z, 0, 0, 0);
		}
		if (player.tickCount % 5 == 0) level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.16f, 0.6f, false);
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
