package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.Line;
import com.mcumod.phases.stark.craft.CraftStock;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity.End;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity.Offer;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.talk.BaseOrders.Reply;
import com.mcumod.phases.stark.jarvis.talk.BaseReplyPayload.Ask;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The workshops of a base, by its voice: what is in its chests, and what is to be made of it. */
final class BaseCrafts {

	/** Kinds of things named in one answer, and told apart in one question. */
	private static final int NAMED = 5, LOOKED_AT = 24;
	/** What may be used up, and the seconds it may take, without being asked first. */
	private static final int MANY = 128, LONG = 60;
	private static final int PERIOD = 20;

	/** What an order came to, until somebody is there to be told. */
	private record News(BlockPos base, Line.Said said) {
	}

	private static final Map<WorkshopBlockEntity, News> NEWS = new WeakHashMap<>();

	private BaseCrafts() {
	}

	static void register() {
		WorkshopBlockEntity.ENDED.register((shop, base, how, item, made, lacks) -> NEWS.put(shop, new News(base, switch (how) {
			case DONE -> Line.CRAFT_DONE.with(made, name(item));
			case LACKS -> Line.CRAFT_SHORT.with(name(item), made, amounts(lacks));
			case STUCK -> Line.CRAFT_STUCK.with(name(item), made);
		})));
	}

	static void tick(ServerLevel level) {
		if (NEWS.isEmpty() || level.getGameTime() % PERIOD != 0) return;
		NEWS.keySet().removeIf(WorkshopBlockEntity::isRemoved);
		for (Map.Entry<WorkshopBlockEntity, News> one : Map.copyOf(NEWS).entrySet()) {
			if (one.getKey().getLevel() != level || !level.isLoaded(one.getValue().base) || !(level.getBlockEntity(one.getValue().base) instanceof JarvisServerBlockEntity base)) continue;
			List<ServerPlayer> audience = JarvisBases.audience(base);
			if (audience.isEmpty()) continue;
			NEWS.remove(one.getKey());
			BaseVoice.tell(base, audience, List.of(one.getValue().said));
		}
	}

	// ------------------------------------------------------------------------------------------------ words

	private static Component name(Item item) {
		return Component.translatable(item.getDescriptionId());
	}

	/** "12 × Iron Ingot, 3 × Redstone": the most of it first. */
	private static Component amounts(Map<Item, Long> all) {
		List<Map.Entry<Item, Long>> sorted = all.entrySet().stream().sorted(Comparator.comparingLong((Map.Entry<Item, Long> one) -> -one.getValue()).thenComparing(one -> one.getKey().getDescriptionId())).toList();
		Component named = BaseVoice.list(sorted.stream().limit(NAMED).map(one -> Component.literal(one.getValue() + " × ").append(name(one.getKey()))).toList());
		return sorted.size() > NAMED ? Component.translatable("assistant.mcu.base.several", named, sorted.size() - NAMED) : named;
	}

	private static List<WorkshopBlockEntity> shops(JarvisServerBlockEntity base) {
		return base.devices().stream().filter(device -> device.kind() == DeviceKind.WORKSHOP && device.here())
				.map(device -> base.getLevel().getBlockEntity(device.pos()) instanceof WorkshopBlockEntity shop && shop.belongsTo(base) ? shop : null).filter(Objects::nonNull).toList();
	}

	private static List<Item> items(List<String> ids) {
		return ids.stream().map(Identifier::tryParse).filter(Objects::nonNull).map(BuiltInRegistries.ITEM::getValue).filter(item -> item != Items.AIR).distinct().toList();
	}

	// ------------------------------------------------------------------------------------------------ orders

	static List<Line.Said> stock(JarvisServerBlockEntity base, List<String> ids) {
		CraftStock stock = WorkshopBlockEntity.all(base);
		if (stock.isNone()) return List.of(Line.STOCK_NONE.with());
		Map<Item, Long> counts = stock.count(), asked = new HashMap<>();
		for (Item item : items(ids)) if (counts.getOrDefault(item, 0L) > 0) asked.put(item, counts.get(item));
		return List.of(asked.isEmpty() ? Line.STOCK_NOTHING.with() : Line.STOCK_HAS.with(amounts(asked)));
	}

