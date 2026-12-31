package com.mcumod.phases.side;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** What a side does to one of its own who strikes it. A stray blow is forgiven; it passes, or ends with their life. */
final class Reprisals {

	/** Which side holds it, for as long as they are cast out they are no longer on it; and until what game time. */
	private record Held(Side side, long until) {
		static final Codec<Held> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.xmap(Side::of, Side::id).fieldOf("side").forGetter(Held::side), Codec.LONG.fieldOf("until").forGetter(Held::until)).apply(i, Held::new));
		static final StreamCodec<ByteBuf, Held> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8.map(Side::of, Side::id), Held::side, ByteBufCodecs.VAR_LONG, Held::until, Held::new);
	}

	/** Told to everybody, like the side itself: beams go through comrades, and stop at those who no longer are. */
	private static final AttachmentType<Held> HELD = AttachmentRegistry.create(McuMod.id("side_grudge"),
			b -> b.persistent(Held.CODEC).syncWith(Held.STREAM_CODEC, AttachmentSyncPredicate.all()));
	private static final Map<UUID, SideRules.Blows> BLOWS = new HashMap<>();

	private Reprisals() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (!(taken > 0) || PantherTactics.isBleeding() || !(culprit(victim, source) instanceof ServerPlayer player)) return;
			if (BLOWS.computeIfAbsent(player.getUUID(), id -> new SideRules.Blows()).land(player.level().getGameTime())) turn(player, "struck");
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (!(culprit(victim, source) instanceof ServerPlayer player)) return;
			turn(player, "killed");
			Sides.trust(player, -SideRules.LIFE);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!(player.getAttached(HELD) instanceof Held held) || player.level().getGameTime() < held.until()) continue;
				player.removeAttached(HELD);
				if (!Sides.shoots(held.side(), player)) player.sendOverlayMessage(Component.translatable("message.mcu.side.over." + held.side().id()));
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BLOWS.clear());
	}

	/** Who did that to a soldier of their own side, or null. One who follows somebody else's will is nobody's. */
	private static ServerPlayer culprit(LivingEntity victim, DamageSource source) {
		if (!(victim instanceof Trooper one) || one.side() == Side.FREE || !(source.getEntity() instanceof ServerPlayer player)) return null;
		return Sides.side(player) == one.side() && !player.isCreative() && !player.isSpectator() && MindControl.masterOf(one) == null ? player : null;
	}

	private static void turn(ServerPlayer player, String why) {
		Side side = Sides.side(player);
		boolean known = against(player, side);
		player.setAttached(HELD, new Held(side, player.level().getGameTime() + SideRules.LASTS));
		if (!known || why.equals("killed")) player.sendOverlayMessage(Component.translatable("message.mcu.side." + why + "." + side.id()));
	}

	static boolean against(Player player, Side side) {
		return player.getAttached(HELD) instanceof Held held && held.side() == side && player.level().getGameTime() < held.until();
	}

	static void forgive(ServerPlayer player) {
		player.removeAttached(HELD);
		BLOWS.remove(player.getUUID());
	}
}
