package com.mcumod.phases.stark.line;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Outcome;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Reply;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Between a production line and its screen. What the machine is doing is seen on the machine itself, on both sides. */
public final class LinePayloads {

	public enum Act {
		/** Only to see what a suit takes, and what the chests have of it now. */
		LOOK, MAKE, STOP;

		private static final Act[] ALL = values();
	}

	/** Characters of the id of a suit, at most, and suits. */
	private static final int ID = 32, SUITS = 64;
	/** Wishes of a player in one tick, ticks between two that only look, and how far the screen can be used from. */
	private static final int MOST = 3, LOOKS = 4, REACH = 10;

	/**
	 * S2C.
	 *
	 * @param suits  all it makes
	 * @param suit   the one this is about
	 * @param rows   what it takes; what is still to be taken for it while it is made
	 * @param closed whoever looks does not know how to make it
	 * @param chest  there is one against the machine
	 * @param open   the player has just clicked on it: there is something to show now
	 * @param answer why what was asked is not done
	 */
	public record View(BlockPos line, List<String> suits, String suit, List<LineNeeds.Row> rows, boolean closed, boolean chest, boolean open, Optional<Component> answer) implements CustomPacketPayload {
		public static final Type<View> TYPE = new Type<>(McuMod.id("production_line"));
		public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, View::line, ByteBufCodecs.stringUtf8(ID).apply(ByteBufCodecs.list(SUITS)), View::suits,
				ByteBufCodecs.stringUtf8(ID), View::suit, LineNeeds.Row.CODEC.apply(ByteBufCodecs.list(64)), View::rows, ByteBufCodecs.BOOL, View::closed, ByteBufCodecs.BOOL, View::chest, ByteBufCodecs.BOOL, View::open,
				ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC), View::answer, View::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S. */
	public record Wish(BlockPos line, int act, String suit) implements CustomPacketPayload {
		public static final Type<Wish> TYPE = new Type<>(McuMod.id("production_line_wish"));
		public static final StreamCodec<ByteBuf, Wish> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Wish::line, ByteBufCodecs.VAR_INT, Wish::act, ByteBufCodecs.stringUtf8(ID), Wish::suit, Wish::new);

		public Wish(BlockPos line, Act act, String suit) {
			this(line, act.ordinal(), suit);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Counting what is in the chests takes a moment: nobody has it done all the time. */
	private static final class Patience {
		int tick, wishes, looked = Integer.MIN_VALUE / 2;
	}

	private static final Map<ServerPlayer, Patience> PATIENCE = new WeakHashMap<>();

	private LinePayloads() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			PATIENCE.clear();
			LineRecipes.KNOWN.clear();
		});
		PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Wish.TYPE, Wish.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Wish.TYPE, (wish, context) -> heard(context.player(), wish));
	}

	static void open(ServerPlayer player, ProductionLineBlockEntity line) {
		show(player, line, line.suit(), true, null);
	}

	/** Whatever the screen says is only a wish: the server looks at everything again. */
	public static void heard(ServerPlayer player, Wish wish) {
		if (wish.act < 0 || wish.act >= Act.ALL.length || !player.isAlive() || player.isSpectator()) return;
		if (!(ProductionLineBlock.of(player.level(), wish.line) instanceof ProductionLineBlockEntity line) || line.middle().distanceToSqr(player.position()) > REACH * REACH || !line.mayUse(player)) return;
		Act act = Act.ALL[wish.act];
		if (!isPatient(player, act)) return;
		Reply reply = switch (act) {
			case LOOK -> null;
			case MAKE -> line.order(player, wish.suit);
			case STOP -> line.stop(player);
		};
		show(player, line, wish.suit, false, reply == null ? null : reply.outcome() == Outcome.LACKS ? Component.translatable("message.mcu.line.lacks", reply.words()) : reply.words());
	}

	private static void show(ServerPlayer player, ProductionLineBlockEntity line, String id, boolean open, Component answer) {
		List<SuitDefinition> suits = LineRecipes.suits(player.level());
		SuitDefinition suit = suits.stream().filter(one -> one.id().equals(id)).findFirst().orElse(suits.isEmpty() ? null : suits.getFirst());
		LineNeeds needs = suit == null ? new LineNeeds(List.of(), true) : line.needs(player.level(), suit, player);
		ServerPlayNetworking.send(player, new View(line.getBlockPos(), suits.stream().map(SuitDefinition::id).limit(SUITS).toList(), suit == null ? "" : suit.id(), needs.rows(), needs.closed(),
				LineStock.of(player.level(), line).hasChest(), open, Optional.ofNullable(answer)));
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
