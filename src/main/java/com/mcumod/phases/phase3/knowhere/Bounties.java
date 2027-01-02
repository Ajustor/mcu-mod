package com.mcumod.phases.phase3.knowhere;

import com.mcumod.McuMod;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.knowhere.BountyRules.Book;
import com.mcumod.phases.phase3.knowhere.BountyRules.Notice;
import com.mcumod.phases.phase3.crew.Crews;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.story.Stories;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The bounties of Knowhere: taken at the board, settled on another planet, paid at the board. Each hunter has an outlaw of their own. */
public final class Bounties {

	/** S2C: the board, as it is for one hunter. Opens it, or brings it up to date. */
	public record Board(List<Notice> today, int done, boolean busy, Notice taken, boolean fromToday, boolean slain) implements CustomPacketPayload {
		public static final Type<Board> TYPE = new Type<>(McuMod.id("bounty_board"));
		private static final StreamCodec<ByteBuf, Notice> NOTICE = StreamCodec.composite(ByteBufCodecs.VAR_INT, Notice::tier, ByteBufCodecs.VAR_INT.map(i -> BountyRules.PLANETS.get(i), BountyRules.PLANETS::indexOf),
				Notice::planet, ByteBufCodecs.VAR_INT, Notice::name, ByteBufCodecs.VAR_INT, Notice::crime, ByteBufCodecs.VAR_INT, Notice::look, Notice::new);
		static final StreamCodec<ByteBuf, Board> CODEC = StreamCodec.composite(NOTICE.apply(ByteBufCodecs.list(BountyRules.A_DAY)), Board::today, ByteBufCodecs.VAR_INT, Board::done, ByteBufCodecs.BOOL, Board::busy,
				NOTICE, Board::taken, ByteBufCodecs.BOOL, Board::fromToday, ByteBufCodecs.BOOL, Board::slain, Board::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S: one of the three to take on, or {@link #ABANDON}, or {@link #CLAIM}. */
	public record Act(int what) implements CustomPacketPayload {
		public static final int ABANDON = -1, CLAIM = -2;
		public static final Type<Act> TYPE = new Type<>(McuMod.id("bounty_act"));
		static final StreamCodec<ByteBuf, Act> CODEC = ByteBufCodecs.VAR_INT.map(Act::new, Act::what);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** An outlaw who is there, and theirs. */
	private record Hunt(Outlaw wanted, List<Outlaw> all) {
	}

	private static final AttachmentType<Book> BOOK = AttachmentRegistry.create(McuMod.id("bounties"), b -> b.persistent(Book.CODEC).initializer(() -> Book.NEW).copyOnDeath());
	private static final int DAY = 24000, PERIOD = 20, REACH = 8;
	/** How far they are at first, and how far one goes before they give it up. */
	private static final int NEAR = 28, FAR = 50, LOST = 130;
	private static final int TRIES = 12, STEEP = 24;

	private static final Map<UUID, Hunt> HUNTS = new HashMap<>();

	private Bounties() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Board.TYPE, Board.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Act.TYPE, (act, context) -> act(context.player(), act.what()));
		ServerTickEvents.END_SERVER_TICK.register(Bounties::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> HUNTS.clear());
	}

	private static long today(MinecraftServer server) {
		return server.overworld().getGameTime() / DAY;
	}

	private static List<Notice> notices(MinecraftServer server, long day) {
		return BountyRules.notices(server.overworld().getSeed(), day);
	}

	public static Book book(ServerPlayer hunter) {
		return hunter.getAttachedOrElse(BOOK, Book.NEW);
	}

	/** What they are after, or null. */
	public static Notice taken(ServerPlayer hunter) {
		Book book = book(hunter);
		return book.busy() ? notices(hunter.level().getServer(), book.taken()).get(book.which()) : null;
	}

	static void show(ServerPlayer hunter) {
		MinecraftServer server = hunter.level().getServer();
		long day = today(server);
		Book book = book(hunter);
		Notice taken = taken(hunter);
		ServerPlayNetworking.send(hunter, new Board(notices(server, day), book.day() == day ? book.done() : 0, book.busy(), taken == null ? notices(server, day).getFirst() : taken, book.taken() == day, book.slain()));
	}

	private static boolean atTheBoard(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator() && BlockPos.betweenClosedStream(player.getBoundingBox().inflate(REACH)).anyMatch(pos -> player.level().getBlockState(pos).is(KnowhereBlocks.BOARD));
	}

	private static void act(ServerPlayer hunter, int what) {
		if (!atTheBoard(hunter)) return;
		Book before = book(hunter), after = switch (what) {
			case Act.ABANDON -> before.abandon();
			case Act.CLAIM -> before.claim();
			default -> before.take(today(hunter.level().getServer()), what);
		};
		if (after != before) {
			if (what == Act.CLAIM) {
				hunter.getInventory().placeItemBackInInventory(new ItemStack(KnowhereItems.UNITS, BountyRules.reward(taken(hunter).tier())), Prediction.SERVER_ONLY);
				hunter.level().playSound(null, hunter.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.3f);
			} else hunter.level().playSound(null, hunter.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
			hunter.setAttached(BOOK, after);
			if (what == Act.CLAIM) Crews.hunted(hunter);
		}
		show(hunter);
	}

	// ------------------------------------------------------------------------------------------------ the hunt
	static boolean has(UUID hunter, Outlaw one) {
		Hunt hunt = HUNTS.get(hunter);
		return hunt != null && hunt.all.contains(one);
	}

	/** Whom that hunter has found, or null. */
	public static Outlaw found(ServerPlayer hunter) {
		Hunt hunt = HUNTS.get(hunter.getUUID());
		return hunt == null ? null : hunt.wanted;
	}

	/** Whoever did it: theirs have nobody to follow any more, and go at their next step. */
	static void fell(UUID who, Outlaw one) {
		Hunt hunt = HUNTS.get(who);
		if (hunt == null || hunt.wanted != one) return;
		HUNTS.remove(who);
		ServerPlayer hunter = one.level().getServer().getPlayerList().getPlayer(who);
		if (hunter == null) return;
		hunter.setAttached(BOOK, book(hunter).slay());
		hunter.sendSystemMessage(Component.translatable("message.mcu.bounty_fell", one.getName()));
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % PERIOD != 0) return;
		HUNTS.entrySet().removeIf(hunt -> {
			ServerPlayer hunter = server.getPlayerList().getPlayer(hunt.getKey());
			Outlaw wanted = hunt.getValue().wanted;
			return hunter == null || wanted.isRemoved() || hunter.level() != wanted.level() || !Stories.takesPart(hunter) || !book(hunter).busy() || hunter.distanceTo(wanted) > LOST;
		});
		for (ServerPlayer hunter : server.getPlayerList().getPlayers()) {
			Notice notice = book(hunter).slain() ? null : taken(hunter);
			if (notice == null || !Stories.takesPart(hunter) || !Universes.is(hunter.level(), Space.world(notice.planet()))) continue;
			Hunt hunt = HUNTS.get(hunter.getUUID());
			if (hunt == null) {
				if (!hunter.isPassenger()) appear(hunter, notice);
			} else if (server.getTickCount() % (PERIOD * 2) == 0) point(hunter, hunt.wanted);
		}
	}

	/** Where they are, as long as they are out of reach of the eyes. */
	private static void point(ServerPlayer hunter, Outlaw wanted) {
		Vec3 to = wanted.position().subtract(hunter.position());
		double far = to.horizontalDistance();
		if (far < 12) return;
		String way = Direction.fromYRot(Math.toDegrees(Math.atan2(-to.x, to.z))).getSerializedName();
		hunter.sendOverlayMessage(Component.translatable("message.mcu.bounty_way", wanted.getName(), (int) far, Component.translatable("direction.mcu." + way)));
	}

	private static void appear(ServerPlayer hunter, Notice notice) {
		ServerLevel level = hunter.level();
		BlockPos at = spot(level, hunter.blockPosition(), NEAR, FAR);
		if (at == null) return; // another try in a moment
		Component name = Component.translatable("bounty.mcu.name." + notice.name());
		List<Outlaw> all = new ArrayList<>();
		Outlaw wanted = place(level, at, hunter, notice.tier(), notice.look(), name);
		all.add(wanted);
		for (int i = 0; i < BountyRules.henchmen(notice.tier()); i++) {
			BlockPos near = spot(level, at, 2, 7);
			all.add(place(level, near == null ? at : near, hunter, -1, notice.look() + 1 + i, null));
		}
		HUNTS.put(hunter.getUUID(), new Hunt(wanted, all));
		all.forEach(level::addFreshEntity);
		hunter.sendSystemMessage(Component.translatable("message.mcu.bounty_near", name));
		level.playSound(null, hunter.blockPosition(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.HOSTILE, 1f, 0.6f);
	}

	private static Outlaw place(ServerLevel level, BlockPos at, ServerPlayer hunter, int tier, int look, Component name) {
		Outlaw one = new Outlaw(KnowhereEntities.OUTLAW, level);
		one.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
		one.hunted(hunter.getUUID(), tier, look, name);
		one.setHomeTo(at, 12);
		return one;
	}

	/** On dry ground under the sky, not far up nor down, where one fits. Null when none was found this time. */
	private static BlockPos spot(ServerLevel level, BlockPos from, int near, int far) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < TRIES; i++) {
			double angle = random.nextDouble() * Math.PI * 2, away = near + random.nextDouble() * (far - near);
			BlockPos column = from.offset((int) (Math.cos(angle) * away), 0, (int) (Math.sin(angle) * away));
			if (!level.isLoaded(column)) continue;
			BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
			if (at.getY() <= level.getMinY() || Math.abs(at.getY() - from.getY()) > STEEP) continue;
			if (!level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP) || !level.getFluidState(at).isEmpty()) continue;
			if (level.noCollision(KnowhereEntities.OUTLAW.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(at)))) return at;
		}
		return null;
	}
}
