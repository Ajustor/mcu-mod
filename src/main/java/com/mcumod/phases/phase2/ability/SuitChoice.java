package com.mcumod.phases.phase2.ability;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.ward.Gifts;
import com.mcumod.phases.stark.ward.Lent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

/**
 * Which suit the key calls when it is only tapped.
 *
 * @param suit    its id, empty for whichever comes first
 * @param orFirst whether another one may come when that one cannot
 */
public record SuitChoice(String suit, boolean orFirst) {

	public static final SuitChoice NONE = new SuitChoice("", false);
	public static final Codec<SuitChoice> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.optionalFieldOf("suit", "").forGetter(SuitChoice::suit),
			Codec.BOOL.optionalFieldOf("or_first", false).forGetter(SuitChoice::orFirst)).apply(i, SuitChoice::new));

	/** What the wheel may ask for. */
	public enum Act {
		/** What there is to choose from. */
		LOOK, CALL,
		/** That one from now on, or none if it was. */
		FAVOURITE, OR_FIRST,
		/** That one, to whoever they look at. */
		GIVE;

		private static final Act[] ALL = values();
	}

	/** C2S. */
	public record Wish(int act, String suit) implements CustomPacketPayload {
		public static final Type<Wish> TYPE = new Type<>(McuMod.id("suit_wheel_wish"));
		public static final StreamCodec<ByteBuf, Wish> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Wish::act, ByteBufCodecs.stringUtf8(32), Wish::suit, Wish::new);

		public Wish(Act act, String suit) {
			this(act.ordinal(), suit);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * One suit of the wheel.
	 *
	 * @param charge out of a hundred, below 0 if that is not known
	 * @param comes  whether it would
	 * @param why    it would not, empty if it does
	 */
	public record Entry(String suit, int charge, boolean comes, Component why) {
		static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Entry::suit, ByteBufCodecs.VAR_INT, Entry::charge,
				ByteBufCodecs.BOOL, Entry::comes, ComponentSerialization.STREAM_CODEC, Entry::why, Entry::new);
	}

	/** S2C. */
	public record View(List<Entry> suits, String favourite, boolean orFirst) implements CustomPacketPayload {
		public static final Type<View> TYPE = new Type<>(McuMod.id("suit_wheel"));
		public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(Entry.CODEC.apply(ByteBufCodecs.list(64)), View::suits,
				ByteBufCodecs.STRING_UTF8, View::favourite, ByteBufCodecs.BOOL, View::orFirst, View::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Wish.TYPE, Wish.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Wish.TYPE, (wish, context) -> heard(context.player(), wish));
	}

	public static SuitChoice of(ServerPlayer player) {
		return player.getAttachedOrElse(McuAttachments.SUIT_CHOICE, NONE);
	}

	/** Null when none was chosen. */
	SuitDefinition definition() {
		return suit.isEmpty() ? null : Suits.byId(suit);
	}

	private static void heard(ServerPlayer player, Wish wish) {
		if (wish.act < 0 || wish.act >= Act.ALL.length || !player.isAlive() || player.isSpectator() || Astral.is(player) || Benatar.carries(player) || HeroPowers.rank(player, SuitCall.ID.path()) == 0) return;
		SuitChoice now = of(player);
		switch (Act.ALL[wish.act]) {
			case LOOK -> {
			}
			case CALL -> {
				SuitDefinition suit = Suits.byId(wish.suit);
				if (suit != null && answersCalls(suit) && Suits.worn(player) == null && !Lent.wears(player)) SuitCall.fromWheel(player, suit);
				return;
			}
			case FAVOURITE -> {
				SuitDefinition suit = Suits.byId(wish.suit);
				if (suit == null || !answersCalls(suit)) return;
				player.setAttached(McuAttachments.SUIT_CHOICE, new SuitChoice(now.suit.equals(suit.id()) ? "" : suit.id(), now.orFirst));
			}
			case GIVE -> {
				SuitDefinition suit = Suits.byId(wish.suit);
				if (suit != null && answersCalls(suit)) Gifts.offer(player, suit);
				return;
			}
			case OR_FIRST -> player.setAttached(McuAttachments.SUIT_CHOICE, new SuitChoice(now.suit, !now.orFirst));
		}
		ServerPlayNetworking.send(player, view(player));
	}

	/** Neither those that only a machine or one's own hands put on, nor the one that closes over another. */
	private static boolean answersCalls(SuitDefinition suit) {
		return suit.isPowered() && !suit.isStationOnly() && !suit.isByHand() && suit != Phase2Suits.HULKBUSTER;
	}

	private static View view(ServerPlayer player) {
		SuitChoice choice = of(player);
		Set<SuitDefinition> all = new LinkedHashSet<>();
		for (Item item : BuiltInRegistries.ITEM) if (item instanceof MarkSuitPieceItem piece && answersCalls(piece.suit())) all.add(piece.suit());
		List<SuitReport.Entry> known = SuitReport.all(player);
		List<Entry> found = new ArrayList<>();
		for (SuitDefinition suit : all) {
			Stations.Reply reply = SuitCall.answers(player, suit);
			boolean absent = reply.answer() == Stations.Answer.NONE;
			if (absent && !suit.id().equals(choice.suit)) continue; // the one that was chosen is always there, to be given up
			int charge = known.stream().filter(entry -> entry.suit().equals(suit.id())).mapToInt(SuitReport.Entry::charge).max().orElse(SuitReport.Entry.NO_BATTERY);
			found.add(new Entry(suit.id(), charge, reply.comes(), absent ? absent(suit) : reply.comes() ? Component.empty() : reply.message()));
		}
		return new View(List.copyOf(found), choice.suit, choice.orFirst);
	}

	static Component absent(SuitDefinition suit) {
		return Component.translatable("message.mcu.suit_choice.absent", Suits.name(suit.id()));
	}
}
