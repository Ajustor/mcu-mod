package com.mcumod.gametest;

import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.synth.NeuralLink;
import com.mcumod.phases.phase2.synth.VisionStone;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.synth.SynthAbilities;
import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.phase2.stone.StonePanels;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.synth.CradleBlock;
import com.mcumod.phases.phase2.synth.SynthLife;
import com.mcumod.phases.phase2.synth.SynthMind;
import com.mcumod.phases.phase2.synth.Infinite;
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
		if ("cradle".equals(Played.part())) {
			cradle();
			com.mcumod.McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		if ("life".equals(Played.part())) {
			life();
			com.mcumod.McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		if ("look".equals(Played.part())) {
			looks();
			return;
		}
		if ("infinite".equals(Played.part())) {
			infinite();
			com.mcumod.McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		if ("infinite_look".equals(Played.part())) {
			infiniteLooks();
			return;
		}
		if ("bodies".equals(Played.part())) {
			bodies();
			com.mcumod.McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		if ("gems".equals(Played.part())) {
			gems();
			com.mcumod.McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		if ("stone".equals(Played.part())) {
			stone();
			com.mcumod.McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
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

	/** A mind is enough to wake him: no lightning for whoever goes in themselves. */
	private void cradle() {
		server(this::reset);
		command("weather clear");
		command("setblock 60 " + y + " -4 mcu:regeneration_cradle[facing=north,part=head]");
		command("setblock 60 " + y + " -3 mcu:regeneration_cradle[facing=north,part=foot]");
		command("setblock 60 " + y + " -4 mcu:regeneration_cradle[facing=north,part=head]");
		command("tp @a 60.5 " + y + " -0.5 180 26");
		view(CameraType.FIRST_PERSON, 180, 26);
		ctx.waitTicks(10);
		hand(Phase2Items.VIBRANIUM_BODY);
		use(false);
		hand(Phase2Items.NEURAL_LINK);
		use(false);
		check("a body without a stone takes one in, and stays without", content() == 0 && test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && p.getAttachedOrElse(McuAttachments.STONELESS, false)));
		hold(Keys.ULTIMATE, 40);
		check("and lets one out", until(100, () -> test(p -> !SyntheticBody.is(p))));
		server(p -> synths(p).forEach(net.minecraft.world.entity.Entity::discard));
		command("tp @a 60.5 " + y + " -0.5 180 26");
		view(CameraType.FIRST_PERSON, 180, 26);
		ctx.waitTicks(10);
		hand(Phase2Items.VIBRANIUM_BODY);
		use(false);
		hand(Phase2Items.MIND_STONE);
		use(false);
		check("the stone is in", content() == 2);
		hand(Phase2Items.NEURAL_LINK);
		server(p -> p.setAttached(McuAttachments.UNDER_SUIT, new com.mcumod.core.attachment.GearContents(List.of(new ItemStack(net.minecraft.world.item.Items.STICK)))));
		use(false);
		check("whoever cannot leave their body loses nothing", content() == 2 && test(p -> !SyntheticBody.is(p) && synths(p).isEmpty()));
		server(p -> p.removeAttached(McuAttachments.UNDER_SUIT));
		use(false);
		check("the link on the cradle: one is Vision, without lightning", until(40, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.VISION)));
		check("the cradle is empty, and nobody else woke up", content() == 0 && test(p -> synths(p).isEmpty()));
		check("with the stone on the forehead", test(p -> !p.getAttachedOrElse(McuAttachments.STONELESS, false)));
		check("and one's own body sleeps beside it", test(p -> p.hasAttached(McuAttachments.OWN_BODY)));
		ctx.waitTicks(10);
		shot("c1_from_the_cradle");

		// It knows them now: worn, and out of the way.
		check("the link is tuned to whoever used it", test(p -> NeuralLink.isTunedTo(p.getMainHandItem(), p)));
		check("a new one cannot be worn yet, nor somebody else's", test(p -> !fits(p, new ItemStack(Phase2Items.NEURAL_LINK)) && !fits(p, tuned(java.util.UUID.randomUUID()))));
		check("one's own can", test(p -> fits(p, p.getMainHandItem())));
		server(p -> {
			Gear.set(p, GearSlot.TEMPLE, p.getMainHandItem().copyAndClear());
			p.closeContainer();
			Synthezoid.create(p.level(), SyntheticBody.ULTRON, new net.minecraft.world.phys.Vec3(60.5, y, 0.5), 180f, p).guard();
		});
		command("tp @a 60.5 " + y + " 3.5 180 10");
		ctx.waitTicks(10);
		sneakTransfer();
		check("worn, crouching: from Vision into the body one looks at", until(40, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.ULTRON)));
		check("Vision stands where he was left", synth(s -> s.kind() == SyntheticBody.VISION));
		server(p -> synths(p).forEach(net.minecraft.world.entity.Entity::discard));
		hold(Keys.ULTIMATE, 40);
		check("back home, the link still worn", until(100, () -> test(p -> !SyntheticBody.is(p) && NeuralLink.isWorn(p))));
		server(p -> synths(p).forEach(net.minecraft.world.entity.Entity::discard));
		command("tp @a 60.5 " + y + " -0.5 180 26");
		ctx.waitTicks(10);
		sneakTransfer();
		check("nobody there: nothing happens", test(p -> !SyntheticBody.is(p) && synths(p).isEmpty()));
		hand(Phase2Items.VIBRANIUM_BODY);
		use(false);
		hand(Phase2Items.MIND_STONE);
		use(false);
		hand(null);
		boolean[] guarded = {true};
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) ->
				guarded[0] && level.getBlockState(hit.getBlockPos()).getBlock() instanceof CradleBlock ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		sneakTransfer();
		check("not where somebody guards the land", content() == 2 && test(p -> !SyntheticBody.is(p) && synths(p).isEmpty()));
		guarded[0] = false;
		ctx.waitTicks(25); // on purpose: the ability rests
		sneakTransfer();
		check("from the cradle too, with nothing in hand", until(40, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.VISION)) && content() == 0);
		server(p -> {
			Synthezoid.create(p.level(), SyntheticBody.ULTRON, new net.minecraft.world.phys.Vec3(60.5, y, 0.5), 180f, p).guard();
			p.setItemInHand(InteractionHand.MAIN_HAND, tuned(java.util.UUID.randomUUID()));
		});
		command("tp @a 60.5 " + y + " 3.5 180 10");
		ctx.waitTicks(10);
		use(false);
		check("somebody else's link takes them nowhere", test(p -> SyntheticBody.of(p) == SyntheticBody.VISION));
		server(p -> Gear.open(p));
		ctx.waitTicks(10);
		shot("c2_worn");
		server(p -> p.closeContainer());
	}

	private void sneakTransfer() {
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(5);
		hold(Keys.SLOT_6, 2);
		ctx.getInput().releaseKey(o -> o.keyShift);
		ctx.waitTicks(5);
	}

	private static ItemStack tuned(java.util.UUID who) {
		ItemStack link = new ItemStack(Phase2Items.NEURAL_LINK);
		link.set(NeuralLink.TUNED, who);
		return link;
	}

	private static boolean fits(ServerPlayer p, ItemStack link) {
		Gear.open(p);
		return p.containerMenu.slots.stream().anyMatch(slot -> slot instanceof com.mcumod.phases.phase2.gear.GearMenu.Place place && place.gear == GearSlot.TEMPLE && place.mayPlace(link));
	}

	/** His three outfits side by side, from before and from behind, then without the stone. */
	private void looks() {
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		for (int bare = 0; bare < 2; bare++) {
			command("kill @e[type=!player]");
			for (int look = 0; look < 3; look++) command("summon mcu:synthezoid " + (62.3 - 1.8 * look) + " " + y + " 0.5 {kind:" + SyntheticBody.VISION + ",look:" + look + ",stoneless:" + (bare == 1) + ",NoAI:1b,NoGravity:1b,Rotation:[180f,0f]}");
			ctx.waitTicks(10);
			closeUp("looks_front_" + bare, 60.5, 1.5, -4.2, 60.5, 1, 0.5, 50);
			closeUp("looks_back_" + bare, 62.5, 2, 4.6, 60.5, 1, 0.5, 50);
		}
	}

	private static final int FAR = 2000;

	static void own(ServerPlayer p, int state) {
		var own = p.getAttached(McuAttachments.OWN_BODY);
		p.setAttached(McuAttachments.OWN_BODY, new com.mcumod.phases.phase2.synth.OwnBody(own.profile(), own.place(), own.body(), own.vigour(), own.food(), state));
	}

	private List<com.mcumod.phases.phase2.synth.SynthBodies.Row> rows() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.BodiesScreen list ? list.rows() : null);
	}

	private void go(java.util.UUID body) {
		ctx.runOnClient(mc -> {
			net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.phase2.synth.SynthBodies.Go(body));
			mc.setScreenAndShow(null);
		});
	}

	private static final String DOLL = "Runaway";

	private <T> T doll(java.util.function.Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayerByName(DOLL) instanceof ServerPlayer one ? what.apply(one) : null);
	}

	private void comeBack() {
		sp.getServer().runOnServer(s -> {
			// What the game does before anybody is in, and a doll does not: what was kept of them is read.
			var kept = s.getPlayerList().loadPlayerData(Doll.id(DOLL)).orElseThrow();
			ServerPlayer one = Doll.connect(s, DOLL);
			one.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, s.registryAccess(), kept));
		});
	}

	/** Dies, and is gone before anything comes of it. @param meanwhile what they try in between */
	private void dieAndLeave(java.util.function.Consumer<ServerPlayer> meanwhile) {
		sp.getServer().runOnServer(s -> {
			ServerPlayer one = s.getPlayerList().getPlayerByName(DOLL);
			Doll.takes(one, List.of()); // in the game for good: nothing hurts anybody before that
			one.hurtServer(one.level(), one.damageSources().genericKill(), Float.MAX_VALUE);
			meanwhile.accept(one);
			one.connection.disconnect(net.minecraft.network.chat.Component.literal("out"));
		});
		check("destroyed, they leave at once", until(200, () -> doll(p -> true) == null));
		ctx.waitTicks(10);
	}

	/** Their body destroyed, they leave the game before their mind is anywhere else: that saves neither them nor the body. */
	private void cutOff() {
		sp.getServer().runOnServer(s -> {
			ServerPlayer one = Doll.connect(s, DOLL);
			one.snapTo(80.5, y, 0.5, 180, 0);
			one.setOnGround(true);
			SynthMind.enter(one, Synthezoid.create(one.level(), SyntheticBody.VISION, new net.minecraft.world.phys.Vec3(80.5, y, 3.5), 180, one));
			own(one, com.mcumod.phases.phase2.synth.OwnBody.LOST);
			Synthezoid.create(one.level(), SyntheticBody.ULTRON, new net.minecraft.world.phys.Vec3(86.5, y, 3.5), 180, one).guard();
		});
		check("somebody else, in Vision, with a body aside", until(60, () -> Boolean.TRUE.equals(doll(p -> SyntheticBody.of(p) == SyntheticBody.VISION && com.mcumod.phases.phase2.synth.SynthBodies.known(p).size() == 1))));
		boolean[] entered = {false};
		dieAndLeave(one -> entered[0] = SynthMind.enter(one, one.level().getEntities(Phase2Entities.SYNTHEZOID, body -> body.belongsTo(one)).getFirst()));
		check("nor do they walk into another one meanwhile, and keep this one", !entered[0]);
		comeBack();
		check("back, they go on in the other body", until(200, () -> Boolean.TRUE.equals(doll(p -> p.isAlive() && SyntheticBody.of(p) == SyntheticBody.ULTRON && !p.hasAttached(McuAttachments.BODY_DESTROYED)))));
		check("and the one destroyed left its stone", test(p -> p.level().getEntities(EntityTypes.ITEM, e -> e.getItem().is(Phase2Items.MIND_STONE)).size() == 1));
		// The same with one body aside, which is destroyed while they are away.
		sp.getServer().runOnServer(s -> {
			ServerPlayer one = s.getPlayerList().getPlayerByName(DOLL);
			one.setHealth(20);
			Synthezoid.create(one.level(), SyntheticBody.ULTRON, new net.minecraft.world.phys.Vec3(90.5, y, 3.5), 180, one).guard();
		});
		check("another body aside", until(60, () -> Boolean.TRUE.equals(doll(p -> com.mcumod.phases.phase2.synth.SynthBodies.known(p).size() == 1))));
		ctx.waitTicks(25); // on purpose: a second blow as hard does nothing right after the first
		dieAndLeave(one -> { });
		command("kill @e[type=mcu:synthezoid]");
		ctx.waitTicks(30);
		comeBack();
		ctx.waitTicks(40);
		check("nothing hurts whoever has only just come", Boolean.TRUE.equals(doll(p -> p.isAlive() && p.hasAttached(McuAttachments.BODY_DESTROYED))));
		sp.getServer().runOnServer(s -> Doll.takes(s.getPlayerList().getPlayerByName(DOLL), List.of()));
		check("once there, they die of it: a human again", until(60, () -> Boolean.TRUE.equals(doll(p -> !p.isAlive() && !SyntheticBody.is(p) && !p.hasAttached(McuAttachments.BODY_DESTROYED)))));
		sp.getServer().runOnServer(s -> s.getPlayerList().getPlayerByName(DOLL).connection.disconnect(net.minecraft.network.chat.Component.literal("out")));
		ctx.waitTicks(10);
		command("kill @e[type=!player]");
		ctx.waitTicks(3);
		command("kill @e[type=item]");
	}

	/** Bodies kept aside: made without a stone, named, listed, gone into from afar, and what becomes of whoever loses theirs. */
	private void bodies() {
		cutOff();
		server(this::reset);
		command("weather clear");
		for (String half : new String[] {"-4 mcu:regeneration_cradle[facing=north,part=head]", "-3 mcu:regeneration_cradle[facing=north,part=foot]", "-4 mcu:regeneration_cradle[facing=north,part=head]"}) command("setblock 60 " + y + " " + half);
		command("tp @a 60.5 " + y + " -0.5 180 26");
		view(CameraType.FIRST_PERSON, 180, 26);
		ctx.waitTicks(10);
		hand(Phase2Items.VIBRANIUM_BODY);
		use(false);
		hand(Phase1Items.ARC_REACTOR);
		use(false);
		check("an arc reactor makes a body without a stone stand up", content() == 0 && synth(s -> s.kind() == SyntheticBody.VISION && s.isStoneless() && s.isEmpty() && s.belongsTo(s.level().players().getFirst())));
		server(p -> {
			Synthezoid s = synths(p).getFirst();
			s.teleportTo(62.5, y + 3, 0.5);
			s.setCustomName(net.minecraft.network.chat.Component.literal("Spare one"));
			p.addItem(new ItemStack(Items.STICK));
		});
		command("summon minecraft:husk 62.5 " + y + " 4.5 {PersistenceRequired:1b,NoAI:1b,equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		ctx.waitTicks(60);
		check("nobody in it: it fell, stays there and fights nobody", synth(s -> s.onGround() && s.distanceToSqr(62.5, y, 0.5) < 1) && test(p -> p.level().getEntities(EntityTypes.HUSK, e -> e.getHealth() == e.getMaxHealth()).size() == 1));
		command("kill @e[type=husk]");
		command("tp @a 62.5 " + y + " 4 180 5");
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(10);
		shot("b1_spare");

		// From one's own body, the link worn: into one that is awake, and not in sight.
		server(p -> {
			synths(p).forEach(s -> s.teleportTo(70.5, y, 0.5));
			p.getInventory().clearContent();
		});
		ctx.waitTicks(25); // on purpose: where they stand is noted once a second
		java.util.UUID awake = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			Synthezoid vision = Synthezoid.create(p.level(), SyntheticBody.VISION, new net.minecraft.world.phys.Vec3(74.5, y, 6.5), 180, p);
			vision.guard();
			return vision.getUUID();
		});
		check("awake, he is known too", until(60, () -> test(p -> com.mcumod.phases.phase2.synth.SynthBodies.known(p).size() == 2)));
		go(awake);
		ctx.waitTicks(20); // on purpose: nothing is to happen
		check("without the link one stays oneself", test(p -> !SyntheticBody.is(p)));
		server(p -> Gear.set(p, GearSlot.TEMPLE, tuned(p.getUUID())));
		ctx.waitTicks(5);
		view(CameraType.FIRST_PERSON, 180, -30);
		sneakTransfer();
		check("with the link, from one's own body: the list, the one awake in it", until(40, () -> rows() != null && rows().stream().anyMatch(row -> row.id().equals(awake) && !row.stoneless())));
		shot("b1_list_from_oneself");
		go(awake);
		check("gone into him, one's own body left asleep", until(100, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && p.distanceToSqr(74.5, y, 6.5) < 4 && p.hasAttached(McuAttachments.OWN_BODY)
				&& p.level().getEntities(EntityTypes.MANNEQUIN, e -> e.distanceToSqr(60.5, y, 0.5) < 4).size() == 1)));
		server(SynthMind::recall);
		check("and back in it", until(100, () -> test(p -> !SyntheticBody.is(p) && p.distanceToSqr(60.5, y, 0.5) < 4)));
		server(p -> synths(p).stream().filter(s -> !s.isStoneless()).forEach(net.minecraft.world.entity.Entity::discard));
		ctx.waitTicks(5);

		// From the body of Vision, his own stone on the forehead.
		server(p -> {
			synths(p).forEach(s -> s.teleportTo(70.5, y, 0.5));
			SynthMind.enter(p, Synthezoid.create(p.level(), SyntheticBody.VISION, new net.minecraft.world.phys.Vec3(60.5, y, 3.5), 180, p));
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
		});
		command("tp @a 60.5 " + y + " 3.5 180 -30");
		ctx.waitTicks(25);
		sneakTransfer();
		check("crouching, without a link: the list of one's bodies", until(40, () -> rows() != null));
		check("the spare one, by its name, where it stands", rows().size() == 1 && rows().getFirst().name().equals("Spare one") && rows().getFirst().health() == 100 && rows().getFirst().stoneless() && Math.abs(rows().getFirst().away() - 10) < 3);
		ctx.waitTicks(5);
		shot("b2_list");
		for (int look = 1; look < com.mcumod.phases.phase2.synth.SynthBodies.LOOKS; look++) {
			int worn = look;
			ctx.runOnClient(mc -> {
				net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.phase2.synth.SynthBodies.Dress(worn));
				mc.setScreenAndShow(null);
			});
			check("in other colours: " + look, until(40, () -> ctx.computeOnClient(mc -> com.mcumod.phases.phase2.synth.SynthBodies.look(mc.player) == worn)));
			view(CameraType.THIRD_PERSON_FRONT, 180, 5);
			ctx.waitTicks(10);
			shot("b3_look_" + look);
			view(CameraType.THIRD_PERSON_BACK, 180, 5);
			ctx.waitTicks(10);
			shot("b4_look_" + look + "_back");
		}
		java.util.UUID spare = sp.getServer().computeOnServer(s -> synths(s.getPlayerList().getPlayers().getFirst()).getFirst().getUUID());
		server(p -> {
			p.setHealth(p.getMaxHealth() / 2);
			Disguise.wear(p, new com.mojang.authlib.GameProfile(new java.util.UUID(7, 7), "Somebody"));
			if (!com.mcumod.phases.phase2.synth.VisionStone.areHidden(p)) com.mcumod.phases.phase2.synth.VisionStone.toggleShown(p);
		});
		go(spare);
		check("gone into the spare one", until(60, () -> test(p -> p.distanceToSqr(70.5, y, 0.5) < 2 && p.getAttachedOrElse(McuAttachments.STONELESS, false) && p.getHealth() > p.getMaxHealth() * 0.9)));
		check("the other stays behind, dressed, worn, with its stone", synth(s -> s.look() == 2 && !s.isStoneless() && Math.abs(s.getHealth() / s.getMaxHealth() - 0.5) < 0.1 && s.distanceToSqr(60.5, y, 0.5) < 4));
		check("it keeps the face it had, and hides its stones", synth(s -> s.look() == 2 && s.getAttached(McuAttachments.DISGUISE) instanceof net.minecraft.world.item.component.ResolvableProfile face
				&& face.partialProfile().name().equals("Somebody") && s.getAttachedOrElse(McuAttachments.STONES_HIDDEN, false) && s.getDisplayName().getString().equals("Somebody")));
		check("whoever left it has neither", test(p -> !p.hasAttached(McuAttachments.DISGUISE) && !p.hasAttached(McuAttachments.STONES_HIDDEN)));
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(10);
		shot("b5_in_the_spare");
		command("tp @a 60.5 " + y + " 7 180 5");
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(10);
		shot("b6_left_with_its_face");
		command("tp @a 75.5 " + y + " 0.5 180 0");
		go(java.util.UUID.randomUUID());
		ctx.waitTicks(20);
		check("an unknown body takes one nowhere", test(p -> SyntheticBody.is(p) && p.distanceToSqr(75.5, y, 0.5) < 4));

		// Far away, where nothing is loaded.
		server(p -> p.teleportTo(p.level(), FAR + 0.5, 150, 0.5, java.util.Set.of(), 180f, 0f, false));
		ctx.waitTicks(40);
		server(p -> p.level().setBlockAndUpdate(new BlockPos(FAR, 149, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
		server(p -> p.teleportTo(p.level(), FAR + 0.5, 150, 0.5, java.util.Set.of(), 180f, 0f, false));
		java.util.UUID home = sp.getServer().computeOnServer(s -> com.mcumod.phases.phase2.synth.SynthBodies.known(s.getPlayerList().getPlayers().getFirst()).getFirst().id());
		check("its land is asleep", until(900, () -> test(p -> p.level().getEntity(home) == null)));
		go(home);
		check("gone home, from " + FAR + " blocks away", until(300, () -> test(p -> p.distanceToSqr(60.5, y, 0.5) < 9 && !p.getAttachedOrElse(McuAttachments.STONELESS, false))));
		check("back in it: the same face, the stones still hidden", until(40, () -> worn().equals("Somebody")) && test(p -> com.mcumod.phases.phase2.synth.VisionStone.areHidden(p)));
		check("the spare keeps its name", test(p -> com.mcumod.phases.phase2.synth.SynthBodies.known(p).stream().anyMatch(one -> one.name().equals("Spare one"))) || until(60, () -> test(p -> com.mcumod.phases.phase2.synth.SynthBodies.known(p).stream().anyMatch(one -> one.name().equals("Spare one")))));

		// Nothing to go home to, and the body destroyed.
		server(p -> own(p, com.mcumod.phases.phase2.synth.OwnBody.LOST));
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), Float.MAX_VALUE));
		check("destroyed, the real body lost: on in the one that is left", until(300, () -> test(p -> p.isAlive() && SyntheticBody.is(p) && p.getX() > FAR - 20)));
		ctx.waitTicks(25); // on purpose: a second blow as hard does nothing right after the first
		check("none is left now", test(p -> com.mcumod.phases.phase2.synth.SynthBodies.known(p).isEmpty()));
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), Float.MAX_VALUE));
		check("the last one destroyed: death", until(60, () -> test(p -> !p.isAlive() && !SyntheticBody.is(p))));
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
		ctx.waitTicks(40);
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
		check(who + " is never hungry", test(p -> SyntheticBody.of(p) == kind && p.getFoodData().getFoodLevel() > 10));
		command("fill 58 " + y + " -2 63 " + (y + 4) + " 3 minecraft:glass");
		command("fill 59 " + y + " -1 62 " + (y + 3) + " 2 minecraft:water");
		view(CameraType.FIRST_PERSON, 180, 0);
		float health = ownHealth();
		server(p -> p.setAirSupply(-15));
		ctx.waitTicks(12);
		check("nor out of breath", test(p -> p.isUnderWater() && p.getAirSupply() > 280) && ownHealth() >= health);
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
		check("with feet on the ground", test(p -> !p.getAbilities().mayfly));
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
		tap(Keys.SLOT_5, 6);
		check("B: whose looks?", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.DisguiseScreen)));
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
		ctx.waitTicks(5);
		check("a name nobody can have is not asked", ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.DisguiseScreen) && worn().equals("jeb_"));
		ctx.waitTicks(35);
		ask("zz_no_one_9x7q_");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		ctx.waitTicks(30);
		shot("d6_unknown");
		ctx.waitTicks(70);
		check("nor does an unknown one change anything", worn().equals("jeb_"));
		ctx.setScreen(() -> null);
		tap(Keys.SLOT_5, 6);
		check("the last name is there already", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.DisguiseScreen asked && asked.typed().equals("jeb_") && Disguise.names(mc.player).equals(List.of("jeb_")))));
		shot("d6_remembered");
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
		check("the names are kept, the last one first", test(p -> Disguise.names(p).equals(List.of(real, "jeb_"))));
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
		check("the mind is in Vision", test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && synths(p).isEmpty()));
		check("one's own body sleeps, in its armour", test(p -> body(p) == 1 && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
		check("what is in the blood stayed there, what is learnt came along", test(p -> !HeroPowers.has(p, "soldier") && HeroPowers.has(p, "mystic")));
		check("a stronger body (" + ownHealth() + ")", test(p -> p.getMaxHealth() >= 50));
		check("that flies", test(p -> p.getAbilities().mayfly));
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
		check("primary: the beam", health() < golem);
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
		ctx.waitTicks(4);
		command("damage @p 10 minecraft:mob_attack");
		ctx.waitTicks(2);
		check("until he is solid again", ownHealth() < before);

		command("fill 50 " + y + " -6 71 " + (y + 7) + " -4 minecraft:stone");
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.SLOT_6, 5);
		check("H: through the wall (z " + playerZ() + ")", playerZ() < -6);
		command("fill 50 " + y + " -6 71 " + (y + 7) + " -4 air");

		// Far away: the body must be fetched.
		command("tp @a 1500.5 " + y + " 1500.5 180 0");
		ctx.waitTicks(40);
		hold(Keys.ULTIMATE, 40);
		for (int i = 0; i < 300 && test(p -> SyntheticBody.is(p)); i++) ctx.waitTicks(1);
		ctx.waitTicks(12);
		check("ultimate: back in one's own body, from far away", test(p -> !SyntheticBody.is(p) && p.distanceToSqr(60.5, y, 0.7) < 9 && body(p) == 0));
		check("with its armour and its powers", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE) && HeroPowers.has(p, "soldier") && HeroPowers.has(p, "mystic")));
		check("and an ordinary health (" + ownHealth() + ")", test(p -> p.getMaxHealth() < 30));
		check("the link is still there", test(p -> p.getInventory().countItem(Phase2Items.NEURAL_LINK) == 1));
		command("tp @a 1500.5 " + y + " 1500.5 180 0");
		settle();
		ctx.waitTicks(20);
		check("Vision stayed where he was left", synth(s -> s.kind() == SyntheticBody.VISION && s.isGuarding()));
		// Crouching with an empty hand: stone and body.
		server(p -> synths(p).getFirst().teleportTo(60.5, y, -1.5));
		view(CameraType.FIRST_PERSON, 180, 0);
		server(p -> synths(p).forEach(net.minecraft.world.entity.Entity::discard));
		server(p -> Synthezoid.create(p.level(), SyntheticBody.VISION, new net.minecraft.world.phys.Vec3(60.5, y, -1.5), 0, p));
		face();
		hand(null);
		use(true);
		ctx.waitTicks(2);
		check("crouching: his stone, and a body to wake again", test(p -> synths(p).isEmpty() && found(p, Phase2Items.MIND_STONE) == 1 && found(p, Phase2Items.VIBRANIUM_BODY) == 1));
		command("kill @e[type=item]");
	}

	private boolean does(ActionSlot slot, com.mcumod.core.abilities.AbilityId id) {
		return sp.getServer().computeOnServer(s -> Reserve.now(s.getPlayerList().getPlayers().getFirst(), slot)).equals(id.path());
	}

	/** In the world or in a body: however often it is taken out and put back, one of them. */
	private int stones() {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return found(p, Phase2Items.MIND_STONE) + (VisionStone.has(p) ? 1 : 0) + (int) synths(p).stream().filter(one -> one.kind() == SyntheticBody.VISION && !one.isStoneless()).count();
		});
	}

	private void crouchWheel() {
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		tap(Keys.UTILITY, 3);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(12);
	}

	private void become() {
		command("kill @e[type=!player]");
		ctx.waitTicks(3);
		command("kill @e[type=item]");
		server(p -> {
			reset(p);
			p.getInventory().clearContent();
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
			SynthMind.enter(p, Synthezoid.create(p.level(), SyntheticBody.VISION, new net.minecraft.world.phys.Vec3(60.5, y, -1.5), 0, p));
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
		});
		ctx.waitTicks(12);
		view(CameraType.FIRST_PERSON, 180, 0);
	}

	private double wounded(double z) {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, g -> Math.abs(g.getZ() - z) < 1.5).stream().mapToDouble(g -> g.getMaxHealth() - g.getHealth()).sum());
	}

	/** The stone on his forehead: in use, out, back, and what becomes of it with the body. */
	private void stone() {
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration false");
		ctx.getInput().moveCursor(3, 0);
		become();
		check("Vision has his stone", test(VisionStone::has) && stones() == 1);
		check("his body: beam, density, looks, wall", does(ActionSlot.PRIMARY, SynthAbilities.MIND_BEAM) && does(ActionSlot.SECONDARY, SynthAbilities.DENSITY) && does(ActionSlot.SLOT_5, Disguise.ID) && does(ActionSlot.SLOT_6, SynthAbilities.PHASE_WALK));
		for (int z : new int[] {-6, -10}) command("summon minecraft:iron_golem 60.5 " + y + " " + z + " {NoAI:1b}");
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 3);
		check("his beam goes through them both (" + wounded(-6) + ", " + wounded(-10) + ")", wounded(-6) > 12 && wounded(-10) > 12);

		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(10);
		shot("s1_wheel");
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(4);
		check("the wheel let go of in the middle: nothing", test(p -> !VisionStone.isInUse(p)));
		tap(Keys.UTILITY, 4);
		check("a tap: the stone is in use", test(VisionStone::isInUse) && does(ActionSlot.PRIMARY, StonePanels.MIND_RAY) && does(ActionSlot.SECONDARY, GauntletAbilities.MIND_STORM) && does(ActionSlot.SLOT_5, StonePanels.LEGION) && does(ActionSlot.ULTIMATE, SynthAbilities.RETURN));
		shot("s2_mind");
		command("kill @e[type=iron_golem]");
		command("summon minecraft:husk 60.5 " + y + " -6.5 {NoAI:1b,PersistenceRequired:1b}");
		ctx.waitTicks(3);
		tap(Keys.ULTIMATE, 6);
		check("Z, a tap: the wave, and no way back", test(p -> SyntheticBody.is(p) && p.level().getEntities(EntityTypes.HUSK, h -> h.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)).size() == 1));
		command("kill @e[type=husk]");

		crouchWheel();
		check("crouching: the stone is in the bag", test(p -> !VisionStone.has(p) && !VisionStone.isInUse(p) && p.getInventory().countItem(Phase2Items.MIND_STONE) == 1) && stones() == 1);
		check("nor does it burn him", ownHealth() > 40);
		tap(Keys.UTILITY, 4);
		check("without it, it cannot be in use", test(p -> !VisionStone.isInUse(p)) && does(ActionSlot.PRIMARY, SynthAbilities.BROW_BEAM));
		server(p -> GauntletAbilities.pick(p, InfinityStone.TIME.ordinal()));
		check("whatever a client asks for", test(p -> !VisionStone.isInUse(p)));
		for (int z : new int[] {-6, -10}) command("summon minecraft:iron_golem 60.5 " + y + " " + z + " {NoAI:1b}");
		ctx.waitTicks(12);
		tap(Keys.PRIMARY, 3);
		double first = wounded(-6);
		check("a weaker beam, on the first alone (" + first + ")", first > 4 && first < 8 && wounded(-10) == 0);
		tap(Keys.PRIMARY, 3);
		ctx.waitTicks(10);
		check("half as often", wounded(-6) == first);
		command("kill @e[type=iron_golem]");
		crouchWheel();
		check("crouching again: it is back", test(VisionStone::has) && stones() == 1);

		server(p -> {
			for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		});
		crouchWheel();
		check("the bag full: at his feet, and only once", stones() == 1 && test(p -> !VisionStone.has(p)));
		command("kill @e[type=item]");
		ctx.waitTicks(3);
		server(p -> p.getInventory().clearContent());
		check("none left", stones() == 0);
		hold(Keys.ULTIMATE, 40);
		check("back home", until(100, () -> test(p -> !SyntheticBody.is(p) && !p.hasAttached(McuAttachments.STONELESS))));
		check("the body left behind has none either", test(p -> synths(p).size() == 1 && synths(p).getFirst().isStoneless()) && stones() == 0);
		server(p -> SynthMind.enter(p, synths(p).getFirst()));
		ctx.waitTicks(12);
		check("nor when one comes back into it", test(p -> SyntheticBody.is(p) && !VisionStone.has(p)));
		command("damage @p 1000 minecraft:mob_attack");
		check("destroyed, it leaves no stone: there was none", until(100, () -> test(p -> !SyntheticBody.is(p))) && stones() == 0);

		become();
		command("damage @p 1000 minecraft:mob_attack");
		check("with one, it leaves that one", until(100, () -> test(p -> !SyntheticBody.is(p))) && stones() == 1);
		command("kill @e[type=item]");
	}

	// ------------------------------------------------------------------------------------------------ a life of metal

	private float energy() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(SynthLife.ENERGY));
	}

	private void energy(float much) {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(SynthLife.ENERGY, much)));
	}

	private void become(int kind) {
		command("kill @e[type=!player]");
		ctx.waitTicks(3);
		command("kill @e[type=item]");
		server(p -> {
			if (SyntheticBody.is(p)) SynthMind.enter(p, Synthezoid.create(p.level(), kind, p.position(), 180, p));
			else {
				reset(p);
				p.getInventory().clearContent();
				SynthMind.enter(p, Synthezoid.create(p.level(), kind, new net.minecraft.world.phys.Vec3(60.5, y, -1.5), 180, p));
			}
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
		});
		ctx.waitTicks(12);
		command("kill @e[type=mcu:synthezoid]");
		ctx.waitTicks(25);
		command("kill @e[type=item]");
		place();
	}

	private void place() {
		server(p -> {
			p.teleportTo(p.level(), 60.5, y, -1.5, java.util.Set.of(), 180f, 0f, false);
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
			p.setHealth(p.getMaxHealth());
		});
		energy(100);
		view(CameraType.FIRST_PERSON, 180, 0);
	}

	private void learnAll(String path) {
		server(p -> {
			HeroPowers.addXp(p, path, 1_000_000);
			var progress = HeroPowers.progress(p);
			for (int pass = 0; pass < 6; pass++) for (var node : com.mcumod.core.progression.SkillTree.ofPath(path)) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ctx.waitTicks(12);
	}

	private void crouched(KeyMapping key) {
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		tap(key, 3);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(4);
	}

	/** How many must sleep where there are two like them. */
	private int needed() {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var night = new net.minecraft.server.players.SleepStatus();
			night.update(List.of(p, p));
			return night.sleepersNeeded(100);
		});
	}

	private boolean learnt(String path) {
		return test(p -> com.mcumod.core.progression.SkillTree.ofPath(path).stream().allMatch(node -> HeroPowers.rank(p, node.id()) == node.maxRank()));
	}

	private void life() {
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration true");
		ctx.getInput().moveCursor(3, 0);
		become(SyntheticBody.VISION);
		check("in the body of Vision, his tree and no other", test(p -> HeroPowers.has(p, "vision") && !HeroPowers.has(p, "ultron")));
		check("nobody can begin with it", com.mcumod.core.progression.HeroPath.all().stream().noneMatch(path -> path.id().equals("vision") || path.id().equals("ultron")));

		energy(20);
		ctx.waitTicks(40);
		float sun = energy();
		check("the sun and the stone feed him (" + sun + ")", sun > 25 && sun < 30);
		command("time set midnight");
		ctx.waitTicks(3);
		energy(20);
		ctx.waitTicks(40);
		float stone = energy();
		check("at night, the stone alone (" + stone + ")", stone > 22 && stone < sun - 1);
		server(p -> p.setAttached(McuAttachments.STONELESS, true));
		energy(20);
		ctx.waitTicks(40);
		check("without either, next to nothing (" + energy() + ")", energy() > 20 && energy() < 21.5);
		energy(2);
		tap(Keys.PRIMARY, 3);
		check("too little is left for the beam", energy() < 4);
		energy(50);
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		tap(Keys.PRIMARY, 3);
		check("the beam costs some (" + energy() + ")", energy() < 45);
		server(p -> p.removeAttached(McuAttachments.STONELESS));
		command("time set noon");

		server(p -> p.setHealth(10));
		ctx.waitTicks(100);
		check("food does not heal him (" + ownHealth() + ")", ownHealth() == 10);
		hand(Items.IRON_INGOT);
		view(CameraType.FIRST_PERSON, 180, -40);
		use(false);
		check("iron mends (" + ownHealth() + ")", ownHealth() == 13 && test(p -> p.getMainHandItem().isEmpty()));
		hand(Phase1Items.VIBRANIUM_INGOT);
		ctx.waitTicks(20);
		use(false);
		check("vibranium mends more (" + ownHealth() + ")", ownHealth() == 28);
		hand(Items.REDSTONE);
		ctx.waitTicks(20);
		energy(10);
		use(false);
		check("redstone is not for him", energy() < 20 && test(p -> p.getMainHandItem().is(Items.REDSTONE)));
		hand(null);
		command("setblock 61 " + y + " -2 mcu:regeneration_cradle[facing=east,part=foot]");
		ctx.waitTicks(45);
		check("a cradle next to him mends him (" + ownHealth() + ")", ownHealth() > 29);
		command("fill 60 " + y + " -4 63 " + y + " 0 air");
		command("kill @e[type=item]");
		server(p -> p.setHealth(15));
		ctx.waitTicks(12);
		check("badly damaged, all he does takes longer", test(p -> SyntheticBody.slowness(p) > 1));
		place();
		energy(5);
		command("damage @p 2 minecraft:lightning_bolt");
		ctx.waitTicks(3);
		check("lightning fills him, and stuns him", energy() > 95 && test(p -> p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)));
		command("effect clear @p");

		place();
		check("the night does not wait for him", needed() == 1);
		command("time set midnight");
		command("setblock 60 " + y + " -3 minecraft:red_bed[facing=north,part=foot]");
		command("setblock 60 " + y + " -4 minecraft:red_bed[facing=north,part=head]");
		ctx.waitTicks(3);
		view(CameraType.FIRST_PERSON, 180, 28);
		use(false);
		shot("l6_bed");
		check("no bed for him, but a place to come back to", test(p -> !p.isSleeping() && p.getRespawnConfig() != null && p.getRespawnConfig().respawnData().pos().equals(new BlockPos(60, y, -4))));
		command("fill 60 " + y + " -4 60 " + y + " -3 air");
		command("time set noon");
		command("kill @e[type=item]");

		learnAll("vision");
		check("everything can be learnt", learnt("vision"));
		check("faster in the air", test(p -> p.getAbilities().getFlyingSpeed() > 1.5f * com.mcumod.phases.phase1.ability.SuitTraits.WALK_IN_THE_AIR));
		ctx.setScreen(com.mcumod.client.gui.SkillScreen::new);
		ctx.waitTicks(5);
		shot("l1_vision_tree");
		ctx.setScreen(() -> null);

		place();
		command("summon minecraft:iron_golem 60.5 " + y + " -4.3 {NoAI:1b}");
		ctx.waitTicks(3);
		double before = health();
		crouched(Keys.PRIMARY);
		check("crouch and R: a hand through the golem (" + (before - health()) + ")", before - health() > 18);
		server(p -> p.level().getEntities(EntityTypes.IRON_GOLEM, g -> true).getFirst().setNoAi(false));
		server(p -> p.level().getEntities(EntityTypes.IRON_GOLEM, g -> true).getFirst().setTarget(p));
		check("who defends himself", test(p -> p.level().getEntities(EntityTypes.IRON_GOLEM, g -> true).getFirst().getTarget() == p));
		command("kill @e[type=iron_golem]");
		command("summon minecraft:iron_golem 60.5 " + y + " -6.5");
		ctx.waitTicks(3);
		server(p -> p.level().getEntities(EntityTypes.IRON_GOLEM, g -> g.isAlive()).getFirst().setTarget(p));
		check("a golem he did nothing to takes him for one of his own", test(p -> p.level().getEntities(EntityTypes.IRON_GOLEM, g -> g.isAlive()).getFirst().getTarget() == null));
		command("kill @e[type=iron_golem]");

		place();
		command("summon minecraft:husk 60.5 " + y + " -9.5 {PersistenceRequired:1b}");
		ctx.waitTicks(3);
		server(p -> p.level().getEntities(EntityTypes.HUSK, h -> true).getFirst().setTarget(p));
		crouched(Keys.SLOT_5);
		ctx.waitTicks(40);
		check("crouch and B: soothed, it wants nothing of him", test(p -> p.level().getEntities(EntityTypes.HUSK, h -> h.isAlive()).getFirst().getTarget() == null));
		check("for eight seconds", until(200, () -> test(p -> p.level().getEntities(EntityTypes.HUSK, h -> h.isAlive()).stream().anyMatch(h -> h.getTarget() == p))));
		command("kill @e[type=husk]");

		place();
		command("summon minecraft:iron_golem 60.5 " + y + " -3.5 {NoAI:1b}");
		server(p -> {
			p.teleportTo(60.5, y + 15, -1.5);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		ctx.waitTicks(3);
		before = health();
		crouched(Keys.SECONDARY);
		check("crouch and G: down from up there (" + (before - health()) + ")", before - health() > 9 && test(p -> p.getY() < y + 1) && ownHealth() > 40);
		shot("l2_fall");

		server(p -> p.setHealth(20));
		hold(Keys.ULTIMATE, 40);
		check("back home: no such tree, no gauge, no eyes for the night", until(100, () -> test(p -> !SyntheticBody.is(p))) && test(p -> !HeroPowers.has(p, "vision") && !p.getAttachedOrCreate(McuAttachments.RESOURCES).isEnabled(SynthLife.ENERGY)
				&& !p.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)));

		check("the night waits for a human", needed() == 2);
		become(SyntheticBody.ULTRON);
		check("in Ultron, his", test(p -> HeroPowers.has(p, "ultron") && !HeroPowers.has(p, "vision")));
		energy(10);
		hand(Items.REDSTONE);
		view(CameraType.FIRST_PERSON, 180, -40);
		use(false);
		check("he drinks redstone (" + energy() + ")", energy() > 24);
		hand(null);
		learnAll("ultron");
		check("everything can be learnt there too", learnt("ultron"));
		ctx.setScreen(com.mcumod.client.gui.SkillScreen::new);
		ctx.waitTicks(5);
		shot("l3_ultron_tree");
		ctx.setScreen(() -> null);
		command("summon minecraft:villager 60.5 " + y + " -6.5");
		check("villagers run from him", until(200, () -> test(p -> p.level().getEntities(EntityTypes.VILLAGER, v -> true).getFirst().distanceTo(p) > 9)));
		command("kill @e[type=villager]");

		place();
		for (double z : new double[] {-6, -10, -14}) command("summon minecraft:iron_golem 60.5 " + y + " " + z + " {NoAI:1b}");
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 4);
		check("his beam goes through one", wounded(-6) > 14 && wounded(-10) > 14 && wounded(-14) == 0);
		command("kill @e[type=iron_golem]");
		place();
		tap(Keys.SLOT_6, 4);
		shot("l4_debris");
		check("H: a shield of scrap", test(p -> p.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE)));
		tap(Keys.UTILITY, 6);
		check("a larger legion", test(p -> synths(p).stream().filter(s -> s.kind() == Synthezoid.DRONE).count() == 5));
		command("effect clear @p");
		command("damage @p 1000 minecraft:mob_attack");
		ctx.waitTicks(10);
		check("destroyed, he goes on in a drone (" + ownHealth() + ")", test(p -> p.isAlive() && SyntheticBody.of(p) == SyntheticBody.ULTRON && synths(p).size() == 4) && ownHealth() > 20 && ownHealth() < 40);
		place();
		command("summon minecraft:iron_golem 60.5 " + y + " -4 {NoAI:1b}");
		ctx.waitTicks(20);
		tap(Keys.SLOT_5, 4);
		check("B: they explode", test(p -> synths(p).isEmpty()) && wounded(-4) > 5);
		shot("l5_detonate");
		command("kill @e[type=iron_golem]");
		command("damage @p 1000 minecraft:mob_attack");
		check("without a drone he goes home", until(100, () -> test(p -> p.isAlive() && !SyntheticBody.is(p) && !HeroPowers.has(p, "ultron"))));
		become(SyntheticBody.VISION);
		check("what he learnt is kept", learnt("vision"));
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
		check("stands up with a reactor", synth(s -> s.isEmpty()) && content() == 0);
		command("setblock 60 " + y + " -3 air");
		face();
		hand(Phase2Items.NEURAL_LINK);
		use(false);
		ctx.waitTicks(12);
		check("the mind is in Ultron", test(p -> SyntheticBody.of(p) == SyntheticBody.ULTRON && body(p) == 1));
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
		check("primary: the red beam", health() < golem);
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
		check("from Vision straight into Ultron", test(p -> SyntheticBody.of(p) == SyntheticBody.ULTRON && body(p) == 1));
		check("Vision stays behind, as worn as he was left", synth(s -> s.kind() == SyntheticBody.VISION && s.isGuarding() && s.getHealth() < s.getMaxHealth() * 0.7f));
		command("kill @e[type=mcu:synthezoid]");
		ctx.waitTicks(25);
		command("kill @e[type=item]");

		command("kill @e[type=mannequin]");
		ctx.waitTicks(5);
		check("one's own body dead, one lives on in Ultron", test(p -> p.isAlive() && SyntheticBody.of(p) == SyntheticBody.ULTRON && body(p) == 0));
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
		check("lightning wakes Vision, for Ultron", test(p -> synths(p).size() == 1 && synths(p).getFirst().kind() == SyntheticBody.VISION && synths(p).getFirst().belongsTo(p)));
		command("setblock 60 " + y + " -3 air");
		command("fill 55 " + y + " -8 65 " + y + " 2 minecraft:air replace minecraft:fire");
		face();
		hand(Phase2Items.NEURAL_LINK);
		use(false);
		ctx.waitTicks(12);
		check("from Ultron into the Vision he made: Vision, with his stone and his powers", soon(40, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && HeroPowers.has(p, "vision") && Infinite.stones(p).has(InfinityStone.MIND.ordinal()) && p.isAlive() && body(p) == 0)));
		check("Ultron's body stands empty behind him", synth(Synthezoid::isEmpty));
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("u5_vision_after_ultron");
	}

	/** Still in Ultron, with a body asleep. */
	private void deaths() {
		command("damage @p 1000 minecraft:mob_attack");
		ctx.waitTicks(15);
		check("the machine destroyed, one wakes up at home", test(p -> p.isAlive() && !SyntheticBody.is(p) && body(p) == 0));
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
		check("without a body to go back to, one stays there", test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && p.isAlive()));
		command("gamerule immediate_respawn true");
		command("kill @a");
		ctx.waitTicks(30);
		check("him destroyed, on in the body Ultron left", test(p -> p.isAlive() && SyntheticBody.of(p) == SyntheticBody.ULTRON && synths(p).isEmpty()));
		command("kill @a");
		ctx.waitTicks(30);
		check("the last one destroyed, death: a human again, with their own powers", test(p -> p.isAlive() && !SyntheticBody.is(p) && HeroPowers.has(p, "spider") && p.getMaxHealth() < 30));
	}

	// ------------------------------------------------------------------------------------------------ Ultron and the six

	private static final String ARCHER = "Archer";

	private int inChest() {
		return sp.getServer().computeOnServer(s -> Integer.bitCount(Infinite.stones(s.getPlayerList().getPlayers().getFirst()).set()));
	}

	private boolean holds(InfinityStone stone) {
		return test(p -> Infinite.stones(p).has(stone.ordinal()));
	}

	private void pick(InfinityStone stone) {
		server(p -> GauntletAbilities.pick(p, stone.ordinal()));
		ctx.waitTicks(3);
	}

	private Long sky() {
		return sp.getServer().computeOnServer(s -> s.overworld().getAttached(McuAttachments.INFINITE_SKY));
	}

	/** From a few steps away, straight at them. @param up above the feet */
	private void shoot(double up) {
		sp.getServer().runOnServer(s -> {
			ServerPlayer one = s.getPlayerList().getPlayerByName(ARCHER), at = s.getPlayerList().getPlayers().getFirst();
			var arrow = new com.mcumod.phases.hawkeye.HawkArrow(at.level(), one, com.mcumod.phases.hawkeye.ArrowKind.PARASITE, null, 1);
			arrow.setPos(at.getX(), at.getY() + up, at.getZ() - 5);
			arrow.setNoGravity(true);
			arrow.shoot(0, 0, 1, 2.5f, 0);
			at.level().addFreshEntity(arrow);
		});
		ctx.waitTicks(25); // on purpose: whoever has just been hurt is not hurt again at once
	}

	private void infinite() {
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration false");
		ctx.getInput().moveCursor(3, 0);
		become(SyntheticBody.ULTRON);
		for (int z : new int[] {-7, -12}) command("summon minecraft:husk 60.5 " + y + " " + z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		ctx.waitTicks(10);
		check("a synthetic body reads what glasses show, without any", ctx.computeOnClient(mc -> com.mcumod.client.hud.HelmetHud.threats() == 2 && com.mcumod.client.hud.HelmetHud.target() != null && !com.mcumod.core.assist.Assistants.glasses(mc.player)));
		shot("i0_eyes");
		command("kill @e[type=husk]");
		// Made by hand: one's own body must stay asleep.
		server(p -> SynthMind.enter(p, Synthezoid.create(p.level(), SyntheticBody.VISION, p.position(), 180, p)));
		ctx.waitTicks(12);
		command("kill @e[type=mcu:synthezoid]");
		ctx.waitTicks(25);
		command("kill @e[type=item]");
		place();
		check("from Ultron into the body of Vision, it is Vision, never the other by itself", test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && HeroPowers.has(p, "vision") && !HeroPowers.has(p, "ultron")));
		check("with the powers of Vision", does(ActionSlot.PRIMARY, SynthAbilities.MIND_BEAM) && does(ActionSlot.SECONDARY, SynthAbilities.DENSITY) && does(ActionSlot.SLOT_6, SynthAbilities.PHASE_WALK));
		check("and his game knows that he may be the other", until(20, () -> ctx.computeOnClient(mc -> Infinite.canBe(mc.player))));
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(10);
		shot("i0b_wheel");
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.core.network.StonePickPayload(HEXARCH)));
		check("chosen on the wheel, he is the Hexarch", until(20, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.INFINITE)));
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(10);
		shot("i0c_wheel");
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(4);
		check("the stone of the forehead is his", soon(20, () -> holds(InfinityStone.MIND) && inChest() == 1));
		check("his keys are those of the stone", does(ActionSlot.PRIMARY, StonePanels.MIND_RAY) && does(ActionSlot.ULTIMATE, SynthAbilities.RETURN) && does(ActionSlot.UTILITY, GauntletAbilities.NEXT_STONE));
		check("he has both trees, and the powers of both", test(p -> HeroPowers.has(p, "ultron") && HeroPowers.has(p, "vision")
				&& com.mcumod.core.McuCore.INPUT_ROUTER.offers(new com.mcumod.core.abilities.ServerPlayerCaster(p)).containsAll(List.of(SynthAbilities.DENSITY, SynthAbilities.PHASE_WALK, SynthAbilities.MAGNETISM))));
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		check("crouching, those of Ultron", does(ActionSlot.PRIMARY, SynthAbilities.ULTRON_BEAM) && does(ActionSlot.SECONDARY, SynthAbilities.MAGNETISM) && does(ActionSlot.SLOT_5, SynthAbilities.LEGION) && does(ActionSlot.UTILITY, VisionStone.SOCKET));
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(4);

		pick(InfinityStone.POWER);
		check("a stone one does not carry is not set", inChest() == 1);
		server(p -> {
			for (InfinityStone stone : InfinityStone.values()) if (stone != InfinityStone.MIND) p.getInventory().add(new ItemStack(stone.bare()));
		});
		for (InfinityStone stone : List.of(InfinityStone.SPACE, InfinityStone.REALITY, InfinityStone.POWER, InfinityStone.TIME)) pick(stone);
		check("set from the wheel, one after the other, none left in the bag", inChest() == 5 && test(p -> p.getInventory().countItem(InfinityStone.POWER.bare()) == 0));
		check("no news yet", sky() == null);
		pick(InfinityStone.SOUL);
		check("the six: the sky knows", inChest() == 6 && until(20, () -> ctx.computeOnClient(mc -> com.mcumod.client.render.InfiniteSky.strength() > 0)));
		ctx.waitTicks(20);
		shot("i1_awakening");
		check("nor does any of them burn him", ownHealth() > 40);

		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.runOnClient(mc -> mc.options.fov().set(45));
		ctx.waitTicks(5);
		shot("i1b_masked");
		ctx.getInput().pressKey(InputConstants.KEY_U);
		check("the key of the helmet raises his mask", until(40, () -> ctx.computeOnClient(mc -> Infinite.unmasked(mc.player) == 1)));
		shot("i1c_unmasked");
		ctx.getInput().pressKey(InputConstants.KEY_U);
		check("and lowers it", until(40, () -> ctx.computeOnClient(mc -> Infinite.unmasked(mc.player) == 0)));
		ctx.runOnClient(mc -> mc.options.fov().set(70));
		view(CameraType.FIRST_PERSON, 180, 0);
		pick(InfinityStone.POWER);
		check("the one chosen is in use", does(ActionSlot.PRIMARY, com.mcumod.phases.phase2.ability.StoneAbilities.POWER_BLAST));
		command("summon minecraft:iron_golem 60.5 " + y + " -6 {NoAI:1b}");
		ctx.waitTicks(3);
		energy(100);
		ctx.getInput().holdKey(Keys.PRIMARY);
		ctx.waitTicks(20);
		shot("i2_power");
		ctx.getInput().releaseKey(Keys.PRIMARY);
		ctx.waitTicks(3);
		check("and strikes (" + wounded(-6) + ")", wounded(-6) > 5);
		command("kill @e[type=iron_golem]");
		ctx.waitTicks(5);

		crouchWheel();
		check("crouching, the wheel's key takes that one out", inChest() == 5 && !holds(InfinityStone.POWER) && test(p -> p.getInventory().countItem(InfinityStone.POWER.bare()) == 1));
		Long told = sky();
		pick(InfinityStone.POWER);
		check("back in, and no news twice", inChest() == 6 && told.equals(sky()));
		wish(com.mcumod.core.network.StonePickPayload.BODY);
		check("Vision again when he wants to, with the six", test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && HeroPowers.has(p, "vision") && !HeroPowers.has(p, "ultron")) && inChest() == 6 && does(ActionSlot.PRIMARY, SynthAbilities.MIND_BEAM));
		wish(HEXARCH);
		check("and the other again, no news either", test(Infinite::is) && inChest() == 6 && told.equals(sky()));
		pick(InfinityStone.POWER);

		sp.getServer().runOnServer(s -> Doll.connect(s, ARCHER).snapTo(75.5, y, -10.5, 90, 0));
		ctx.waitTicks(10);
		place();
		ctx.waitTicks(5);
		shoot(0.9);
		check("the parasite in the chest: nothing", test(p -> !Infinite.isCut(p) && p.getHealth() < p.getMaxHealth()) && does(ActionSlot.PRIMARY, com.mcumod.phases.phase2.ability.StoneAbilities.POWER_BLAST));
		shoot(sp.getServer().computeOnServer(s -> (double) s.getPlayerList().getPlayers().getFirst().getEyeHeight()));
		check("in the eye: the stones do not hear him", test(Infinite::isCut) && inChest() == 6 && test(p -> com.mcumod.phases.phase2.stone.InfinityGauntletItem.selected(p) == null));
		check("his own powers do", does(ActionSlot.PRIMARY, SynthAbilities.ULTRON_BEAM) && does(ActionSlot.SECONDARY, SynthAbilities.MAGNETISM));
		pick(InfinityStone.TIME);
		check("whatever a client asks for", test(p -> Infinite.stones(p).selected() == InfinityStone.POWER.ordinal()));
		crouchWheel();
		check("nor can one be taken out meanwhile", inChest() == 6);
		server(p -> {
			SynthMind.enter(p, Synthezoid.create(p.level(), SyntheticBody.ULTRON, p.position(), 180, p));
			SynthMind.enter(p, synths(p).stream().filter(one -> one.kind() == SyntheticBody.INFINITE).findFirst().orElseThrow());
		});
		ctx.waitTicks(12);
		check("out of that body and back: Vision", soon(40, () -> test(p -> SyntheticBody.of(p) == SyntheticBody.VISION)));
		wish(HEXARCH);
		check("the other again: still cut, still the six", test(p -> Infinite.is(p) && Infinite.isCut(p)) && inChest() == 6);
		command("kill @e[type=mcu:synthezoid]");
		ctx.waitTicks(25);
		command("kill @e[type=item]");
		server(p -> p.setAttached(McuAttachments.STONES_CUT, p.level().getGameTime() + 5));
		ctx.waitTicks(8);
		pick(InfinityStone.POWER);
		check("then they hear him again", test(p -> !Infinite.isCut(p)) && does(ActionSlot.PRIMARY, com.mcumod.phases.phase2.ability.StoneAbilities.POWER_BLAST));
		sp.getServer().runOnServer(s -> s.getPlayerList().getPlayerByName(ARCHER).connection.disconnect(net.minecraft.network.chat.Component.literal("out")));
		ctx.waitTicks(5);

		hold(Keys.ULTIMATE, 40);
		check("back home", until(100, () -> test(p -> !SyntheticBody.is(p) && !p.hasAttached(McuAttachments.INFINITE_STONES))));
		check("that body stays there, with the six", synth(s -> s.kind() == SyntheticBody.INFINITE && Integer.bitCount(s.stones()) == 6 && s.isEmpty()));
		server(p -> SynthMind.enter(p, synths(p).getFirst()));
		ctx.waitTicks(12);
		check("they are there when one comes back, as Vision, who may be the other", soon(40, () -> test(Infinite::canBe)) && inChest() == 6);
		ctx.waitTicks(25); // on purpose: nothing hurts right after
		command("damage @p 1000 minecraft:mob_attack");
		check("destroyed, he leaves each of them once", until(100, () -> test(p -> !SyntheticBody.is(p))) && test(p -> java.util.Arrays.stream(InfinityStone.values()).allMatch(stone -> found(p, stone.bare()) == 1)));
		command("kill @e[type=item]");

		become(SyntheticBody.ULTRON);
		server(p -> SynthMind.enter(p, Synthezoid.create(p.level(), SyntheticBody.VISION, p.position(), 180, p)));
		ctx.waitTicks(12);
		command("kill @e[type=mcu:synthezoid]");
		ctx.waitTicks(25);
		command("kill @e[type=item]");
		wish(HEXARCH);
		server(p -> Synthezoid.create(p.level(), Synthezoid.DRONE, new net.minecraft.world.phys.Vec3(63.5, y, -1.5), 180, p));
		ctx.waitTicks(5);
		command("damage @p 1000 minecraft:mob_attack");
		ctx.waitTicks(10);
		check("destroyed beside a drone he goes on in it, as Ultron", test(p -> p.isAlive() && SyntheticBody.of(p) == SyntheticBody.ULTRON && Infinite.stones(p).isEmpty()));
		check("and the stone stays where he fell", test(p -> found(p, Phase2Items.MIND_STONE) == 1));
		command("kill @e[type=item]");
		server(SynthMind::recall);
		check("home again", until(100, () -> test(p -> !SyntheticBody.is(p))));

		become(SyntheticBody.VISION);
		check("from one's own flesh it is Vision, as ever", test(p -> SyntheticBody.of(p) == SyntheticBody.VISION && !Infinite.canBe(p)));
		wish(HEXARCH);
		check("who never was Ultron cannot be the other", test(p -> SyntheticBody.of(p) == SyntheticBody.VISION));
	}

	private static final int HEXARCH = com.mcumod.core.network.StonePickPayload.HEXARCH;
	private static final int MIND = 1 << InfinityStone.MIND.ordinal(), ALL = com.mcumod.phases.phase2.stone.GauntletStones.ALL;

	private int inVision() {
		return sp.getServer().computeOnServer(s -> com.mcumod.phases.phase2.synth.Infinite.stones(s.getPlayerList().getPlayers().getFirst()).set());
	}

	private int seenOnHim() {
		return ctx.computeOnClient(mc -> com.mcumod.client.render.StonesLayer.seen(mc.player));
	}

	private void wish(int what) {
		server(p -> GauntletAbilities.pick(p, what));
		ctx.waitTicks(3);
	}

	/** Every stone in Vision: taken in, used, out again, seen or not; and never two of one. */
	private void gems() {
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration false");
		ctx.getInput().moveCursor(3, 0);
		become();
		check("that of the Mind alone to begin with", inVision() == MIND);
		wish(InfinityStone.POWER.ordinal());
		check("none he does not carry", inVision() == MIND && test(p -> !VisionStone.isInUse(p)));
		server(p -> {
			for (InfinityStone stone : InfinityStone.values()) if (stone != InfinityStone.MIND) p.getInventory().add(new ItemStack(stone.bare()));
		});
		wish(InfinityStone.POWER.ordinal());
		check("the one picked on the wheel goes in, and is in use", inVision() == (MIND | 1 << InfinityStone.POWER.ordinal()) && does(ActionSlot.PRIMARY, StoneAbilities.POWER_BLAST)
				&& test(p -> p.getInventory().countItem(InfinityStone.POWER.bare()) == 0));
		crouchWheel();
		check("crouching, the one in his hand goes in, though another is in use", inVision() == (MIND | 1 << InfinityStone.POWER.ordinal() | 1 << InfinityStone.SPACE.ordinal()) && test(p -> p.getMainHandItem().isEmpty()));
		tap(Keys.UTILITY, 4);
		check("a tap: his body again", does(ActionSlot.PRIMARY, SynthAbilities.MIND_BEAM) && does(ActionSlot.SECONDARY, SynthAbilities.DENSITY));
		for (int i = 0; i < 3; i++) crouchWheel();
		check("crouching, those he carries, one after the other (" + inVision() + ")", inVision() == ALL);
		check("no alarm, no sky: he is no Hexarch", test(p -> !p.level().hasAttached(McuAttachments.INFINITE_SKY)));
		for (InfinityStone stone : InfinityStone.values()) {
			wish(stone.ordinal());
			check(stone + " answers", test(p -> com.mcumod.phases.phase2.stone.InfinityGauntletItem.selected(p) == stone) && does(ActionSlot.UTILITY, VisionStone.WHEEL) && does(ActionSlot.ULTIMATE, SynthAbilities.RETURN));
		}
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(10);
		shot("v1_wheel");
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(4);

		check("all of them are seen", until(40, () -> seenOnHim() == ALL));
		wish(com.mcumod.core.network.StonePickPayload.BODY);
		tap(Keys.HELMET, 3);
		check("U: nobody sees them", until(40, () -> seenOnHim() == 0) && inVision() == ALL);
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		shot("v3_hidden");
		tap(Keys.HELMET, 3);
		check("U again: they are back", until(40, () -> seenOnHim() == ALL));
		shot("v3_shown");
		view(CameraType.FIRST_PERSON, 180, 0);

		// With the body.
		server(p -> p.level().getEntities(EntityTypes.ITEM, e -> true).forEach(net.minecraft.world.entity.Entity::discard));
		hold(Keys.ULTIMATE, 40);
		check("back home, they stay in that body", until(100, () -> test(p -> !SyntheticBody.is(p) && synths(p).size() == 1 && synths(p).getFirst().stones() == ALL)) && inVision() == 0);
		server(p -> SynthMind.enter(p, synths(p).getFirst()));
		check("and are there when one comes back", until(40, () -> inVision() == ALL));
		ctx.waitTicks(12);
		wish(InfinityStone.SOUL.ordinal());
		crouchWheel();
		check("crouching with one in use: that one comes out", inVision() == (ALL & ~(1 << InfinityStone.SOUL.ordinal())) && test(p -> p.getInventory().countItem(InfinityStone.SOUL.bare()) == 1));
		server(p -> p.getInventory().clearContent());
		command("damage @p 1000 minecraft:mob_attack");
		check("destroyed, each of them once on the ground", until(100, () -> test(p -> !SyntheticBody.is(p) && java.util.Arrays.stream(InfinityStone.values())
				.allMatch(stone -> p.level().getEntities(EntityTypes.ITEM, e -> e.getItem().is(stone.bare())).size() + p.getInventory().countItem(stone.bare()) == (stone == InfinityStone.SOUL ? 0 : 1)))));

		// To be looked at: with all of them, in his three outfits, then hidden.
		command("kill @e[type=item]");
		server(p -> p.getInventory().clearContent());
		command("kill @e[type=!player]");
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		for (int look = 0; look < 3; look++) command("summon mcu:synthezoid " + (62.3 - 1.8 * look) + " " + y + " 0.5 {kind:" + SyntheticBody.VISION + ",look:" + look + ",stones:" + ALL + ",NoAI:1b,NoGravity:1b,Rotation:[180f,0f]}");
		ctx.waitTicks(10);
		closeUp("v4_front", 60.5, 1.5, -4.2, 60.5, 1, 0.5, 50);
		closeUp("v5_near", 62.3, 1.5, -2, 62.3, 1.1, 0.5, 55);
		closeUp("v6_ivory", 60.9, 1.6, -1.8, 60.5, 1.1, 0.5, 55);
		closeUp("v7_dusk", 59.1, 1.6, -1.8, 58.7, 1.1, 0.5, 55);
	}

	private void infiniteLooks() {
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		int[] sets = {2, 7, 15, 63};
		for (int i = 0; i < sets.length; i++) command("summon mcu:synthezoid " + (63.2 - 1.8 * i) + " " + y + " 0.5 {kind:" + SyntheticBody.INFINITE + ",stones:" + sets[i] + ",NoAI:1b,NoGravity:1b,Rotation:[180f,0f]}");
		ctx.waitTicks(10);
		closeUp("infinite_front", 60.5, 1.5, -4.6, 60.5, 1, 0.5, 55);
		closeUp("infinite_side", 55.5, 1.8, -2.6, 58, 1, 0.5, 45);
		closeUp("infinite_back", 60.5, 1.8, 5.4, 60.5, 1, 0.5, 55);
		closeUp("infinite_near", 58.6, 1.7, -2.3, 57.8, 1.1, 0.5, 60);
		command("kill @e[type=mcu:synthezoid]");
		server(p -> p.level().setAttached(McuAttachments.INFINITE_SKY, p.level().getGameTime()));
		ctx.waitTicks(40);
		closeUp("infinite_sky", 60.5, 3, 0.5, 60.5, 5, -12, 70);
	}
}
