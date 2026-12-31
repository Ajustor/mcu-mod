package com.mcumod.gametest;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.synth.CradleBlock;
import com.mcumod.phases.phase2.synth.SynthMind;
import com.mcumod.phases.phase2.synth.Synthezoid;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Vision and Ultron: born in the cradle, at somebody's side, and with somebody inside. */
final class SynthScenes extends HeroScenes {

	private static final BlockPos.MutableBlockPos CRADLE = new BlockPos.MutableBlockPos();

	SynthScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
		CRADLE.set(60, ground, -3);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("time set noon");
		command("gamemode survival @a");
		needs(SyntheticBody.VISION, "vision");
		needs(SyntheticBody.ULTRON, "ultron");
		disguise();
		if (!"needs".equals(Played.part())) {
			birth();
			ally();
			upload();
			ultron();
			deaths();
		}
		com.mcumod.McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void hand(Item item) {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, item == null ? ItemStack.EMPTY : new ItemStack(item)));
		ctx.waitTicks(3);
	}

	private void use(boolean crouching) {
		if (crouching) ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(4);
	}

	private void hold(KeyMapping key, int ticks) {
		ctx.getInput().holdKey(key);
		ctx.waitTicks(ticks);
		ctx.getInput().releaseKey(key);
		ctx.waitTicks(2);
	}

	private List<Synthezoid> synths(ServerPlayer p) {
		return List.copyOf(p.level().getEntities(Phase2Entities.SYNTHEZOID, s -> s.isAlive()));
	}

	private boolean synth(Predicate<Synthezoid> what) {
		return test(p -> synths(p).size() == 1 && what.test(synths(p).getFirst()));
	}

	private int content() {
		return sp.getServer().computeOnServer(s -> {
			var state = s.overworld().getBlockState(CRADLE);
			var other = s.overworld().getBlockState(CRADLE.north());
			return state.hasProperty(CradleBlock.CONTENT) && other.hasProperty(CradleBlock.CONTENT) && state.getValue(CradleBlock.CONTENT).equals(other.getValue(CradleBlock.CONTENT))
					? state.getValue(CradleBlock.CONTENT) : -1;
		});
	}

	private void birth() {
		server(this::reset);
		view(CameraType.FIRST_PERSON, 180, 45);
		hand(Phase2Items.CRADLE_ITEM);
		view(CameraType.FIRST_PERSON, 180, 28);
		use(false);
		if (content() != 0) command("setblock 60 " + y + " -3 mcu:regeneration_cradle[facing=north,part=foot]");
		check("the cradle stands on two blocks", content() == 0);
		view(CameraType.FIRST_PERSON, 180, 26);
		hand(Phase2Items.VIBRANIUM_BODY);
		use(false);
		check("a body in the cradle", content() == 1);
		hand(Phase2Items.MIND_STONE);
		use(false);
		check("and the stone on its forehead", content() == 2 && test(p -> p.getMainHandItem().isEmpty()));
		command("tp @a 58.2 " + (y + 1.2) + " -1.8 -145 38");
		server(p -> p.getAbilities().flying = false);
		ctx.waitTicks(4);
		shot("v1_cradle");
		view(CameraType.FIRST_PERSON, 180, 26);
		hand(null);
		use(true);
		check("crouching, the stone comes out again", content() == 1 && test(p -> p.level().getEntities(EntityTypes.ITEM, e -> e.getItem().is(Phase2Items.MIND_STONE)).size()
				+ p.getInventory().countItem(Phase2Items.MIND_STONE) == 1));
		command("kill @e[type=item]");
		server(p -> p.getInventory().clearContent());
		hand(Phase2Items.MIND_STONE);
		use(false);
		check("no life without lightning", content() == 2 && test(p -> synths(p).isEmpty()));
		// Thor's own lightning, struck beside the cradle.
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.withValor(1000).with("thor"));
			HeroScenes.maxOut(p, "thor");
		});
		hand(Phase1Items.MJOLNIR);
		command("tp @a 60.5 " + y + " 2.5 195 25");
		ctx.waitTicks(5);
		hold(Keys.PRIMARY, 2);
		ctx.waitTicks(3);
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE));
		hand(null);
		check("Thor's lightning wakes Vision", content() == 0 && synth(s -> s.kind() == SyntheticBody.VISION));
		check("for whoever stood there", test(p -> synths(p).getFirst().belongsTo(p)));
		ctx.waitTicks(25);
		command("effect clear @a");
		command("fill 55 " + y + " -8 65 " + y + " 2 minecraft:air replace minecraft:fire");
		command("setblock 60 " + y + " -3 air");
		command("kill @e[type=item]");
	}

	private void ally() {
		server(this::reset);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(30);
		shot("v2_vision_beside");
		check("he stays at one's side", test(p -> synths(p).getFirst().distanceTo(p) < 5));

		// A wall between them does not stop him.
		command("fill 50 " + y + " 8 71 " + (y + 7) + " 9 minecraft:stone");
		command("tp @a 60.5 " + y + " 14.5 180 0");
		boolean ghostly = false;
		for (int i = 0; i < 120; i++) {
			ctx.waitTicks(1);
			if (!ghostly && synth(Synthezoid::isPhasing)) {
				ghostly = true;
				ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
				ctx.waitTicks(3);
				shot("v3_through_the_wall");
			}
		}
		check("he goes through walls", ghostly && test(p -> synths(p).getFirst().distanceTo(p) < 5));
		check("and is solid again on the other side", synth(s -> !s.isPhasing()));
		command("fill 50 " + y + " 8 71 " + (y + 7) + " 9 air");

		view(CameraType.FIRST_PERSON, 180, 0);
		command("summon minecraft:husk 60.5 " + y + " -8.5 {PersistenceRequired:1b,NoAI:1b}");
		for (int i = 0; i < 160 && test(p -> p.level().getEntities(EntityTypes.HUSK, e -> e.getHealth() == e.getMaxHealth()).size() == 1); i++) ctx.waitTicks(1);
		shot("v4_his_beam");
		for (int i = 0; i < 200 && test(p -> !p.level().getEntities(EntityTypes.HUSK, e -> e.isAlive()).isEmpty()); i++) ctx.waitTicks(1);
		check("his beam kills monsters", test(p -> p.level().getEntities(EntityTypes.HUSK, e -> e.isAlive()).isEmpty()));

		// Face to face: hammer, orders, and back to being a body.
		face();
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.withValor(100).with("thor")));
		hand(Phase1Items.MJOLNIR);
		use(false);
		check("he lifts Mjolnir", synth(s -> s.getMainHandItem().is(Phase1Items.MJOLNIR)) && test(p -> !p.getMainHandItem().is(Phase1Items.MJOLNIR)));
		ctx.waitTicks(6);
		shot("v5_vision_lifts");
		hand(null);
		use(false);
		check("and gives it back", synth(s -> s.getMainHandItem().isEmpty()) && holds(Phase1Items.MJOLNIR));
		server(this::reset);
		face();
		use(false);
		server(p -> {
			synths(p).getFirst().setNoAi(true);
			synths(p).getFirst().teleportTo(60.5, y, -1.5);
		});
		ctx.waitTicks(4);
		use(false); // the first click made him follow again
		server(p -> synths(p).getFirst().setNoAi(false));
		check("told to stay, he guards", synth(Synthezoid::isGuarding));
		command("tp @a 60.5 " + y + " 25.5 180 0");
		ctx.waitTicks(40); // on purpose: long enough for him to come
		check("he does not follow then", test(p -> synths(p).getFirst().distanceTo(p) > 15));
		face();
		use(false);
		check("told again, he follows", synth(s -> !s.isGuarding()));
	}

	/** Right in front of him; he is told to stay. */
	private void face() {
		server(p -> {
			Synthezoid s = synths(p).getFirst();
			s.guard();
			s.teleportTo(60.5, y, -1.5);
			s.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
			s.guard();
			p.teleportTo(p.level(), 60.5, y, 0.7, java.util.Set.of(), 180f, 8f, false);
		});
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(5);
	}

	private int body(ServerPlayer p) {
		int n = 0;
		for (Mannequin m : p.level().getEntities(EntityTypes.MANNEQUIN, e -> true)) if (SynthMind.isOwnBody(m) && m.isAlive()) n++;
		return n;
	}

	/** Neither food nor air, and wings that cost nothing. */
	private void needs(int kind, String who) {
		server(p -> {
			reset(p);
			SynthMind.enter(p, Synthezoid.create(p.level(), kind, new net.minecraft.world.phys.Vec3(60.5, y, -1.5), 0, p));
		});
		ctx.waitTicks(15);
		server(p -> p.getFoodData().setFoodLevel(3));
		ctx.waitTicks(12);
		check(who + " is never hungry", until(100, () -> test(p -> SyntheticBody.of(p) == kind && p.getFoodData().getFoodLevel() == 20)));
		command("fill 58 " + y + " -2 63 " + (y + 4) + " 3 minecraft:glass");
		command("fill 59 " + y + " -1 62 " + (y + 3) + " 2 minecraft:water");
		view(CameraType.FIRST_PERSON, 180, 0);
		float health = ownHealth();
		server(p -> p.setAirSupply(-15));
		ctx.waitTicks(12);
		boolean breathes = until(60, () -> test(p -> p.isUnderWater() && p.getAirSupply() > 280));
		check("nor out of breath", breathes && ownHealth() >= health);
		shot("n1_no_bars_" + who);
		command("fill 58 " + y + " -2 63 " + (y + 4) + " 3 air");
		ctx.waitTicks(10);
		for (int i = 0; i < 2; i++) {
			ctx.getInput().holdKey(options -> options.keyJump);
			ctx.waitTicks(i == 0 ? 1 : 16);
			ctx.getInput().releaseKey(options -> options.keyJump);
			ctx.waitTicks(1);
		}
		boolean flies = test(p -> p.getAbilities().flying);
		for (int i = 0; i < 40; i++) {
			server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(com.mcumod.core.abilities.ResourceType.STAMINA, -1000)));
			ctx.waitTicks(1);
			flies &= test(p -> p.getAbilities().flying);
		}
		check("and flies with no stamina left", flies && playerY() > y + 2);
		server(SynthMind::recall);
		check("back home", until(100, () -> test(p -> !SyntheticBody.is(p))));
		ctx.waitTicks(15);
		check("with feet on the ground", until(100, () -> test(p -> !p.getAbilities().mayfly)));
		shot("n2_bars_again_" + who);
		server(p -> synths(p).forEach(net.minecraft.world.entity.Entity::discard));
	}

	private String worn() {
		return ctx.computeOnClient(mc -> {
			var name = com.mcumod.phases.phase2.synth.Disguise.name(mc.player);
			return name == null ? "" : name.getString();
		});
	}

	private String listed() {
		return ctx.computeOnClient(mc -> mc.gui.hud.getTabList().getNameForDisplay(mc.getConnection().getPlayerInfo(mc.player.getUUID())).getString());
	}

	private void ask(String who) {
		ctx.setScreen(() -> null);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 6);
		check("slot 8: whose looks?", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.DisguiseScreen)));
		ctx.getInput().typeChars(who);
		ctx.waitTicks(3);
	}

	/** Vision in the looks of a real player, who is asked of {@link Strangers}. */
	private void disguise() {
		server(p -> {
			reset(p);
			SynthMind.enter(p, Synthezoid.create(p.level(), SyntheticBody.VISION, new net.minecraft.world.phys.Vec3(60.5, y, -1.5), 0, p));
		});
		ctx.waitTicks(15);
		String real = test(p -> true) ? ctx.computeOnClient(mc -> mc.player.getDisplayName().getString()) : "";
		ask("jeb_");
		shot("d1_whose_looks");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		check("the looks and the name of a player who is not there (" + worn() + ")", until(300, () -> worn().equals("jeb_")));
		check("read above the head", ctx.computeOnClient(mc -> mc.player.getDisplayName().getString().equals("jeb_")));
		check("the server speaks of them so too, and still knows who it is", test(p -> p.getDisplayName().getString().equals("jeb_") && p.getGameProfile().name().equals(real)));
		check("and so does the player list (" + listed() + ")", until(40, () -> listed().equals("jeb_")));
		check("their skin arrives", until(300, () -> ctx.computeOnClient(mc -> mc.player.getSkin().body().texturePath().getPath().startsWith("skins/"))));
		ctx.waitTicks(20);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("d2_as_somebody");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		shot("d3_from_behind");
		view(CameraType.FIRST_PERSON, 180, 0);
		hand(null);
		shot("d4_their_arm");
		ask("no such one");
		shot("d5_bad_name");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		ctx.waitTicks(5); // on purpose: it would have closed the screen at once
		check("a name nobody can have is not asked", ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.DisguiseScreen) && worn().equals("jeb_"));
		ctx.waitTicks(35);
		ask("zz_no_one_9x7q_");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		ctx.waitTicks(30);
		shot("d6_unknown");
		ctx.waitTicks(70); // on purpose: long enough for the answer to come
		check("nor does an unknown one change anything", worn().equals("jeb_"));
		ask("");
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.phase2.synth.Disguise.Wish("")));
		check("Vision again", until(40, () -> worn().isEmpty() && listed().equals(real)));
		ctx.setScreen(() -> null);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("d7_vision_again");
		ctx.waitTicks(35);
		ask(real);
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		check("their own human looks", until(40, () -> worn().equals(real)));
		server(SynthMind::recall);
		check("back home, nothing worn", until(100, () -> test(p -> !SyntheticBody.is(p) && !p.hasAttached(McuAttachments.DISGUISE))));
		ctx.waitTicks(15);
		server(p -> synths(p).forEach(net.minecraft.world.entity.Entity::discard));
	}

	private void upload() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.withValor(30).with("soldier").with("mystic"));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		});
		ctx.waitTicks(12);
		face();
		hand(Phase2Items.NEURAL_LINK);
		use(false);
		ctx.waitTicks(12);
		check("the mind is in Vision", until(100, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && synths(p).isEmpty())));
		check("one's own body sleeps, in its armour", until(60, () -> test(p -> body(p) == 1 && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty())));
		check("what is in the blood stayed there, what is learnt came along", test(p -> !HeroPowers.has(p, "soldier") && HeroPowers.has(p, "mystic")));
		boolean stronger = until(60, () -> test(p -> p.getMaxHealth() >= 50));
		check("a stronger body (" + ownHealth() + ")", stronger);
		check("that flies", until(60, () -> test(p -> p.getAbilities().mayfly)));
		server(p -> p.teleportTo(p.level(), 60.5, y, -3.5, java.util.Set.of(), 0f, 25f, false));
		ctx.waitTicks(4);
		shot("v6_own_body_asleep");
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("v7_as_vision");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		shot("v8_his_cape");

		target(-9);
		view(CameraType.FIRST_PERSON, 180, 0);
		float golem = health();
		ctx.getInput().holdKey(Keys.PRIMARY);
		ctx.waitTicks(2);
		shot("v9_mind_beam");
		ctx.getInput().releaseKey(Keys.PRIMARY);
		ctx.waitTicks(4);
		check("primary: the beam", until(60, () -> health() < golem));
		clearTargets();

		float before = ownHealth();
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(6);
		command("damage @p 10 minecraft:mob_attack");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(4);
		shot("v10_weightless");
		check("secondary: nothing touches him", ownHealth() >= before);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		until(40, () -> !channelling());
		command("damage @p 10 minecraft:mob_attack");
		ctx.waitTicks(2); // on purpose: it hurts at once, and what is lost comes back
		check("until he is solid again", ownHealth() < before);

		command("fill 50 " + y + " -6 71 " + (y + 7) + " -4 minecraft:stone");
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.UTILITY, 5);
		check("utility: through the wall (z " + playerZ() + ")", playerZ() < -6);
		command("fill 50 " + y + " -6 71 " + (y + 7) + " -4 air");

		// Far away: the body must be fetched.
		command("tp @a 1500.5 " + y + " 1500.5 180 0");
		ctx.waitTicks(40);
		hold(Keys.ULTIMATE, 40);
		for (int i = 0; i < 300 && test(p -> SyntheticBody.is(p)); i++) ctx.waitTicks(1);
		ctx.waitTicks(12);
		check("ultimate: back in one's own body, from far away", until(100, () -> test(p -> !SyntheticBody.is(p) && p.distanceToSqr(60.5, y, 0.7) < 9 && body(p) == 0)));
		check("with its armour and its powers", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE) && HeroPowers.has(p, "soldier") && HeroPowers.has(p, "mystic")));
		boolean ordinary = until(100, () -> test(p -> p.getMaxHealth() < 30));
		check("and an ordinary health (" + ownHealth() + ")", ordinary);
		check("the link is still there", test(p -> p.getInventory().countItem(Phase2Items.NEURAL_LINK) == 1));
		command("tp @a 1500.5 " + y + " 1500.5 180 0");
		settle();
		ctx.waitTicks(20);
		check("Vision stayed where he was left", until(200, () -> synth(s -> s.kind() == SyntheticBody.VISION && s.isGuarding())));
		// Crouching with an empty hand: stone and body.
		server(p -> synths(p).getFirst().teleportTo(60.5, y, -1.5));
		view(CameraType.FIRST_PERSON, 180, 0);
		server(p -> synths(p).forEach(net.minecraft.world.entity.Entity::discard));
		server(p -> Synthezoid.create(p.level(), SyntheticBody.VISION, new net.minecraft.world.phys.Vec3(60.5, y, -1.5), 0, p));
		face();
		hand(null);
		use(true);
		ctx.waitTicks(2);
		check("crouching: his stone, and a body to wake again", until(60, () -> test(p -> synths(p).isEmpty() && found(p, Phase2Items.MIND_STONE) == 1 && found(p, Phase2Items.VIBRANIUM_BODY) == 1)));
		command("kill @e[type=item]");
	}

	private int found(ServerPlayer p, Item item) {
		return p.getInventory().countItem(item) + p.level().getEntities(EntityTypes.ITEM, e -> e.isAlive() && e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	private void ultron() {
		server(this::reset);
		command("setblock 60 " + y + " -4 mcu:regeneration_cradle[facing=north,part=head]");
		command("setblock 60 " + y + " -3 mcu:regeneration_cradle[facing=north,part=foot]");
		command("setblock 60 " + y + " -4 mcu:regeneration_cradle[facing=north,part=head]");
		view(CameraType.FIRST_PERSON, 180, 26);
		hand(Phase2Items.ULTRON_BODY);
		use(false);
		check("the body of Ultron", content() == 3);
		ctx.waitTicks(3);
		shot("u1_cradle");
		hand(Phase1Items.ARC_REACTOR);
		use(false);
		ctx.waitTicks(3);
		check("stands up with a reactor", until(60, () -> synth(s -> s.isEmpty()) && content() == 0));
		command("setblock 60 " + y + " -3 air");
		face();
		hand(Phase2Items.NEURAL_LINK);
		use(false);
		ctx.waitTicks(12);
		check("the mind is in Ultron", until(100, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.ULTRON && body(p) == 1)));
		check("who is not worthy of the hammer", test(p -> !((com.mcumod.phases.phase1.item.ThorWeaponItem) Phase1Items.MJOLNIR).obeys(p)));
		hand(null);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("u2_as_ultron");
		target(-9);
		view(CameraType.FIRST_PERSON, 180, 0);
		float golem = health();
		ctx.getInput().holdKey(Keys.PRIMARY);
		ctx.waitTicks(2);
		shot("u3_red_beam");
		ctx.getInput().releaseKey(Keys.PRIMARY);
		ctx.waitTicks(4);
		check("primary: the red beam", until(60, () -> health() < golem));
		clearTargets();
		command("summon minecraft:husk 60.5 " + y + " -11.5 {PersistenceRequired:1b,equipment:{chest:{id:\"minecraft:iron_chestplate\"}}}");
		ctx.waitTicks(3);
		double far = huskZ();
		tap(Keys.SECONDARY, 6);
		check("secondary: metal comes to him (z " + far + " then " + huskZ() + ")", huskZ() > far + 1);
		tap(Keys.UTILITY, 10);
		check("utility: three drones", test(p -> synths(p).stream().filter(s -> s.kind() == Synthezoid.DRONE).count() == 3));
		shot("u4_legion");
		for (int i = 0; i < 200 && test(p -> !p.level().getEntities(EntityTypes.HUSK, e -> e.isAlive()).isEmpty()); i++) ctx.waitTicks(1);
		check("who fight for him", test(p -> p.level().getEntities(EntityTypes.HUSK, e -> e.isAlive()).isEmpty()));
		command("kill @e[type=mcu:synthezoid]");
		ctx.waitTicks(25);
		command("kill @e[type=item]");
	}

	private double huskZ() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).stream().mapToDouble(e -> e.getZ()).findFirst().orElse(99));
	}

	/** In Vision with a body asleep: into Ultron and, once that body is dead, into a Vision built with Ultron's own hands. */
	private void hop() {
		hand(null);
		server(p -> {
			p.teleportTo(p.level(), 60.5, y, 0.7, java.util.Set.of(), 180f, 8f, false);
			p.setHealth(p.getMaxHealth() / 2);
			Synthezoid.create(p.level(), SyntheticBody.ULTRON, new net.minecraft.world.phys.Vec3(60.5, y, -1.5), 0, p);
		});
		ctx.waitTicks(10);
		hand(Phase2Items.NEURAL_LINK);
		use(false);
		ctx.waitTicks(12);
		check("from Vision straight into Ultron", until(100, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.ULTRON && body(p) == 1)));
		check("Vision stays behind, as worn as he was left", synth(s -> s.kind() == SyntheticBody.VISION && s.isGuarding() && s.getHealth() < s.getMaxHealth() * 0.7f));
		command("kill @e[type=mcu:synthezoid]");
		ctx.waitTicks(25);
		command("kill @e[type=item]");

		command("kill @e[type=mannequin]");
		ctx.waitTicks(5);
		check("one's own body dead, one lives on in Ultron", until(60, () -> test(p -> p.isAlive() && SyntheticBody.of(p) == SyntheticBody.ULTRON && body(p) == 0)));
		command("setblock 60 " + y + " -4 mcu:regeneration_cradle[facing=north,part=head]");
		command("setblock 60 " + y + " -3 mcu:regeneration_cradle[facing=north,part=foot]");
		command("setblock 60 " + y + " -4 mcu:regeneration_cradle[facing=north,part=head]");
		command("tp @a 60.5 " + y + " 0.5 180 26");
		ctx.waitTicks(8);
		hand(Phase2Items.VIBRANIUM_BODY);
		use(false);
		hand(Phase2Items.MIND_STONE);
		use(false);
		check("Ultron lays Vision's body in the cradle", content() == 2);
		hand(null);
		command("summon minecraft:lightning_bolt 60.5 " + y + " -6.5");
		ctx.waitTicks(20);
		check("lightning wakes Vision, for Ultron", until(100, () -> test(p -> synths(p).size() == 1 && synths(p).getFirst().kind() == SyntheticBody.VISION && synths(p).getFirst().belongsTo(p))));
		command("setblock 60 " + y + " -3 air");
		command("fill 55 " + y + " -8 65 " + y + " 2 minecraft:air replace minecraft:fire");
		face();
		hand(Phase2Items.NEURAL_LINK);
		use(false);
		ctx.waitTicks(12);
		check("from Ultron into the Vision he made", until(100, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && p.isAlive() && body(p) == 0)));
		check("Ultron's body stands empty behind him", synth(Synthezoid::isEmpty));
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("u5_vision_after_ultron");
	}

	/** Still in Ultron, with a body asleep. */
	private void deaths() {
		command("damage @p 1000 minecraft:mob_attack");
		ctx.waitTicks(15);
		check("the machine destroyed, one wakes up at home", until(100, () -> test(p -> p.isAlive() && !SyntheticBody.is(p) && body(p) == 0)));
		check("nothing left of the machine but scrap", test(p -> synths(p).isEmpty() && found(p, Phase1Items.TITANIUM_INGOT) == 6));
		command("kill @e[type=item]");

		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("spider"));
			Synthezoid.create(p.level(), SyntheticBody.VISION, new net.minecraft.world.phys.Vec3(60.5, y, -1.5), 0, p);
		});
		face();
		hand(Phase2Items.NEURAL_LINK);
		use(false);
		ctx.waitTicks(12);
		hop();
		hold(Keys.ULTIMATE, 40);
		check("without a body to go back to, one stays Vision", test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && p.isAlive()));
		command("gamerule immediate_respawn true");
		command("kill @a");
		ctx.waitTicks(30);
		check("and dies with him: a human again, with their own powers", until(200, () -> test(p -> p.isAlive() && !SyntheticBody.is(p) && HeroPowers.has(p, "spider") && p.getMaxHealth() < 30)));
	}
}
