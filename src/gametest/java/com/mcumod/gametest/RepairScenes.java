package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

/** A station that repairs the suit in it: what that takes, why it stops, and what is asked of the assistant about it. */
final class RepairScenes extends HeroScenes {

	private static final Item METAL = Phase1Items.GOLD_TITANIUM_INGOT;

	/** The station, and what stands against its side. */
	private final BlockPos at, chest;

	private RepairScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		at = new BlockPos(60, y, -4);
		chest = at.west();
	}

	static void play(ClientGameTestContext ctx) {
		String part = Played.part("");
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			RepairScenes scenes = new RepairScenes(ctx, sp, ground);
			scenes.stage();
			if (part.isEmpty() || part.equals("rules")) scenes.rules();
			if (part.equals("look")) scenes.look();
			if (part.equals("films") || part.equals("film")) scenes.film();
			if (part.isEmpty() || part.equals("rules")) scenes.beforeStopping();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		if (part.isEmpty() || part.equals("rules")) try (TestSingleplayerContext sp = save.open()) {
			RepairScenes scenes = new RepairScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ rules

	private void rules() {
		workshop(0.5, 100_000, 0);
		check("a suit of nanites has no place in a station: nothing repairs it twice", !Phase3Suits.MARK_50.isAutonomous() && !Phase3Suits.MARK_85.isAutonomous());
		bringsCurrent(2_000);
		int before = wear();
		ctx.waitTicks(40); // on purpose: nothing may happen: there is no state to wait for
		check("no chest: it charges and repairs nothing", wear() == before && charge() == 102_000);

		stock("chest", METAL, 8);
		until(60, () -> overlay().contains("no current"));
		check("metal and no current: no ingot is taken, and it says so: " + overlay(), ingots() == 8 && wear() == before && overlay().contains("no current"));
		answers("repair the mark 43", "no current in the station");

		bringsCurrent(1_000);
		check("it repairs on its own", until(100, () -> wear() < before));
		check("the client knows which piece", until(40, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof SuitStationBlockEntity s && s.repairing() != null)));
		check("one ingot at a time: " + ingots(), ingots() == 7);
		full(); // for as long as the answer takes
		answers("repair the mark 43", "is being repaired");
		until(100, () -> energy() == 0);
		long charged = charge();
		for (int i = 0; i < 100; i++) {
			bringsCurrent(40); // what a palladium generator gives
			ctx.waitTicks(1);
		}
		until(100, () -> energy() == 0);
		charged = charge() - charged;
		check("half of it goes to the battery: " + charged + " of 4000", Math.abs(charged - 2_000) <= 100);
		until(60, () -> !repairs());
		int stopped = wear();
		ctx.waitTicks(40); // on purpose: long enough for it to have gone on
		check("the current is gone: it stops", wear() == stopped && !repairs());

		// The chest goes, with the ingots in it: what was left of the last one is still used, and nothing more.
		full();
		command("setblock " + place(chest) + " air");
		check("without its chest it stops, and says of what: " + overlay(), until(1200, () -> {
			bringsCurrent(1_000);
			return overlay().contains("Gold-Titanium");
		}));
		charge(StarkPower.SUIT_CAPACITY); // the battery would go on
		bringsCurrent(1_000);
		stopped = wear();
		long stored = energy();
		ctx.waitTicks(40); // on purpose: long enough for it to have gone on
		check("then no wear and no current moves", stopped == wear() && energy() == stored && stopped > 0);
		answers("repair the mark 43", "Its station is out of this: Gold-Titanium");
		command("kill @e[type=minecraft:item]");

		// Wrong metal, a hopper, then a barrel underneath.
		stock("chest", Phase1Items.TITANIUM_INGOT, 8);
		answers("repair my suits", "out of this");
		check("not with another metal", countIn(chest, Phase1Items.TITANIUM_INGOT) == 8);
		command("setblock " + place(chest) + " air");
		command("kill @e[type=minecraft:item]");
		stock("hopper", METAL, 8);
		answers("repair my suits", "out of this");
		check("a hopper is left alone", ingots() == 8 && wear() == stopped);
		command("setblock " + place(chest) + " air");
		command("kill @e[type=minecraft:item]");
		command("setblock " + place(at.below()) + " barrel");
		put(at.below(), METAL, 8);
		int left = wear();
		bringsCurrent(1_000);
		check("a barrel underneath will do", until(100, () -> wear() < left) && countIn(at.below(), METAL) == 7);

		whole();
		low();
		calledBack();
		broken();
	}

	/** To the end: what it took in all. */
	private void whole() {
		workshop(0.9, StarkPower.SUIT_CAPACITY, 16);
		int wear = wear();
		long spent = 0;
		for (int i = 0; i < 2000 && wear() > 0; i++) {
			spent += bringsCurrent(40);
			ctx.waitTicks(1);
		}
		spent -= energy();
		check("as new, " + wear + " points for " + spent + " FE", wear() == 0 && spent > 41_000 && spent < 45_500);
		check("with " + (16 - ingots()) + " ingots, one a piece", 16 - ingots() == 4);
		answers("repair the mark 43", "as good as new");
		answers("repair my suits", "nothing to repair");
		answers("repair the mark 50", "does not go anywhere on its own");
	}

	/** The battery first. */
	private void low() {
		workshop(0.5, 1_000, 8);
		int wear = wear();
		bringsCurrent(10_000);
		until(20, () -> level(l -> ((SuitStationBlockEntity) l.getBlockEntity(at)).hasCurrent(l))); // it finds out on its next tick
		answers("repair the mark 43", "is charging first");
		until(200, () -> energy() == 0);
		check("under 20 % all of it goes to the battery: " + charge(), wear() == wear && charge() == 11_000 && ingots() == 8);
		charge(StarkPower.SUIT_CAPACITY / 5);
		bringsCurrent(1_000);
		check("from 20 % on both have some", until(100, () -> wear() < wear));
	}

	/** One that stands guard outside. */
	private void calledBack() {
		workshop(0.5, 150_000, 8);
		full();
		until(100, this::repairs);
		server(p -> Stations.of(p.level()).call(p, Phase2Suits.MARK_43));
		check("it leaves for its owner", until(300, () -> level(l -> !l.getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved() && !e.isBusy()).isEmpty())));
		int ingots = ingots();
		ctx.waitTicks(40); // on purpose: long enough for it to have gone on
		check("nothing is used while it is away", ingots() == ingots && !repairs());
		answers("repair the mark 43", "going back to its station for repairs");
		check("it is back in its station", until(600, () -> level(l -> l.getBlockEntity(at) instanceof SuitStationBlockEntity s && s.isWhole())));
		full(); // the battery had all there was
		check("and it is repaired", until(100, this::repairs));
	}

	/** In the middle of it, with an ingot begun. */
	private void broken() {
		workshop(0.5, 150_000, 8);
		full();
		int before = wear();
		until(200, () -> wear() < before - 20);
		int wear = wear(), ingots = ingots();
		level(l -> l.destroyBlock(at, true));
		until(20, () -> !pieces().isEmpty());
		List<ItemStack> fell = pieces();
		int then = fell.stream().mapToInt(ItemStack::getDamageValue).sum();
		check("broken midway: " + fell.size() + " pieces on the ground, the rest of the ingot in them (" + wear + " then " + then + ")", fell.size() == 4 && then <= wear && then > 0);
		check("and the chest has the others", ingots() == ingots && ingots == 7);
	}

	private void beforeStopping() {
		workshop(0.5, 150_000, 8);
		full();
		int before = wear();
		until(200, () -> wear() < before - 20);
		check("an ingot is begun when the world is left", ingots() == 7);
	}

	private void afterStopping() {
		sp.getConnection().waitForChunksRender();
		check("the ingot that was begun is still there: it goes on without another", ingots() == 7 && wear() > 0);
		int before = wear();
		charge(StarkPower.SUIT_CAPACITY);
		full();
		check("and it is repaired again", until(100, () -> wear() < before - 5) && ingots() == 7);
	}

	// ------------------------------------------------------------------------------------------------ pictures

	/** A piece at a time, by day then at dusk. */
	private void look() {
		for (String time : List.of("noon", "13800")) {
			command("time set " + time);
			for (SuitPiece piece : SuitPiece.values()) {
				workshop(0, StarkPower.SUIT_CAPACITY, 8);
				level(l -> {
					ItemStack stack = ((SuitStationBlockEntity) l.getBlockEntity(at)).piece(piece);
					stack.setDamageValue((int) (stack.getMaxDamage() * 0.9));
					return 0;
				});
				full();
				until(100, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof SuitStationBlockEntity s && s.repairing() == piece));
				camera();
				shot(time + "_" + piece.name().toLowerCase(java.util.Locale.ROOT));
				FixedCamera.leave(ctx);
			}
		}
	}

	private void film() {
		workshop(0.1, StarkPower.SUIT_CAPACITY, 8);
		command("time set 13000");
		camera();
		Film film = Film.start(ctx, "reparation").roll(10);
		full();
		film.until(500, () -> wear() == 0).roll(20).stop();
		FixedCamera.leave(ctx);
	}

	private void camera() {
		FixedCamera.place(ctx, new Vec3(62.4, y + 1.7, -0.6), new Vec3(60.4, y + 1.1, -3.5), 50);
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("gamemode survival @a");
		command("time set noon");
		ctx.runOnClient(mc -> {
			ClientSettings.get().assistant = Assistant.JARVIS;
			ClientSettings.get().listening = false;
			ModLanguage.choose("en_us");
		});
	}

	/** A Mark 43 worn that much in a new station, and that many ingots in a chest against it, if any. */
	private void workshop(double worn, long charge, int ingots) {
		level(l -> {
			if (l.getBlockEntity(at) instanceof SuitStationBlockEntity station) for (SuitPart part : SuitPart.values()) while (!station.release(part).isEmpty()) ;
			l.removeBlock(at, false);
			return 0;
		});
		for (BlockPos each : List.of(chest, at.below())) command("setblock " + place(each) + (each.equals(chest) ? " air" : " stone"));
		command("kill @e[type=!minecraft:player]");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			p.getInventory().clearContent();
			Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET)));
		});
		command("tp @a 60.5 " + y + " 1.5 180 10");
		until(60, () -> Math.abs(playerZ() - 1.5) < 0.1);
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StarkBlocks.STATION));
			p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false)));
		});
		if (ingots > 0) stock("chest", METAL, ingots);
		SuitDefinition suit = Phase2Suits.MARK_43;
		server(p -> {
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack stack = new ItemStack(Phase1Items.piece(suit, piece));
				stack.setDamageValue((int) (stack.getMaxDamage() * worn));
				SuitCharge.set(stack, charge);
				pieces.add(stack);
			}
			if (!((SuitStationBlockEntity) p.level().getBlockEntity(at)).accept(p.getUUID(), pieces)) McuMod.LOGGER.error("[check] FAIL the station refused the suit");
		});
		until(60, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof SuitStationBlockEntity s && s.isWhole()));
	}

	private static String place(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	private void stock(String block, Item item, int count) {
		command("setblock " + place(chest) + " " + block);
		put(chest, item, count);
	}

	private void put(BlockPos where, Item item, int count) {
		level(l -> {
			((Container) l.getBlockEntity(where)).setItem(0, new ItemStack(item, count));
			return 0;
		});
	}

	private int countIn(BlockPos where, Item item) {
		return level(l -> l.getBlockEntity(where) instanceof Container there ? there.countItem(item) : 0);
	}

	private int ingots() {
		return countIn(chest, METAL);
	}

	/** Through the socket at its back, as a cable does. @return what went in */
	private long bringsCurrent(long fe) {
		return level(l -> {
			EnergyStorage socket = EnergyStorage.SIDED.find(l, at, Direction.NORTH);
			try (Transaction transaction = Transaction.openOuter()) {
				long in = socket.insert(fe, transaction);
				transaction.commit();
				return in;
			}
		});
	}

	private void full() {
		bringsCurrent(StarkPower.STATION_CAPACITY);
	}

	private long energy() {
		return station(SuitStationBlockEntity::energy);
	}

	private long charge() {
		return station(s -> SuitCharge.get(s.chest()));
	}

	private void charge(long charge) {
		station(s -> {
			SuitCharge.set(s.chest(), charge);
			return 0;
		});
	}

	/** Points, over the whole suit. */
	private int wear() {
		return station(s -> {
			int wear = 0;
			for (SuitPiece piece : SuitPiece.values()) wear += s.piece(piece).getDamageValue();
			return wear;
		});
	}

	private boolean repairs() {
		return station(s -> s.repairing() != null);
	}

	private List<ItemStack> pieces() {
		return level(l -> l.getEntities(EntityTypes.ITEM, e -> !e.isRemoved()).stream().map(ItemEntity::getItem).filter(stack -> StationScenes.one(stack) > 0).toList());
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T station(Function<SuitStationBlockEntity, T> what) {
		return level(l -> what.apply((SuitStationBlockEntity) l.getBlockEntity(at)));
	}

	private String overlay() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof net.minecraft.network.chat.Component text ? text.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** Typed, as a player does. */
	private void answers(String sentence, String part) {
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
		String[] said = {null};
		boolean right = until(100, () -> {
			String now = ctx.computeOnClient(mc -> AssistantHud.last());
			if (now != null) said[0] = now;
			return said[0] != null && said[0].contains(part);
		});
		check("\"" + sentence + "\": " + said[0], right);
	}
}
