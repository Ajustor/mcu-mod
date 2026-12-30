package com.mcumod.phases.stark.jarvis;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.jarvis.talk.Departures;
import com.mcumod.phases.wakanda.dome.BaseDomePayloads;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Between a server and its screen. */
public final class JarvisPayloads {

	/** What one may ask of a server from its screen. All of them are answered with a {@link View}. */
	public enum Act {
		/** Only to see it as it is now. */
		LOOK,
		/** Of a relay: see {@link RelayCommand}; LEVEL with the value. */
		ON, OFF, TOGGLE, LEVEL,
		/** Of a relay or a sensor, with the text. */
		NAME,
		/** Of a relay, with the ordinal of a {@link RelayMode}, then with ticks. */
		MODE, PULSE,
		/** With the id of the assistant, then with the name of a player. */
		ASSISTANT, INVITE, DISMISS,
		/** Of a pod station: the next routine for when its pod leaves, then for when it is back; the one before with a value below 0. */
		LEAVES, RETURNS;

		private static final Act[] ALL = values();
	}

	/** Characters of a wish, at most: a name may come with more than is kept of it. */
	public static final int TEXT = 64;
	/** Wishes of a player in one tick, and ticks between two that only look. */
	private static final int MOST = 4, LOOKS = 5;

	/** @param relay how a relay is set and what it gives, for one that is there; departures: the routines of a pod station */
	public record Entry(Device device, Optional<RelaySignal> relay, Reading reading, Optional<Departures.Chosen> departures) {
		static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(Device.STREAM_CODEC, Entry::device, ByteBufCodecs.optional(RelaySignal.STREAM_CODEC), Entry::relay,
				Reading.STREAM_CODEC, Entry::reading, ByteBufCodecs.optional(Departures.Chosen.STREAM_CODEC), Entry::departures, Entry::new);

		public Entry(Device device, Optional<RelaySignal> relay, Reading reading) {
			this(device, relay, reading, Optional.empty());
		}
	}

	/**
	 * S2C: a server and everything on its network, as they are at that moment.
	 *
	 * @param right   of whoever sees it
	 * @param reserve ticks it could last without current
	 * @param older   the server that has this network instead of this one
	 * @param left    relays and sensors there was no room for
	 * @param open    the player has just clicked on the server: there is something to show now
	 * @param answer  what came of what was asked, if anything was
	 */
	public record View(BlockPos server, String owner, Right right, ServerState state, int reserve, Optional<BlockPos> older, String assistant, int left, List<Friend> friends, List<Entry> devices,
			boolean open, Optional<Answer> answer) implements CustomPacketPayload {
		public static final Type<View> TYPE = new Type<>(McuMod.id("jarvis_server"));
		public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, View::server, ByteBufCodecs.STRING_UTF8, View::owner, Right.STREAM_CODEC, View::right,
				ServerState.STREAM_CODEC, View::state, ByteBufCodecs.VAR_INT, View::reserve, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), View::older, ByteBufCodecs.stringUtf8(16), View::assistant,
				ByteBufCodecs.VAR_INT, View::left, BaseDomePayloads.View.FRIEND.apply(ByteBufCodecs.list(64)), View::friends, Entry.CODEC.apply(ByteBufCodecs.list(4 * JarvisRules.DEVICES)), View::devices,
				ByteBufCodecs.BOOL, View::open, ByteBufCodecs.optional(Answer.STREAM_CODEC), View::answer, View::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S. @param device the one it is about, or the server itself */
	public record Wish(BlockPos server, int act, BlockPos device, int value, String text) implements CustomPacketPayload {
		public static final Type<Wish> TYPE = new Type<>(McuMod.id("jarvis_server_wish"));
		public static final StreamCodec<ByteBuf, Wish> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Wish::server, ByteBufCodecs.VAR_INT, Wish::act, BlockPos.STREAM_CODEC, Wish::device,
				ByteBufCodecs.VAR_INT, Wish::value, ByteBufCodecs.stringUtf8(TEXT), Wish::text, Wish::new);

		public Wish(BlockPos server, Act act, BlockPos device, int value, String text) {
			this(server, act.ordinal(), device, value, text.length() > TEXT ? text.substring(0, TEXT) : text);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Reading a whole base takes a moment: nobody has it done all the time. */
	private static final class Patience {
		int tick, wishes, looked = Integer.MIN_VALUE / 2;
	}

	private static final Map<ServerPlayer, Patience> PATIENCE = new WeakHashMap<>();

	private JarvisPayloads() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Wish.TYPE, Wish.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Wish.TYPE, (wish, context) -> heard(context.player(), wish));
	}

	/** Whatever the screen says is only a wish: the server looks at everything again. */
	public static void heard(ServerPlayer player, Wish wish) {
		if (wish.act < 0 || wish.act >= Act.ALL.length || !player.isAlive() || player.isSpectator()) return;
		if (!player.level().isLoaded(wish.server) || !(player.level().getBlockEntity(wish.server) instanceof JarvisServerBlockEntity server) || !server.isWithinReach(player)) return;
		if (!server.right(player).mayCommand()) return;
		Act act = Act.ALL[wish.act];
		if (!isPatient(player, act)) return;
		Answer answer = switch (act) {
			case LOOK -> null;
			case ON -> server.command(player, wish.device, RelayCommand.ON);
			case OFF -> server.command(player, wish.device, RelayCommand.OFF);
			case TOGGLE -> server.command(player, wish.device, RelayCommand.TOGGLE);
			case LEVEL -> server.command(player, wish.device, RelayCommand.level(wish.value));
			case NAME -> server.rename(player, wish.device, wish.text);
			case MODE -> server.setMode(player, wish.device, RelayMode.of(wish.value));
			case PULSE -> server.setPulse(player, wish.device, wish.value);
			case ASSISTANT -> server.setAssistant(player, wish.text);
			case INVITE -> server.invite(player, wish.text);
			case DISMISS -> server.dismiss(player, wish.text);
			case LEAVES, RETURNS -> server.setRoutine(player, wish.device, act == Act.LEAVES, wish.value >= 0);
		};
		server.show(player, false, answer);
	}

	private static boolean isPatient(ServerPlayer player, Act act) {
		Patience patience = PATIENCE.computeIfAbsent(player, key -> new Patience());
		int now = player.level().getServer().getTickCount();
		if (now != patience.tick) {
			patience.tick = now;
			patience.wishes = 0;
		}
		if (act == Act.LOOK && now - patience.looked < LOOKS || ++patience.wishes > MOST) return false;
		if (act == Act.LOOK) patience.looked = now;
		return true;
	}
}
