package com.mcumod.phases.octopus;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.phases.octopus.LiftRules.Support;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/**
 * The arms carry their wearer over the ground, or along a wall. Everybody owns their own movement: the game of whoever is carried moves them
 * ({@code ArmsWalk} on the client), and the server looks at every step whether claws could do that. When they could not, they let go.
 */
public final class ArmsLift {

	/** @param lands being put down @param highest blocks over the ground, at most */
	public record State(boolean lands, int highest) {

		static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, State::lands, ByteBufCodecs.VAR_INT, State::highest, State::new);
	}

	/** On whoever is carried, seen by everybody. */
	public static final AttachmentType<State> STATE = AttachmentRegistry.create(McuMod.id("arms_lift"), b -> b.syncWith(State.CODEC, AttachmentSyncPredicate.all()));
	/** They were up there when they left the game: the way down is on the arms. */
	private static final AttachmentType<Boolean> LEFT = AttachmentRegistry.create(McuMod.id("arms_lift_left"), b -> b.persistent(Codec.BOOL));

	private ArmsLift() {
	}

	static void register() {
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> {
			if (connection.player.removeAttached(LEFT) != null) FallGuard.untilLanding(connection.player);
		});
	}

	public static boolean isLifted(Player player) {
		return player.hasAttached(STATE);
	}

	/** Something else moves them, or lies them down. Both sides. */
	public static boolean isElsewhere(Player player) {
		return player.getAbilities().flying || player.isPassenger() || player.isSleeping() || player.isFallFlying();
	}

	/** What the claws find around, with where they want to go; both sides. */
	public static Support around(Player player, int highest, double wx, double wz) {
		return LiftRules.around(player.getX(), player.getY(), player.getZ(), player.getScale(), highest, wx, wz, true, (x0, y0, z0, x1, y1, z1) ->
				OctopusArms.surface(player, new net.minecraft.world.phys.Vec3(x0, y0, z0), new net.minecraft.world.phys.Vec3(x1, y1, z1)));
	}

	static void tick(Rig rig, long now) {
		ServerPlayer player = rig.player;
		State state = player.getAttached(STATE);
		if (state == null) return;
		int highest = Octopus.highest(player);
		if (isElsewhere(player)) {
			end(rig);
			return;
		}
		Support around = around(player, highest, 0, 0);
		double y = player.getY();
		if (!rig.check.tick(player.getX(), y, player.getZ(), around, highest)) {
			end(rig); // whatever holds them up there, it is not the arms
			return;
		}
		player.connection.resetFlyingTicks();
		player.resetFallDistance();
		if (state.lands() && (player.onGround() || player.isInWater() && !around.stands())) {
			end(rig);
			return;
		}
		if (state.highest() != highest) player.setAttached(STATE, new State(state.lands(), highest));
		if (around.climbs(y, highest)) stand(rig, ArmMode.HOLD, 0);
		else if (around.stands()) stand(rig, ArmMode.CARRY, (int) Math.ceil(Math.clamp(y - Math.min(around.top(), around.mean()), 1, OctopusArms.HIGHEST)));
		else stand(rig, ArmMode.REST, 0);
		OctopusPowers.drain(rig, ArmsCost.carried(around.stands() ? y - around.top() : 0));
	}

	/** Told only when it changes. */
	private static void stand(Rig rig, ArmMode stance, int height) {
		if (rig.stance == stance && rig.stands == height) return;
		rig.stance = stance;
		rig.stands = height;
		switch (stance) {
			case CARRY -> OctopusArms.carry(rig.player, height);
			case HOLD -> OctopusArms.hold(rig.player, LiftRules.WALL);
			default -> OctopusArms.stance(rig.player, stance);
		}
	}

	private static void begin(Rig rig) {
		ServerPlayer player = rig.player;
		rig.tasks.carry(true);
		rig.check.forget();
		player.setAttached(STATE, new State(false, Octopus.highest(player)));
		player.setAttached(LEFT, true);
		OctopusPowers.sound(player, SoundEvents.PISTON_EXTEND, 0.8f, 0.7f);
	}

	/** Put down gently, or not after all. */
	static void land(ServerPlayer player, boolean on) {
		State state = player.getAttached(STATE);
		if (state != null) player.setAttached(STATE, new State(on, state.highest()));
	}

	/** Whatever ends it. In the air, they fall. */
	static void end(Rig rig) {
		ServerPlayer player = rig.player;
		player.removeAttached(STATE);
		player.removeAttached(LEFT);
		rig.tasks.carry(false);
		stand(rig, ArmMode.REST, 0);
		OctopusPowers.sound(player, SoundEvents.PISTON_CONTRACT, 0.8f, 0.7f);
	}

	static final class Lift extends Octopus.Power {
		Lift() {
			super(Octopus.LIFT, 8);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Rig rig = OctopusPowers.of(player);
			if (rig == null || isElsewhere(player)) return false;
			State state = player.getAttached(STATE);
			if (state != null) {
				rig.stows = false;
				land(player, !state.lands());
				return true;
			}
			if (!player.onGround() && !around(player, Octopus.highest(player), 0, 0).isAny()) {
				Octopus.say(player, "no_hold");
				return false;
			}
			if (!rig.isOut(id(), ctx)) return false;
			begin(rig);
			return true;
		}
	}
}