	static Reply craft(ServerPlayer player, JarvisServerBlockEntity base, BaseRequest request) {
		ServerLevel level = player.level();
		List<WorkshopBlockEntity> shops = shops(base);
		if (shops.isEmpty()) return Reply.of(Line.CRAFT_NONE.with());
		List<Item> named = items(request.names()), items = named.stream().filter(item -> WorkshopBlockEntity.isKnown(level, item)).limit(LOOKED_AT).toList();
		if (named.isEmpty()) return Reply.of(Line.BASE_NOWHERE.with());
		if (items.isEmpty()) return Reply.of(Line.CRAFT_UNKNOWN.with(name(named.getFirst())));
		WorkshopBlockEntity shop = shops.stream().filter(one -> !one.isBusy() && !one.stock(level).isNone()).findFirst().orElse(null);
		if (shop == null) return Reply.of(shops.stream().filter(WorkshopBlockEntity::isBusy).findFirst().map(one -> Line.CRAFT_BUSY.with(name(one.wanted()))).orElseGet(Line.CRAFT_NO_CHEST::with));

		int count = Math.clamp(request.level(), 1, WorkshopBlockEntity.MOST);
		Map<Item, Offer> offers = new java.util.LinkedHashMap<>();
		for (Item item : items) offers.put(item, shop.offer(level, player, base.getBlockPos(), item, count));
		List<Item> possible = items.stream().filter(item -> offers.get(item).isPossible()).toList(), left = possible.isEmpty() ? items : possible;
		if (left.size() > 1) {
			List<Item> some = left.subList(0, Math.min(NAMED, left.size()));
			return new Reply(List.of(Line.BASE_WHICH.with(BaseVoice.list(some.stream().map(BaseCrafts::name).toList()))), Ask.WHICH, some.stream().map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).toList());
		}
		Item item = left.getFirst();
		Offer offer = offers.get(item);
		if (!offer.isPossible()) {
			List<Line.Said> said = new ArrayList<>(List.of(Line.CRAFT_LACKS.with(count, name(item), amounts(offer.lacks()))));
			if (offer.most() > 0) said.add(Line.CRAFT_SOME.with(offer.most()));
			return Reply.of(said);
		}
		long used = offer.plan().taken().values().stream().mapToLong(Long::longValue).sum();
		if (!request.all() && (used > MANY || offer.seconds() > LONG)) return new Reply(List.of(Line.CRAFT_CONFIRM.with(count, name(item), amounts(offer.plan().taken()), offer.seconds())), Ask.CONFIRM, List.of());
		shop.begin(player, base.getBlockPos(), item, count, offer);
		return Reply.of(Line.CRAFT_STARTS.with(count, name(item), offer.seconds()));
	}

	/** With the production lines of suits: one asks how far "the production" is. */
	static List<Line.Said> making(JarvisServerBlockEntity base) {
		List<WorkshopBlockEntity> shops = shops(base);
		return with(shops.stream().filter(WorkshopBlockEntity::isBusy).limit(3).map(shop -> switch (shop.held()) {
			case NOTHING -> Line.CRAFT_GOES.with(name(shop.wanted()), shop.made(), shop.total());
			case CURRENT -> Line.CRAFT_HELD.with(name(shop.wanted()));
			case FULL -> Line.CRAFT_FULL.with(name(shop.wanted()));
			case FUEL -> Line.CRAFT_COLD.with(name(shop.wanted()));
		}).toList(), BaseLines.making(base), shops.isEmpty());
	}

	static List<Line.Said> stop(ServerPlayer player, JarvisServerBlockEntity base) {
		List<WorkshopBlockEntity> shops = shops(base);
		List<Line.Said> said = new ArrayList<>();
		for (WorkshopBlockEntity shop : shops) if (shop.isBusy()) {
			said.add(Line.CRAFT_STOPPED.with(name(shop.wanted()), shop.made()));
			shop.stop();
		}
		return with(said, BaseLines.stop(player, base), shops.isEmpty());
	}

	private static List<Line.Said> with(List<Line.Said> crafts, List<Line.Said> lines, boolean noShop) {
		boolean none = lines.getFirst().line() == Line.LINE_NONE, idle = lines.getFirst().line() == Line.LINE_IDLE;
		if (crafts.isEmpty()) return none && !noShop ? List.of(Line.CRAFT_IDLE.with()) : lines;
		List<Line.Said> all = new ArrayList<>(crafts);
		if (!none && !idle) all.addAll(lines);
		return all;
	}
}
