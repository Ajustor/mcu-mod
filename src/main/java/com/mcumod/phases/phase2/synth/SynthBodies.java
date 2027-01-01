package com.mcumod.phases.phase2.synth;

import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.McuMod;
import com.mcumod.core.Leaving;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.SyntheticBody;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Every synthetic body that stands somewhere and belongs to somebody, whether its land is loaded or not: a mind that is in one of them
 * can go into any other. What is known of a body is what it was when last seen.
 */
public final class SynthBodies extends SavedData {

	/** @param health out of a hundred */
	public record Known(UUID id, UUID owner, int kind, String name, GlobalPos place, int health, boolean stoneless) {
		static final Codec<Known> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Known::id), UUIDUtil.CODEC.fieldOf("owner").forGetter(Known::owner),
				Codec.INT.fieldOf("kind").forGetter(Known::kind), Codec.STRING.optionalFieldOf("name", "").forGetter(Known::name),
				GlobalPos.CODEC.fieldOf("place").forGetter(Known::place), Codec.INT.fieldOf("health").forGetter(Known::health),
				Codec.BOOL.optionalFieldOf("stoneless", false).forGetter(Known::stoneless)).apply(i, Known::new));
	}

	/** One line of the list. @param away in blocks, or -1 in another world */
	public record Row(UUID id, int kind, String name, String world, BlockPos pos, int away, int health, boolean stoneless) {
		static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Row::id, ByteBufCodecs.VAR_INT, Row::kind, ByteBufCodecs.STRING_UTF8, Row::name,
				ByteBufCodecs.STRING_UTF8, Row::world, BlockPos.STREAM_CODEC, Row::pos, ByteBufCodecs.INT, Row::away, ByteBufCodecs.VAR_INT, Row::health, ByteBufCodecs.BOOL, Row::stoneless, Row::new);
	}

	/** S2C: the list of their bodies. */
	public record Open(List<Row> rows) implements CustomPacketPayload {
		public static final Type<Open> TYPE = new Type<>(McuMod.id("synth_bodies"));
		static final StreamCodec<ByteBuf, Open> CODEC = Row.CODEC.apply(ByteBufCodecs.list()).map(Open::new, Open::rows);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S: into that one. */
	public record Go(UUID body) implements CustomPacketPayload {
		public static final Type<Go> TYPE = new Type<>(McuMod.id("synth_go"));
		static final StreamCodec<ByteBuf, Go> CODEC = UUIDUtil.STREAM_CODEC.map(Go::new, Go::body);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S: in those colours. */
	public record Dress(int look) implements CustomPacketPayload {
		public static final Type<Dress> TYPE = new Type<>(McuMod.id("synth_dress"));
		static final StreamCodec<ByteBuf, Dress> CODEC = ByteBufCodecs.VAR_INT.map(Dress::new, Dress::look);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The colours Vision can wear. */
	public static final int CLASSIC = 0, IVORY = 1, DUSK = 2, LOOKS = 3;
	/** As many as the list shows; ticks a far land is given to load. */
	private static final int MOST = 64, PATIENCE = 200, SHORT = 25;

	private static final Codec<SynthBodies> CODEC = Known.CODEC.listOf().xmap(SynthBodies::new, s -> List.copyOf(s.known.values()));
	private static final SavedDataType<SynthBodies> TYPE = new SavedDataType<>(McuMod.id("synth_bodies"), () -> new SynthBodies(List.of()), CODEC, null);

	/** A mind on its way. @param flees from a body that was destroyed: if it finds no other it dies */
	private static final class Journey {
		private Known to;
		private final boolean flees;
		/** They left from their own body, by the neural link. */
		private final boolean human;
		private final Set<UUID> tried = new HashSet<>();
		private int waited;

		Journey(Known to, boolean flees, boolean human) {
			this.to = to;
			this.human = human;
			this.flees = flees;
		}
	}

	private static final Map<ServerPlayer, Journey> JOURNEYS = new HashMap<>();

	private final Map<UUID, Known> known = new LinkedHashMap<>();

	private SynthBodies(List<Known> all) {
		all.forEach(one -> known.put(one.id(), one));
	}

	static SynthBodies of(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Open.TYPE, Open.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Go.TYPE, Go.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Dress.TYPE, Dress.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Go.TYPE, (go, context) -> go(context.player(), go.body()));
		ServerPlayNetworking.registerGlobalReceiver(Dress.TYPE, (dress, context) -> dress(context.player(), dress.look()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(JOURNEYS.keySet())) travel(server, player, JOURNEYS.get(player));
			// Their body destroyed and no way out found: also after they left the game and came back. As often as it takes, for nothing hurts whoever has only just come.
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				if (!player.hasAttached(McuAttachments.BODY_DESTROYED) || JOURNEYS.containsKey(player) || !player.isAlive()) continue;
				if (!SyntheticBody.is(player)) player.removeAttached(McuAttachments.BODY_DESTROYED);
				else if (!flee(player)) SynthMind.perish(player);
			}
		});
		Leaving.listen(JOURNEYS::remove);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOURNEYS.clear());
	}

	// ------------------------------------------------------------------------------------------------ what is known

	/** Seen where it stands, as it is. */
	static void saw(ServerLevel level, Synthezoid synth, UUID owner) {
		SynthBodies all = of(level.getServer());
		Known now = new Known(synth.getUUID(), owner, synth.kind(), synth.hasCustomName() ? synth.getCustomName().getString() : "", GlobalPos.of(level.dimension(), synth.blockPosition()),
				Math.round(100 * synth.getHealth() / synth.getMaxHealth()), synth.isStoneless());
		if (now.equals(all.known.put(now.id(), now))) return;
		all.setDirty();
	}

	static void gone(ServerLevel level, UUID body) {
		SynthBodies all = of(level.getServer());
		if (all.known.remove(body) != null) all.setDirty();
	}

	/** The nearest first, those of other worlds last. */
	public static List<Known> known(ServerPlayer player) {
		List<Known> own = new ArrayList<>(of(player.level().getServer()).known.values());
		own.removeIf(one -> !one.owner().equals(player.getUUID()));
		own.sort(Comparator.comparingDouble(one -> away(player, one)));
		return own;
	}

	private static double away(ServerPlayer player, Known one) {
		return one.place().dimension().equals(player.level().dimension()) ? Math.sqrt(one.place().pos().distSqr(player.blockPosition())) : Double.MAX_VALUE;
	}

	/** Shows them their list. */
	static void open(ServerPlayer player) {
		ServerPlayNetworking.send(player, new Open(known(player).stream().limit(MOST).map(one -> {
			double away = away(player, one);
			return new Row(one.id(), one.kind(), one.name(), one.place().dimension().identifier().toString(), one.place().pos(), away == Double.MAX_VALUE ? -1 : (int) Math.round(away), one.health(), one.stoneless());
		}).toList()));
	}

	// ------------------------------------------------------------------------------------------------ going there

	/** On their way, or about to be: there is nothing left of the body of theirs that was destroyed. */
	static boolean isTravelling(ServerPlayer player) {
		return JOURNEYS.containsKey(player) || player.hasAttached(McuAttachments.BODY_DESTROYED);
	}

	/** Asked by a client: from one of their bodies, or from their own with the neural link, into another of theirs. */
	static void go(ServerPlayer player, UUID body) {
		if (!canGo(player) || !player.isAlive() || player.isSpectator() || Astral.is(player) || isTravelling(player)) return;
		Known to = of(player.level().getServer()).known.get(body);
		if (to == null || !to.owner().equals(player.getUUID())) return;
		String why = SynthMind.obstacle(player);
		if (why != null) player.sendOverlayMessage(Component.translatable(why));
		else JOURNEYS.put(player, new Journey(to, false, !SyntheticBody.is(player)));
	}

	/** Known by both sides. */
	public static boolean canGo(Player player) {
		return SyntheticBody.is(player) || NeuralLink.isWorn(player);
	}

	/** Their body is destroyed and nothing waits for them at home. False: nor is there any other body. */
	static boolean flee(ServerPlayer player) {
		List<Known> own = known(player);
		if (own.isEmpty()) return false;
		player.setAttached(McuAttachments.BODY_DESTROYED, true);
		JOURNEYS.put(player, new Journey(own.getFirst(), true, false));
		return true;
	}

	private static void travel(MinecraftServer server, ServerPlayer player, Journey journey) {
		if (!canGo(player) || SyntheticBody.is(player) == journey.human || !player.isAlive() || player.isSpectator()) {
			JOURNEYS.remove(player);
			return;
		}
		ServerLevel there = server.getLevel(journey.to.place().dimension());
		if (there != null && journey.waited % 100 == 0) there.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(journey.to.place().pos()), 2);
		if (there != null && there.getEntity(journey.to.id()) instanceof Synthezoid body && body.isAlive() && body.belongsTo(player)) {
			JOURNEYS.remove(player);
			if (journey.human) SynthMind.enter(player, body);
			else SynthMind.arrive(player, body, journey.flees);
			return;
		}
		// Even for a world that is no more: a deadly blow right after another does nothing.
		if (++journey.waited < (there == null ? SHORT : PATIENCE)) {
			if (journey.waited == 20) player.sendOverlayMessage(Component.translatable("message.mcu.synth_reaching"));
			return;
		}
		// Its land is there and it is not, or that world is no more: what was known of it is no longer true.
		gone(player.level(), journey.to.id());
		journey.tried.add(journey.to.id());
		journey.waited = 0;
		Known next = journey.flees ? known(player).stream().filter(one -> !journey.tried.contains(one.id())).findFirst().orElse(null) : null;
		if (next != null) {
			journey.to = next;
			return;
		}
		JOURNEYS.remove(player);
		if (journey.flees) SynthMind.perish(player);
		else player.sendOverlayMessage(Component.translatable("message.mcu.synth_body_gone"));
	}

	// ------------------------------------------------------------------------------------------------ what Vision wears

	public static int look(net.minecraft.world.entity.LivingEntity player) {
		return Math.clamp(player.getAttachedOrElse(McuAttachments.BODY_LOOK, CLASSIC), CLASSIC, LOOKS - 1);
	}

	static void dress(ServerPlayer player, int look) {
		if (SyntheticBody.of(player) != SyntheticBody.VISION || !player.isAlive() || look < 0 || look >= LOOKS) return;
		if (look == CLASSIC) player.removeAttached(McuAttachments.BODY_LOOK);
		else player.setAttached(McuAttachments.BODY_LOOK, look);
	}
}
