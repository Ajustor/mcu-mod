package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.render.SuitPlates;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Plates that open to let a body in, then shut on it: on somebody else than whoever looks, however they are put on and taken off. Parts of the
 * scene: checks, films (MCU_FILM: names of those to make).
 */
final class SuitUpScenes extends HeroScenes {

	private static final double X = 60.5, Z = 0.5;

	private SuitUpScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			SuitUpScenes scenes = new SuitUpScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			scenes.stage();
			String part = Played.part("");
			if (part.isEmpty() || part.equals("checks")) scenes.checks();
			if (part.isEmpty() || part.equals("films")) scenes.films();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "show_advancement_messages false", "send_command_feedback false")) command("gamerule " + rule);
		command("time set 4000");
		command("tp @a " + X + " " + y + " " + (Z + 6) + " 180 0");
		command("fill 48 " + (y - 1) + " -12 73 " + (y - 1) + " 13 minecraft:light_gray_concrete");
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = Doll.join(s);
			HeroPowers.grantPath(doll, IronManAbilities.PATH);
			maxOut(doll, IronManAbilities.PATH);
		});
		command("gamemode spectator @a[name=!" + Doll.NAME + "]");
		stand(0);
	}

	private void stand(float yaw) {
		for (float way : new float[]{yaw - 90, yaw + 50, yaw}) { // the body only follows the head when that is far round: it ends straight
			command("tp " + Doll.NAME + " " + X + " " + y + " " + Z + " " + way + " 0");
			ctx.waitTicks(6);
		}
	}

	private void doll(Consumer<ServerPlayer> what) {
		sp.getServer().runOnServer(s -> Doll.with(s, what::accept));
	}

	private boolean of(Predicate<ServerPlayer> what) {
		return sp.getServer().computeOnServer(s -> what.test(s.getPlayerList().getPlayerByName(Doll.NAME)));
	}

	private static ItemStack stack(SuitDefinition suit, SuitPart part) {
		ItemStack whole = new ItemStack(Phase1Items.piece(suit, part.piece()));
		return part.piece() == SuitPiece.CHEST && suit.travelsInPieces() ? SuitParts.take(whole, part) : whole;
	}

	private void bare() {
		doll(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
			p.getInventory().clearContent();
		});
		ctx.waitTicks(40);
	}

	private void wear(SuitDefinition suit) {
		doll(p -> {
			dress(p, suit);
		});
	}

	private void mask(boolean up) {
		doll(p -> {
			if (p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) != up) SuitTraits.toggleHelmet(p);
		});
	}

	private boolean wears(SuitPart... parts) {
		return of(p -> {
			for (SuitPart part : parts) if (!SuitParts.of(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(part.piece()))).contains(part)) return false;
			return true;
		});
	}

	/** Those parts of the Mark 42, each from its own place around, that many ticks after one another. */
	private void send(int apart, Vec3 from, SuitPart... parts) {
		doll(p -> {
			int wait = 0;
			for (SuitPart part : parts) {
				Vec3 start = p.position().add(from).add(0, 0.35 * part.ordinal(), 0);
				FlyingSuitPiece.launch(p.level(), p, stack(Phase2Suits.MARK_42, part), start, 0f, new Vec3(0, 0.6, 0), wait, true, null);
				wait += apart;
			}
		});
	}

	// ------------------------------------------------------------------------------------------------ what is drawn

	private static final Map<Plate, Float> OPEN = new EnumMap<>(Plate.class);
	private static final Map<SuitPart, String> BY = new EnumMap<>(SuitPart.class);
	private static final List<String> WRONG = new ArrayList<>();
	private static boolean registered, on;
	private static int hands;
	private static float widest;

	/** Every tick on the client: who draws each part, and how open it is there. */
	private static void look(Minecraft mc) {
		if (!on || mc.level == null) return;
		Player doll = mc.level.players().stream().filter(p -> p.getGameProfile().name().equals(Doll.NAME)).findFirst().orElse(null);
		if (doll == null) return;
		SuitPlates plates = BodyAnim.plates(doll, 0f);
		for (SuitPart part : SuitPart.values()) {
			String by = null;
			float[] open = new float[Plate.values().length];
			ItemStack worn = doll.getItemBySlot(ArmorGantryBlockEntity.slotOf(part.piece()));
			if (worn.getItem() instanceof MarkSuitPieceItem && SuitParts.of(worn).contains(part)) {
				by = "body";
				if (plates != null) open = plates.open().clone();
			}
			for (Entity e : mc.level.entitiesForRendering()) {
				if (!(e instanceof FlyingSuitPiece piece) || piece.isWorn() || piece.isStillOn() || !piece.parts().contains(part)) continue;
				if (by != null) wrong(part + " is drawn by " + by + " and in the air");
				by = "air";
				for (Plate plate : SuitPlates.of(part)) {
					if (piece.wearerId() == doll.getId()) open[plate.ordinal()] = PlateSequence.open(plate, piece.since(0f));
					else if (piece.leaving(0f) < Float.MAX_VALUE) open[plate.ordinal()] = PlateSequence.open(plate, PlateSequence.leaving(part.piece(), piece.leaving(0f)));
				}
			}
			for (BodyAnim.Leaving piece : BodyAnim.leaving(doll, 0f)) if (SuitParts.of(piece.stack()).contains(part) && piece.slot() == ArmorGantryBlockEntity.slotOf(part.piece())) {
				if (by != null) wrong(part + " is drawn by " + by + " and as it comes off");
				by = "back";
				open = piece.plates().open().clone();
			}
			String before = by == null ? BY.remove(part) : BY.put(part, by);
			if (by == null && "body".equals(before)) wrong("%s vanishes from %s".formatted(part, before));
			boolean handed = "air".equals(before) && "body".equals(by);
			for (Plate plate : SuitPlates.of(part)) {
				float now = open[plate.ordinal()], was = OPEN.getOrDefault(plate, now);
				widest = Math.max(widest, now);
				if (before != null && by != null && Math.abs(now - was) > 0.5f) wrong("%s goes from %.2f to %.2f, from %s to %s".formatted(plate, was, now, before, by));
				if (handed && (now != 1f || was != 1f)) wrong("%s is %.3f open in the air, then %.3f on the body".formatted(plate, was, now));
				OPEN.put(plate, now);
			}
			if (handed) hands++;
		}
	}

	private static void wrong(String what) {
		if (WRONG.size() < 12) WRONG.add(what);
	}

	private void watch() {
		if (!registered) {
			ClientTickEvents.START_CLIENT_TICK.register(SuitUpScenes::look); // what came over the network has been read, and nothing has ticked yet
			ClientTickEvents.END_CLIENT_TICK.register(SuitUpScenes::look);
		}
		registered = true;
		ctx.runOnClient(mc -> {
			OPEN.clear();
			BY.clear();
			WRONG.clear();
			hands = 0;
			widest = 0f;
			on = true;
			Trajectories.start(List.of());
		});
	}

	private void seen(String what, int handed) {
		List<String> wrong = ctx.computeOnClient(mc -> {
			on = false;
			List<String> all = new ArrayList<>(WRONG);
			all.addAll(Trajectories.stop());
			return all;
		});
		check(what + ": opens (" + widest + "), " + hands + " parts handed over as open as they were, nothing jumps nor is seen twice" + (wrong.isEmpty() ? "" : " " + wrong), wrong.isEmpty() && widest == 1f && hands == handed);
	}

	private void shut(String what) {
		check(what + ": all of it shut in the end", ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p.getGameProfile().name().equals(Doll.NAME)).allMatch(p -> BodyAnim.plates(p, 0f) == null)));
	}

	private void checks() {
		plated();
		camera(20, 4.5, 1.4, 1.1, 55);
		send(3, new Vec3(3, 0.6, -4), SuitPart.values());
		ctx.waitTicks(2);
		watch();
		until(120, () -> wears(SuitPart.values()));
		check("somebody else puts on the Mark 42", wears(SuitPart.values()));
		ctx.waitTicks(30);
		seen("out of the air", 8);
		shut("out of the air");
		watch();
		doll(p -> {
			for (SuitPart part : SuitPart.values()) ModularSuit.toggle(p, part.ordinal());
		});
		ctx.waitTicks(90);
		seen("taken off", 0);
		check("it is in their inventory", of(p -> p.getInventory().getNonEquipmentItems().stream().anyMatch(s -> s.getItem() instanceof MarkSuitPieceItem)) && !wears(SuitPart.HELMET) && !wears(SuitPart.TORSO));
		watch();
		doll(p -> {
			ModularSuit.call(p, Phase2Suits.MARK_42, SuitPart.ALL, true);
		});
		until(160, () -> wears(SuitPart.values()));
		ctx.waitTicks(30);
		seen("out of their pack", 8);
		bare();
		wear(Phase1Suits.MARK_III);
		ctx.waitTicks(2);
		watch();
		check("a suit put on by hand protects at once", of(p -> p.getArmorValue() > 0));
		ctx.waitTicks(60);
		seen("by hand", 0);
		shut("by hand");
		bare();
		wear(Phase1Suits.MARK_III);
		ctx.waitTicks(2);
		watch();
		for (int leap : new int[]{0, -8, 12, -4}) { // the server sets the clock of the world right, every second
			ctx.runOnClient(mc -> mc.level.setTimeFromServer(mc.level.getGameTime() + leap));
			ctx.waitTicks(5);
		}
		ctx.waitTicks(40);
		seen("by hand, while the clock leaps", 0);
		shut("by hand, while the clock leaps");
		mask(true);
		ctx.waitTicks(15);
		watch();
		for (SuitPiece piece : List.of(SuitPiece.HELMET, SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS)) {
			doll(p -> p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY));
			ctx.waitTicks(3);
		}
		ctx.waitTicks(40);
		seen("taken off by hand", 0);
		bare();
		send(3, new Vec3(3, 0.6, -4), SuitPart.values());
		ctx.waitTicks(2);
		watch();
		goAtOnce(true);
		until(120, () -> wears(SuitPart.values()));
		ctx.waitTicks(40);
		goAtOnce(false);
		seen("out of the air, on and gone from there in one word of the server", 8);
		shut("out of the air, on and gone from there in one word of the server");
		bare();
		watch();
		carrier(Phase1Suits.MARK_V);
		until(120, () -> wears(SuitPart.values()));
		ctx.waitTicks(40);
		List<String> wrong = ctx.computeOnClient(mc -> {
			on = false;
			Trajectories.stop();
			return List.copyOf(WRONG);
		});
		check("the mark5 out of its case: worn, nothing flies nor is seen twice " + wrong, wears(SuitPart.values()) && wrong.isEmpty() && hands == 0);
		shut("mark5");
		bare();
		watch();
		carrier(Phase1Suits.MARK_VII);
		until(120, () -> wears(SuitPart.values()));
		ctx.waitTicks(40);
		List<String> twice = ctx.computeOnClient(mc -> {
			on = false;
			Trajectories.stop();
			return List.copyOf(WRONG);
		});
		check("the mark7 out of its pod: worn, nothing flies nor is seen twice " + twice, wears(SuitPart.values()) && twice.isEmpty() && hands == 0);
		shut("mark7");
		bare();
		watch();
		carrier(Phase2Suits.HULKBUSTER);
		until(260, () -> wears(SuitPart.values()));
		ctx.waitTicks(40);
		seen("the mark44 out of what brings it", 8);
		shut("mark44");
		ctx.waitTicks(60);
		bare();
		visorTurnsBack();
		cut();
	}

	/** Every armour of Stark that has plates, and nothing else. */
	private void plated() {
		List<String> ids = Phase1Items.SUITS.entrySet().stream().filter(suit -> suit.getValue().values().iterator().next().equipMode().isPlated()).map(Map.Entry::getKey).sorted().toList();
		check("the armours that open: " + ids, ids.equals(java.util.stream.Stream.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 39, 42, 43, 44, 45, 46, 47).map(n -> "mark" + n).sorted().toList()));
	}

	/** Told to open, then to shut before it is open. */
	private void visorTurnsBack() {
		wear(Phase1Suits.MARK_III);
		ctx.waitTicks(60);
		watch();
		for (int[] step : new int[][]{{1, 3}, {0, 2}, {1, 12}, {0, 30}}) {
			mask(step[0] == 1);
			ctx.waitTicks(step[1]);
		}
		seen("a visor that changes its mind", 0);
		shut("a visor that changes its mind");
	}

	/** As after a moment without a word from the server: that a piece is on, and that it is no longer in the air, are heard at the same tick. */
	private void goAtOnce(boolean from) {
		if (!hurries) ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!atOnce) return;
			for (FlyingSuitPiece piece : level.getEntities(Phase2Entities.FLYING_SUIT_PIECE, one -> one.getItem().isEmpty())) {
				tells(piece.target());
				piece.discard();
			}
		});
		hurries = true;
		atOnce = from;
	}

	/** What they have on, before anything else is said: they would do it themselves later in the same tick. */
	private static void tells(Player player) {
		try {
			var tells = net.minecraft.world.entity.LivingEntity.class.getDeclaredMethod("detectEquipmentUpdates");
			tells.setAccessible(true);
			tells.invoke(player);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean hurries;
	private static volatile boolean atOnce;

	private void carrier(SuitDefinition suit) {
		doll(p -> {
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET)) pieces.add(new ItemStack(Phase1Items.piece(suit, piece)));
			SuitCarrier.deliver(p.level(), p, suit, pieces);
		});
	}

	// ------------------------------------------------------------------------------------------------ films

	/** Around the doll. @param around degrees from its front, towards its left; look: the height looked at */
	private void camera(double around, double far, double up, double look, int fov) {
		cut();
		double a = Math.toRadians(around), cx = X + far * Math.sin(a), cz = Z + far * Math.cos(a);
		double yaw = Math.toDegrees(Math.atan2(cx - X, Z - cz)), pitch = Math.toDegrees(Math.atan2(up - look, far));
		command("summon minecraft:armor_stand " + cx + " " + (y + up) + " " + cz + " {Marker:1b,Invisible:1b,NoGravity:1b,Rotation:[" + yaw + "f," + pitch + "f]}");
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.ARMOR_STAND) mc.setCameraEntity(e);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(fov);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(12); // the lens takes its time
	}

	private void cut() {
		ctx.runOnClient(mc -> {
			mc.setCameraEntity(mc.player);
			mc.options.fov().set(70);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		command("kill @e[type=minecraft:armor_stand]");
	}

	private void films() {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		film(only, "casque", () -> {
			camera(48, 2.5, 1.95, 1.72, 42);
			arrives("casque", 0, new Vec3(3.5, 1.2, -3), SuitPart.HELMET);
		});
		film(only, "torse", () -> {
			camera(40, 3, 1.5, 1.15, 42);
			arrives("torse", 0, new Vec3(3.5, 0.6, -3), SuitPart.TORSO);
		});
		film(only, "bras", () -> {
			camera(28, 3, 1.35, 1.1, 44);
			arrives("bras", 7, new Vec3(3.5, 0, -3), SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE);
		});
		film(only, "jambes", () -> {
			camera(48, 3.3, 0.9, 0.55, 42);
			arrives("jambes", 12, new Vec3(3.5, 0, -3), SuitPart.BOOTS, SuitPart.LEGS);
		});
		film(only, "mark42", () -> {
			camera(28, 4.1, 1.3, 1, 46);
			arrives("mark42", 4, new Vec3(4.5, -0.6, -5), SuitPart.BOOTS, SuitPart.LEGS, SuitPart.TORSO, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE, SuitPart.HELMET);
		});
		film(only, "retirer", () -> {
			wear(Phase2Suits.MARK_42);
			camera(38, 4.1, 1.4, 1, 46);
			ctx.waitTicks(40);
			Film film = Film.start(ctx, "retirer").roll(6);
			for (SuitPart part : new SuitPart[]{SuitPart.HELMET, SuitPart.LEFT_GLOVE, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_ARM, SuitPart.RIGHT_ARM, SuitPart.TORSO, SuitPart.LEGS, SuitPart.BOOTS}) {
				doll(p -> {
					p.getInventory().setSelectedSlot(8); // the pieces go into the first ones
					ModularSuit.toggle(p, part.ordinal());
				});
				film.roll(4);
			}
			film.roll(46).stop();
		});
		film(only, "sac", () -> {
			doll(p -> {
				p.getInventory().setSelectedSlot(8);
				for (SuitPiece piece : SuitPiece.values()) p.getInventory().add(new ItemStack(Phase1Items.piece(Phase2Suits.MARK_42, piece)));
			});
			camera(38, 4.1, 1.4, 1, 46);
			doll(p -> ModularSuit.call(p, Phase2Suits.MARK_42, SuitPart.ALL, true));
			Film.start(ctx, "sac").until(120, () -> wears(SuitPart.values())).roll(24).stop();
		});
		film(only, "main", () -> {
			camera(40, 4.1, 1.4, 1, 46);
			Film film = Film.start(ctx, "main").roll(4);
			for (SuitPiece piece : List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET)) {
				doll(p -> {
					p.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0b1111));
					p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, piece)));
				});
				film.roll(8);
			}
			film.roll(36);
			for (SuitPiece piece : List.of(SuitPiece.HELMET, SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS)) {
				doll(p -> p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY));
				film.roll(8);
			}
			film.roll(26).stop();
		});
		film(only, "mark1_main", () -> {
			stand(0);
			camera(12, 4.1, 1.35, 1, 46);
			Film film = Film.start(ctx, "mark1_main").roll(6);
			for (SuitPiece piece : ONE_BY_ONE) {
				doll(p -> {
					p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.piece(Phase1Suits.MARK_I, piece)));
					p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
				});
				film.roll(26);
			}
			film.roll(16).stop();
			check("the Mark I is on, by hand", wears(SuitPart.values()));
		});
		film(only, "mark1_premiere", this::ownPlates);
		suitcase(only, "valise_exterieur", 32, 4.3, false);
		suitcase(only, "valise_dos", 212, 4.3, false);
		suitcase(only, "valise_rangement", 32, 4.3, true);
		film(only, "valise_premiere", () -> ownCase("valise_premiere", false, false));
		film(only, "valise_premiere_rangement", () -> ownCase("valise_premiere_rangement", true, false));
		film(only, "valise_pieds", () -> ownCase("valise_pieds", false, true));
		film(only, "valise_pieds_rangement", () -> ownCase("valise_pieds_rangement", true, true));
		film(only, "valise_gauche", () -> {
			doll(p -> {
				ItemStack three = suitcase(true);
				three.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(SuitCarrierItem.contents(three).subList(0, 3)));
				p.setItemInHand(InteractionHand.OFF_HAND, three);
			});
			camera(-32, 4.3, 1.5, 0.98, 42);
			ctx.waitTicks(20);
			Film film = Film.start(ctx, "valise_gauche").roll(4);
			doll(p -> SuitCarrierItem.toggle(p, p.getOffhandItem()));
			film.roll(CaseSequence.LENGTH + 10);
			ctx.waitTicks(10);
			doll(p -> SuitCarrierItem.toggle(p, p.getOffhandItem()));
			film.roll(CaseSequence.LENGTH + 10).stop();
			doll(p -> p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY));
		});
		film(only, "valise_appelee", () -> {
			doll(p -> p.getInventory().setItem(5, suitcase(true)));
			camera(32, 4.3, 1.5, 0.98, 42);
			Film film = Film.start(ctx, "valise_appelee").roll(4);
			doll(p -> SuitCarrierItem.toggle(p, p.getInventory().getItem(5)));
			film.roll(CaseSequence.LENGTH + 10);
			ctx.waitTicks(10);
			doll(p -> SuitCarrierItem.toggle(p, p.getInventory().getItem(5)));
			film.roll(CaseSequence.LENGTH + 10).stop();
		});
		film(only, "porteur_" + Phase2Suits.HULKBUSTER.id(), () -> { // that of the Mark VII is in Mark7Scenes
			camera(80, 9, 2.2, 1.5, 50);
			carrier(Phase2Suits.HULKBUSTER);
			until(100, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase2Entities.FLYING_SUIT_PIECE, e -> true).size()) > 0);
			Film.start(ctx, "porteur_" + Phase2Suits.HULKBUSTER.id()).until(160, () -> wears(SuitPart.values())).roll(40).stop();
			ctx.waitTicks(60);
		});
		film(only, "premiere", this::ownEyes);
		visor(only, Phase1Suits.MARK_III, 1);
		visor(only, Phase1Suits.MARK_V, 1);
		visor(only, Phase1Suits.MARK_VII, 1);
		visor(only, Phase2Suits.MARK_42, 1);
		visor(only, Phase3Suits.MARK_46, 1);
		visor(only, Phase2Suits.HULKBUSTER, 2);
		cut();
	}

	private void film(String only, String name, Runnable what) {
		if (!only.isEmpty() && !List.of(only.split(",")).contains(name)) return;
		bare();
		what.run();
	}

	private void arrives(String name, int apart, Vec3 from, SuitPart... parts) {
		send(apart, from, parts);
		ctx.waitTicks(2);
		watch();
		Film.start(ctx, name).until(120, () -> wears(parts)).roll(30).stop();
		seen(name, parts.length);
	}

	private void visor(String only, SuitDefinition suit, double big) {
		film(only, "visiere_" + suit.id(), () -> {
			wear(suit);
			command("time set 13000");
			command("setblock " + BlockPos.containing(X, y, Z + 2).toShortString().replace(",", "") + " minecraft:light[level=9]");
			camera(big > 1 ? 10 : 32, 1.7 * big, big > 1 ? 3.3 : 1.78, big > 1 ? 2.75 : 1.7, 34);
			ctx.waitTicks(30);
			mask(true);
			ctx.waitTicks(20);
			Film film = Film.start(ctx, "visiere_" + suit.id()).roll(8);
			mask(false);
			film.roll(32);
			mask(true);
			film.roll(18).stop();
			command("setblock " + BlockPos.containing(X, y, Z + 2).toShortString().replace(",", "") + " minecraft:air");
			command("time set 4000");
		});
	}

	/** The Mark V out of the suitcase in their hand, or back into it. */
	private void suitcase(String only, String name, double around, double far, boolean storing) {
		film(only, name, () -> {
			stand(0);
			if (storing) wear(Phase1Suits.MARK_V);
			doll(p -> p.setItemInHand(InteractionHand.MAIN_HAND, suitcase(!storing)));
			camera(around, far, 1.5, 0.98, 42);
			ctx.waitTicks(40);
			Film film = Film.start(ctx, name).roll(10);
			doll(p -> SuitCarrierItem.toggle(p, p.getMainHandItem()));
			film.roll(CaseSequence.LENGTH + 26).stop();
		});
	}

	private static ItemStack suitcase(boolean full) {
		ItemStack suitcase = new ItemStack(Phase2Items.MARK_5_CASE);
		if (full) suitcase.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(java.util.stream.Stream.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET)
				.map(piece -> new ItemStack(Phase1Items.piece(Phase1Suits.MARK_V, piece))).toList()));
		return suitcase;
	}

	/** Through the eyes of whoever opens it, or stores it: they look down at it while it is there, or all along. */
	private void ownCase(String name, boolean storing, boolean stare) {
		eyes();
		ctx.getInput().resizeWindow(1280, 720); // what is on the screen goes with the picture
		server(p -> {
			if (storing) dress(p, Phase1Suits.MARK_V);
			p.setItemInHand(InteractionHand.MAIN_HAND, suitcase(!storing));
		});
		ctx.waitTicks(storing ? 60 : 20);
		Film film = Film.start(ctx, name).roll(8);
		ctx.getInput().pressKey(options -> options.keyUse);
		for (int i = 0; i < CaseSequence.LENGTH + 24; i++) {
			int at = storing ? CaseSequence.LENGTH - i : i;
			double down = stare ? 1 : Math.clamp(at / 5.0, 0, 1) - Math.clamp((at - 9) / 7.0, 0, 1);
			ctx.runOnClient(mc -> mc.player.setXRot(6f + 60f * (float) (down * down * (3 - 2 * down))));
			film.roll(1);
		}
		film.stop();
		ctx.getInput().resizeWindow(854, 480);
		ownEyesShut();
	}

	/** Through the eyes of whoever looks. */
	private void ownEyes() {
		eyes();
		server(p -> {
			int wait = 0;
			for (SuitPart part : new SuitPart[]{SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.TORSO, SuitPart.HELMET}) {
				FlyingSuitPiece.launch(p.level(), p, stack(Phase2Suits.MARK_42, part), p.position().add(p.getLookAngle().scale(7)).add(0, 1.4, 0), p.getYRot(), new Vec3(0, 0.5, 0), wait, true, null);
				wait += 8;
			}
		});
		Film.start(ctx, "premiere").roll(90).stop();
		ownEyesShut();
	}

	private static final List<SuitPiece> ONE_BY_ONE = List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET);

	/** The Mark I, a click for each piece, through the eyes of whoever puts it on. */
	private void ownPlates() {
		eyes();
		ctx.getInput().resizeWindow(1280, 720);
		server(p -> {
			p.getInventory().setSelectedSlot(0);
			for (SuitPiece piece : ONE_BY_ONE) p.getInventory().setItem(ONE_BY_ONE.indexOf(piece), new ItemStack(Phase1Items.piece(Phase1Suits.MARK_I, piece)));
		});
		command("tp @a[name=!" + Doll.NAME + "] " + (X + 5) + " " + y + " " + (Z + 5) + " -30 6"); // nobody before them
		ctx.waitTicks(20);
		Film film = Film.start(ctx, "mark1_premiere").roll(6);
		for (int i = 0; i < ONE_BY_ONE.size(); i++) {
			int slot = i;
			ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
			film.roll(5);
			ctx.getInput().pressKey(options -> options.keyUse);
			film.roll(26);
		}
		film.roll(10).stop();
		ctx.getInput().resizeWindow(854, 480);
		check("and on themselves", test(p -> java.util.Arrays.stream(SuitPiece.values()).allMatch(piece -> p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase1Suits.MARK_I, piece)))));
		ownEyesShut();
	}

	private void eyes() {
		cut();
		language("fr_fr");
		command("gamemode adventure @a");
		command("tp @a[name=!" + Doll.NAME + "] " + (X + 5) + " " + y + " " + (Z + 5) + " 150 6");
		server(p -> {
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			for (var each : p.level().getServer().getAdvancements().getAllAdvancements()) for (String criterion : p.getAdvancements().getOrStartProgress(each).getRemainingCriteria()) p.getAdvancements().award(each, criterion);
			for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
			p.getInventory().clearContent();
		});
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> {
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(true);
		});
	}

	private void ownEyesShut() {
		server(p -> {
			for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
		});
		command("gamemode spectator @a[name=!" + Doll.NAME + "]");
		language("en_us");
	}

	/** Of what is written on the screen, which goes with those pictures. */
	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}
}
