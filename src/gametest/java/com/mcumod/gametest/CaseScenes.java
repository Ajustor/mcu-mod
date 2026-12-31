package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.CaseStep;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.CaseRig;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Mark V suitcase becoming the armour of whoever plays, and the other way round, whatever happens half way. The pieces are counted at the
 * end of every tick of the server, in every land. Parts of {@code carriers}: case, save. Its films are with the others, see {@link SuitUpScenes}.
 */
final class CaseScenes extends HeroScenes {

	private static final int SUIT = 4, HALF = 30;
	/** Looked at every tick of the server: the pieces there were, those in the air, and the tick each was first worn on. */
	private static volatile int least, most, flown, tick;
	private static final Map<SuitPiece, Integer> WORN = new TreeMap<>();
	/** Those there are: one that has gone after its owner is out of sight until the ground is there. */
	private static final Set<SuitCarrier> CARRIERS = new HashSet<>();
	/** Looked at every tick of the client: what one is, one thing after the other, how far the clock went at a time, and how big the plates got. */
	private static final List<String> SEEN = new ArrayList<>();
	/** The same tick by tick, for the log when it is not what it should be. */
	private static final List<String> TICKS = new ArrayList<>();
	private static float clock, fastest, back, biggest;
	private static boolean watching;

	private CaseScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if (!watching) {
			ServerTickEvents.END_SERVER_TICK.register(CaseScenes::look);
			ClientTickEvents.START_CLIENT_TICK.register(CaseScenes::look); // what came over the network has been read, and nothing has ticked yet
			ClientTickEvents.END_CLIENT_TICK.register(CaseScenes::look);
		}
		watching = true;
		boolean stops = "save".equals(Played.part());
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			CaseScenes scenes = new CaseScenes(ctx, sp, ground);
			scenes.stage();
			if (stops) scenes.half(false);
			else scenes.checks();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		if (stops) {
			try (TestSingleplayerContext sp = save.open()) {
				CaseScenes scenes = new CaseScenes(ctx, sp, ground);
				scenes.failures = failures;
				scenes.afterStopping(false);
				scenes.half(true);
				failures = scenes.failures;
				save = sp.getWorldSave();
			}
			try (TestSingleplayerContext sp = save.open()) {
				CaseScenes scenes = new CaseScenes(ctx, sp, ground);
				scenes.failures = failures;
				scenes.afterStopping(true);
				failures = scenes.failures;
			}
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ every tick

	private static int one(ItemStack stack) {
		int n = Phase1Items.SUITS.get(Phase1Suits.MARK_V.id()).containsValue(stack.getItem()) ? stack.getCount() : 0;
		for (ItemStack in : SuitCarrierItem.contents(stack)) n += one(in);
		return n;
	}

	private static int everywhere(MinecraftServer server) {
		int n = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += one(p.getInventory().getItem(i));
			for (SuitPiece piece : SuitPiece.values()) n += one(UnderSuit.get(p, piece));
		}
		for (ServerLevel level : server.getAllLevels()) for (Entity e : level.getAllEntities()) {
			if (e instanceof SuitCarrier carrier) CARRIERS.add(carrier);
			if (e instanceof FlyingSuitPiece piece) n += one(piece.getItem());
			if (e instanceof ItemEntity item) n += one(item.getItem());
		}
		CARRIERS.removeIf(carrier -> carrier.isRemoved() || carrier.level().getServer() != server);
		for (SuitCarrier carrier : CARRIERS) for (ItemStack held : carrier.held()) n += one(held);
		return n;
	}

	private static void look(MinecraftServer server) {
		int n = everywhere(server);
		least = Math.min(least, n);
		most = Math.max(most, n);
		tick++;
		for (Entity e : server.overworld().getAllEntities()) if (e instanceof FlyingSuitPiece) flown++;
		if (server.getPlayerList().getPlayers().isEmpty()) return;
		ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
		for (SuitPiece piece : SuitPiece.values()) if (has(p, piece)) WORN.putIfAbsent(piece, tick);
	}

