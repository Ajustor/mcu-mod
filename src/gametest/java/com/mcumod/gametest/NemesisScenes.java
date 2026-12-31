package com.mcumod.gametest;

import com.mcumod.core.McuConfig;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.phases.phase1.entity.HulkRock;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.rival.Killmonger;
import com.mcumod.phases.rival.Rival;
import com.mcumod.phases.rival.RivalKind;
import com.mcumod.phases.rival.RivalRules;
import com.mcumod.phases.rival.Rivals;
import com.mcumod.phases.rival.Trophies;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.Trooper;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The rivals: what they look like, how each of them fights, and the story of one of them from the first meeting to a revenge. */
final class NemesisScenes extends HydraFights {

	/** Far from where the world begins: they go near no home. */
	private static final int FAR = 400;

	private NemesisScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "look" -> twice(ctx, NemesisScenes::new, NemesisScenes::look, null);
			case "fights" -> twice(ctx, NemesisScenes::new, NemesisScenes::fights, null);
			default -> twice(ctx, NemesisScenes::new, NemesisScenes::story, NemesisScenes::revenge);
		}
	}

	// ------------------------------------------------------------------------------------------------ what they look like

	private void look() {
		floor();
		server(p -> {
			p.getInventory().clearContent();
			for (RivalKind kind : RivalKind.values()) {
				Rival one = kind.type().create(p.level(), EntitySpawnReason.EVENT);
				one.setNoAi(true);
				one.snapTo(FAR + 0.5 + (kind.ordinal() - 2) * 2.3, high, -5.5, 0, 0);
				one.setYHeadRot(0);
				one.setYBodyRot(0);
				p.level().addFreshEntity(one);
			}
		});
		check("five of them", within(60, p -> rivals(p).size() == 5));
		face(new Vec3(FAR + 0.5, high + 1.2, -5.5));
		settle();
		shot("a_together");
		for (RivalKind kind : RivalKind.values()) {
			server(p -> p.teleportTo(FAR + 0.5 + (kind.ordinal() - 2) * 2.3, high, kind == RivalKind.ABOMINATION ? -1.6 : -2.7));
			ctx.waitTicks(4);
			face(new Vec3(FAR + 0.5 + (kind.ordinal() - 2) * 2.3, high + (kind == RivalKind.ABOMINATION ? 1.8 : 1.3), -5.5));
			settle();
			shot("b_" + kind.id());
		}
		server(p -> rivals(p).forEach(Rival::discard));
		for (RivalKind kind : RivalKind.values()) {
			server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Trophies.of(kind))));
			check(kind.id() + ": what he left is on the face", until(40, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(Trophies.WORN, -1)) == kind.ordinal()));
			look(CameraType.THIRD_PERSON_FRONT);
			settle();
			shot("c_" + kind.id());
		}
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)));
		check("a helmet hides it", until(40, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(Trophies.WORN, -1)) == -1));
		server(p -> {
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Trophies.of(RivalKind.KILLMONGER)));
			Gear.set(p, GearSlot.FACE, ItemStack.EMPTY);
			for (RivalKind kind : RivalKind.values()) p.getInventory().add(new ItemStack(Trophies.of(kind)));
		});
		ctx.waitTicks(6);
		shot("d_on_the_head");
		look(CameraType.FIRST_PERSON);
		shot("e_icons");
	}

	private void look(CameraType from) {
		ctx.runOnClient(mc -> mc.options.setCameraType(from));
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------------------------------------ how they fight

	private void fights() {
		floor();
		command("effect give @a minecraft:resistance infinite 2 true");
		for (RivalKind kind : RivalKind.values()) {
			server(p -> {
				p.getInventory().clearContent();
				p.setHealth(p.getMaxHealth());
				p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
				HeroPowers.grantPath(p, kind.path());
				HeroPowers.addXp(p, kind.path(), HeroProgress.xpForLevel(20));
			});
			call(kind);
			switch (kind) {
				case CROSSBONES -> crossbones();
				case WHIPLASH -> whiplash();
				case MORDO -> mordo();
				case ABOMINATION -> abomination();
				case KILLMONGER -> killmonger();
			}
			server(p -> rivals(p).forEach(Rival::discard));
			ctx.waitTicks(10);
		}
	}

	private void call(RivalKind kind) {
		put(FAR + 0.5, high, 0.5);
		check(kind.id() + " comes when he is called", until(200, () -> test(p -> him(p) != null || Rivals.come(p, kind) != null)));
		check(kind.id() + " is ready", until(120, () -> test(p -> him(p) != null && him(p).action() != Trooper.AWAKEN)));
	}

	/** Makes him do that, from that far, and waits for what comes of it. */
	private boolean does(String picture, int action, double away, int ticks, Predicate<ServerPlayer> then) {
		boolean[] done = {false};
		for (int tries = 0; tries < 6 && !done[0]; tries++) {
			server(p -> {
				Rival him = him(p);
				p.setHealth(p.getMaxHealth());
				him.setNoGravity(false);
				him.teleportTo(FAR + 0.5, high, 0.5);
				him.setDeltaMovement(Vec3.ZERO);
				p.teleportTo(FAR + 0.5, high, 0.5 + away);
			});
			boolean began = until(400, () -> {
				facing();
				return test(p -> {
					if (p.getHealth() < 8) p.setHealth(p.getMaxHealth());
					return him(p) != null && him(p).action() == action;
				});
			});
			if (began && tries == 0) {
				ctx.waitTicks(8);
				facing();
				shot(picture);
			}
			done[0] = began && until(ticks, () -> test(p -> him(p) != null && then.test(p)));
		}
		return done[0];
	}

	private static boolean hurt(ServerPlayer p) {
		return p.getHealth() < p.getMaxHealth() - 0.5f;
	}

	private void crossbones() {
		check("crossbones charges", does("f_charge", Trooper.WIND_UP, 7, 60, NemesisScenes::hurt));
		check("crossbones punches", does("f_piston", Trooper.THROW, 2, 60, NemesisScenes::hurt));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD)));
		ctx.getInput().holdKey(o -> o.keyUse);
		check("the shield is up", until(60, () -> test(ServerPlayer::isBlocking)));
		check("no shield holds his fists", does("f_guard", Trooper.THROW, 2, 60, p -> p.getCooldowns().isOnCooldown(new ItemStack(Items.SHIELD))));
		ctx.getInput().releaseKey(o -> o.keyUse);
	}

	private void whiplash() {
		server(p -> {
			HeroScenes.dress(p, Phase1Suits.MARK_III);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.ARC_ENERGY, 100000f));
		});
		float[] full = {energy()};
		check("whiplash lashes, and tears a piece off", does("g_lash", Trooper.THROW, 7.5, 60, p -> !all(p).isEmpty()));
		server(p -> all(p).forEach(it -> it.setDeltaMovement(Vec3.ZERO)));
		ctx.waitTicks(10);
		facing();
		shot("g_torn");
		check("the reactor stays", test(p -> !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
		check("whiplash sweeps", does("g_sweep", Trooper.VOLLEY, 3, 60, NemesisScenes::hurt));
		check("and the suit is emptier (" + full[0] + " to " + energy() + ")", energy() < full[0] - 5);
		check("one piece in a fight, no more", test(p -> missing(p) == 1 || missing(p) == 0));
		server(p -> all(p).forEach(it -> it.teleportTo(p.getX(), p.getY(), p.getZ())));
		check("only its owner picks it up", until(60, () -> test(p -> all(p).isEmpty())) && carriedPieces() == 4);
	}

	private static List<ItemEntity> all(ServerPlayer p) {
		return p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(40), it -> it.getItem().getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem);
	}

	private static int missing(ServerPlayer p) {
		int missing = 0;
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) if (p.getItemBySlot(slot).isEmpty()) missing++;
		return missing;
	}

	private int carriedPieces() {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = one(s);
			int n = 4 - missing(p);
			for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem) n++;
			return n;
		});
	}

	private float energy() {
		return sp.getServer().computeOnServer(s -> one(s).getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
	}

	private void mordo() {
		check("mordo throws bolts", does("h_bolts", Trooper.VOLLEY, 9, 90, p -> !p.level().getEntitiesOfClass(EnergyBolt.class, p.getBoundingBox().inflate(30)).isEmpty()));
		check("mordo strikes with the staff", does("h_staff", Trooper.THROW, 2.4, 60, NemesisScenes::hurt));
		server(p -> {
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) p.level().setBlockAndUpdate(new BlockPos(FAR + x, high + 7, 8 + z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
			him(p).teleportTo(FAR + 0.5, high, 0.5);
			p.teleportTo(FAR + 0.5, high + 8, 8.5);
		});
		check("high up, he walks on air to them", until(400, () -> test(p -> him(p) != null && him(p).getY() > high + 5 && him(p).isNoGravity())));
		facing();
		shot("h_on_air");
		put(FAR + 0.5, high, 8.5);
		check("and comes down again", until(200, () -> test(p -> him(p) != null && him(p).onGround() && !him(p).isNoGravity())));
		command("fill " + (FAR - 1) + " " + (high + 7) + " 7 " + (FAR + 1) + " " + (high + 7) + " 9 minecraft:air");
	}

	private void abomination() {
		check("the abomination throws a rock", does("i_rock", Trooper.VOLLEY, 12, 60, p -> !p.level().getEntitiesOfClass(HulkRock.class, p.getBoundingBox().inflate(30)).isEmpty()));
		check("the abomination strikes", does("i_fist", Trooper.THROW, 3, 60, NemesisScenes::hurt));
		check("the abomination shakes the ground", does("i_smash", Trooper.BURST, 3, 60, NemesisScenes::hurt));
		check("and the land stays as it is", test(p -> {
			for (int x = -8; x <= 8; x++) for (int z = -8; z <= 14; z++) if (p.level().getBlockState(new BlockPos(FAR + x, high - 1, z)).isAir()) return false;
			return true;
		}));
	}

	private void killmonger() {
		check("killmonger leaps", does("j_leap", Trooper.WIND_UP, 7, 60, NemesisScenes::hurt));
		check("killmonger claws", does("j_claws", Trooper.THROW, 2, 60, NemesisScenes::hurt));
		server(p -> {
			for (int i = 0; i < 8; i++) {
				him(p).damageCooldownTime = 0;
				him(p).hurtServer(p.level(), p.damageSources().magic(), 9);
			}
		});
		float kept = sp.getServer().computeOnServer(s -> ((Killmonger) him(one(s))).charge());
		check("his suit keeps the blows (" + kept + ")", kept > 0.5f);
		check("and gives them back", does("j_wave", Trooper.BURST, 3, 60, NemesisScenes::hurt));
		check("then it is empty", until(20, () -> test(p -> ((Killmonger) him(p)).charge() < 0.2f)));
	}

	// ------------------------------------------------------------------------------------------------ the story of one of them

	private void story() {
		command("gamerule send_command_feedback false");
		floor();
		command("effect give @a minecraft:resistance infinite 2 true");
		server(p -> {
			p.getInventory().clearContent();
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, "soldier");
			HeroPowers.addXp(p, "soldier", HeroProgress.xpForLevel(Stories.OWN_STORY - 1));
		});
		check("nothing before level " + Stories.OWN_STORY, goalOf("trail") == -1);
		server(p -> HeroPowers.addXp(p, "soldier", HeroProgress.xpForLevel(12)));
		check("then a story of their own", until(20, () -> goalOf("trail") == 0));
		ctx.waitTicks(120); // on purpose: nobody may come
		check("nobody comes before the outpost is found", count() == 0);
		server(p -> p.setAttached(McuAttachments.STORY, progress(p).atLeast("reach:mcu:hydra_outpost", 1)));
		check("it is found", goalOf("trail") == 1);

		command("execute as @a run mcu rivals off");
		ctx.waitTicks(200); // on purpose: nobody may come
		check("they stay away when the server says so", count() == 0 && !McuConfig.rivals());
		command("execute as @a run mcu rivals on");
		int points = points();
		check("he comes for the first time", within(900, p -> him(p) != null));
		facing();
		shot("k_comes");
		check("it is the first time", test(p -> him(p).meeting() == RivalRules.FIRST));
		ready();
		wound(0.6f, false);
		check("he fights on", test(p -> him(p) != null && !him(p).isLeaving()));
		wound(0.49f, false);
		check("at half his life he runs", until(5, () -> test(p -> him(p) != null && him(p).isLeaving())));
		facing();
		ctx.waitTicks(3);
		shot("l_runs");
		check("in the smoke", until(60, () -> count() == 0));
		check("the mission is done and worth a point", goalOf("trail") == -1 && goalOf("trial") == 0 && points() == points + 1);
		check("he remembers what hurt him", test(p -> !Rivals.past(p, RivalKind.CROSSBONES).marks().isEmpty()));

		// The trial: one after the other.
		int times = 8;
		beat();
		check("the first one is not enough", trial() == 0);
		for (int i = 0; i < times; i++) beat();
		check("one after the other, they count (" + trial() + ")", goalOf("trial") == 1);

		sp.getServer().runOnServer(s -> Rivals.soon(one(s)));
		check("he comes again", within(900, p -> him(p) != null));
		check("a little harder to hurt the same way", test(p -> him(p).meeting() == RivalRules.SECOND));
		ready();
		wound(0.4f, false);
		check("this time he holds longer", test(p -> him(p) != null && !him(p).isLeaving()));
		risen();
		wound(0.24f, false);
		check("at a quarter he runs", until(80, () -> count() == 0) && goalOf("trial") == -1 && goalOf("duel") == 0);

		sp.getServer().runOnServer(s -> Rivals.soon(one(s)));
		ctx.waitTicks(200); // on purpose: nobody may come
		check("the duel is not anywhere", count() == 0);
		server(p -> p.setAttached(McuAttachments.STORY, progress(p).found("mcu:hydra_fortress", new StoryProgress.Place("minecraft:overworld", p.getBlockX(), p.getBlockZ()))));
		check("near his lair he waits", within(900, p -> him(p) != null && him(p).meeting() == RivalRules.DUEL));
		ready();
		wound(0.1f, false);
		check("he does not run any more", test(p -> him(p) != null && !him(p).isLeaving()));
		risen();
		wound(0, true);
		check("beaten, he is on his knees", until(20, () -> test(p -> him(p) != null && him(p).isLeaving() && him(p).action() == Trooper.KNEEL)));
		facing();
		ctx.waitTicks(12);
		shot("m_on_his_knees");
		check("then he is gone", until(200, () -> count() == 0));
		check("and leaves his mask", until(100, () -> goalOf("duel") == -1 && carried(Trophies.of(RivalKind.CROSSBONES)) == 1));
		check("and two points (" + points() + " from " + points + ")", points() == points + 4);
		sp.getServer().runOnServer(s -> Rivals.soon(one(s)));
		ctx.waitTicks(200); // on purpose: nobody may come
		check("no revenge for ten days", count() == 0);
	}

	/** The world loaded again, and ten days later. */
	private void revenge() {
		check("what was won is kept", test(p -> Rivals.past(p, RivalKind.CROSSBONES).meeting() == RivalRules.REVENGE) && carried(Trophies.of(RivalKind.CROSSBONES)) == 1);
		put(FAR + 0.5, high, 0.5);
		sp.getServer().runOnServer(s -> ((net.minecraft.world.level.storage.ServerLevelData) s.overworld().getLevelData()).setGameTime(s.overworld().getGameTime() + RivalRules.PEACE));
		check("ten days later, a revenge", within(900, p -> him(p) != null && him(p).meeting() == RivalRules.REVENGE));
		ready();
		wound(0, true);
		check("beaten once more", until(260, () -> count() == 0) && test(p -> Rivals.past(p, RivalKind.CROSSBONES).revenges() == 1));
		check("nothing more to tell, no second mask", carried(Trophies.of(RivalKind.CROSSBONES)) == 1);
	}

	private void ready() {
		check("he gets up to it", until(120, () -> test(p -> him(p) != null && him(p).action() != Trooper.AWAKEN)));
		until(40, () -> test(p -> him(p) != null && him(p).getTarget() != null));
	}

	/** Half his life gone, he gets up again, and nothing reaches him meanwhile. */
	private void risen() {
		check("he no longer holds back", until(40, () -> test(p -> him(p) != null && him(p).action() == Trooper.AWAKEN)) && until(120, () -> test(p -> him(p) != null && him(p).action() != Trooper.AWAKEN)));
	}

	/** Down to that part of his life, by a blow of theirs. */
	private void wound(float left, boolean last) {
		server(p -> {
			Rival him = him(p);
			him.damageCooldownTime = 0;
			if (last || him.getHealth() > him.getMaxHealth() * left) him.setHealth(Math.max(1, him.getMaxHealth() * left + 0.5f));
			him.hurtServer(p.level(), p.damageSources().playerAttack(p), last ? 60 : 4);
		});
		ctx.waitTicks(2);
	}

	private void beat() {
		server(p -> {
			Mob husk = EntityTypes.HUSK.create(p.level(), EntitySpawnReason.EVENT);
			husk.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
			p.level().addFreshEntity(husk);
			husk.hurtServer(p.level(), p.damageSources().playerAttack(p), 500);
		});
		ctx.waitTicks(3);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void floor() {
		put(FAR + 0.5, high, 0.5);
		check("a lawn to fight on", until(200, () -> {
			ground(FAR, 0, 48);
			return test(p -> !p.level().getBlockState(new BlockPos(FAR - 48, high - 1, -48)).isAir() && !p.level().getBlockState(new BlockPos(FAR + 48, high - 1, 48)).isAir());
		}));
		put(FAR + 0.5, high, 0.5);
	}

	private static ServerPlayer one(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static List<Rival> rivals(ServerPlayer p) {
		return p.level().getEntitiesOfClass(Rival.class, new AABB(p.blockPosition()).inflate(80));
	}

	private static Rival him(ServerPlayer p) {
		return rivals(p).stream().findFirst().orElse(null);
	}

	private int count() {
		return sp.getServer().computeOnServer(s -> rivals(one(s)).size());
	}

	private void facing() {
		Vec3 at = sp.getServer().computeOnServer(s -> him(one(s)) == null ? null : him(one(s)).getEyePosition());
		if (at != null) face(at);
	}

	/** Those of the missions: each level gives one as well, and fights give levels. */
	private int points() {
		return sp.getServer().computeOnServer(s -> HeroPowers.progress(one(s)).points("soldier") - HeroPowers.progress(one(s)).level("soldier"));
	}

	private int trial() {
		return sp.getServer().computeOnServer(s -> progress(one(s)).deeds().getOrDefault("use:mcu:crossbones_trial", 0));
	}

	private static StoryProgress progress(ServerPlayer p) {
		return p.getAttachedOrElse(McuAttachments.STORY, StoryProgress.NEW);
	}

	/** Which goal of it is next; -1 when none is, or nobody asks for it. */
	private int goalOf(String mission) {
		return sp.getServer().computeOnServer(s -> {
			var story = Stories.of(one(s).registryAccess());
			var progress = Stories.progress(one(s));
			return story.open(progress).stream().filter(it -> it.id().equals("mcu:rival_crossbones/" + mission)).findFirst().map(it -> story.current(progress, it)).orElse(-1);
		});
	}
}
