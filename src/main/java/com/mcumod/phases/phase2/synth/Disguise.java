package com.mcumod.phases.phase2.synth;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.SyntheticBody;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringUtil;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Vision takes the looks and the name of any player of the game, there or not. Everybody is fooled:
 * the body, the chat and the player list. Commands still take the real name, but for what is asked of an assistant, and the log says who hides behind which.
 */
public final class Disguise extends PlayerAbility {

	public static final AbilityId ID = AbilityId.mcu("disguise");
	public static final int MAX_NAME = 16;
	/** As many names as are kept. */
	public static final int KEPT = 4;
	/** Ticks between two questions of the same player: each may be one to Mojang's servers. */
	private static final int REST = 30;
	private static final Map<UUID, Integer> ASKED = new HashMap<>();

	/** S2C: ask them whose looks they want. */
	public record Open() implements CustomPacketPayload {
		public static final Type<Open> TYPE = new Type<>(McuMod.id("open_disguise"));
		static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.unit(new Open());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S: whose looks, or nobody's. */
	public record Wish(String name) implements CustomPacketPayload {
		public static final Type<Wish> TYPE = new Type<>(McuMod.id("disguise"));
		static final StreamCodec<ByteBuf, Wish> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(MAX_NAME), Wish::name, Wish::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** S2C: the faces of the player list, also for those too far away to be seen. */
	public record Faces(Map<UUID, ResolvableProfile> worn) implements CustomPacketPayload {
		public static final Type<Faces> TYPE = new Type<>(McuMod.id("disguised_faces"));
		static final StreamCodec<ByteBuf, Faces> CODEC = ByteBufCodecs.<ByteBuf, UUID, ResolvableProfile, Map<UUID, ResolvableProfile>>map(
				HashMap::new, UUIDUtil.STREAM_CODEC, ResolvableProfile.STREAM_CODEC).map(Faces::new, Faces::worn);

		static Faces now(MinecraftServer server) {
			Map<UUID, ResolvableProfile> out = new HashMap<>();
			for (ServerPlayer one : server.getPlayerList().getPlayers()) if (of(one) != null) out.put(one.getUUID(), of(one));
			return new Faces(out);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private Disguise() {
		super(ID, null, AbilityCost.free(10));
	}

	static Disguise create() {
		return new Disguise();
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Open.TYPE, Open.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Faces.TYPE, Faces.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Wish.TYPE, Wish.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Wish.TYPE, (wish, context) -> asked(context.player(), wish.name().strip()));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (of(handler.player) != null) announce(handler.player);
			else sender.sendPacket(Faces.now(server));
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((before, after, alive) -> {
			if (before.hasAttached(McuAttachments.DISGUISE)) announce(after);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ASKED.clear());
	}

	/** Whose looks they have, or null. Known by both sides. */
	public static ResolvableProfile of(Player player) {
		return SyntheticBody.of(player) == SyntheticBody.VISION ? player.getAttached(McuAttachments.DISGUISE) : null;
	}

	/** The name everybody reads, or null. */
	public static Component name(Player player) {
		ResolvableProfile worn = of(player);
		return worn == null ? null : Component.literal(worn.partialProfile().name());
	}

	@Override
	protected boolean canUse(Player player) {
		return SyntheticBody.of(player) == SyntheticBody.VISION;
	}

	@Override
	protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
		ServerPlayNetworking.send(player, new Open());
		return true;
	}

	private static boolean able(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator() && SyntheticBody.of(player) == SyntheticBody.VISION;
	}

	private static void asked(ServerPlayer player, String name) {
		if (!able(player)) return;
		if (name.isEmpty()) {
			if (player.hasAttached(McuAttachments.DISGUISE)) {
				drop(player);
				shimmer(player);
				tell(player, Component.translatable("message.mcu.disguise_off"));
			}
			return;
		}
		if (!isName(name)) {
			tell(player, Component.translatable("message.mcu.disguise_bad_name").withStyle(ChatFormatting.RED));
			return;
		}
		MinecraftServer server = player.level().getServer();
		int now = server.getTickCount();
		Integer last = ASKED.put(player.getUUID(), now);
		if (last != null && now - last < REST) {
			ASKED.put(player.getUUID(), last);
			tell(player, Component.translatable("message.mcu.disguise_wait"));
			return;
		}
		ServerPlayer there = server.getPlayerList().getPlayerByName(name);
		if (there != null) {
			wear(player, there.getGameProfile());
			return;
		}
		tell(player, Component.translatable("message.mcu.disguise_searching", name));
		UUID who = player.getUUID();
		CompletableFuture.supplyAsync(() -> search(server, name), Util.nonCriticalIoPool()).thenAcceptAsync(found -> {
			ServerPlayer asker = server.getPlayerList().getPlayer(who);
			if (asker == null || !able(asker)) return; // gone, or somebody else since
			if (found.isPresent()) wear(asker, found.get());
			else tell(asker, Component.translatable("message.mcu.disguise_unknown", name).withStyle(ChatFormatting.RED));
		}, server);
	}

	/** Those of the game, not of any server: the same on one that does not check accounts. */
	public static boolean isName(String name) {
		return !name.isEmpty() && StringUtil.isValidPlayerName(name) && name.chars().allMatch(c -> c == '_' || c < 128 && Character.isLetterOrDigit(c));
	}

	/** Slow: away from the game's own thread. */
	private static Optional<GameProfile> search(MinecraftServer server, String name) {
		try {
			return server.services().profileRepository().findProfileByName(name).flatMap(found -> server.services().profileResolver().fetchById(found.id()));
		} catch (RuntimeException e) {
			McuMod.LOGGER.warn("No answer about the player {}", name, e);
			return Optional.empty();
		}
	}

	public static void wear(ServerPlayer player, GameProfile looks) {
		player.setAttached(McuAttachments.DISGUISE, ResolvableProfile.createResolved(looks));
		player.setAttached(McuAttachments.DISGUISE_NAMES, SynthRules.remembered(names(player), looks.name(), KEPT));
		announce(player);
		shimmer(player);
		tell(player, Component.translatable("message.mcu.disguise_on", looks.name()));
	}

	/** Those they took the looks of, the last one first. */
	public static List<String> names(Player player) {
		return player.getAttachedOrElse(McuAttachments.DISGUISE_NAMES, List.of());
	}

	/** Back in a body that was left with that face. */
	static void resume(ServerPlayer player, ResolvableProfile face) {
		player.setAttached(McuAttachments.DISGUISE, face);
		announce(player);
	}

	/** Their own looks again, whatever body they are in. */
	static void drop(ServerPlayer player) {
		if (player.removeAttached(McuAttachments.DISGUISE) != null) announce(player);
	}

	/** To every player list, and to the log: the chat it writes only has the name that is worn. */
	private static void announce(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		Component name = name(player);
		McuMod.LOGGER.info("{} is now seen as {}", player.getGameProfile().name(), name == null ? "themselves" : name.getString());
		server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, player));
		Faces faces = Faces.now(server);
		for (ServerPlayer one : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(one, faces);
	}

	private static void shimmer(ServerPlayer player) {
		player.level().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 24, 0.35, 0.7, 0.35, 0.02);
		player.level().playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8f, 1.3f);
	}

	private static void tell(ServerPlayer player, Component what) {
		player.sendOverlayMessage(what);
	}
}
