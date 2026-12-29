package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.JarvisPayloads;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Right;
import com.mcumod.phases.stark.jarvis.ServerState;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Between the routines of a base and the screen of its server. */
public final class RoutinePayloads {

	/** All of them are answered with a {@link View}, by a base that listens to whoever asks. */
	public enum Act {
		/** Only to see them. For whoever may command. */
		LOOK,
		/** With the name of the one it replaces, empty for a new one, and the routine. For whoever manages the base. */
		SAVE,
		/** With its name. For whoever manages the base. */
		REMOVE,
		/** With its name. For whoever may command: what could not be done is said by the speaker. */
		RUN;

		private static final Act[] ALL = values();
	}

	/** Wishes of a player in one tick, at most. */
	private static final int MOST = 4;

	/** S2C: those of that server, as they are now. @param answer what came of what was asked, if it was not only to look */
	public record View(BlockPos server, List<Routine> routines, Optional<Answer> answer) implements CustomPacketPayload {
		public static final Type<View> TYPE = new Type<>(McuMod.id("jarvis_routines"));
		public static final StreamCodec<ByteBuf, View> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, View::server, Routine.STREAM_CODEC.apply(ByteBufCodecs.list(Routines.MOST)), View::routines,
				ByteBufCodecs.optional(Answer.STREAM_CODEC), View::answer, View::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S. @param which the name of the one it is about; routine: only to save one */
	public record Wish(BlockPos server, int act, String which, Optional<Routine> routine) implements CustomPacketPayload {
		public static final Type<Wish> TYPE = new Type<>(McuMod.id("jarvis_routines_wish"));
		public static final StreamCodec<ByteBuf, Wish> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Wish::server, ByteBufCodecs.VAR_INT, Wish::act, ByteBufCodecs.stringUtf8(JarvisPayloads.TEXT), Wish::which,
				ByteBufCodecs.optional(Routine.STREAM_CODEC), Wish::routine, Wish::new);

		public Wish(BlockPos server, Act act, String which, Routine routine) {
			this(server, act.ordinal(), which.length() > JarvisPayloads.TEXT ? which.substring(0, JarvisPayloads.TEXT) : which, Optional.ofNullable(routine));
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private static final class Patience {
		int tick, wishes;
	}

	private static final Map<ServerPlayer, Patience> PATIENCE = new WeakHashMap<>();

	private RoutinePayloads() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Wish.TYPE, Wish.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Wish.TYPE, (wish, context) -> heard(context.player(), wish));
	}

	/** Whatever the screen says is only a wish: right, distance and current are looked at here. */
	public static void heard(ServerPlayer player, Wish wish) {
		if (wish.act < 0 || wish.act >= Act.ALL.length || !isPatient(player)) return;
		if (!player.level().isLoaded(wish.server) || !(player.level().getBlockEntity(wish.server) instanceof JarvisServerBlockEntity base) || base.refuses(player, Right.COMMAND) != null) return;
		Answer answer = switch (Act.ALL[wish.act]) {
			case LOOK -> null;
			case SAVE -> wish.routine.isEmpty() ? Answer.GONE : save(player, base, wish.which, wish.routine.get());
			case REMOVE -> remove(player, base, wish.which);
			case RUN -> BaseOrders.run(player, base, wish.which);
		};
		ServerPlayNetworking.send(player, new View(wish.server, base.routines().all(), Optional.ofNullable(answer)));
	}

	public static Answer save(ServerPlayer player, JarvisServerBlockEntity base, String which, Routine routine) {
		Answer refused = manages(player, base);
		return refused != null ? refused : base.routines().save(which, routine, name -> base.named(name) != null);
	}

	public static Answer remove(ServerPlayer player, JarvisServerBlockEntity base, String which) {
		Answer refused = manages(player, base);
		return refused != null ? refused : base.routines().remove(which);
	}

	/** Like names and settings: only for whoever manages the base, and without current too. */
	private static Answer manages(ServerPlayer player, JarvisServerBlockEntity base) {
		return base.state() == ServerState.SECOND ? Answer.SECOND : base.refuses(player, Right.MANAGE);
	}

	private static boolean isPatient(ServerPlayer player) {
		Patience patience = PATIENCE.computeIfAbsent(player, key -> new Patience());
		int now = player.level().getServer().getTickCount();
		if (now != patience.tick) {
			patience.tick = now;
			patience.wishes = 0;
		}
		return ++patience.wishes <= MOST;
	}
}
