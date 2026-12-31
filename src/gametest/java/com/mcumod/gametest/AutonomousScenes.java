package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.SuitTask.Doing;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The suits that go on their own, told what to do as an order would. The parts are counted at the end of every tick, whatever happens to them. */
final class AutonomousScenes extends HeroScenes {

	private static final int SUIT = 8;
	/** Looked at every tick of the server: parts there were, what the suit did, and how often it was in a wall. */
	private static volatile int least, most, buried;
	private static volatile double fastest;
	private static final Set<Mode> DID = java.util.Collections.synchronizedSet(EnumSet.noneOf(Mode.class));
	private static volatile String where = "";
	private static boolean watching;
	/** The camera turns to the suit; or goes along with it too, a little aside, and sees whom it fights. */
	private static volatile boolean tracks, goesAlong;
	/** Where that is by now: the server puts it back where it was from time to time. */
	private static Vec3 camera;

	private AutonomousScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if (!watching) {
			ServerTickEvents.END_SERVER_TICK.register(server -> look(server.overworld()));
			ClientTickEvents.END_CLIENT_TICK.register(AutonomousScenes::turnCamera);
		}
		watching = true;
		int ground, failures;
		TestWorldSave save;
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			AutonomousScenes scenes = new AutonomousScenes(ctx, sp, ground);
			scenes.stage();
			if (part.isEmpty() || part.equals("steps")) scenes.steps();
			if (part.isEmpty() || part.equals("guard")) scenes.guard();
			if (part.isEmpty() || part.equals("flight")) scenes.flight();
			if (part.isEmpty() || part.equals("narrow")) scenes.narrow();
			if (part.isEmpty() || part.equals("fight")) scenes.fight();
			if (part.isEmpty() || part.equals("empty")) scenes.empty();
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
			AutonomousScenes scenes = new AutonomousScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	/** One that looks behind it for as long as it stands, as they do now and then. */
	private static volatile SuitSentry behind;