	private static boolean has(Player p, SuitPiece piece) {
		return p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase1Suits.MARK_V, piece));
	}

	private static int on(Player p) {
		int n = 0;
		for (SuitPiece piece : SuitPiece.values()) if (has(p, piece)) n++;
		return n;
	}

	private static void look(Minecraft mc) {
		if (mc.player == null) return;
		CasePose.Frame frame = CaseStep.frame(mc.player, 0f);
		int on = on(mc.player);
		String now = frame != null ? "unfolding" : on == SUIT ? "worn" : on == 0 ? "bare" : "in pieces";
		if (SEEN.isEmpty() || !SEEN.getLast().equals(now)) SEEN.add(now);
		StringBuilder there = new StringBuilder();
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SuitCarrier carrier) there.append(' ').append(carrier.getId()).append(" on ").append(carrier.wearerId()).append(" at ").append(carrier.played(0f));
		TICKS.add(mc.level.getGameTime() + " " + now + (frame == null ? "" : " " + frame.t) + " x " + mc.player.getBlockX() + (mc.level.getChunkSource().hasChunk(mc.player.chunkPosition().x(), mc.player.chunkPosition().z()) ? "" : " no ground") + (mc.gui.screen() == null ? "" : " " + mc.gui.screen().getClass().getSimpleName()) + " [" + there + "]");
		if (frame == null) {
			clock = -1f;
			return;
		}
		if (clock >= 0f) {
			fastest = Math.max(fastest, Math.abs(frame.t - clock));
			back = Math.max(back, frame.storing ? frame.t - clock : clock - frame.t);
		}
		clock = frame.t;
		for (CaseRig.Plate plate : CaseRig.plates()) for (Vector3f side : new Vector3f[]{new Vector3f(1f, 0f, 0f), new Vector3f(0f, 1f, 0f), new Vector3f(0f, 0f, 1f)}) {
			biggest = Math.max(biggest, plate.place(frame.t).transformDirection(side).length());
		}
	}

	private void watch() {
		server(p -> {
			least = most = SUIT;
			flown = tick = 0;
			WORN.clear();
		});
		ctx.runOnClient(mc -> {
			SEEN.clear();
			TICKS.clear();
			clock = -1f;
			fastest = back = biggest = 0f;
		});
	}

	/** @param seen what one was in turn, or null when it does not matter */
	private void whole(String what, List<String> seen) {
		whole(what, seen, 1.01f);
	}

	private void whole(String what, List<String> seen, float jump) {
		if (seen != null && !soon(60, () -> ctx.computeOnClient(mc -> SEEN.getLast().equals(seen.getLast())))) McuMod.LOGGER.info("[check] note: {} it is still not over", what);
		ctx.waitTicks(10); // whatever would still come after it
		int now = sp.getServer().computeOnServer(CaseScenes::everywhere);
		check(what + ": four pieces at every tick (" + least + " to " + most + "), none in the air", least == SUIT && most == SUIT && now == SUIT && flown == 0);
		List<String> was = ctx.computeOnClient(mc -> List.copyOf(SEEN));
		if (seen != null && jump > 2f) McuMod.LOGGER.info("[check] note: {} it was out of sight for {} looks, {} of them without the ground", what, ctx.computeOnClient(mc -> TICKS.stream().filter(t -> t.contains("unfolding") && t.endsWith("[]")).count()), ctx.computeOnClient(mc -> TICKS.stream().filter(t -> t.contains("no ground")).count()));
		if (seen != null && (!was.equals(seen) || back > 0.01f)) McuMod.LOGGER.info("[check] note: tick by tick {}", (Object) ctx.computeOnClient(mc -> String.join(", ", TICKS)));
		if (seen != null) check(what + ": nothing else is seen on the way " + was + ", " + fastest + " tick at a time", was.equals(seen) && fastest <= jump + Rough.leap());
		if (seen != null) check(what + ": it never steps back (" + back + ")", back < 0.01f);
	}

	private static final List<String> UP = List.of("bare", "unfolding", "worn"), DOWN = List.of("worn", "unfolding", "bare");

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "show_advancement_messages false", "send_command_feedback false", "immediate_respawn true", "natural_health_regeneration false")) command("gamerule " + rule);
		command("time set 4000");
		command("gamemode survival @a");
		command("fill 40 " + (y - 1) + " -20 80 " + (y - 1) + " 20 minecraft:light_gray_concrete");
	}

	/** The case in one's hand, with the suit in it. */
	private void ready() {
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(new ItemStack(Phase2Items.MARK_5_CASE)));
			p.setItemInHand(InteractionHand.MAIN_HAND, full());
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(5);
	}

	private static ItemStack full() {
		ItemStack suitcase = new ItemStack(Phase2Items.MARK_5_CASE);
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET)) pieces.add(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_V, piece)));
		suitcase.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
		return suitcase;
	}

	/** Already on. */
	private void readyWorn() {
		ready();
		server(p -> {
			dress(p, Phase1Suits.MARK_V);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.MARK_5_CASE));
		});
		ctx.waitTicks(10);
	}

	private void use() {
		ctx.getInput().pressKey(options -> options.keyUse);
	}

	private boolean worn() {
		return test(p -> on(p) == SUIT);
	}

	private boolean stored() {
		return test(p -> on(p) == 0 && SuitCarrierItem.contents(p.getMainHandItem()).size() == SUIT);
	}

	private boolean busy() {
		return test(SuitCarrier::isPlaying);
	}

	private int carriers() {
		return sp.getServer().computeOnServer(s -> {
			everywhere(s);
			return CARRIERS.size();
		});
	}

	private Vec3 me() {
		return ctx.computeOnClient(mc -> mc.player.position());
	}

	private float[] turned() {
		return ctx.computeOnClient(mc -> new float[]{mc.player.getYRot(), mc.player.getXRot(), mc.player.yBodyRot});
	}

	/** Keys of all kinds are held meanwhile, and the mouse moves. */
	private void stays(String what) {
		soon(20, () -> ctx.computeOnClient(mc -> CaseStep.holds(mc.player))); // before that, their game does not know yet
		Vec3 from = me();
		float[] before = turned();
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.getInput().holdKey(Keys.JUMP);
		double far = 0, up = 0;
		float body = 0f, set = 0f;
		for (int i = 0; i < 50; i++) {
			if (i % 5 == 0) ctx.getInput().moveCursor(90, i < 25 ? 20 : -20);
			ctx.waitTicks(1);
			Vec3 now = me();
			far = Math.max(far, now.subtract(from).horizontalDistance());
			up = Math.max(up, Math.abs(now.y - from.y));
			if (i == 5) set = turned()[2];
			if (i >= 5 && i < 12) body = Math.max(body, Math.abs(turned()[2] - set));
		}
		float[] after = turned();
		check(what + ": neither a step nor a jump (" + far + ", " + up + ")", far < 0.01 && up < 0.01);
		check(what + ": one looks around freely (" + (after[0] - before[0]) + ")", Math.abs(after[0] - before[0]) > 60f);
		if (what.equals("unfolding")) check("the body does not turn as long as the case is on the ground (" + body + ")", body < 0.01f);
		until(30, () -> !busy());
		from = me();
		Vec3 stood = from;
		soon(60, () -> me().subtract(stood).horizontalDistance() > 0.5);
		check(what + ": then one walks again", me().subtract(from).horizontalDistance() > 0.5);
		ctx.getInput().releaseKey(Keys.FORWARD);
		ctx.getInput().releaseKey(Keys.JUMP);
		ctx.waitTicks(15);
	}

	// ------------------------------------------------------------------------------------------------ checks

	private void checks() {
		ready();
		watch();
		use();
		stays("unfolding");
		check("worn", worn() && carriers() == 0);
		whole("putting it on", UP);
		Map<SuitPiece, Integer> when = sp.getServer().computeOnServer(s -> new TreeMap<>(WORN));
		check("the legs, the chest, the boots, then the helmet are worn once they are shut " + when, when.size() == SUIT && when.get(SuitPiece.LEGS) < when.get(SuitPiece.CHEST) && when.get(SuitPiece.CHEST) < when.get(SuitPiece.BOOTS) && when.get(SuitPiece.BOOTS) < when.get(SuitPiece.HELMET));
		check("no plate gets bigger than it is (" + biggest + ")", biggest > 0.99f && biggest < 1.001f);
		watch();
		use();
		ctx.waitTicks(2);
		check("stored at once", soon(10, () -> stored() && busy()));
		stays("storing");
		whole("storing it", DOWN);
		check("the case is in hand again", stored() && carriers() == 0);

		ready();
		watch();
		use();
		ctx.waitTicks(HALF);
		// Of the whole bar: each piece that closes makes it longer, and what is left in it as well.
		float[] left = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			float before = p.getHealth() / p.getMaxHealth();
			p.hurtServer(p.level(), p.damageSources().generic(), 4f);
			return new float[]{before, p.getHealth() / p.getMaxHealth()};
		});
		use();
		tap(Keys.SLOT_5, 2);
		check("one can be hurt meanwhile", left[1] < left[0] && soon(20, () -> Math.abs(ctx.computeOnClient(mc -> mc.player.getHealth() / mc.player.getMaxHealth()) - left[1]) < 0.01f));
		check("neither the case nor the key does anything meanwhile", busy() && test(p -> !SuitCarrierItem.isLoaded(p.getMainHandItem())));
		check("worn all the same", until(60, this::worn));
		ctx.waitTicks(15);
		whole("hurt half way", UP);

		for (boolean storing : new boolean[]{false, true}) {
			String way = storing ? "storing" : "unfolding";
			half(way + ", killed");
			command("kill @a");
			ctx.waitTicks(30);
			whole("killed while " + way, null);
			check("killed while " + way + ": all of it is on the ground", sp.getServer().computeOnServer(s -> {
				int n = 0;
				for (Entity e : s.overworld().getAllEntities()) if (e instanceof ItemEntity item) n += one(item.getItem());
				return n;
			}) == SUIT && carriers() == 0);

			command("execute in minecraft:the_nether run forceload add 180 20 190 30");
			ctx.waitTicks(20);
			half(way);
			command("execute in minecraft:the_nether run fill 180 99 20 190 99 30 minecraft:stone");
			command("execute in minecraft:the_nether run fill 180 100 20 190 104 30 minecraft:air");
			command("execute in minecraft:the_nether run tp @a 185.5 100 25.5");
			check("into another land while " + way + ": " + (storing ? "in the case" : "worn"), until(120, () -> (storing ? stored() : worn()) && carriers() == 0));
			whole("into another land while " + way, null);
			command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5");
			ctx.waitTicks(20);

			half(way);
			command("tp @a 460.5 " + (y + 1) + " 0.5");
			check("sent far away while " + way + ": " + (storing ? "in the case" : "worn"), until(120, () -> (storing ? stored() : worn()) && carriers() == 0));
			ctx.waitTicks(10);
			whole("sent far away while " + way, storing ? DOWN : UP, 6f); // the ground there takes a moment, and so does the clock

			half(way);
			command("kill @e[type=mcu:suit_carrier]");
			ctx.waitTicks(2);
			check("its entity destroyed while " + way + ": " + (storing ? "in the case" : "worn"), soon(20, () -> storing ? stored() : worn()));
			ctx.waitTicks(10);
			whole("its entity destroyed while " + way, storing ? DOWN : UP);
		}

		ready();
		server(p -> {
			for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).isEmpty()) p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
		});
		watch();
		use();
		ctx.waitTicks(90);
		check("what was worn waits underneath, the inventory full", soon(100, () -> worn() && test(p -> UnderSuit.get(p, SuitPiece.CHEST).is(Items.IRON_CHESTPLATE) && UnderSuit.get(p, SuitPiece.BOOTS).is(Items.IRON_BOOTS))));
		use();
		ctx.waitTicks(90);
		check("and is worn again", soon(100, () -> stored() && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE) && p.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS))));
		whole("over armour", null);

		command("fill 58 " + y + " -2 63 " + (y + 3) + " 3 minecraft:water");
		ready();
		watch();
		use();
		check("in water it unfolds too", until(90, this::worn));
		ctx.waitTicks(15);
		whole("in water", UP);
		command("fill 58 " + y + " -2 63 " + (y + 3) + " 3 minecraft:air");
		ready();
		watch();
		command("tp @a 60.5 " + (y + 14) + " 0.5 180 0");
		command("effect give @a minecraft:slow_falling 10 0 true");
		ctx.waitTicks(3);
		use();
		check("in the air it unfolds too", until(90, this::worn));
		ctx.waitTicks(15);
		whole("in the air", UP);
		command("effect clear @a");
		away();
	}

	/** Putting it on or storing it, half way. */
	private void half(String way) {
		if (way.startsWith("storing")) readyWorn();
		else ready();
		watch();
		use();
		ctx.waitTicks(HALF);
	}

	/** Somebody else leaves the game half way, then comes back. */
	private void away() {
		command("clear @a");
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = Doll.join(s);
			doll.teleportTo(64.5, y, 0.5);
			HeroPowers.grantPath(doll, IronManAbilities.PATH);
			doll.setItemInHand(InteractionHand.MAIN_HAND, full());
		});
		ctx.waitTicks(20);
		sp.getServer().runOnServer(s -> Doll.with(s, p -> SuitCarrierItem.toggle(p, p.getMainHandItem())));
		ctx.waitTicks(48);
		int[] worn = {0};
		sp.getServer().runOnServer(s -> Doll.with(s, p -> {
			worn[0] = on(p);
			s.getPlayerList().remove(p);
		}));
		ctx.waitTicks(100);
		int waits = sp.getServer().computeOnServer(s -> {
			for (Entity e : s.overworld().getAllEntities()) if (e instanceof SuitCarrier carrier) return carrier.held().size();
			return -1;
		});
		check("gone from the game half way, the case waits there with the rest (" + worn[0] + " worn, " + waits + " in it)", worn[0] > 0 && worn[0] + waits == SUIT);
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = Doll.join(s);
			// Whoever really logs in is read from their file first.
			doll.load(TagValueInput.create(ProblemReporter.DISCARDING, s.registryAccess(), s.getPlayerList().loadPlayerData(doll.nameAndId()).orElseThrow()));
			doll.teleportTo(66.5, y, 0.5);
		});
		ctx.waitTicks(60);
		int back = sp.getServer().computeOnServer(s -> on(s.getPlayerList().getPlayerByName(Doll.NAME)));
		check("back in the game, the rest closes on them (" + back + ")", back == SUIT && carriers() == 0);
	}

	/** The game is left half way. */
	private void half(boolean storing) {
		half(storing ? "storing" : "unfolding");
		check("the game stops half way, " + (storing ? "storing" : "unfolding"), busy());
	}

	private void afterStopping(boolean storing) {
		sp.getConnection().waitForChunksRender();
		check("after the restart: " + (storing ? "in the case" : "worn"), until(120, () -> (storing ? stored() : worn()) && carriers() == 0));
		ctx.waitTicks(10);
		int now = sp.getServer().computeOnServer(CaseScenes::everywhere);
		check("after the restart: four pieces (" + now + ")", now == SUIT);
		check("after the restart: nothing holds one any more", ctx.computeOnClient(mc -> !CaseStep.holds(mc.player)));
	}
}
