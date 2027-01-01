package com.mcumod.phases.wakanda.dome;

import com.mcumod.McuMod;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Between a generator and its screen. */
public final class BaseDomePayloads {

	/** From how far beyond one's reach a generator still listens to its screen. */
	private static final double REACH = 4;

	/** What one may ask of a generator. */
	public enum Act {
		/** On when the value is not 0. */
		SWITCH, RADIUS,
		/** The reactor comes out; the amplifier when the value is 1. */
		EJECT, INVITE, DISMISS,
		/** Whether it obeys signals: when the value is not 0. */
		REDSTONE;

		private static final Act[] ALL = values();
	}

	/**
	 * S2C: what the screen shows. What is left in the reactor is not in it: the dome itself is known to every client.
	 *
	 * @param manage   whether this player may change the list
	 * @param redstone whether it obeys signals
	 * @param notice   why what was asked was not done
	 */
	public record View(BlockPos pos, String owner, boolean manage, int radius, boolean on, boolean redstone, ItemStack reactor, ItemStack amplifier, List<Friend> friends, Optional<Component> notice) implements CustomPacketPayload {
		public static final Type<View> TYPE = new Type<>(McuMod.id("base_dome"));
		public static final StreamCodec<ByteBuf, Friend> FRIEND = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Friend::id, ByteBufCodecs.STRING_UTF8, Friend::name, Friend::new);
		public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, View::pos, ByteBufCodecs.STRING_UTF8, View::owner,
				ByteBufCodecs.BOOL, View::manage, ByteBufCodecs.VAR_INT, View::radius, ByteBufCodecs.BOOL, View::on, ByteBufCodecs.BOOL, View::redstone, ItemStack.OPTIONAL_STREAM_CODEC, View::reactor, ItemStack.OPTIONAL_STREAM_CODEC, View::amplifier,
				FRIEND.apply(ByteBufCodecs.list(64)), View::friends, ComponentSerialization.OPTIONAL_STREAM_CODEC, View::notice, View::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S. */
	public record Wish(BlockPos pos, int act, int value, String name) implements CustomPacketPayload {
		public static final Type<Wish> TYPE = new Type<>(McuMod.id("base_dome_wish"));
		public static final StreamCodec<ByteBuf, Wish> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Wish::pos, ByteBufCodecs.VAR_INT, Wish::act,
				ByteBufCodecs.VAR_INT, Wish::value, ByteBufCodecs.stringUtf8(32), Wish::name, Wish::new);

		public Wish(BlockPos pos, Act act, int value, String name) {
			this(pos, act.ordinal(), value, name);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private BaseDomePayloads() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Wish.TYPE, Wish.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Wish.TYPE, (wish, context) -> heard(context.player(), wish));
	}

	static void heard(ServerPlayer player, Wish wish) {
		if (wish.act < 0 || wish.act >= Act.ALL.length || !player.isAlive() || !player.isWithinBlockInteractionRange(wish.pos, REACH)) return;
		if (!player.level().isLoaded(wish.pos) || !(player.level().getBlockEntity(wish.pos) instanceof BaseDomeBlockEntity generator)) return;
		if (player.isSpectator()) return;
		generator.asked(player, Act.ALL[wish.act], wish.value, wish.name);
	}
}
