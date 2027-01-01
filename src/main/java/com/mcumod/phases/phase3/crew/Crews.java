package com.mcumod.phases.phase3.crew;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.crew.CrewRules.Book;
import com.mcumod.phases.phase3.crew.CrewRules.Member;
import com.mcumod.phases.phase3.crew.CrewRules.Order;
import com.mcumod.phases.phase3.knowhere.Knowhere;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.phase3.vormir.VormirBlocks;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.item.StoryItems;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The crews: who has joined whom, where they are to be, and what their captain tells them. Everybody has their own. */
public final class Crews {

	/** S2C: opens the list, or brings it up to date. {@code orders} and {@code here} go by {@link Member}; -1 for who has not joined. */
	public record View(List<Integer> orders, int here, boolean flies, int goal) implements CustomPacketPayload {
		public static final Type<View> TYPE = new Type<>(McuMod.id("crew"));
		static final StreamCodec<ByteBuf, View> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(4)), View::orders, ByteBufCodecs.VAR_INT, View::here, ByteBufCodecs.BOOL, View::flies,
				ByteBufCodecs.VAR_INT, View::goal, View::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S: an {@link Order} for one of them, or {@link #FLY} for the pilot, with where to. */
	public record Tell(int who, int what, int planet) implements CustomPacketPayload {
		public static final int FLY = 10;
		public static final Type<Tell> TYPE = new Type<>(McuMod.id("crew_tell"));
		static final StreamCodec<ByteBuf, Tell> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Tell::who, ByteBufCodecs.VAR_INT, Tell::what, ByteBufCodecs.VAR_INT, Tell::planet, Tell::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private static final AttachmentType<Book> BOOK = AttachmentRegistry.create(McuMod.id("crew"), b -> b.persistent(Book.CODEC).initializer(() -> Book.NEW).copyOnDeath()
			.syncWith(ByteBufCodecs.fromCodec(Book.CODEC), AttachmentSyncPredicate.targetOnly()));
	private static final List<Planet> TO_SEE = List.of(Planet.VORMIR, Planet.TITAN, Planet.MORAG);
	private static final int PERIOD = 10;
	/** Farther than that from their captain, they catch up in their own way; and how far the post of a guard is kept an eye on. */
	private static final double LOST = 40, KEPT = 96;

	/** Those who are out, by captain. */
	private static final Map<UUID, CrewMate[]> OUT = new HashMap<>();

	private Crews() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Tell.TYPE, Tell.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Tell.TYPE, (tell, context) -> told(context.player(), tell));
		ServerTickEvents.END_SERVER_TICK.register(Crews::tick);
		// For operators: /mcu crew [who], whatever they asked for.
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
			LiteralArgumentBuilder<CommandSourceStack> crew = Commands.literal("crew").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
				for (Member one : Member.values()) enlist(c.getSource().getPlayerOrException(), one);
				return Member.values().length;
			});
			for (Member one : Member.values()) crew.then(Commands.literal(one.id).executes(c -> {
				enlist(c.getSource().getPlayerOrException(), one);
				return 1;
			}));
			dispatcher.register(Commands.literal("mcu").then(crew));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> OUT.clear());
	}

	/** On both sides of the game; on that of a player, only their own. */
	public static Book book(Player captain) {
		return captain.getAttachedOrElse(BOOK, Book.NEW);
	}

	private static void write(ServerPlayer captain, Book book) {
		if (!book.equals(book(captain))) captain.setAttached(BOOK, book);
	}

	// ------------------------------------------------------------------------------------------------ at the tavern

	/** What they want to be brought; nothing for those who want something done. */
	static Map<Item, Integer> wanted(Member one) {
		Map<Item, Integer> wanted = new LinkedHashMap<>();
		if (one == Member.MECHANIC) {
			wanted.put(Phase1Items.TITANIUM_INGOT, 12);
			wanted.put(StarkItems.ADVANCED_CIRCUIT, 3);
			wanted.put(StoryItems.TESSERACT_CELL, 2);
		} else if (one == Member.HEALER) {
			wanted.put(VormirBlocks.SAND.asItem(), 8);
			wanted.put(SpaceBlocks.CRUST.asItem(), 8);
			wanted.put(Items.GLOW_BERRIES, 8);
		}
		return wanted;
	}

	/** Somebody speaks to one of the four at their table. */
	public static void talk(ServerPlayer captain, Member one) {
		Book book = book(captain);
		if (!book.isAsked(one)) {
			write(captain, book.ask(one));
			say(captain, one, "asks");
			return;
		}
		if (book.has(one)) {
			if (book.order(one) == Order.PORT) {
				write(captain, book.order(one, Order.WITH, "", 0));
				say(captain, one, "again");
			} else say(captain, one, "out");
			return;
		}
		Map<Item, Integer> wanted = wanted(one);
		MutableComponent bill = Component.empty();
		boolean ready = book.isReady(one);
		for (Map.Entry<Item, Integer> part : wanted.entrySet()) {
			int has = captain.isCreative() ? part.getValue() : Math.min(part.getValue(), captain.getInventory().countItem(part.getKey()));
			ready &= has >= part.getValue();
			if (!bill.getSiblings().isEmpty()) bill.append(", ");
			bill.append(part.getKey().getName(new ItemStack(part.getKey()))).append(" " + has + "/" + part.getValue());
		}
		if (!ready) {
			if (one == Member.PILOT) bill.append(Component.translatable("message.mcu.crew.worlds", book.seen(), CrewRules.WORLDS));
			else if (one == Member.BRUISER) bill.append(Component.translatable("message.mcu.crew.hunts", book.hunts(), CrewRules.HUNTS));
			captain.sendSystemMessage(Component.translatable("message.mcu.crew.waits", name(one), bill));
			return;
		}
		if (!captain.isCreative()) wanted.forEach((item, count) -> captain.getInventory().clearOrCountMatchingItems(stack -> stack.is(item), false, count, captain.inventoryMenu.getCraftSlots()));
		write(captain, book.join(one));
		say(captain, one, "joins");
		captain.sendSystemMessage(Component.translatable("message.mcu.crew.how"));
		captain.level().playSound(null, captain.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1f);
	}

	private static Component name(Member one) {
		return Component.translatable("entity.mcu.crew." + one.id);
	}

	private static void say(ServerPlayer captain, Member one, String what) {
		captain.sendSystemMessage(Component.translatable("message.mcu.crew.says", name(one), Component.translatable("message.mcu.crew." + one.id + "." + what)));
	}

	/** Of the crew and at hand, whatever they asked for. */
	public static void enlist(ServerPlayer captain, Member one) {
		write(captain, book(captain).ask(one).join(one).order(one, Order.WITH, "", 0));
	}

	/** A bounty was paid. */
	public static void hunted(ServerPlayer captain) {
		write(captain, book(captain).hunt());
	}

	// ------------------------------------------------------------------------------------------------ orders

	/** @return whether there is a crew to speak to */
	public static boolean open(ServerPlayer captain) {
		Book book = book(captain);
		if (book.joined() == 0) return false;
		int here = 0;
		for (Member one : Member.values()) if (mate(captain, one) != null) here |= 1 << one.ordinal();
		Benatar ship = piloted(captain);
		ServerPlayNetworking.send(captain, new View(java.util.Arrays.stream(Member.values()).map(one -> book.has(one) ? book.order(one).ordinal() : -1).toList(), here, ship != null, ship == null ? -1 : ship.course()));
		return true;
	}

	/** The ship they are at the helm of, with their pilot beside them; or null. */
	private static Benatar piloted(ServerPlayer captain) {
		CrewMate pilot = mate(captain, Member.PILOT);
		return pilot != null && captain.getVehicle() instanceof Benatar ship && ship.getControllingPassenger() == captain && ship.hasPassenger(pilot) ? ship : null;
	}

	private static void told(ServerPlayer captain, Tell tell) {
		if (!captain.isAlive() || captain.isSpectator() || tell.who() < 0 || tell.who() >= Member.values().length) return;
		Member one = Member.values()[tell.who()];
		if (!book(captain).has(one)) return;
		if (tell.what() == Tell.FLY) {
			Benatar ship = piloted(captain);
			if (one != Member.PILOT || ship == null || tell.planet() < -1 || tell.planet() >= Planet.values().length) return;
			if (tell.planet() >= 0 && Space.planet(captain.level()) == Planet.values()[tell.planet()]) return;
			ship.steerTo(tell.planet());
			if (tell.planet() >= 0) captain.sendOverlayMessage(Component.translatable("message.mcu.crew.course", Component.translatable("planet.mcu." + Planet.values()[tell.planet()].name().toLowerCase(java.util.Locale.ROOT))));
			return;
		}
		if (tell.what() < 0 || tell.what() >= Order.values().length) return;
		Order order = Order.values()[tell.what()];
		// Called back from anywhere; but to guard, one has to be there.
		if (order == Order.GUARD && (captain.isPassenger() || mate(captain, one) == null)) return;
		// Whoever went back to the port has to be met there again.
		if (order == Order.WITH && book(captain).order(one) == Order.PORT && !Knowhere.isKnowhere(captain.level())) {
			captain.sendOverlayMessage(Component.translatable("message.mcu.crew.at_port", name(one)));
			return;
		}
		write(captain, book(captain).order(one, order, captain.level().dimension().identifier().toString(), captain.blockPosition().asLong()));
		captain.sendOverlayMessage(Component.translatable("message.mcu.crew.order_" + order.name().toLowerCase(java.util.Locale.ROOT), name(one)));
		look(captain);
		open(captain);
	}

	/** They were struck down: the port, and no grudge. */
	static void fell(ServerPlayer captain, CrewMate mate) {
		write(captain, book(captain).order(mate.member(), Order.PORT, "", 0));
		captain.sendSystemMessage(Component.translatable("message.mcu.crew.fell", name(mate.member())));
	}

	// ------------------------------------------------------------------------------------------------ being there

	/** The one who is out, or null. */
	public static CrewMate mate(ServerPlayer captain, Member one) {
		CrewMate mate = OUT.containsKey(captain.getUUID()) ? OUT.get(captain.getUUID())[one.ordinal()] : null;
		return mate == null || mate.isRemoved() ? null : mate;
	}

	/** Going to another world makes somebody new of them: the one who came last is them. */
	static boolean isTheOne(ServerPlayer captain, CrewMate mate) {
		if (book(captain).order(mate.member()) == Order.PORT) return false;
		CrewMate known = mate(captain, mate.member());
		if (known == null) OUT.computeIfAbsent(captain.getUUID(), id -> new CrewMate[Member.values().length])[mate.member().ordinal()] = mate;
		return known == null || known == mate;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % PERIOD != 0) return;
		for (ServerPlayer captain : server.getPlayerList().getPlayers()) {
			Book book = book(captain);
			Planet on = Space.planet(captain.level()); // none in space, nor in worlds of no planet
			int world = on == null ? -1 : TO_SEE.indexOf(on);
			if (world >= 0 && book.visit(world) != book) {
				write(captain, book.visit(world));
				captain.sendOverlayMessage(Component.translatable("message.mcu.crew.seen", book.seen() + 1, CrewRules.WORLDS));
			}
			if (book.joined() != 0) look(captain);
		}
	}

	private static void look(ServerPlayer captain) {
		Book book = book(captain);
		for (Member one : Member.values()) {
			if (!book.has(one)) continue;
			CrewMate mate = mate(captain, one);
			switch (book.order(one)) {
				case PORT -> {
					if (mate != null) mate.leave((ServerLevel) mate.level());
				}
				case WITH -> accompany(captain, one, mate);
				case GUARD -> guard(captain, one, mate, book.post(one));
			}
		}
	}

	private static void accompany(ServerPlayer captain, Member one, CrewMate mate) {
		ServerLevel level = captain.level();
		if (captain.getVehicle() instanceof Benatar ship) {
			if (mate != null && (mate.getVehicle() == ship || mate.level() != level)) return; // the ship takes them along
			if (!ship.hasRoom(true)) {
				if (mate != null && mate.distanceTo(captain) > 12) mate.leave(level);
				return; // they find their own way, and are there when one lands
			}
			if (mate == null) mate = appear(level, captain, one, captain.position());
			mate.stopRiding();
			mate.startRiding(ship);
			return;
		}
		if (mate != null && mate.level() == level && !mate.isPassenger() && mate.distanceTo(captain) < LOST) {
			mate.guard(null);
			return;
		}
		// On firm ground only: in the air, or adrift in space, nobody can follow.
		if (!Stories.takesPart(captain) || captain.isPassenger() || !captain.onGround() || Space.isSpace(level)) {
			if (mate != null && mate.level() != level) mate.leave((ServerLevel) mate.level());
			return;
		}
		if (mate != null) mate.leave((ServerLevel) mate.level());
		appear(level, captain, one, beside(level, captain));
	}

	private static void guard(ServerPlayer captain, Member one, CrewMate mate, CrewRules.Post post) {
		ServerLevel level = captain.level();
		BlockPos at = BlockPos.of(post.pos());
		boolean near = level.dimension().identifier().toString().equals(post.world()) && captain.blockPosition().distSqr(at) < KEPT * KEPT;
		if (mate != null && near && mate.level() == level && mate.blockPosition().distSqr(at) < LOST * LOST) {
			if (mate.isPassenger()) mate.stopRiding();
			mate.guard(at);
			return;
		}
		if (mate != null) mate.leave((ServerLevel) mate.level());
		if (near && level.isPositionEntityTicking(at)) appear(level, captain, one, Vec3.atBottomCenterOf(at)).guard(at);
	}

	private static CrewMate appear(ServerLevel level, ServerPlayer captain, Member one, Vec3 at) {
		CrewMate mate = CrewMate.of(level, captain, one);
		mate.snapTo(at.x, at.y, at.z, captain.getYRot(), 0);
		OUT.computeIfAbsent(captain.getUUID(), id -> new CrewMate[Member.values().length])[one.ordinal()] = mate;
		level.addFreshEntity(mate);
		return mate;
	}

	/** Where there is room, behind rather than in front. */
	private static Vec3 beside(ServerLevel level, ServerPlayer captain) {
		for (int i = 0; i < 10; i++) {
			Vec3 at = captain.position().add(Vec3.directionFromRotation(0, captain.getYRot() + 100 + level.getRandom().nextFloat() * 160).scale(2 + level.getRandom().nextDouble() * 1.5));
			BlockPos pos = BlockPos.containing(at);
			for (int up = 1; up >= -2; up--) {
				BlockPos feet = pos.above(up);
				Vec3 stands = Vec3.atBottomCenterOf(feet);
				if (!level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty() && level.noCollision(com.mcumod.phases.phase3.knowhere.KnowhereEntities.CREW.getDimensions().makeBoundingBox(stands))) return stands;
			}
		}
		return captain.position();
	}

	/** Out with that player: for them, the chair at the tavern is empty. */
	public static boolean isOut(Player captain, Member one) {
		return captain != null && book(captain).has(one) && book(captain).order(one) != Order.PORT;
	}

	/** Whether that one is somebody's who told them to stay. */
	public static boolean staysBehind(Entity one) {
		return one instanceof CrewMate mate && !mate.comesAboard();
	}
}
