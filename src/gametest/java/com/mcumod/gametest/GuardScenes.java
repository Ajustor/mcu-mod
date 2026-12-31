package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.assistant.Order;
import com.mcumod.assistant.OrderPayload;
import com.mcumod.assistant.Orders;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.SuitTask.Kind;
import com.mcumod.core.suit.WalkInSequence;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitAloft;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mcumod.phases.stark.ward.Lent;
import com.mcumod.phases.stark.ward.SuitOrders;
import com.mcumod.phases.stark.ward.Ward;
import com.mcumod.phases.stark.ward.Wards;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Suits that are given an order: attack, protect somebody from outside, close on them, go home. There is one player here: for the suits they
 * own they give the orders, for those of somebody who is not there they are the one it closes on. The parts are counted at every tick.
 */
final class GuardScenes extends HeroScenes {

	private static final int SUIT = 8;
	/** Somebody who does not play. */
	private static final UUID TONY = new UUID(0, 7);
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static volatile int least, most;
	private static volatile String odd = "";
	private static volatile List<BlockPos> places = List.of();
	private static boolean counting;
	/** To fly, asked for at the end of a tick, once the server has told where everyone goes: the worst moment. */
	private static volatile boolean takeOff;

	private final BlockPos near, second;

	private GuardScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		near = new BlockPos(52, y, 2);
		second = new BlockPos(48, y, 2);
		places = List.of(near, second);
	}

	/** What the assistant in the helmet does of an order given aloud. */
	private static void told(ServerPlayer player, Order order) {
		Orders.handle(player, new OrderPayload(order.id(), ""));
	}

	static void play(ClientGameTestContext ctx) {
		if (!counting) ServerTickEvents.END_SERVER_TICK.register(server -> {
			int n = parts(server.overworld());
			if (n < least || n > most) odd += (odd.isEmpty() ? "" : ", ") + n + " at " + server.getTickCount();
			least = Math.min(least, n);
			most = Math.max(most, n);
			if (takeOff) told(server.getPlayerList().getPlayers().getFirst(), Order.TAKE_OFF);
			takeOff = false;
		});
		counting = true;
		int ground, failures;
		TestWorldSave save;
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			GuardScenes scenes = new GuardScenes(ctx, sp, ground);
			scenes.stage();
			if (part.isEmpty() || part.equals("attack")) scenes.attack();
			if (part.isEmpty() || part.equals("drone")) scenes.drone();
			if (part.isEmpty() || part.equals("wear")) scenes.wear();
			if (part.isEmpty() || part.equals("pieces")) scenes.pieces();
			if (part.isEmpty() || part.equals("mishaps")) scenes.mishaps();
			if (part.isEmpty() || part.equals("locks")) scenes.locks();
			if (part.isEmpty() || part.equals("orders")) scenes.orders();
			if (part.equals("films")) scenes.films();
			if (part.isEmpty() || part.equals("save")) scenes.beforeStopping();
			failures = scenes.failures;
			save = sp.getWorldSave();
			if (!part.isEmpty() && !part.equals("save")) {
				McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
				return;
			}
		}
		try (TestSingleplayerContext sp = save.open()) {
			GuardScenes scenes = new GuardScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private static int parts(ServerLevel overworld) {
		int n = 0;
		for (ServerLevel level : overworld.getServer().getAllLevels()) n += StationScenes.carried(level) + Stations.of(level).inTransit().mapToInt(StationScenes::one).sum();
		for (BlockPos at : places) {
			if (overworld.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) { // nobody near: what is known of it
				for (UUID owner : owners(overworld)) for (KnownStation station : Stations.of(overworld).of(owner)) if (station.pos().equals(at)) n += Integer.bitCount(station.mask());
			} else if (overworld.getBlockEntity(at) instanceof SuitStationBlockEntity there) for (SuitPiece piece : SuitPiece.values()) n += StationScenes.one(there.piece(piece));
		}
		return n;
	}

	private static List<UUID> owners(ServerLevel level) {
		List<UUID> all = new ArrayList<>(List.of(TONY));
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) all.add(p.getUUID());
		return all;
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "immediate_respawn true", "mob_griefing false", "natural_health_regeneration true")) command("gamerule " + rule);
		command("gamemode survival @a");
		command("time set noon");
		command("spawnpoint @a 60 " + y + " 2");
		clean();
	}

	private void clean() {
		command("gamemode survival @a");
		server(p -> Wards.detach(p, Wards.Why.QUIT));
		for (BlockPos at : List.of(near, second)) level(l -> {
			if (l.getBlockEntity(at) instanceof SuitStationBlockEntity station) for (SuitPart part : SuitPart.values()) while (!station.release(part).isEmpty()) ;
			return l.removeBlock(at, false);
		});
		command("kill @e[type=!minecraft:player]");
		command("kill @e[type=minecraft:item]");
		command("effect clear @a");
		fill(35, 0, -40, 85, 14, 12, "air");
		fill(35, -1, -40, 85, -1, 12, "grass_block");
		server(p -> {
			reset(p);
			for (GearSlot slot : GearSlot.values()) if (slot != GearSlot.REACTOR) Gear.set(p, slot, ItemStack.EMPTY);
		});
		stand(60.5, 0.5, 180, 5);
		ctx.waitTicks(2);
		start(0);
	}

	private void start(int suits) {
		ctx.waitTicks(1);
		least = most = suits * SUIT;
		odd = "";
	}

	private void fill(int x, int up, int z, int x2, int up2, int z2, String block) {
		for (int from = up; from <= up2; from += 5) command("fill " + x + " " + (y + from) + " " + z + " " + x2 + " " + (y + Math.min(up2, from + 4)) + " " + z2 + " " + block);
	}

	private void stand(double x, double z, float yaw, float pitch) {
		command("tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(15);
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T player(Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	private Vec3 at(double x, double up, double z) {
		return new Vec3(x, y + up, z);
	}

	private UUID me() {
		return player(ServerPlayer::getUUID);
	}

	/** Of that player, with that suit in it if there is one. */
	private void station(BlockPos at, UUID owner, SuitDefinition suit, long charge) {
		level(l -> {
			l.setBlockAndUpdate(at, StarkBlocks.STATION.defaultBlockState());
			return 0;
		});
		int[] id = net.minecraft.core.UUIDUtil.uuidToIntArray(owner);
		command("data merge block " + at.getX() + " " + at.getY() + " " + at.getZ() + " {owner:[I;" + id[0] + "," + id[1] + "," + id[2] + "," + id[3] + "]}");
		level(l -> {
			SuitStationBlockEntity station = (SuitStationBlockEntity) l.getBlockEntity(at);
			if (suit != null && !station.accept(owner, pieces(l, suit, charge))) McuMod.LOGGER.error("[check] FAIL the station refused the suit");
			return 0;
		});
		// It makes itself known within a few ticks, even empty.
		ctx.waitTicks(12);
	}

	private static List<ItemStack> pieces(ServerLevel level, SuitDefinition suit, long charge) {
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(level, suit, piece, charge));
		return pieces;
	}

	private SuitSentry post(UUID owner, SuitDefinition suit, long charge, Vec3 at, float yaw) {
		level(l -> SuitSentry.stand(l, owner, pieces(l, suit, charge), at, yaw, SuitTask.guard(at)));
		ctx.waitTicks(8);
		return left(suit);
	}

	private SuitSentry left(SuitDefinition suit) {
		return level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.suit() == suit).stream().findFirst().orElse(null));
	}

	private <T extends Mob> T mob(EntityType<T> type, double x, double z, double health) {
		return level(l -> {
			T made = type.create(l, EntitySpawnReason.COMMAND);
			made.snapTo(x, y, z, 0, 0);
			made.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
			made.setHealth((float) health);
			made.setPersistenceRequired();
			l.addFreshEntity(made);
			return made;
		});
	}

	private SuitOrders.Reply give(UUID owner, SuitDefinition suit, Kind kind, LivingEntity whom) {
		return level(l -> SuitOrders.give(l, owner, l.players().getFirst().position(), suit, kind, whom));
	}

	private static String said(SuitOrders.Reply reply) {
		return reply.answer() + (reply.suit() == null ? "" : " " + reply.suit().id()) + (reply.before() == null ? "" : ", before " + reply.before().id());
	}

	private void whole(String what, int suits) {
		int now = level(GuardScenes::parts);
		check(what + ": " + suits + " suit(s) at every tick (" + least + " to " + most + " parts, now " + now + ")" + (least == most ? "" : " " + odd), least == suits * SUIT && most == suits * SUIT && now == suits * SUIT);
	}

	private boolean isHome(BlockPos at) {
		return level(l -> l.getBlockEntity(at) instanceof SuitStationBlockEntity station && station.isWhole());
	}

	/** In its station, as it was made, whatever happened to its battery. */
	private boolean intact(BlockPos at, SuitDefinition suit) {
		return level(l -> {
			if (!(l.getBlockEntity(at) instanceof SuitStationBlockEntity station)) return false;
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack bare = station.piece(piece).copy();
				SuitCharge.forget(bare);
				bare.setDamageValue(20 + piece.ordinal()); // it may have been hit
				if (!ItemStack.matches(bare, StationScenes.marked(l, suit, piece, StarkPower.SUIT_CAPACITY))) return false;
			}
			return true;
		});
	}

	private boolean wears(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (!(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn) || worn.suit() != suit) return false;
			return true;
		});
	}

	private boolean isFree() {
		return test(p -> !Lent.wears(p) && Wards.of(p) == null && !p.getInventory().contains(Lent::is));
	}

	private void press() {
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(2);
		tap(Keys.SLOT_5, 2);
	}

	private String told(SuitSentry suit) {
		return level(l -> suit.isRemoved() ? "gone" : suit.task().kind() + ", " + suit.mode() + " at " + suit.position() + ", " + suit.doing());
	}

	/** Their own armour, one that can be told from any other. */
	private void dress() {
		server(p -> {
			ItemStack[] own = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS)};
			for (int i = 0; i < own.length; i++) {
				own[i].setDamageValue(3 + i);
				p.setItemSlot(ARMOR[i], own[i]);
			}
		});
		ctx.waitTicks(2);
	}

	/** On them again, all four, and nowhere else. */
	private boolean isDressed() {
		return test(p -> {
			for (int i = 0; i < ARMOR.length; i++) if (p.getItemBySlot(ARMOR[i]).getDamageValue() != 3 + i || p.getItemBySlot(ARMOR[i]).isEmpty()) return false;
			return iron(p) == ARMOR.length;
		});
	}

	private static int iron(ServerPlayer p) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS).contains(p.getInventory().getItem(i).getItem())) n++;
		return n;
	}

	// ------------------------------------------------------------------------------------------------ attack

	private void attack() {
		clean();
		station(near, me(), null, 0);
		SuitSentry suit = post(me(), Phase2Suits.MARK_43, 150_000, at(60.5, 0, -4.5), 180);
		start(1);
		Mob enemy = mob(EntityTypes.HUSK, 60.5, -22.5, 30);
		check("sent after a husk", give(me(), null, Kind.ATTACK, enemy).isDone() && level(l -> suit.task().kind() == Kind.ATTACK));
		check("the husk is dead", until(500, () -> level(l -> !enemy.isAlive())));
		check("then it goes home by itself, " + told(suit), until(600, () -> isHome(near)));
		check("as it was", intact(near, Phase2Suits.MARK_43));
		whole("attack", 1);

		// Out of its station, this time.
		Mob next = mob(EntityTypes.HUSK, 66.5, -16.5, 30);
		SuitOrders.Reply reply = give(me(), Phase2Suits.MARK_43, Kind.ATTACK, next);
		check("it leaves its station for the next one: " + said(reply), reply.isDone());
		check("which dies too", until(700, () -> level(l -> !next.isAlive())));
		check("and it is home again", until(700, () -> isHome(near)));
		whole("attack from a station", 1);

		// The Mark 42 leaves in parts, and is whole to fight.
		clean();
		station(near, me(), Phase2Suits.MARK_42, 180_000);
		start(1);
		Mob third = mob(EntityTypes.HUSK, 60.5, -16.5, 30);
		check("the Mark 42 too", give(me(), null, Kind.ATTACK, third).isDone());
		ctx.waitTicks(25);
		shot("a_mark42_leaves");
		check("it came as a whole", until(400, () -> left(Phase2Suits.MARK_42) != null) && level(l -> left(l, Phase2Suits.MARK_42).parts().size() == SUIT));
		check("and wins", until(700, () -> level(l -> !third.isAlive())));
		check("then home", until(700, () -> isHome(near)));
		check("as it was", intact(near, Phase2Suits.MARK_42));
		whole("the Mark 42", 1);

		// Without a station it stays there.
		clean();
		SuitSentry alone = post(me(), Phase1Suits.MARK_IX, 150_000, at(60.5, 0, -4.5), 180);
		start(1);
		Mob last = mob(EntityTypes.HUSK, 60.5, -14.5, 10);
		give(me(), null, Kind.ATTACK, last);
		until(500, () -> level(l -> !last.isAlive()));
		check("without a station it stands guard, " + told(alone), until(300, () -> level(l -> alone.task().kind() == Kind.GUARD && alone.mode() == Mode.GROUND)));
		check("not after its owner", give(me(), null, Kind.ATTACK, player(p -> p)).answer() == SuitOrders.Answer.NOT_THEM);
		whole("no station", 1);
	}

	private static SuitSentry left(ServerLevel level, SuitDefinition suit) {
		return level.getEntities(Phase2Entities.SUIT_SENTRY, s -> s.suit() == suit).getFirst();
	}

	// ------------------------------------------------------------------------------------------------ from outside

	private void drone() {
		clean();
		station(near, me(), null, 0);
		SuitSentry suit = post(me(), Phase2Suits.MARK_43, 150_000, at(68.5, 0, -8.5), 180);
		start(1);
		Mob golem = mob(EntityTypes.IRON_GOLEM, 60.5, -14.5, 100);
		check("it protects a golem", give(me(), null, Kind.FOLLOW, golem).isDone());
		check("and stays next to it, " + told(suit), until(200, () -> level(l -> suit.distanceTo(golem) < 7)));
		// No monster, and it did nothing to anybody else: only because it bites.
		Mob wolf = mob(EntityTypes.WOLF, 60.5, -20.5, 20);
		ctx.waitTicks(60); // on purpose: long enough for it to be aimed at
		check("a wolf that only stands there is left alone", level(l -> wolf.isAlive() && wolf.getHealth() == 20));
		level(l -> golem.hurtServer(l, l.damageSources().mobAttack(wolf), 1));
		check("one that bites is not", until(300, () -> level(l -> !wolf.isAlive())));
		check("it goes on protecting, " + told(suit), level(l -> suit.task().kind() == Kind.FOLLOW && golem.isAlive()));
		Mob husk = mob(EntityTypes.HUSK, 60.5, -22.5, 20);
		check("monsters neither", until(300, () -> level(l -> !husk.isAlive())));
		level(l -> {
			golem.discard();
			return 0;
		});
		check("nobody left to protect: home", until(900, () -> isHome(near)));
		whole("drone", 1);

		// Me, on the wing.
		check("it protects its owner as well", give(me(), Phase2Suits.MARK_43, Kind.FOLLOW, player(p -> p)).isDone());
		check("up to them", until(400, () -> left(Phase2Suits.MARK_43) != null && level(l -> left(l, Phase2Suits.MARK_43).distanceTo(l.players().getFirst()) < 8)));
		check("called back", level(l -> SuitOrders.home(l, l.players().getFirst().getUUID(), Vec3.ZERO, null)).isDone() && until(400, () -> isHome(near)));
		whole("escort", 1);

		// One at a time.
		station(second, me(), Phase1Suits.MARK_IX, 200_000);
		start(2);
		Mob sheep = mob(EntityTypes.SHEEP, 66.5, -10.5, 20);
		SuitOrders.Reply best = give(me(), null, Kind.FOLLOW, sheep);
		check("the most charged of them goes: " + said(best), best.isDone() && best.suit() == Phase1Suits.MARK_IX);
		until(300, () -> left(Phase1Suits.MARK_IX) != null);
		ctx.waitTicks(20);
		SuitOrders.Reply other = give(me(), Phase2Suits.MARK_43, Kind.FOLLOW, sheep);
		check("the next one takes its place: " + said(other), other.isDone() && other.before() == Phase1Suits.MARK_IX);
		check("the first one is home", until(500, () -> isHome(second)));
		check("the other one is there", until(300, () -> left(Phase2Suits.MARK_43) != null));
		check("an order without a name is for that one", give(me(), null, Kind.FOLLOW, player(p -> p)).suit() == Phase2Suits.MARK_43);
		whole("one at a time", 2);
	}

	// ------------------------------------------------------------------------------------------------ closing on somebody

	private boolean closes(SuitDefinition suit) {
		SuitOrders.Reply reply = give(TONY, suit, Kind.WEAR, player(p -> p));
		check("it is to close on them: " + said(reply), reply.answer() == SuitOrders.Answer.DONE);
		boolean on = until(500, () -> wears(suit));
		check(suit.id() + " closed on them", on && test(Lent::wears));
		ctx.waitTicks(10);
		return on;
	}

	private void wear() {
		clean();
		dress();
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		start(1);
		float reactor = player(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
		if (!closes(Phase3Suits.MARK_46)) return;
		shot("w_on");
		check("their own armour is in their pack", test(p -> iron(p) == ARMOR.length));
		check("no power of their own", test(p -> !HeroPowers.has(p, IronManAbilities.PATH)));

		// Its weapons, on its battery.
		Mob husk = mob(EntityTypes.HUSK, 60.5, -8.5, 60);
		level(l -> {
			husk.setNoAi(true);
			return 0;
		});
		view(CameraType.FIRST_PERSON, 180, 5);
		long before = charge();
		tap(Keys.PRIMARY, 25);
		check("the repulsor fires, " + (before - charge()) + " FE", level(l -> husk.getHealth() < 60) && before - charge() > 2500);
		check("their own energy is as it was", player(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY)) == reactor);
		int health = level(l -> (int) husk.getHealth());
		tap(Keys.SECONDARY, 40);
		check("the second weapon too", level(l -> husk.getHealth() < health || !husk.isAlive()));
		shot("w_fires");
		// Its flight.
		check("it can fly", until(30, () -> test(p -> p.getAbilities().mayfly)));
		takeOff = true;
		ctx.waitTicks(15);
		check("off the ground without a jump, even asked for at the end of a tick", soon(40, () -> test(p -> p.getAbilities().flying && !p.onGround()) && ctx.computeOnClient(mc -> mc.player.getAbilities().flying)));
		server(p -> told(p, Order.LAND));
		ctx.waitTicks(40);
		check("down again when asked", soon(100, () -> test(p -> !p.getAbilities().flying && p.onGround())));
		jumpTwice();
		ctx.getInput().holdKey(options -> options.keyJump);
		ctx.waitTicks(25);
		ctx.getInput().releaseKey(options -> options.keyJump);
		check("in the air", test(p -> p.getAbilities().flying && !p.onGround()));
		before = charge();
		ctx.waitTicks(100); // on purpose: what a hundred ticks of flight cost
		check("flying costs " + (before - charge()) + " FE in five seconds", before - charge() > 4000 && before - charge() < 14000);
		check("no advancement for it", test(p -> !p.getAdvancements().getOrStartProgress(p.level().getServer().getAdvancements().get(McuMod.id("mark46"))).isDone()));
		check("no experience", player(p -> HeroPowers.progress(p).xp(IronManAbilities.PATH)) == 0);

		// Out of it in the air.
		double high = player(ServerPlayer::getY);
		press();
		check("out, " + (int) (high - y) + " blocks up", until(20, this::isFree));
		shot("w_out");
		float hp = player(ServerPlayer::getHealth);
		check("their own armour again", isDressed());
		check("down on the ground", until(400, () -> test(p -> p.onGround())));
		check("without a scratch, " + hp + " and " + player(ServerPlayer::getHealth), player(p -> p.getHealth() >= Math.min(hp, p.getMaxHealth())));
		ctx.waitTicks(5);
		check("nothing left of the fall", soon(40, () -> test(p -> !p.hasEffect(MobEffects.SLOW_FALLING) && !p.getAbilities().mayfly)));
		check("the suit is home", until(500, () -> isHome(near)));
		check("as it was, and nobody else's", intact(near, Phase3Suits.MARK_46));
		whole("wear", 1);

		// And on the ground.
		if (!closes(Phase3Suits.MARK_46)) return;
		press();
		ctx.waitTicks(12);
		shot("w_opens");
		check("out on the ground", isFree() && isDressed());
		check("and home again", until(500, () -> isHome(near)));
		whole("twice", 1);

		// Each of them.
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_VII, Phase1Suits.MARK_X, Phase3Suits.MARK_39, Phase3Suits.MARK_45, Phase3Suits.MARK_47)) {
			clean();
			station(near, TONY, suit, 160_000);
			start(1);
			if (!closes(suit)) continue;
			press();
			check(suit.id() + " is home again", until(500, () -> isHome(near)) && isFree());
			whole(suit.id(), 1);
		}

		// It cannot close on them: it stays beside them.
		clean();
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		start(1);
		server(p -> p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Phase1Items.piece(Phase3Suits.MARK_85, SuitPiece.CHEST))));
		check("in a suit already: it protects them from outside", give(TONY, null, Kind.WEAR, player(p -> p)).answer() == SuitOrders.Answer.AS_DRONE);
		check("there it is", until(300, () -> left(Phase3Suits.MARK_46) != null) && level(l -> left(l, Phase3Suits.MARK_46).task().kind() == Kind.FOLLOW));
		whole("drone instead", 1);
	}

	private long charge() {
		return player(p -> SuitCharge.get(Lent.battery(p)));
	}

	// ------------------------------------------------------------------------------------------------ part by part

	private void pieces() {
		clean();
		dress();
		station(near, TONY, Phase2Suits.MARK_42, 180_000);
		start(1);
		check("the Mark 42 sets off", give(TONY, null, Kind.WEAR, player(p -> p)).answer() == SuitOrders.Answer.DONE);
		check("the torso is on first", until(200, () -> test(Lent::wears)) && test(p -> SuitCharge.isIn(p.getItemBySlot(EquipmentSlot.CHEST))));
		check("not all of it yet, and what is under the rest stays on", test(p -> p.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS)) && !wears(Phase2Suits.MARK_42));
		shot("p_some");
		check("then all of it", until(200, () -> wears(Phase2Suits.MARK_42) && !test(p -> com.mcumod.phases.phase1.item.SuitParts.isShare(p.getItemBySlot(EquipmentSlot.CHEST)))));
		whole("on, part by part", 1);
		press();
		check("off again", isFree() && isDressed());
		ctx.waitTicks(20);
		shot("p_leaves");
		check("all of it is home", until(500, () -> isHome(near)));
		check("as it was", intact(near, Phase2Suits.MARK_42));
		whole("off, part by part", 1);

		// Changes their mind while half of it is in the air.
		give(TONY, null, Kind.WEAR, player(p -> p));
		until(200, () -> test(Lent::wears));
		press();
		check("off halfway", isFree() && isDressed());
		check("the parts in the air go home too", until(500, () -> isHome(near)));
		check("as it was", intact(near, Phase2Suits.MARK_42));
		whole("halfway", 1);

		// From a suit that stands guard, with nowhere to go back to.
		clean();
		post(TONY, Phase2Suits.MARK_42, 180_000, at(60.5, 0, -8.5), 0);
		start(1);
		if (!closes(Phase2Suits.MARK_42)) return;
		press();
		check("no station: it stands there, " + told(left(Phase2Suits.MARK_42)), until(100, () -> left(Phase2Suits.MARK_42) != null && level(l -> left(l, Phase2Suits.MARK_42).parts().size() == SUIT && !left(l, Phase2Suits.MARK_42).isBusy())));
		whole("without a station", 1);
	}

	// ------------------------------------------------------------------------------------------------ whatever goes wrong

	private void mishaps() {
		for (boolean keeps : new boolean[]{false, true}) {
			clean();
			dress();
			command("gamerule keep_inventory " + keeps);
			station(near, TONY, Phase3Suits.MARK_46, 160_000);
			start(1);
			if (!closes(Phase3Suits.MARK_46)) return;
			server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1000));
			ctx.waitTicks(20);
			String how = keeps ? "dead, keeping what they had" : "dead";
			check(how + ": free of it", isFree());
			check(how + ": their own armour is " + (keeps ? "on them" : "on the ground"), keeps ? isDressed() : test(p -> iron(p) == 0) && level(l -> l.getEntities(EntityTypes.ITEM, e -> e.getItem().is(Items.IRON_CHESTPLATE) && e.getItem().getDamageValue() == 4).size()) == 1);
			check(how + ": the suit went home", until(600, () -> isHome(near)) && intact(near, Phase3Suits.MARK_46));
			whole(how, 1);
		}
		command("gamerule keep_inventory false");

		// Elsewhere.
		clean();
		dress();
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		start(1);
		if (closes(Phase3Suits.MARK_46)) {
			command("execute in minecraft:the_nether run tp @a 60.5 128 0.5");
			ctx.waitTicks(40);
			check("in the Nether without it", soon(200, () -> isFree() && isDressed() && test(p -> p.level().dimension() == net.minecraft.world.level.Level.NETHER)));
			ctx.waitTicks(100);
			command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 5");
			ctx.waitTicks(40);
			check("it is home", until(600, () -> isHome(near)) && intact(near, Phase3Suits.MARK_46));
			// Nobody is left there: the land goes to sleep with the suit in it, and it goes on once they are back.
			check("another dimension: never two of it, and one now", most == SUIT && (least == SUIT || least == 0) && level(GuardScenes::parts) == SUIT);
		}

		// Out of the End: the game makes them anew, and it is no change of dimension like the others.
		clean();
		dress();
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		start(1);
		if (closes(Phase3Suits.MARK_46)) {
			server(p -> p.wonGame = true);
			ctx.runOnClient(mc -> mc.player.respawn());
			ctx.waitTicks(40);
			check("out of the End without it", soon(100, () -> isFree() && isDressed() && test(p -> !p.wonGame)));
			stand(60.5, 0.5, 180, 5);
			check("it is home then too", until(600, () -> isHome(near)) && intact(near, Phase3Suits.MARK_46));
			check("made anew: never two of it, and one now", most == SUIT && (least == SUIT || least == 0) && level(GuardScenes::parts) == SUIT);
		}

		// No room in their pack.
		clean();
		dress();
		server(p -> {
			for (int i = 0; i < p.getInventory().getNonEquipmentItems().size(); i++) p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
		});
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		start(1);
		if (closes(Phase3Suits.MARK_46)) {
			check("with a full pack nothing is dropped", test(p -> iron(p) == 0) && level(l -> l.getEntities(EntityTypes.ITEM, e -> true).isEmpty()));
			press();
			check("it is all on them again", isFree() && isDressed() && level(l -> l.getEntities(EntityTypes.ITEM, e -> true).isEmpty()));
			check("home", until(600, () -> isHome(near)));
			whole("full pack", 1);
		}

		// Out of power, high up.
		clean();
		dress();
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		start(1);
		if (closes(Phase3Suits.MARK_46)) {
			until(30, () -> test(p -> p.getAbilities().mayfly));
			server(p -> {
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
			});
			command("tp @a 60.5 " + (y + 40) + " -6.5 180 40");
			ctx.waitTicks(5);
			server(p -> SuitCharge.set(p.getItemBySlot(EquipmentSlot.CHEST), 1500));
			check("it lets them go", until(200, this::isFree));
			ctx.waitTicks(16);
			shot("m_empty");
			float hp = player(ServerPlayer::getHealth);
			check("it is " + (int) (player(ServerPlayer::getY) - y) + " blocks up", test(p -> p.getY() > y + 20));
			check("down without a scratch", until(900, () -> test(p -> p.onGround())) && player(p -> p.getHealth() >= Math.min(hp, p.getMaxHealth())) && isDressed());
			SuitSentry dark = left(Phase3Suits.MARK_46);
			check("the suit came down and is dark: " + (dark == null ? "gone" : told(dark)), dark != null && until(600, () -> level(l -> dark.isDark() && dark.onGround())));
			whole("empty", 1);
		}

		// Its station is gone.
		clean();
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		start(1);
		if (closes(Phase3Suits.MARK_46)) {
			level(l -> l.removeBlock(near, false));
			ctx.waitTicks(5);
			press();
			check("no station any more: it stands guard there", until(100, () -> left(Phase3Suits.MARK_46) != null && level(l -> left(l, Phase3Suits.MARK_46).task().kind() == Kind.GUARD && !left(l, Phase3Suits.MARK_46).isBusy())));
			whole("station gone", 1);
		}

		// Its owner calls it back.
		clean();
		dress();
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		start(1);
		if (closes(Phase3Suits.MARK_46)) {
			SuitOrders.Reply no = give(TONY, null, Kind.FOLLOW, mob(EntityTypes.SHEEP, 66.5, -4.5, 10));
			check("it does not leave them for somebody else: " + said(no), no.answer() == SuitOrders.Answer.ON_SOMEBODY && wears(Phase3Suits.MARK_46));
			check("but it does when called back", level(l -> SuitOrders.home(l, TONY, Vec3.ZERO, null)).isDone() && isFree() && isDressed());
			check("home", until(500, () -> isHome(near)));
			whole("called back", 1);
		}
	}

	/** Nothing they do makes it theirs. */
	private void locks() {
		clean();
		station(near, TONY, Phase3Suits.MARK_46, 160_000);
		station(second, me(), null, 0);
		start(1);
		if (!closes(Phase3Suits.MARK_46)) return;
		check("they cannot take it off by hand", test(p -> {
			for (int slot = 5; slot <= 8; slot++) {
				p.inventoryMenu.clicked(slot, 0, ContainerInput.PICKUP, p);
				p.inventoryMenu.clicked(slot, 0, ContainerInput.QUICK_MOVE, p);
				p.inventoryMenu.clicked(slot, 1, ContainerInput.THROW, p);
				p.inventoryMenu.clicked(slot, 3, ContainerInput.SWAP, p);
			}
			return p.inventoryMenu.getCarried().isEmpty();
		}) && wears(Phase3Suits.MARK_46));
		server(p -> {
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_CHESTPLATE));
			p.getMainHandItem().use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
		});
		check("nor swap it", wears(Phase3Suits.MARK_46));
		command("tp @a " + (second.getX() + 0.5) + " " + (y + 1) + " " + (second.getZ() + 0.5) + " 180 0");
		ctx.waitTicks(40); // on purpose: a station takes in the suit of whoever stands in it well before that
		check("nor leave it in a station of theirs", wears(Phase3Suits.MARK_46) && level(l -> ((SuitStationBlockEntity) l.getBlockEntity(second)).isEmpty()));
		// Somehow in their hands all the same.
		server(p -> {
			p.getInventory().setItem(7, p.getItemBySlot(EquipmentSlot.HEAD).copy());
			p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		});
		check("a piece in their pack: all of it goes", until(40, this::isFree));
		check("home, whole", until(600, () -> isHome(near)) && intact(near, Phase3Suits.MARK_46));
		if (!closes(Phase3Suits.MARK_46)) return;
		server(p -> {
			p.drop(p.getItemBySlot(EquipmentSlot.FEET).copy(), true, net.minecraft.util.Prediction.SERVER_ONLY);
			p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		});
		ctx.waitTicks(10);
		check("a piece on the ground is nobody's", soon(40, () -> level(l -> l.getEntities(EntityTypes.ITEM, e -> Lent.is(e.getItem())).isEmpty())));
		press();
		whole("whatever they do", 1);
	}

	// ------------------------------------------------------------------------------------------------ in words

	private String ask(String sentence) {
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
		String[] said = {null};
		until(100, () -> (said[0] = ctx.computeOnClient(mc -> AssistantHud.last())) != null);
		McuMod.LOGGER.info("[jarvis] \"{}\" -> {}", sentence, said[0]);
		return said[0];
	}

	private void expect(String sentence, String part) {
		String said = ask(sentence);
		check("\"" + sentence + "\": " + said, said != null && said.contains(part));
	}

	private void glasses() {
		server(p -> {
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET)));
		});
		refill();
		ctx.waitTicks(5);
	}

	private void orders() {
		clean();
		glasses();
		start(0);
		view(CameraType.FIRST_PERSON, 180, 5);
		expect("attack my target", "I see nobody there");
		Mob husk = mob(EntityTypes.HUSK, 60.5, -12.5, 30);
		level(l -> {
			husk.setNoAi(true);
			return 0;
		});
		ctx.waitTicks(10);
		expect("attack my target", "No suit is able to go");
		expect("protect Bob", "bob is nowhere to be found");
		station(near, me(), Phase2Suits.MARK_43, 3_000);
		start(1);
		expect("send the mark 43 after my target", "is not fit to go");
		level(l -> {
			SuitCharge.set(((SuitStationBlockEntity) l.getBlockEntity(near)).chest(), 180_000);
			((SuitStationBlockEntity) l.getBlockEntity(near)).accept(l.players().getFirst().getUUID(), List.of()); // says nothing, and is told
			return 0;
		});
		ctx.waitTicks(25);
		expect("send the mark 7 after my target", "Mark VII does not answer");
		expect("send the mark 3 after my target", "does not go anywhere on its own");
		expect("protect him", "is not to be touched that way");
		expect("send the mark 43 after my target", "Mark 43 will deal with this");
		check("the husk is dead", until(700, () -> level(l -> !husk.isAlive())));
		check("home", until(700, () -> isHome(near)));
		expect("send the mark 43 back to its station", "already");
		Mob golem = mob(EntityTypes.IRON_GOLEM, 60.5, -8.5, 100);
		level(l -> {
			golem.setNoAi(true); // it would walk out of sight
			return 0;
		});
		ctx.waitTicks(10);
		expect("protect him", "Mark 43 will watch over them, sir: Iron Golem");
		until(300, () -> left(Phase2Suits.MARK_43) != null);
		ctx.waitTicks(20);
		expect("put him in the mark 43", "cannot close on them just now");
		expect("send the mark 43 back to its station", "Mark 43 is going home");
		check("it goes home", until(500, () -> isHome(near)));
		expect("protect me", "Mark 43 will watch over them");
		until(300, () -> left(Phase2Suits.MARK_43) != null);
		ctx.waitTicks(20);
		station(second, me(), Phase1Suits.MARK_IX, 200_000);
		start(2);
		expect("send the mark 9 to protect him", "Iron Golem. Mark 43 returns to its station meanwhile");
		check("the other one is home", until(500, () -> isHome(near)));
		until(300, () -> left(Phase1Suits.MARK_IX) != null);
		expect("release him", "Mark IX is going home");
		check("so is that one", until(500, () -> isHome(second)));
		level(l -> {
			golem.discard();
			return 0;
		});
		whole("in words", 2);
		check("the one that is steered is not touched by that: " + ask("attack"), level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> true).isEmpty()));
	}

	// ------------------------------------------------------------------------------------------------ stopping

	private void beforeStopping() {
		clean();
		dress();
		station(near, TONY, Phase2Suits.MARK_42, 180_000);
		station(second, me(), null, 0);
		SuitSentry drone = post(me(), Phase2Suits.MARK_43, 150_000, at(66.5, 0, -4.5), 180);
		start(2);
		Mob golem = mob(EntityTypes.IRON_GOLEM, 70.5, -10.5, 100);
		give(me(), Phase2Suits.MARK_43, Kind.FOLLOW, golem);
		give(TONY, null, Kind.WEAR, player(p -> p));
		check("half of it is on, half of it in the air", until(200, () -> test(Lent::wears)) && !wears(Phase2Suits.MARK_42));
		check("the other one protects, " + told(drone), level(l -> drone.task().kind() == Kind.FOLLOW));
		whole("before stopping", 2);
	}

	private void afterStopping() {
		sp.getConnection().waitForChunksRender();
		int now = level(GuardScenes::parts);
		check("the game starts again: " + now + " parts", now == 2 * SUIT);
		start(2);
		check("nothing of it on them, and their own armour", isFree() && isDressed());
		check("it goes home", until(700, () -> isHome(near)) && intact(near, Phase2Suits.MARK_42));
		SuitSentry drone = left(Phase2Suits.MARK_43);
		check("the other one still protects: " + (drone == null ? "gone" : told(drone)), drone != null && level(l -> drone.task().kind() == Kind.FOLLOW && drone.task().isOrdered()));
		whole("after stopping", 2);
	}

	// ------------------------------------------------------------------------------------------------ films

	/** Somebody else, seen from outside: whoever is protected, or gives the orders. */
	private void doll(Consumer<ServerPlayer> what) {
		sp.getServer().runOnServer(s -> Doll.with(s, what::accept));
	}

	private <T> T dolls(Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayerByName(Doll.NAME)));
	}

	private void film(double x, double up, double z, double tx, double tUp, double tz, int fov) {
		double yaw = Math.toDegrees(Math.atan2(x - tx, tz - z)), pitch = Math.toDegrees(Math.atan2(up - tUp, Math.hypot(tx - x, tz - z)));
		command("summon minecraft:armor_stand " + x + " " + (y + up) + " " + z + " {Marker:1b,Invisible:1b,NoGravity:1b,Rotation:[" + yaw + "f," + pitch + "f]}");
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.ARMOR_STAND) mc.setCameraEntity(e);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(fov);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(14);
	}

	private void cut() {
		ctx.runOnClient(mc -> {
			mc.setCameraEntity(mc.player);
			mc.options.fov().set(70);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		command("kill @e[type=minecraft:armor_stand]");
	}

	/** Nobody in the picture but the doll, there and turned that way. */
	private void set(double x, double z, float yaw) {
		clean();
		doll(p -> {
			Wards.detach(p, Wards.Why.QUIT);
			reset(p);
			p.getAbilities().flying = false;
			p.getInventory().clearContent();
		});
		command("kill @e[type=!minecraft:player]");
		command("tp @a[name=!" + Doll.NAME + "] 80.5 " + y + " 10.5 180 5");
		for (float way : new float[]{yaw - 90, yaw + 50, yaw}) {
			command("tp " + Doll.NAME + " " + x + " " + y + " " + z + " " + way + " 0");
			ctx.waitTicks(6);
		}
	}

	private boolean isIn(SuitDefinition suit) {
		return dolls(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (!(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn) || worn.suit() != suit || com.mcumod.phases.phase1.item.SuitParts.isShare(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)))) return false;
			return true;
		});
	}

	private void film(String name, Runnable what) {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		if (only.isEmpty() || only.contains(name)) what.run();
		cut();
	}

	/** A doll has no game of its own to walk it in and out: see SuitStep. */
	private static void step(net.minecraft.server.MinecraftServer server) {
		Doll.with(server, p -> {
			p.setOnGround(p.getY() <= places.getFirst().getY() + 0.01);
			for (SuitSentry suit : p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> e.isBusy() && e.riderId() == p.getId())) {
				boolean enters = suit.phase().isEntering();
				if (suit != stepping) {
					stepping = suit;
					from = enters ? p.position() : suit.position().add(Vec3.directionFromRotation(0, suit.getYRot()).scale(1.3));
				}
				p.setDeltaMovement(Vec3.ZERO);
				p.setPos(from.lerp(suit.position(), WalkInSequence.inside(suit.phase(), suit.clock())));
				if (!enters || suit.clock() <= WalkInSequence.PLATES) return;
				p.setYRot(p.getYRot() + 0.35f * Mth.wrapDegrees(suit.getYRot() - p.getYRot()));
				p.setYHeadRot(p.getYRot());
				return;
			}
			stepping = null;
		});
	}

	private static SuitSentry stepping;
	private static Vec3 from;

	/** The camera turns to the suit. */
	private static void turn(Minecraft mc) {
		if (mc.level == null || !(mc.getCameraEntity() instanceof ArmorStand eye)) return;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof SuitSentry || e instanceof SuitAloft)) continue; // on its way home it is only a picture
			Vec3 way = e.position().add(0, 1, 0).subtract(eye.position());
			float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
			eye.setYRot(eye.getYRot() + 0.35f * Mth.wrapDegrees(yaw - eye.getYRot()));
			eye.setXRot(eye.getXRot() + 0.35f * (pitch - eye.getXRot()));
			eye.yRotO = eye.getYRot();
			eye.xRotO = eye.getXRot();
			eye.setYHeadRot(eye.getYRot());
			eye.yHeadRotO = eye.getYRot();
			return;
		}
	}

	private void films() {
		command("gamerule show_advancement_messages false");
		command("gamerule send_command_feedback false");
		ServerTickEvents.END_SERVER_TICK.register(GuardScenes::step);
		sp.getServer().runOnServer(Doll::join);

		film("proteger_drone", () -> {
			set(60.5, 0.5, 180);
			post(me(), Phase2Suits.MARK_43, 150_000, at(63.5, 0, -1.5), 180);
			level(l -> SuitOrders.give(l, me(), at(60.5, 0, 0.5), Phase2Suits.MARK_43, Kind.FOLLOW, l.getServer().getPlayerList().getPlayerByName(Doll.NAME)));
			film(79, 4, -7.5, 60.5, 3, -7.5, 48);
			Mob husk = mob(EntityTypes.HUSK, 60, -9.5, 30);
			ctx.waitTicks(10);
			Film.start(ctx, "proteger_drone").until(170, () -> level(l -> !husk.isAlive())).roll(24).stop();
		});
		film("proteger_enfile", () -> {
			set(60.5, 0.5, 180);
			post(me(), Phase3Suits.MARK_46, 150_000, at(58.5, 0, -16.5), 0);
			film(64.3, 1.8, 2.6, 60.6, 1.1, -0.9, 60);
			level(l -> SuitOrders.give(l, me(), at(60.5, 0, 0.5), Phase3Suits.MARK_46, Kind.WEAR, l.getServer().getPlayerList().getPlayerByName(Doll.NAME)));
			ctx.waitTicks(22);
			Film.start(ctx, "proteger_enfile").until(260, () -> isIn(Phase3Suits.MARK_46)).roll(30).stop();
		});
		film("proteger_morceaux", () -> {
			set(60.5, 0.5, 180);
			post(me(), Phase2Suits.MARK_42, 150_000, at(57.5, 0, -10.5), 0);
			film(64.2, 1.7, -3.4, 60.4, 1.15, 0.2, 50);
			ctx.waitTicks(20); // the smoke of what was there
			Film film = Film.start(ctx, "proteger_morceaux").roll(8);
			level(l -> SuitOrders.give(l, me(), at(60.5, 0, 0.5), Phase2Suits.MARK_42, Kind.WEAR, l.getServer().getPlayerList().getPlayerByName(Doll.NAME)));
			film.until(200, () -> isIn(Phase2Suits.MARK_42)).roll(30).stop();
		});
		film("proteger_ejection", () -> {
			set(60.5, 0.5, 180);
			post(me(), Phase3Suits.MARK_46, 150_000, at(60.5, 0, -5.5), 0);
			level(l -> SuitOrders.give(l, me(), at(60.5, 0, 0.5), Phase3Suits.MARK_46, Kind.WEAR, l.getServer().getPlayerList().getPlayerByName(Doll.NAME)));
			until(260, () -> isIn(Phase3Suits.MARK_46));
			ctx.waitTicks(20);
			doll(p -> {
				p.getAbilities().mayfly = p.getAbilities().flying = true;
				p.setOnGround(false);
			});
			command("tp " + Doll.NAME + " 60.5 " + (y + 5) + " 0.5 180 0");
			film(64.4, 2.9, -4.6, 60.4, 3.1, -0.2, 68);
			doll(p -> SuitCharge.set(p.getItemBySlot(EquipmentSlot.CHEST), 200));
			Film.start(ctx, "proteger_ejection").until(60, () -> dolls(p -> !Lent.wears(p))).until(220, () -> dolls(p -> p.onGround()) && level(l -> left(Phase3Suits.MARK_46) != null && left(Phase3Suits.MARK_46).isDark())).roll(24).stop();
		});
		film("attaquer", () -> {
			set(60.5, 1.5, 180);
			UUID doll = dolls(ServerPlayer::getUUID);
			glassesOnDoll();
			post(doll, Phase2Suits.MARK_43, 150_000, at(62.7, 0, 0.2), 180);
			Mob husk = mob(EntityTypes.POLAR_BEAR, 60.5, -10.5, 22); // no monster: a suit on guard would not wait for the order
			level(l -> {
				husk.setYBodyRot(0);
				return 0;
			});
			film(77, 3.6, -6, 60.5, 2.8, -6, 52);
			Film film = Film.start(ctx, "attaquer").roll(8);
			level(l -> SuitOrders.give(l, doll, at(60.5, 0, 0.5), Phase2Suits.MARK_43, Kind.ATTACK, husk));
			film.until(170, () -> level(l -> !husk.isAlive())).roll(24).stop();
		});
		film("rentrer", () -> {
			set(63.5, 0.5, -135);
			UUID doll = dolls(ServerPlayer::getUUID);
			glassesOnDoll();
			station(near, doll, null, 0);
			post(doll, Phase2Suits.MARK_43, 150_000, at(66.5, 0, -2.5), 90);
			film(56.8, 1.9, -5.8, 66.5, 1, -2.5, 60);
			Film film = Film.start(ctx, "rentrer").roll(8);
			level(l -> SuitOrders.home(l, doll, at(60.5, 0, 0.5), null));
			film.until(240, () -> {
				ctx.runOnClient(GuardScenes::turn);
				return isHome(near);
			}).roll(24).stop();
		});
	}

	private void glassesOnDoll() {
		doll(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
	}
}