	private static void look(ServerLevel level) {
		int n = StationScenes.carried(level);
		least = Math.min(least, n);
		most = Math.max(most, n);
		for (SuitSentry suit : level.getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved())) {
			DID.add(suit.mode());
			if (suit == behind) {
				if (suit.mode() == Mode.GROUND) suit.setYHeadRot(suit.getYRot() + 170);
				else behind = null;
			}
			fastest = Math.max(fastest, suit.position().distanceTo(new Vec3(suit.xo, suit.yo, suit.zo)));
			if (level.noCollision(suit, suit.getBoundingBox().deflate(0.06))) continue;
			buried++;
			where = suit.mode() + " at " + suit.position();
		}
	}

	private static void turnCamera(Minecraft mc) {
		if (!tracks || mc.level == null || !(mc.getCameraEntity() instanceof Entity eye) || eye == mc.player) return;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof SuitSentry suit)) continue;
			Vec3 seen = suit.look(1f).at().add(0, suit.mode() == Mode.APART ? 0.3 : 1, 0);
			if (goesAlong && suit.aimed(1f) != null) {
				Vec3 back = seen.subtract(suit.aimed(1f)).multiply(1, 0, 1).normalize().yRot(1.4f).scale(4.4), from = camera = camera == null ? eye.position() : camera.lerp(seen.add(back).add(0, -0.4, 0), 0.25);
				eye.setPos(from);
				eye.xo = eye.xOld = from.x;
				eye.yo = eye.yOld = from.y;
				eye.zo = eye.zOld = from.z;
				seen = seen.lerp(suit.aimed(1f), 0.35);
			}
			Vec3 way = seen.subtract(eye.getEyePosition());
			float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
			eye.setYRot(eye.getYRot() + 0.35f * Mth.wrapDegrees(yaw - eye.getYRot()));
			eye.setXRot(eye.getXRot() + 0.35f * (pitch - eye.getXRot()));
			eye.yRotO = eye.getYRot();
			eye.xRotO = eye.getXRot();
			eye.setYHeadRot(eye.getYRot());
			if (eye instanceof LivingEntity body) body.yHeadRotO = eye.getYRot();
			return;
		}
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("gamerule immediate_respawn true");
		command("gamerule mob_griefing false");
		command("gamemode survival @a");
		command("time set noon");
		clean();
	}

	private void clean() {
		tracks = goesAlong = false;
		command("kill @e[type=!minecraft:player]");
		command("kill @e[type=minecraft:item]");
		fill(35, 0, -62, 85, 14, 12, "air");
		fill(35, -1, -62, 85, -1, 12, "grass_block");
		server(p -> {
			reset(p);
			p.getInventory().clearContent();
			for (GearSlot slot : GearSlot.values()) if (slot != GearSlot.REACTOR) Gear.set(p, slot, ItemStack.EMPTY);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
		});
		stand(60.5, 6.5, 180, 5);
		refill();
		ctx.waitTicks(2);
		start(0);
	}

	private void start(int suits) {
		least = most = suits * SUIT;
		buried = 0;
		fastest = 0;
		DID.clear();
	}

	/** Relative to the ground, in as many commands as it takes. */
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

	private Vec3 at(double x, double up, double z) {
		return new Vec3(x, y + up, z);
	}

	/** Out of nowhere, for one who has not worn it. */
	private SuitSentry post(SuitDefinition suit, long charge, Vec3 at, float yaw) {
		SuitSentry sentry = level(l -> {
			ServerPlayer p = l.players().getFirst();
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(l, suit, piece, charge));
			SuitSentry.stand(l, p, pieces, at, yaw);
			SuitSentry made = SuitSentry.left(p, suit);
			made.guard();
			return made;
		});
		start(1);
		ctx.waitTicks(10);
		return sentry;
	}

	private void whole(String what, SuitDefinition suit) {
		int now = level(StationScenes::carried);
		check(what + ": eight parts at every tick (" + least + " to " + most + ", now " + now + ")", least == SUIT && most == SUIT && now == SUIT);
		check(what + ": never in a wall" + (buried == 0 ? "" : ", but " + buried + " times, " + where), buried == 0);
	}

	private boolean intact(SuitDefinition suit, Function<SuitPiece, ItemStack> where) {
		return level(l -> {
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack bare = where.apply(piece).copy();
				SuitCharge.forget(bare);
				if (!ItemStack.matches(bare, StationScenes.marked(l, suit, piece, StarkPower.SUIT_CAPACITY))) return false;
			}
			return true;
		});
	}

	private boolean is(SuitSentry suit, Mode mode) {
		return level(l -> suit.mode() == mode);
	}

	private long charge(SuitSentry suit) {
		return level(l -> SuitCharge.get(suit.getItemBySlot(EquipmentSlot.CHEST)));
	}

	private void charge(SuitSentry suit, long charge) {
		level(l -> {
			SuitCharge.set(suit.getItemBySlot(EquipmentSlot.CHEST), charge);
			return 0;
		});
	}

	private double away(SuitSentry suit, Vec3 from) {
		return level(l -> suit.position().distanceTo(from));
	}

	/** Its task is over, and it is on its feet. */
	private boolean settled(SuitSentry suit) {
		return level(l -> suit.task().kind() == SuitTask.Kind.GUARD && suit.mode() == Mode.GROUND && suit.doing() == Doing.GUARD);
	}

	private String told(SuitSentry suit) {
		return level(l -> suit.task().kind() + ", " + suit.mode() + " at " + suit.position() + ", " + suit.doing());
	}

	private Mob husk(double x, double z, double health) {
		return level(l -> {
			Mob made = EntityTypes.HUSK.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			made.snapTo(x, y, z, 0, 0);
			made.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
			made.setHealth((float) health);
			made.setPersistenceRequired();
			l.addFreshEntity(made);
			return made;
		});
	}

	private void use(SuitSentry suit, boolean crouching) {
		server(p -> {
			p.setShiftKeyDown(crouching);
			p.interactOn(suit, InteractionHand.MAIN_HAND, Vec3.ZERO);
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(2);
	}

	private void press(boolean crouching) {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		ctx.waitTicks(2);
		if (crouching) ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 2);
		if (crouching) ctx.getInput().releaseKey(Keys.SNEAK);
	}

	private boolean wears(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (!(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn) || worn.suit() != suit) return false;
			return true;
		});
	}

	private SuitSentry left(SuitDefinition suit) {
		return level(l -> SuitSentry.left(l.players().getFirst(), suit));
	}

	private void wear(SuitDefinition suit) {
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), StationScenes.marked(p.level(), suit, piece, StarkPower.SUIT_CAPACITY));
		});
		ctx.waitTicks(3);
		start(1);
	}

	private void watch() {
		ctx.runOnClient(mc -> Trajectories.start(List.of()));
	}

	private void smooth(String what) {
		List<String> wrong = ctx.computeOnClient(mc -> Trajectories.stop());
		check(what + ": nothing jumps, vanishes or is seen twice (" + ctx.computeOnClient(mc -> Trajectories.summary()) + ")" + (wrong.isEmpty() ? "" : " " + wrong), wrong.isEmpty());
	}

	// ------------------------------------------------------------------------------------------------ in and out

	private void steps() {
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X)) {
			clean();
			wear(suit);
			press(false);
			check(suit.id() + " opens and stays there", until(80, () -> left(suit) != null) && !wears(suit));
			SuitSentry there = left(suit);
			if (there == null) continue;
			until(100, () -> !level(l -> there.isBusy()));
			check(suit.id() + " stands guard, " + told(there), settled(there));
			check(suit.id() + " is the same as before", intact(suit, piece -> there.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece))));
			ctx.waitTicks(20);
			use(there, false);
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(20);
			shot("a_" + suit.id() + "_open");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			check(suit.id() + " closes on its owner", until(100, () -> wears(suit)) && left(suit) == null);
			whole(suit.id(), suit);
		}
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X)) fromAGantry(suit);
		// The Mark VII has somewhere to go too.
		clean();
		wear(Phase1Suits.MARK_VII);
		server(p -> Gear.set(p, GearSlot.WRISTS, new ItemStack(Phase2Items.MARK_7_BRACELETS)));
		press(false);
		check("with its bracelets the Mark VII goes back into its pod", until(200, () -> test(p -> SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.WRISTS)))) && left(Phase1Suits.MARK_VII) == null);
		ctx.waitTicks(80);
		press(false);
		check("and comes out of it", until(300, () -> wears(Phase1Suits.MARK_VII)));
		ctx.waitTicks(40);
		press(true);
		check("crouching, it stays there as any other", until(80, () -> left(Phase1Suits.MARK_VII) != null) && !wears(Phase1Suits.MARK_VII));
		until(100, () -> !level(l -> left(Phase1Suits.MARK_VII).isBusy()));
		server(p -> p.getMainHandItem().setCount(0));
		server(p -> {
			ItemStack bracelets = Gear.get(p, GearSlot.WRISTS).copy();
			Gear.set(p, GearSlot.WRISTS, ItemStack.EMPTY);
			p.setItemInHand(InteractionHand.MAIN_HAND, bracelets);
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
			bracelets.use(p.level(), p, InteractionHand.MAIN_HAND);
		});
		check("used by hand, its empty bracelets take it in from there", until(200, () -> test(p -> SuitCarrierItem.isLoaded(p.getMainHandItem()))) && left(Phase1Suits.MARK_VII) == null);
		clean();
	}

	/** It was hung there when there still were some: saved like that, and taken back by hand. */
	private void fromAGantry(SuitDefinition suit) {
		clean();
		BlockPos at = BlockPos.containing(at(60.5, 0, 3.5));
		server(p -> {
			ServerLevel l = p.level();
			l.setBlockAndUpdate(at, Phase1Blocks.ARMOR_GANTRY.defaultBlockState());
			NonNullList<ItemStack> rack = NonNullList.withSize(SuitPiece.values().length, ItemStack.EMPTY);
			for (SuitPiece piece : SuitPiece.values()) rack.set(piece.ordinal(), StationScenes.marked(l, suit, piece, StarkPower.SUIT_CAPACITY));
			TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, l.registryAccess());
			ContainerHelper.saveAllItems(saved, rack);
			l.getBlockEntity(at).loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, l.registryAccess(), saved.buildResult()));
			p.getInventory().setSelectedSlot(8); // with an empty hand every time
			p.gameMode.useItemOn(p, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
			p.getInventory().setSelectedSlot(0);
		});
		check(suit.id() + " left in a gantry comes back by hand, all of it", intact(suit, piece -> held(suit, piece)) && level(l -> ((ArmorGantryBlockEntity) l.getBlockEntity(at)).rackIsEmpty()));
	}

	private ItemStack held(SuitDefinition suit, SuitPiece piece) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().getNonEquipmentItems().stream().filter(i -> i.is(Phase1Items.piece(suit, piece))).findFirst().orElse(ItemStack.EMPTY));
	}

	// ------------------------------------------------------------------------------------------------ on guard

	private void guard() {
		clean();
		server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
		Vec3 post = at(60.5, 0, -6.5);
		SuitSentry suit = post(Phase2Suits.MARK_43, 150_000, post, 180);
		ctx.waitTicks(100);
		long before = charge(suit);
		ctx.waitTicks(200);
		long spent = before - charge(suit);
		check("on guard it spends one a tick (" + spent + " in 200)", spent >= 160 && spent <= 240);
		check("the glasses say what it does: " + report(), report() != null && report().doing() == Doing.GUARD && report().charge() == 74);
		shot("b_glasses");
		watch();
		Mob enemy = husk(60.5, -17.5, 20);
		check("a monster comes near: it takes off and fights", until(100, () -> level(l -> suit.mode() == Mode.FLYING && suit.doing() == Doing.FIGHT)));
		check("the monster dies", until(400, () -> !level(l -> enemy.isAlive())));
		until(300, () -> settled(suit));
		check("then it goes back to its post and lands there, " + told(suit), settled(suit) && away(suit, post) < 1.8);
		smooth("defending its post");
		whole("on guard", Phase2Suits.MARK_43);
		check("it did all that itself: " + DID, DID.containsAll(Set.of(Mode.TAKE_OFF, Mode.FLYING, Mode.LANDING, Mode.TOUCH)));
		clean();
	}

	private SuitReport.Entry report() {
		return ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.SUIT_REPORT, SuitReport.NONE).suits().stream().filter(s -> s.place() == SuitReport.Place.STANDING).findFirst().orElse(null));
	}

	// ------------------------------------------------------------------------------------------------ on its way

	private void flight() {
		clean();
		SuitSentry suit = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -2.5), 180);
		DID.clear();
		check("told to", level(l -> suit.goTo(at(65.5, 0, -5.5))));
		until(200, () -> settled(suit));
		check("a few blocks on flat ground: " + told(suit), settled(suit) && away(suit, at(65.5, 0, -5.5)) < 1.8);
		check("it walked (" + DID + ")", DID.equals(Set.of(Mode.GROUND)));

		fill(48, 0, -18, 76, 8, -17, "stone_bricks");
		watch();
		long before = charge(suit);
		level(l -> suit.goTo(at(62.5, 0, -32.5)));
		until(400, () -> settled(suit));
		check("over a wall: " + told(suit), settled(suit) && away(suit, at(62.5, 0, -32.5)) < 1.8);
		check("it flew (" + DID + ", up to %.2f blocks a tick)".formatted(fastest), DID.contains(Mode.FLYING) && fastest > 0.4 && fastest < 1);
		check("for " + (before - charge(suit)) + " FE", before - charge(suit) > 1000 && before - charge(suit) < 6000);
		smooth("over a wall");
		whole("over a wall", Phase2Suits.MARK_43);

		// A way in, but not where it is.
		fill(55, 0, -52, 69, 6, -40, "stone_bricks");
		fill(56, 0, -51, 68, 5, -41, "air");
		fill(69, 1, -47, 69, 3, -46, "air");
		behind = suit;
		check("it looks behind it", until(60, () -> ctx.computeOnClient(mc -> mc.level.getEntity(suit.getId()) instanceof SuitSentry seen && Math.abs(Mth.wrapDegrees(seen.yHeadRot - seen.yBodyRot)) > 70)));
		watch();
		level(l -> suit.goTo(at(58.5, 0, -48.5)));
		until(600, () -> settled(suit));
		check("into a house by its only window: " + told(suit), settled(suit) && away(suit, at(58.5, 0, -48.5)) < 1.8);
		smooth("into a house");
		float round = ctx.computeOnClient(mc -> Trajectories.turned());
		check("its head came round in its own time (" + round + ")", round < 26);
		whole("into a house", Phase2Suits.MARK_43);

		fill(69, 1, -47, 69, 3, -46, "stone_bricks");
		start(1);
		level(l -> suit.goTo(at(62.5, 0, -20.5)));
		until(900, () -> settled(suit));
		check("shut in, it gives up and stays: " + told(suit), settled(suit) && away(suit, at(62, 0, -46)) < 9);
		whole("shut in", Phase2Suits.MARK_43);

		// Neither water nor lava, nor land that is not there.
		clean();
		fill(50, -1, -30, 70, -1, -12, "lava");
		SuitSentry over = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -4.5), 180);
		level(l -> over.goTo(at(60.5, 0, -21.5)));
		boolean burnt = false;
		for (int i = 0; i < 100 && !settled(over); i++) {
			ctx.waitTicks(4);
			burnt |= level(l -> over.isInLava());
		}
		ctx.waitTicks(60);
		check("in the middle of a lake of lava it stays out of it: " + told(over), !burnt && settled(over));
		fill(50, -1, -30, 70, -1, -12, "water");
		fill(50, -4, -30, 70, -2, -12, "water");
		level(l -> {
			over.guard();
			over.snapTo(60.5, y - 3, -20.5);
			return 0;
		});
		ctx.waitTicks(40);
		until(300, () -> settled(over));
		check("under water it comes out: " + told(over), settled(over) && !level(l -> over.isInWater()));
		fill(50, -4, -30, 70, -2, -12, "dirt");
		start(1);
		int chunks = level(l -> l.getChunkSource().getLoadedChunksCount());
		level(l -> over.goTo(at(3000.5, 0, -4.5)));
		until(500, () -> level(l -> over.getX() > 100) && is(over, Mode.GROUND));
		ctx.waitTicks(60);
		int now = level(l -> l.getChunkSource().getLoadedChunksCount());
		check("sent far beyond what is loaded, it goes as far as the world goes, " + told(over) + ", " + chunks + " chunks then, " + now + " now",
				level(l -> !over.isRemoved() && over.getX() > 100 && l.getChunkSource().getChunkNow(3000 >> 4, -5 >> 4) == null) && Math.abs(now - chunks) < 40);
		whole("sent far", Phase2Suits.MARK_43);

		// Behind somebody, then hanging next to them when they fly.
		level(l -> over.follow(l.players().getFirst(), 4));
		check("it comes back to follow", until(600, () -> away(over, at(60.5, 0, 6.5)) < 6 && is(over, Mode.GROUND)));
		check("and goes on following: " + told(over), level(l -> over.task().kind() == SuitTask.Kind.FOLLOW && over.doing() == Doing.FOLLOW));
		command("gamemode creative @a");
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		command("tp @a 60.5 " + (y + 10) + " -8.5 180 20");
		check("above it, it joins them in the air", until(300, () -> is(over, Mode.FLYING) && away(over, at(60.5, 10, -8.5)) < 6));
		ctx.waitTicks(60);
		check("and hangs there, " + told(over), is(over, Mode.FLYING) && level(l -> over.getDeltaMovement().length()) < 0.02);
		command("tp @a 60.5 " + y + " -8.5 180 20");
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		});
		check("down with them", until(300, () -> is(over, Mode.GROUND)));
		command("gamemode survival @a");
		whole("following", Phase2Suits.MARK_43);
		clean();
	}

	// ------------------------------------------------------------------------------------------------ in parts

	/** Nothing but a hole of one block between two halves of the world, as far as one can see. */
	private void window() {
		fill(35, 0, -20, 85, 14, -20, "stone_bricks");
		fill(35, 14, -20, 85, 14, 12, "glass");
		fill(35, 0, 12, 85, 14, 12, "glass");
		fill(35, 0, -20, 35, 14, 12, "glass");
		fill(85, 0, -20, 85, 14, 12, "glass");
		fill(60, 2, -20, 60, 2, -20, "air");
	}

	private void narrow() {
		clean();
		window();
		SuitSentry suit = post(Phase2Suits.MARK_42, 150_000, at(60.5, 0, -8.5), 180);
		watch();
		level(l -> suit.goTo(at(62.5, 0, -28.5)));
		check("it comes apart", until(60, () -> is(suit, Mode.APART)));
		ctx.waitTicks(12);
		shot("c_apart");
		until(300, () -> settled(suit));
		check("all of it has gone through a hole of one block: " + told(suit), settled(suit) && away(suit, at(62.5, 0, -28.5)) < 1.8 && level(l -> suit.parts().size()) == SUIT);
		smooth("through a hole");
		whole("through a hole", Phase2Suits.MARK_42);
		check("the same as before", intact(Phase2Suits.MARK_42, piece -> suit.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece))));

		// Back, but the hole is shut while they are on their way.
		watch();
		level(l -> suit.goTo(at(60.5, 0, -4.5)));
		until(60, () -> is(suit, Mode.APART));
		ctx.waitTicks(10);
		fill(60, 2, -20, 60, 2, -20, "stone_bricks");
		until(900, () -> settled(suit));
		check("shut in front of them: they gather as near as they can, " + told(suit), settled(suit) && level(l -> suit.getZ() < -20 || suit.getY() > y + 14));
		smooth("shut in front of them");
		whole("shut in front of them", Phase2Suits.MARK_42);
		fill(60, 2, -20, 60, 2, -20, "air");

		// Told something else halfway, then something to shoot at.
		watch();
		level(l -> suit.goTo(at(60.5, 0, -4.5)));
		until(60, () -> is(suit, Mode.APART));
		ctx.waitTicks(26);
		level(l -> suit.goTo(at(50.5, 0, -40.5)));
		until(400, () -> settled(suit));
		check("told to go elsewhere halfway: " + told(suit), settled(suit) && away(suit, at(50.5, 0, -40.5)) < 1.8);
		smooth("told to go elsewhere");
		whole("told to go elsewhere", Phase2Suits.MARK_42);

		// A long way with nothing in between.
		clean();
		SuitSentry far = post(Phase2Suits.MARK_42, 150_000, at(60.5, 0, -2.5), 180);
		watch();
		level(l -> far.goTo(at(60.5, 0, -42.5)));
		check("a long way is flown in parts too", until(60, () -> is(far, Mode.APART)));
		until(300, () -> settled(far));
		check("and it is whole again there: " + told(far), settled(far) && away(far, at(60.5, 0, -42.5)) < 1.8);
		smooth("a long way");
		whole("a long way", Phase2Suits.MARK_42);
		level(l -> far.goTo(at(60.5, 0, -2.5)));
		until(60, () -> is(far, Mode.APART));
		ctx.waitTicks(20);
		Mob enemy = husk(60.5, -14.5, 20);
		level(l -> far.attack(enemy));
		check("sent to fight halfway, it gathers first", until(200, () -> level(l -> far.mode() != Mode.APART && enemy.isAlive())));
		check("then it fights: " + told(far), until(500, () -> !level(l -> enemy.isAlive())));
		whole("gathered to fight", Phase2Suits.MARK_42);

		// Somebody who makes off each time it is near enough to gather.
		clean();
		SuitSentry after = post(Phase2Suits.MARK_42, 150_000, at(60.5, 0, -42.5), 180);
		level(l -> after.goTo(at(60.5, 0, -2.5)));
		until(60, () -> is(after, Mode.APART));
		ctx.waitTicks(20);
		Mob runs = husk(60.5, -14.5, 20);
		level(l -> {
			runs.setNoAi(true);
			return after.attack(runs);
		});
		check("after somebody who makes off, it gathers all the same", soon(200, () -> level(l -> {
			if (after.mode() == Mode.APART && after.distanceTo(runs) < 20.6) runs.setPos(runs.getX(), runs.getY(), runs.getZ() + 0.3);
			return after.mode() != Mode.APART;
		})));

		// It comes to its end in the middle of it all.
		clean();
		SuitSentry lost = post(Phase2Suits.MARK_42, 150_000, at(60.5, 0, -10.5), 180);
		watch();
		level(l -> lost.goTo(at(60.5, 0, -50.5)));
		until(60, () -> is(lost, Mode.APART));
		ctx.waitTicks(24);
		check("still in parts", is(lost, Mode.APART));
		server(p -> lost.kill(p.level()));
		ctx.waitTicks(30);
		int down = level(l -> l.getEntities(EntityTypes.ITEM, e -> true).stream().mapToInt(e -> StationScenes.one(e.getItem())).sum());
		check("destroyed halfway: all of it falls down there, once (" + down + " on the ground, " + level(StationScenes::carried) + " in all)", down == SUIT);
		whole("destroyed halfway", Phase2Suits.MARK_42);
		clean();

		// Just out of reach, and as far as it takes to come apart: it has to get nearer, not to start again and again.
		SuitSentry edge = post(Phase2Suits.MARK_42, 150_000, at(60.5, 0, -2.5), 180);
		Mob still = husk(60.5, -22.3, 20);
		level(l -> {
			still.setNoAi(true);
			return edge.attack(still);
		});
		check("one that stands at the edge of its reach is shot too", until(400, () -> !level(l -> still.isAlive())));
		clean();
	}

	// ------------------------------------------------------------------------------------------------ in a fight

	private void fight() {
		clean();
		SuitSentry suit = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -8.5), 180);
		check("never its owner", !test(suit::attack) && level(l -> suit.task().kind() == SuitTask.Kind.GUARD));
		Mob enemy = husk(60.5, -20.5, 60);
		watch();
		long before = charge(suit);
		int start = level(l -> suit.tickCount);
		check("sent after somebody", level(l -> suit.attack(enemy)));
		check("it aims before it shoots, from the air", until(100, () -> level(l -> suit.aim() == enemy && suit.mode() == Mode.FLYING)));
		float last = level(l -> enemy.getHealth());
		int hits = 0;
		boolean faces = true;
		for (int i = 0; i < 600 && level(l -> enemy.isAlive()); i++) {
			ctx.waitTicks(1);
			float now = level(l -> enemy.getHealth());
			if (now >= last) continue;
			hits++;
			if (hits == 2) shot("d_shot");
			faces &= level(l -> {
				Vec3 way = enemy.position().subtract(suit.position());
				return Math.abs(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - suit.yBodyRot)) < 75;
			});
			last = now;
		}
		int took = level(l -> suit.tickCount) - start;
		check("it dies of %d shots in %d ticks".formatted(hits, took), hits >= 11 && hits <= 15 && took < 520);
		check("always turned to it", faces);
		ctx.waitTicks(45);
		long spent = before - charge(suit), most = 11L * took + 200L * hits + 45 * 20 + 800;
		check("it paid for the fight and each shot: " + spent + " FE, at most " + most, spent > 200L * hits + 8L * took && spent < most);
		until(300, () -> settled(suit));
		check("then it stands guard there, " + told(suit), settled(suit));
		smooth("a fight in the air");
		whole("a fight in the air", Phase2Suits.MARK_43);

		// Under a ceiling, or with little left, it fights on its feet.
		clean();
		fill(45, 3, -30, 75, 3, 5, "stone_bricks");
		SuitSentry low = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -8.5), 180);
		Mob other = husk(60.5, -18.5, 30);
		level(l -> low.attack(other));
		check("under a ceiling it fights standing", until(500, () -> !level(l -> other.isAlive())) && !DID.contains(Mode.FLYING));
		whole("a fight on the ground", Phase2Suits.MARK_43);

		// Until it is told otherwise, and only two shots at a player.
		clean();
		SuitSentry back = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -8.5), 180);
		Mob third = husk(60.5, -20.5, 200);
		level(l -> back.attack(third));
		until(200, () -> level(l -> third.getHealth() < 200));
		level(l -> back.goTo(at(60.5, 0, 1.5)));
		ctx.waitTicks(3);
		check("called off, it goes: " + told(back), level(l -> back.getTarget() == null && back.task().kind() == SuitTask.Kind.GO));
		clean();
	}

	// ------------------------------------------------------------------------------------------------ out of power

	private void empty() {
		clean();
		SuitSentry suit = post(Phase2Suits.MARK_43, 40_050, at(60.5, 0, -4.5), 180);
		ctx.waitTicks(100);
		check("told at 20 %: " + overlay(), overlay().contains("20 %"));
		level(l -> suit.follow(l.players().getFirst(), 4));
		command("gamemode creative @a");
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		command("tp @a 60.5 " + (y + 12) + " -8.5 180 30");
		check("it flies with its owner", until(200, () -> is(suit, Mode.FLYING) && away(suit, at(60.5, 12, -8.5)) < 7));
		watch();
		charge(suit, 10_100);
		until(300, () -> is(suit, Mode.GROUND));
		ctx.waitTicks(5);
		check("at 5 % it comes down by itself, " + told(suit), is(suit, Mode.GROUND) && level(l -> suit.onGround()));
		check("and says so: " + overlay(), overlay().contains("5 %"));
		ctx.waitTicks(60);
		check("it does not take off again", is(suit, Mode.GROUND));
		charge(suit, 60);
		check("without anything left it goes dark", until(200, () -> level(l -> suit.isDark() && suit.doing() == Doing.EMPTY)));
		check("its owner knows where it is: " + overlay(), overlay().contains("" + level(l -> suit.blockPosition().getZ())));
		smooth("running out of power");
		command("gamemode survival @a");
		command("tp @a 60.5 " + y + " 0.5 180 10");
		ctx.waitTicks(40);
		shot("e_dark");
		Mob enemy = husk(60.5, -14.5, 20);
		ctx.waitTicks(80);
		check("it does not shoot any more", level(l -> enemy.getHealth() == enemy.getMaxHealth() && suit.getTarget() == null) && !level(l -> suit.goTo(at(60.5, 0, 0))));
		level(l -> {
			enemy.discard();
			return 0;
		});
		press(false);
		ctx.waitTicks(5);
		check("nor come when called: " + overlay(), level(l -> suit.isDark()) && overlay().contains("power"));
		Vec3 there = level(l -> suit.position());
		command("tp @a " + (there.x + 1.5) + " " + y + " " + there.z + " 90 10");
		ctx.waitTicks(10);
		use(suit, false);
		check("but its owner gets in", until(100, () -> wears(Phase2Suits.MARK_43)));
		whole("out of power", Phase2Suits.MARK_43);
		press(false);
		until(100, () -> left(Phase2Suits.MARK_43) != null && !level(l -> left(Phase2Suits.MARK_43).isBusy()));
		SuitSentry again = left(Phase2Suits.MARK_43);
		charge(again, 0);
		until(100, () -> level(l -> again.isDark()));
		use(again, true);
		check("or takes it along", left(Phase2Suits.MARK_43) == null && level(StationScenes::carried) == SUIT && intact(Phase2Suits.MARK_43, piece -> level(l -> {
			var pack = l.players().getFirst().getInventory();
			for (int i = 0; i < pack.getContainerSize(); i++) if (pack.getItem(i).getItem() instanceof MarkSuitPieceItem item && item.piece() == piece) return pack.getItem(i);
			return ItemStack.EMPTY;
		})));

		// Cut off in the air, over water.
		clean();
		fill(45, -3, -50, 75, -1, -6, "water");
		SuitSentry high = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -2.5), 180);
		Mob far = husk(60.5, -2.5, 20);
		level(l -> {
			far.discard();
			high.guard();
			high.goTo(at(60.5, 0, -55.5));
			return 0;
		});
		until(100, () -> level(l -> high.getZ() < -20));
		charge(high, 0);
		boolean fell = until(200, () -> level(l -> high.isDark()));
		check("cut off above a lake, it still ends up on its feet: " + told(high), fell && level(l -> high.getHealth() == high.getMaxHealth()));
		whole("cut off in the air", Phase2Suits.MARK_43);

		// The Hulkbuster has no battery and wants none.
		clean();
		SuitSentry big = post(Phase2Suits.HULKBUSTER, 0, at(60.5, 0, -4.5), 180);
		ctx.waitTicks(60);
		check("the Hulkbuster does as before", level(l -> !big.isDark() && big.isDeaf() && big.doing() == Doing.NOTHING));
		clean();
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

	// ------------------------------------------------------------------------------------------------ stopping halfway

	private void beforeStopping() {
		clean();
		SuitSentry suit = post(Phase2Suits.MARK_42, 150_000, at(60.5, 0, 0.5), 180);
		level(l -> suit.goTo(at(60.5, 0, -52.5)));
		until(60, () -> is(suit, Mode.APART));
		ctx.waitTicks(42);
		check("in parts, halfway, when the game stops: " + told(suit), is(suit, Mode.APART) && level(l -> suit.getZ() < -6 && suit.getZ() > -46));
		whole("before stopping", Phase2Suits.MARK_42);
	}

	private void afterStopping() {
		sp.getConnection().waitForChunksRender();
		int now = level(StationScenes::carried);
		check("the game starts again: " + now + " parts", now == SUIT);
		start(1);
		SuitSentry suit = left(Phase2Suits.MARK_42);
		check("it still belongs to the same one, and knows what it was told", suit != null && level(l -> suit.task().kind() == SuitTask.Kind.GO || suit.task().kind() == SuitTask.Kind.GUARD));
		if (suit == null) return;
		until(500, () -> settled(suit));
		check("it goes on, and is whole again there: " + told(suit), settled(suit) && away(suit, at(60.5, 0, -52.5)) < 1.8);
		check("the same as before", intact(Phase2Suits.MARK_42, piece -> suit.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece))));
		whole("after stopping", Phase2Suits.MARK_42);
	}

	// ------------------------------------------------------------------------------------------------ films

	private void film(double x, double up, double z, double yaw, double pitch, int fov, boolean follows) {
		command("summon minecraft:armor_stand " + x + " " + (y + up) + " " + z + " {Marker:1b,Invisible:1b,NoGravity:1b,Rotation:[" + yaw + "f," + pitch + "f]}");
		ctx.waitTicks(4);
		tracks = follows;
		ctx.runOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.ARMOR_STAND) mc.setCameraEntity(e);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(fov);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(14);
	}

	private void cut() {
		tracks = goesAlong = false;
		ctx.runOnClient(mc -> {
			mc.setCameraEntity(mc.player);
			mc.options.fov().set(70);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		command("kill @e[type=minecraft:armor_stand]");
	}

	private static boolean films(String name) {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		return only.isEmpty() || only.contains(name);
	}

	private void films() {
		if (films("vol")) flying();
		if (films("stationnaire")) hovering();
		if (films("combat")) fighting();
		if (films("vide")) emptying();
		if (films("mark42")) splitting();
	}

	/** Out of the picture. */
	private void hide() {
		stand(80.5, 10.5, 180, 5);
	}

	private void flying() {
		clean();
		hide();
		SuitSentry suit = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -4.5), 160);
		film(58.2, 0.8, -9.4, -25, -4, 62, true);
		watch();
		Film film = Film.start(ctx, "decollage").roll(8);
		level(l -> suit.goTo(at(60.5, 0, -44.5)));
		film.roll(32).stop();
		smooth("taking off");
		cut();
		until(300, () -> settled(suit));

		// Told to turn back while it is at full speed: all the way round the camera, with nothing in between.
		clean();
		hide();
		SuitSentry round = post(Phase2Suits.MARK_43, 150_000, at(48.5, 0, 7.5), 180);
		film(61.5, 21, -20, 60, 20, 30, true);
		watch();
		level(l -> round.goTo(at(48.5, 0, -90.5)));
		until(200, () -> level(l -> round.getZ() < -12));
		film = Film.start(ctx, "virage").until(60, () -> level(l -> round.getZ() < -33));
		level(l -> round.goTo(at(78.5, 0, 30.5)));
		film.until(100, () -> level(l -> round.getZ() > -6)).stop();
		smooth("turning back at full speed");
		cut();

		clean();
		hide();
		SuitSentry down = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -40.5), 0);
		film(58.0, 1.0, -0.6, -147, -12, 62, true);
		watch();
		level(l -> down.goTo(at(60.5, 0, -4.5)));
		until(200, () -> level(l -> down.getZ() > -24));
		film = Film.start(ctx, "atterrissage").until(140, () -> settled(down)).roll(16);
		film.stop();
		smooth("landing");
		cut();
	}

	private void hovering() {
		clean();
		command("gamemode creative @a");
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		command("tp @a 60.5 " + (y + 6) + " 2.5 180 0");
		SuitSentry suit = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -4.5), 0);
		level(l -> suit.follow(l.players().getFirst(), 5));
		until(200, () -> is(suit, Mode.FLYING));
		ctx.waitTicks(90);
		Vec3 at = level(l -> suit.position());
		film(at.x + 2.6, at.y - y + 0.2, at.z + 3.4, 143, -5, 52, false);
		Film.start(ctx, "stationnaire").roll(110).stop();
		cut();
		command("gamemode survival @a");
	}

	private void fighting() {
		clean();
		hide();
		SuitSentry suit = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -8.5), 180);
		Mob enemy = husk(60.5, -20.5, 200);
		level(l -> {
			enemy.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.06);
			return suit.attack(enemy);
		});
		film(63.5, 2, -5, 160, -8, 62, true);
		camera = null;
		goesAlong = true;
		ctx.waitTicks(68);
		watch();
		Film.start(ctx, "combat").roll(84).stop();
		smooth("fighting");
		cut();
	}

	private void emptying() {
		clean();
		command("time set 12700");
		hide();
		SuitSentry suit = post(Phase2Suits.MARK_43, 150_000, at(60.5, 0, -30.5), 0);
		level(l -> suit.goTo(at(60.5, 0, -4.5)));
		until(200, () -> level(l -> suit.getZ() > -16));
		film(58.9, 1.1, -1.3, -153, -8, 60, true);
		until(200, () -> is(suit, Mode.LANDING));
		watch();
		charge(suit, 700);
		Film.start(ctx, "vide").until(200, () -> level(l -> suit.isDark())).roll(75).stop();
		smooth("going dark");
		cut();
		command("time set noon");
	}

	private void splitting() {
		clean();
		hide();
		fill(45, 0, -16, 75, 9, -16, "stone_bricks");
		fill(60, 2, -16, 60, 2, -16, "air");
		SuitSentry suit = post(Phase2Suits.MARK_42, 150_000, at(60.5, 0, -6.5), 180);
		film(63.4, 1.4, -2.7, 153, 0, 62, false);
		watch();
		Film film = Film.start(ctx, "mark42_separe").roll(8);
		level(l -> suit.goTo(at(61.5, 0, -25.5)));
		film.roll(54).stop();
		cut();
		until(300, () -> settled(suit));
		smooth("coming apart");
		film(64.4, 1.3, -30.2, 27, 0, 60, false);
		level(l -> suit.goTo(at(60.5, 0, -5.5)));
		until(400, () -> settled(suit));
		watch();
		level(l -> suit.goTo(at(61.5, 0, -25.5)));
		until(60, () -> is(suit, Mode.APART));
		ctx.waitTicks(26);
		Film.start(ctx, "mark42_rassemble").until(160, () -> settled(suit)).roll(16).stop();
		smooth("gathering");
		whole("filmed", Phase2Suits.MARK_42);
		cut();
		clean();
	}
}
