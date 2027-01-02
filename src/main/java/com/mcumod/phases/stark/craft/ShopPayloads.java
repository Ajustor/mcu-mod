package com.mcumod.phases.stark.craft;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Between a workshop and its screen: the same orders as by voice, for whoever would rather point at things. */
public final class ShopPayloads {

	public enum Act {
		/** Only to see what that takes, and how far the work is. */
		LOOK, MAKE, STOP;

		private static final Act[] ALL = values();
	}

	private static final StreamCodec<RegistryFriendlyByteBuf, Item> ITEM = ByteBufCodecs.registry(Registries.ITEM);
	/** Kinds of things one order may name on the screen; ticks between two looks; blocks it can be used from. */
	private static final int ROWS = 64, LOOKS = 4, REACH = 8;

	/** @param lacks that many are missing, rather than used up */
	public record Row(Item item, int count, boolean lacks) {
		static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(ITEM, Row::item, ByteBufCodecs.VAR_INT, Row::count, ByteBufCodecs.BOOL, Row::lacks, Row::new);
	}

	/** What the order that was asked about comes to. @param item air while nothing is chosen; most: how many could be made, when not all */
	public record Order(Item item, int count, List<Row> rows, int most, int seconds) {
		static final StreamCodec<RegistryFriendlyByteBuf, Order> CODEC = StreamCodec.composite(ITEM, Order::item, ByteBufCodecs.VAR_INT, Order::count, Row.CODEC.apply(ByteBufCodecs.list(ROWS)), Order::rows,
				ByteBufCodecs.VAR_INT, Order::most, ByteBufCodecs.VAR_INT, Order::seconds, Order::new);

		public boolean isPossible() {
			return item != Items.AIR && rows.stream().noneMatch(Row::lacks);
		}
	}

	/** What it is at. @param item air for nothing; held: as {@link WorkshopBlockEntity.Held} counts */
	public record Work(Item item, int made, int total, int held, boolean current, boolean chest) {
		static final StreamCodec<RegistryFriendlyByteBuf, Work> CODEC = StreamCodec.composite(ITEM, Work::item, ByteBufCodecs.VAR_INT, Work::made, ByteBufCodecs.VAR_INT, Work::total,
				ByteBufCodecs.VAR_INT, Work::held, ByteBufCodecs.BOOL, Work::current, ByteBufCodecs.BOOL, Work::chest, Work::new);

		public boolean isBusy() {
			return item != Items.AIR;
		}
	}

	/** S2C. @param known all that can be made, only when the screen opens */
	public record View(BlockPos shop, List<Item> known, Order order, Work work, Optional<Component> answer) implements CustomPacketPayload {
		public static final Type<View> TYPE = new Type<>(McuMod.id("workshop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, View::shop, ITEM.apply(ByteBufCodecs.list()), View::known, Order.CODEC, View::order,
				Work.CODEC, View::work, ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC), View::answer, View::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S. */
	public record Wish(BlockPos shop, int act, Item item, int count) implements CustomPacketPayload {
		public static final Type<Wish> TYPE = new Type<>(McuMod.id("workshop_wish"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Wish> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Wish::shop, ByteBufCodecs.VAR_INT, Wish::act, ITEM, Wish::item, ByteBufCodecs.VAR_INT, Wish::count, Wish::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The last tick of each player's wishes: working a chain out takes a moment, nobody has it done all the time. */
	private static final Map<ServerPlayer, Integer> LOOKED = new WeakHashMap<>(), ASKED = new WeakHashMap<>();

	private ShopPayloads() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Wish.TYPE, Wish.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Wish.TYPE, (wish, context) -> heard(context.player(), wish));
	}

	/** The base it is plugged into, or null: it works without one. */
	private static JarvisServerBlockEntity base(ServerLevel here, BlockPos shop) {
		for (JarvisServerBlockEntity base : JarvisBases.servers(here)) if (base.device(shop) != null) return base;
		return null;
	}

	/** As by voice: in a base, those it obeys. */
	private static boolean mayUse(ServerPlayer player, BlockPos shop) {
		JarvisServerBlockEntity base = base(player.level(), shop);
		return player.level().mayInteract(player, shop) && (base == null || base.right(player).mayCommand());
	}

	static void open(ServerPlayer player, WorkshopBlockEntity shop) {
		if (!mayUse(player, shop.getBlockPos())) {
			player.sendOverlayMessage(Component.translatable("message.mcu.workshop.theirs"));
			return;
		}
		List<Item> known = new ArrayList<>(CraftMethods.known(player.level()).ways().keySet());
		show(player, shop, known, new Order(Items.AIR, 1, List.of(), 0, 0), null);
	}

	/** Whatever the screen says is only a wish: the server looks at everything again. */
	public static void heard(ServerPlayer player, Wish wish) {
		ServerLevel here = player.level();
		if (wish.act < 0 || wish.act >= Act.ALL.length || !player.isAlive() || player.isSpectator() || player.distanceToSqr(Vec3.atCenterOf(wish.shop)) > REACH * REACH) return;
		if (!here.isLoaded(wish.shop) || !(here.getBlockEntity(wish.shop) instanceof WorkshopBlockEntity shop) || !mayUse(player, wish.shop)) return;
		Act act = Act.ALL[wish.act];
		int now = here.getServer().getTickCount();
		Map<ServerPlayer, Integer> before = act == Act.LOOK ? LOOKED : ASKED;
		if (now - before.getOrDefault(player, now - LOOKS) < LOOKS) return;
		before.put(player, now);
		if (act == Act.STOP) shop.stop();
		int count = Math.clamp(wish.count, 1, WorkshopBlockEntity.MOST);
		if (wish.item == Items.AIR || !WorkshopBlockEntity.isKnown(here, wish.item)) {
			show(player, shop, List.of(), new Order(Items.AIR, count, List.of(), 0, 0), null);
			return;
		}
		JarvisServerBlockEntity base = base(here, wish.shop);
		BlockPos server = base == null ? BlockPos.ZERO : base.getBlockPos();
		WorkshopBlockEntity.Offer offer = shop.offer(here, player, server, wish.item, count);
		Component answer = null;
		if (act == Act.MAKE) {
			if (shop.isBusy()) answer = Component.translatable("message.mcu.workshop.busy");
			else if (shop.stock(here).isNone()) answer = Component.translatable("message.mcu.workshop.no_chest");
			else if (offer.isPossible()) shop.begin(player, server, wish.item, count, offer);
		}
		List<Row> rows = new ArrayList<>();
		offer.lacks().forEach((item, lacks) -> rows.add(new Row(item, (int) Math.min(Integer.MAX_VALUE, lacks), true)));
		if (offer.isPossible()) offer.plan().taken().forEach((item, taken) -> rows.add(new Row(item, (int) Math.min(Integer.MAX_VALUE, taken), false)));
		show(player, shop, List.of(), new Order(wish.item, count, rows.subList(0, Math.min(ROWS, rows.size())), offer.most(), offer.seconds()), answer);
	}

	private static void show(ServerPlayer player, WorkshopBlockEntity shop, List<Item> known, Order order, Component answer) {
		Work work = new Work(shop.isBusy() ? shop.wanted() : Items.AIR, shop.made(), shop.total(), shop.held().ordinal(), shop.hasCurrent(), !shop.stock(player.level()).isNone());
		ServerPlayNetworking.send(player, new View(shop.getBlockPos(), known, order, work, Optional.ofNullable(answer)));
	}
}
