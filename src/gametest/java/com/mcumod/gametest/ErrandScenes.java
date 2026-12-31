package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.phases.contract.ContractEntities;
import com.mcumod.phases.contract.ContractPayload.Choice;
import com.mcumod.phases.contract.ContractView;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.contract.Job;
import com.mcumod.phases.contract.Roster;
import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.contract.entity.Crate;
import com.mcumod.phases.contract.entity.FieldBeacon;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.Vanish;
import com.mcumod.phases.octopus.ClawGrab;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The other kinds of contracts, each won, lost, died in, saved in the middle, for one side and a look at the other; and the squad sent after whoever changed sides. */
class ErrandScenes extends ContractScenes {

	static final String SAMPLES = "mcu:shield_samples", ARMS = "mcu:hydra_arms_crate", RADIO = "mcu:shield_dead_air", STATIC = "mcu:hydra_static",
			AGENT = "mcu:shield_missing_agent", CAPTAIN = "mcu:hydra_captain", RELAY = "mcu:shield_relay", FOOTHOLD = "mcu:hydra_foothold";
	/** Where the bases are built. */
	static final int BASE = FAR + 220, OTHER = FAR + 900;

	ErrandScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx, String part) {
		switch (part) {
			case "retrieve" -> twice(ctx, ErrandScenes::new, ErrandScenes::retrieve, ErrandScenes::retrieveAgain);
			case "sabotage" -> twice(ctx, ErrandScenes::new, ErrandScenes::sabotage, ErrandScenes::sabotageAgain);
			case "extraction" -> twice(ctx, ErrandScenes::new, ErrandScenes::extraction, ErrandScenes::extractionAgain);
			case "defence" -> twice(ctx, ErrandScenes::new, ErrandScenes::defence, ErrandScenes::defenceAgain);
			case "bunker", "old_base" -> BunkerScenes.contracts(ctx, part);
			case "rival" -> twice(ctx, RivalScenes::new, RivalScenes::rival, RivalScenes::rivalAgain);
			case "betrayal" -> twice(ctx, ErrandScenes::new, ErrandScenes::betrayal, ErrandScenes::betrayalAgain);
			default -> throw new IllegalArgumentException(part);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	/** All that is there for the contract, and loaded. */
	static List<Entity> crew(ServerPlayer p) {
		Job job = Contracts.of(p);
		return job == null ? List.of() : job.roster().people().stream().map(one -> job.level().getEntity(one.id())).filter(Objects::nonNull).toList();
	}

	static List<Trooper> foes(ServerPlayer p) {
		return crew(p).stream().filter(one -> one instanceof Trooper t && t.isAlive() && t.side() != Contracts.of(p).contract().side()).map(Trooper.class::cast).toList();
	}

	static List<Trooper> mates(ServerPlayer p) {
		return crew(p).stream().filter(one -> one instanceof Trooper t && !(t instanceof Captive) && t.isAlive() && t.side() == Contracts.of(p).contract().side()).map(Trooper.class::cast).toList();
	}

	static <T extends Entity> T one(ServerPlayer p, Class<T> type) {
		return p.level().getServer().overworld().getEntitiesOfClass(type, EVERYWHERE, Entity::isAlive).stream().findFirst().orElse(null);
	}

	/** Whatever contracts bring into the world. */
	private static int left(ServerPlayer p) {
		var level = p.level().getServer().overworld();
		return level.getEntitiesOfClass(Crate.class, EVERYWHERE).size() + level.getEntitiesOfClass(FieldBeacon.class, EVERYWHERE).size() + level.getEntitiesOfClass(Captive.class, EVERYWHERE).size() + troops(p).size();
	}

	void nothingLeft(String when) {
		boolean gone = soon(500, p -> left(p) == 0);
		check("nothing is left " + when + (gone ? "" : ": " + ask(p -> p.level().getServer().overworld().getEntitiesOfClass(Entity.class, EVERYWHERE, e -> !(e instanceof ServerPlayer)).stream().map(Entity::toString).limit(6).toList().toString())), gone);
	}

	/** Where to go, once those who wait are there: what the players are told is up to a second late. */
	BlockPos settled() {
		ctx.waitTicks(25);
		return view().current().orElseThrow().goal();
	}

	String task() {
		return view().current().map(ContractView.Current::task).orElse("none").replace("contract.mcu.task.", "");
	}

	void go(double x, double up, double z) {
		command("tp " + ME + " " + x + " " + up + " " + z);
		ctx.waitTicks(3);
	}

	void go(Vec3 at) {
		go(at.x, at.y, at.z);
	}

	static double flat(BlockPos one, BlockPos other) {
		return Math.hypot(one.getX() - other.getX(), one.getZ() - other.getZ());
	}

	/**
	 * Goes there and waits; and follows the marker, as whoever plays does: what stands there already is only known from near, and where everybody looks nothing comes. The contract goes
	 * elsewhere then.
	 *
	 * @return how many things appeared before somebody's eyes, or -1 when what is waited for did not come
	 */
	int unveil(Vec3 from, int ticks, Predicate<ServerPlayer> all) {
		Set<UUID> known = new HashSet<>(ask(p -> crew(p).stream().map(Entity::getUUID).toList()));
		int[] seen = {0};
		boolean came = false;
		Vec3 at = from;
		for (int i = 0; i < 6 && !came; i++) {
			BlockPos to = ask(p -> Contracts.of(p) == null ? null : Contracts.of(p).place());
			if (at != null) go(at);
			came = soon(ticks, p -> {
				for (Entity one : crew(p)) if (known.add(one.getUUID()) && isInSight(p, one)) {
					seen[0]++;
					McuMod.LOGGER.info("[note] seen as it came: {} from {}", one, p.position());
				}
				return Contracts.of(p) != null && (all.test(p) || from != null && to != null && flat(Contracts.of(p).place(), to) > 30);
			});
			BlockPos now = ask(p -> Contracts.of(p) == null ? null : Contracts.of(p).place());
			if (!came || from == null || to == null || now == null || flat(now, to) <= 30) break;
			McuMod.LOGGER.info("[note] no longer at {}, but at {}", to, now);
			came = false;
			at = ground(at.add(now.getX() - to.getX(), 0, now.getZ() - to.getZ()));
		}
		if (!came) McuMod.LOGGER.info("[note] still waiting: {}, its land {}, at {}, crew {}", view().current(), ask(p -> Contracts.of(p) != null && p.level().isPositionEntityTicking(Contracts.of(p).place()) ? "is there" : "is not there"), (Object) ask(p -> p.position().toString()), ask(p -> crew(p).stream().map(Entity::toString).toList().toString()));
		return came ? seen[0] : -1;
	}

	/** The same place, at the height of the land there. */
	Vec3 ground(Vec3 at) {
		return at;
	}

	Vec3 place(double x, double z) {
		BlockPos at = ask(p -> Contracts.of(p).place());
		return new Vec3(at.getX() + x, at.getY(), at.getZ() + z);
	}

	boolean isThere(Vec3 from) {
		go(from);
		return soon(60, p -> Contracts.of(p) != null && Contracts.of(p).isThere());
	}

	void strike(int count) {
		tell(p -> foes(p).stream().limit(count).forEach(t -> t.hurtServer(p.level().getServer().overworld(), p.damageSources().playerAttack(p), 1000)));
		ctx.waitTicks(2);
	}

	/** A picture without anybody's hands in it, then back to where one was. */
	void picture(String name, Vec3 of, double away, double turn, double up) {
		Vec3 back = ask(ServerPlayer::position);
		command("gamemode spectator " + ME);
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		double angle = Math.toRadians(turn);
		closeUp(name, of.x + Math.cos(angle) * away, of.y - y + up, of.z + Math.sin(angle) * away, of.x, of.y - y, of.z, 60);
		ctx.runOnClient(mc -> {
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		command("gamemode survival " + ME);
		go(back);
	}

	void hold(int ticks) {
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(ticks);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(3);
	}

	/** Dead, and back where the world begins. */
	void die() {
		command("kill " + ME);
		soon(60, ServerPlayer::isAlive);
		ctx.setScreen(() -> null);
		safe();
		ctx.waitTicks(30); // they are told of their contract again within a second
	}

	String start(String contract) {
		return ask(p -> String.valueOf(Contracts.start(p, contract, 220, 220)));
	}

	void open() {
		command("gamerule immediate_respawn true");
		i("side shield");
	}

	// ------------------------------------------------------------------------------------------------ the crate

	static double pace(ServerPlayer p) {
		return p.getAttributeValue(Attributes.MOVEMENT_SPEED);
	}

	boolean isWorn() {
		boolean server = ask(p -> Crate.onBack(p) != null);
		ctx.waitTicks(2);
		return server && ctx.computeOnClient(mc -> Crate.onBack(mc.player) != null);
	}

	/** With the mouse, from two steps away: from another side if whoever guards it stands in between. */
	void take() {
		Vec3 at = ask(p -> one(p, Crate.class).position());
		for (Vec3 from : List.of(new Vec3(0, 0, 2), new Vec3(2, 0, 0), new Vec3(0, 0, -2), new Vec3(-2, 0, 0))) {
			go(at.add(from));
			face(at.add(0, 0.3, 0));
			// It is not shown the moment one gets there, when the machine has a lot to do.
			if (until(60, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult on && on.getEntity() instanceof Crate))) break;
		}
		use();
	}

	void crouchClick() {
		// What those who fell left is picked up in passing: the hand has to be empty.
		command("kill @e[type=minecraft:item]");
		tell(p -> p.getInventory().clearContent());
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		use();
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(4);
	}

	private void retrieve() {
		open();
		begin(SAMPLES);
		check("on the way to it (" + task() + ")", isOn(SAMPLES) && task().equals("retrieve.go"));
		int seen = unveil(place(76, 0), 500, p -> one(p, Crate.class) != null && foes(p).size() >= 3);
		check("a crate and the three who hold it, before anybody could see them (" + seen + ")", seen == 0);
		check("the crate is where one is sent", ask(p -> flat(one(p, Crate.class).blockPosition(), Contracts.of(p).place()) < 2 && one(p, Crate.class).owner() == Side.SHIELD));
		check("there (" + task() + ")", isThere(place(14, 0)) && task().equals("retrieve.there"));
		check("they fight", soon(200, p -> foes(p).stream().anyMatch(t -> t.getTarget() == p)));
		strike(9);
		Vec3 lies = ask(p -> one(p, Crate.class).position());
		picture("r1_crate", lies.add(0, 0.3, 0), 1.9, 60, 0.8);
		double before = ask(ErrandScenes::pace);
		take();
		check("taken with a click", isWorn() && ask(p -> one(p, Crate.class).isCarried()));
		check("which slows them (" + before + ", " + ask(ErrandScenes::pace) + ")", Math.abs(ask(ErrandScenes::pace) / before - 0.85) < 0.001);
		check("and is to be brought elsewhere (" + task() + ")", task().equals("retrieve.bring"));
		BlockPos site = ask(p -> Contracts.of(p).place()), goal = view().current().orElseThrow().goal();
		check("neither near nor far (" + flat(site, goal) + ")", flat(site, goal) >= 119 && flat(site, goal) <= 201);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		settle();
		shot("r2_on_the_back");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

		crouchClick();
		check("put down, crouched and with an empty hand (" + task() + ")", !isWorn() && ask(p -> !one(p, Crate.class).isCarried() && one(p, Crate.class).distanceTo(p) < 1.5) && task().equals("retrieve.again"));
		check("at their own pace again", Math.abs(ask(ErrandScenes::pace) - before) < 1e-6);
		ctx.waitTicks(20);
		take();
		check("and taken up again", isWorn());
		int came = unveil(null, 500, p -> foes(p).size() >= 2);
		check("some come after it, out of sight (" + came + ")", came == 0);
		check("and after whoever has it", soon(400, p -> foes(p).stream().anyMatch(t -> t.getTarget() == p)));

		// Death in the middle, far from it.
		Vec3 fell = ask(ServerPlayer::position);
		die();
		check("dead, they do not have it any more", !isWorn() && Math.abs(ask(ErrandScenes::pace) - before) < 1e-6);
		check("the contract goes on: it lies where they fell (" + task() + ")", isOn(SAMPLES) && task().equals("retrieve.again") && flat(view().current().orElseThrow().goal(), BlockPos.containing(fell)) < 3);
		go(fell.add(3, 0, 0));
		check("still there, and only one", soon(100, p -> one(p, Crate.class) != null) && ask(p -> p.level().getEntitiesOfClass(Crate.class, EVERYWHERE).size() == 1));
		strike(9);
		take();
		check("taken from there", isWorn());

		// To another world with it: it stays in this one.
		Vec3 left = ask(ServerPlayer::position);
		command("execute in minecraft:the_nether run tp " + ME + " 0.5 100 0.5");
		ctx.waitTicks(40);
		check("in another world, it is not on their back any more (" + task() + ")", until(100, () -> ask(p -> p.level() != p.level().getServer().overworld()) && !isWorn() && isOn(SAMPLES) && task().equals("retrieve.again")));
		check("nor does it slow them", Math.abs(ask(ErrandScenes::pace) - before) < 1e-6);
		command("execute in minecraft:overworld run tp " + ME + " " + (left.x + 3) + " " + left.y + " " + left.z);
		safe();
		ctx.waitTicks(40);
		check("it lies where they left, and only one", soon(100, p -> one(p, Crate.class) != null) && ask(p -> p.level().getEntitiesOfClass(Crate.class, EVERYWHERE).size() == 1 && one(p, Crate.class).position().distanceTo(left) < 3));
		strike(9);
		take();
		check("and is taken from there too", isWorn());

		// More than half of the way, then its end.
		BlockPos end = view().current().orElseThrow().goal();
		go(site.getX() + (end.getX() - site.getX()) * 0.6, y, site.getZ() + (end.getZ() - site.getZ()) * 0.6);
		check("others on the way", unveil(null, 400, p -> foes(p).size() >= 2) == 0);
		strike(9);
		int waits = unveil(new Vec3(site.getX() + (end.getX() - site.getX()) * 0.75, y, site.getZ() + (end.getZ() - site.getZ()) * 0.75), 400, p -> mates(p).size() == 2);
		check("two of their own wait there, whom nobody saw come (" + waits + ")", waits == 0);
		tell(p -> p.getInventory().clearContent());
		int trust = ask(p -> Sides.of(p).trust());
		BlockPos last = settled();
		go(last.getX() + 3.5, y, last.getZ() + 0.5);
		check("brought: over, and paid", soon(200, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1 && ask(p -> !p.getInventory().isEmpty()));
		check("off their back", !isWorn() && Math.abs(ask(ErrandScenes::pace) - before) < 1e-6);
		face(ask(p -> troops(p).isEmpty() ? p.getEyePosition().add(1, 0, 0) : troops(p).getFirst().getEyePosition()));
		shot("r3_they_leave_with_it");
		nothingLeft("once it was brought");

		// The crate itself is gone, whatever took it.
		begin(SAMPLES);
		check("another", unveil(place(76, 0), 500, p -> one(p, Crate.class) != null && foes(p).size() >= 3) == 0 && isThere(place(14, 0)));
		command("kill @e[type=mcu:contract_crate]");
		check("without it, it cannot be done", soon(1200, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		nothingLeft("once it was lost");

		// The other side, with somebody they trust.
		i("side hydra");
		i("side trust 8");
		begin(ARMS);
		check("a crate of HYDRA", unveil(place(76, 0), 500, p -> one(p, Crate.class) != null && foes(p).size() >= 2) == 0 && ask(p -> one(p, Crate.class).owner() == Side.HYDRA && foes(p).stream().allMatch(t -> t instanceof ShieldAgent)));
		check("two soldiers come along for whoever is trusted", isThere(place(14, 0)) && unveil(null, 400, p -> mates(p).size() == 2) == 0);
		check("and help", soon(400, p -> mates(p).stream().anyMatch(t -> t.getTarget() instanceof ShieldAgent)));
		command("kill @e[type=minecraft:item]");
		command("kill @e[type=minecraft:experience_orb]");
		tell(p -> mates(p).forEach(t -> t.hurtServer(p.level(), p.level().damageSources().mobAttack(t), 1000)));
		ctx.waitTicks(25); // on purpose: the time a body takes to leave what it has
		check("nobody is the richer for their death", ask(p -> p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, EVERYWHERE).isEmpty()
				&& p.level().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, EVERYWHERE).isEmpty()));
		strike(9);
		picture("r4_crate_hydra", ask(p -> one(p, Crate.class).position()).add(0, 0.3, 0), 1.9, 60, 0.8);
		take();
		check("taken", isWorn());
		i("contract stop");
		check("stopped with it on the back", !isWorn());
		nothingLeft("once it was stopped");

		// To be saved, on the back of somebody.
		i("side shield");
		begin(SAMPLES);
		check("one more", unveil(place(76, 0), 500, p -> one(p, Crate.class) != null && foes(p).size() >= 3) == 0 && isThere(place(14, 0)));
		strike(9);
		take();
		check("saved with it on the back", isWorn());
	}

	private void retrieveAgain() {
		ctx.waitTicks(40);
		safe();
		check("read again: on the ground, once (" + task() + ")", isOn(SAMPLES) && !isWorn() && task().equals("retrieve.again") && soon(100, p -> p.level().getEntitiesOfClass(Crate.class, EVERYWHERE).size() == 1));
		check("nobody is slowed", ask(p -> Math.abs(pace(p) - 0.1) < 0.001));
		take();
		check("taken again", isWorn());
		BlockPos end = view().current().orElseThrow().goal();
		int trust = ask(p -> Sides.of(p).trust());
		check("somebody waits for it", unveil(new Vec3(end.getX() + 30, y, end.getZ()), 400, p -> mates(p).size() == 2) >= 0);
		BlockPos last = settled();
		go(last.getX() + 3.5, y, last.getZ() + 0.5);
		check("and to its end", soon(200, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		nothingLeft("after all that");
	}

	// ------------------------------------------------------------------------------------------------ the radio

	private BlockPos radio(int x, Post post) {
		return new BlockPos(x, high, 0).offset(post.at);
	}

	private boolean isSilent(int x, Post post) {
		return ask(p -> p.level().getServer().overworld().getBlockState(radio(x, post)).getValue(TransmitterBlock.SILENT));
	}

	/** Not with the mouse: they walk about in front of it. */
	void touch(ServerPlayer p, BlockPos radio) {
		p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(radio), Direction.SOUTH, radio, false));
	}

	/** Those there first, then with it until the end: back to it when somebody pushes them away. */
	boolean turnOff(BlockPos radio) {
		clearOut();
		for (int i = 0; i < 120 && ask(p -> Contracts.of(p) != null); i++) {
			if (ask(p -> p.position().distanceTo(Vec3.atBottomCenterOf(radio)) > 2.5)) go(radio.getX() + 0.5, radio.getY(), radio.getZ() + 1.5);
			tell(p -> touch(p, radio));
			ctx.waitTicks(4);
		}
		return ask(p -> Contracts.of(p) == null);
	}

	private static int deed(ServerPlayer p) {
		return Stories.progress(p).deed("use:mcu:hydra_outpost");
	}

	private void sabotage() {
		open();
		check("no outpost anywhere: refused", start(RADIO).equals("message.mcu.contract.nowhere") && isFree());
		build("hydra_outpost", BASE);
		BlockPos radio = radio(BASE, Post.HYDRA_OUTPOST);
		begin(RADIO);
		check("the one that is known (" + task() + ")", isOn(RADIO) && ask(p -> flat(Contracts.of(p).place(), new BlockPos(BASE, 0, 0)) < 20) && task().equals("sabotage.go"));
		sp.getServer().runOnServer(Doll::join);
		command("tp " + Doll.NAME + " " + (FAR + 0.5) + " " + y + " 60.5");
		check("not for two at once", sp.getServer().computeOnServer(s -> {
			Sides.join(doll(s), Side.SHIELD);
			return Contracts.start(doll(s), RADIO, 220, 220) != null;
		}));
		int seen = unveil(new Vec3(BASE + 0.5, high, 38.5), 500, p -> foes(p).size() >= 2);
		check("two more than usual, inside, unseen (" + seen + ")", seen == 0 && ask(p -> troops(p).size() >= 6));
		check("there (" + task() + ")", isThere(new Vec3(BASE + 0.5, high, 25.5)) && task().equals("sabotage.there"));
		face(Vec3.atCenterOf(radio));
		shot("s1_outpost");
		check("the radio works", !isSilent(BASE, Post.HYDRA_OUTPOST));

		go(BASE + 0.5, high, -1.5);
		tell(p -> touch(p, radio));
		ctx.waitTicks(25);
		check("somebody is at it (" + view().current().orElseThrow() + ")", until(100, () -> task().equals("sabotage.hold") && view().current().orElseThrow().total() == 8));
		go(BASE + 0.5, high, 12.5);
		check("not from there: undone (" + task() + ")", soon(80, p -> Contracts.view(p).current().orElseThrow().task().endsWith("there")));
		check("no mission has moved on", ask(p -> deed(p) == 0) && !isSilent(BASE, Post.HYDRA_OUTPOST));
		check("more of them have come", unveil(null, 300, p -> foes(p).size() >= 4) >= 0);

		// Death in the middle of it.
		go(BASE + 0.5, high, -1.5);
		tell(p -> touch(p, radio));
		ctx.waitTicks(30);
		die();
		check("dead: it goes on without them, undone", isOn(RADIO) && soon(100, p -> !Contracts.view(p).current().orElseThrow().task().endsWith("hold")));
		go(BASE + 0.5, high, -1.5);

		// Somebody else is there for a mission.
		command("effect give " + Doll.NAME + " minecraft:resistance infinite 4 true");
		command("tp " + Doll.NAME + " " + (BASE + 1.5) + " " + high + " -2.5");
		ctx.waitTicks(3);
		sp.getServer().runOnServer(s -> touch(doll(s), radio));
		check("whoever is not on it may turn it off for their mission", sp.getServer().computeOnServer(s -> deed(doll(s)) == 1) && isOn(RADIO) && !isSilent(BASE, Post.HYDRA_OUTPOST));
		command("tp " + Doll.NAME + " " + (FAR + 0.5) + " " + y + " 60.5");

		int trust = ask(p -> Sides.of(p).trust());
		Set<UUID> theirs = ask(p -> new HashSet<>(crew(p).stream().map(Entity::getUUID).toList()));
		tell(p -> touch(p, radio));
		ctx.waitTicks(80);
		face(Vec3.atCenterOf(radio));
		shot("s2_radio");
		check("quiet after eight seconds: over, and paid", soon(200, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		check("off", isSilent(BASE, Post.HYDRA_OUTPOST));
		check("still no mission of theirs", ask(p -> deed(p) == 0));
		check("those who came for it are gone, the others are not", soon(400, p -> troops(p).stream().noneMatch(t -> theirs.contains(t.getUUID()))) && ask(p -> !troops(p).isEmpty()));
		later(1300);
		ctx.waitTicks(40); // on purpose: the time it would take to work again
		check("off for good, as somebody's mission left it", isSilent(BASE, Post.HYDRA_OUTPOST));

		// It is lent again, and given back as it was.
		sweep();
		begin(RADIO);
		check("lit again for another contract", isOn(RADIO) && unveil(new Vec3(BASE + 0.5, high, 38.5), 500, p -> foes(p).size() >= 2) >= 0 && soon(60, p -> !p.level().getBlockState(radio).getValue(TransmitterBlock.SILENT)));
		i("contract stop");
		check("then off as before", soon(60, p -> p.level().getBlockState(radio).getValue(TransmitterBlock.SILENT)));
		check("and it still does for a mission", ask(p -> {
			touch(p, radio);
			return deed(p) == 1;
		}));

		// The radio is taken away.
		sweep();
		begin(RADIO);
		unveil(new Vec3(BASE + 0.5, high, 38.5), 500, p -> foes(p).size() >= 2);
		check("one more, there", isThere(new Vec3(BASE + 0.5, high, 25.5)));
		command("setblock " + radio.getX() + " " + radio.getY() + " " + radio.getZ() + " minecraft:air");
		check("no radio, no contract", soon(60, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		check("nobody of it is left", soon(400, p -> troops(p).isEmpty()));

		// The other side: a radio that has never been silent.
		i("side hydra");
		build("shield_outpost", OTHER);
		BlockPos other = radio(OTHER, Post.SHIELD_OUTPOST);
		sweep();
		begin(STATIC);
		check("an outpost of S.H.I.E.L.D.", isOn(STATIC) && ask(p -> flat(Contracts.of(p).place(), new BlockPos(OTHER, 0, 0)) < 20));
		check("agents", unveil(new Vec3(OTHER + 0.5, high, 38.5), 500, p -> !foes(p).isEmpty()) >= 0 && ask(p -> foes(p).stream().allMatch(t -> t instanceof ShieldAgent)));
		check("there", isThere(new Vec3(OTHER + 0.5, high, 25.5)));
		int before = ask(p -> Sides.of(p).trust());
		check("quiet too, and paid", turnOff(other) && isSilent(OTHER, Post.SHIELD_OUTPOST) && ask(p -> Sides.of(p).trust()) == before + 1);
		shot("s3_shield_outpost_silent");
		later(1300);
		check("and it works again by itself", soon(80, p -> !p.level().getBlockState(other).getValue(TransmitterBlock.SILENT)));

		// To be saved in the middle.
		sweep();
		begin(STATIC);
		check("once more", isOn(STATIC) && unveil(new Vec3(OTHER + 0.5, high, 28.5), 500, p -> !foes(p).isEmpty()) >= 0 && isThere(new Vec3(OTHER + 0.5, high, 25.5)));
		clearOut();
		go(OTHER + 0.5, high, -1.5);
		tell(p -> touch(p, other));
		ctx.waitTicks(40); // on purpose: in the middle of it
		check("saved while they are at it", task().equals("sabotage.hold"));
	}

	private void sabotageAgain() {
		safe();
		ctx.waitTicks(20);
		boolean over = ask(p -> Contracts.of(p) == null);
		check("read again: they are still at it, or done (" + task() + ")", over || isOn(STATIC));
		check("and to its end", soon(300, p -> Contracts.of(p) == null) && isSilent(OTHER, Post.SHIELD_OUTPOST));
		later(1300);
		check("the radio works again", soon(80, p -> !p.level().getBlockState(radio(OTHER, Post.SHIELD_OUTPOST)).getValue(TransmitterBlock.SILENT)));
	}

	// ------------------------------------------------------------------------------------------------ the captive

	Captive captive(ServerPlayer p) {
		return one(p, Captive.class);
	}

	void beside(double x, double z) {
		Vec3 at = ask(p -> captive(p).position());
		go(at.add(x, 0, z));
		face(at.add(0, 1, 0));
	}

	/** All those who would come between them. */
	private void clearOut() {
		tell(p -> troops(p).stream().filter(t -> !(t instanceof com.mcumod.phases.story.entity.NickFury)).forEach(t -> t.hurtServer(p.level(), p.damageSources().playerAttack(p), 1000)));
		ctx.waitTicks(3);
	}

	boolean follows(int ticks) {
		return soon(ticks, p -> captive(p) != null && captive(p).distanceTo(p) < 7);
	}

	private void extraction() {
		open();
		command("gamerule fall_damage false");
		build("hydra_laboratory", BASE);
		begin(AGENT);
		check("on the way to the laboratory (" + task() + ")", isOn(AGENT) && task().equals("extraction.go") && ask(p -> flat(Contracts.of(p).place(), new BlockPos(BASE, 0, 0)) < 20));
		int seen = unveil(new Vec3(BASE + 28.5, high, 0.5), 500, p -> captive(p) != null && foes(p).size() >= 2);
		check("the captive and more guards, unseen (" + seen + ")", seen == 0);
		check("bound, sitting where they are held", ask(p -> captive(p).isBound() && captive(p).blockPosition().getY() == high - 12 && captive(p).side() == Side.SHIELD));
		check("there (" + task() + ")", isThere(new Vec3(BASE + 14.5, high, 0.5)) && task().equals("extraction.there"));
		beside(0, 2);
		ctx.waitTicks(40); // on purpose: the time those who guard them would need
		check("nobody harms them there", ask(p -> captive(p).getHealth() == captive(p).getMaxHealth() && !captive(p).hurtServer(p.level(), p.level().damageSources().mobAttack(troops(p).getFirst()), 5)));
		clearOut();
		beside(0, 2);
		picture("e1_bound", ask(p -> captive(p).position()).add(0, 0.7, 0), 2.6, 65, 0.7);
		beside(0, 1.8);
		hold(35);
		ctx.waitTicks(10); // on purpose: half of the time it takes
		check("not in half of the time", ask(p -> captive(p).isBound()));
		ctx.waitTicks(60);
		beside(0, 1.8);
		hold(75);
		check("untied (" + task() + ")", ask(p -> !captive(p).isBound() && !captive(p).isNoAi()) && task().equals("extraction.bring"));
		command("effect give @e[type=mcu:captive_agent] minecraft:resistance infinite 4 true");
		picture("e2_free", ask(p -> captive(p).position()).add(0, 1, 0), 2.8, 65, 0.6);
		go(BASE - 0.5, high - 12, 4.5);
		check("they follow, through the doors", follows(300));
		check("others are after them", unveil(null, 300, p -> foes(p).size() >= 2) == 0);

		// Up, and out: they are not led by the hand.
		go(BASE + 24.5, high, 8.5);
		Vec3 below = ask(p -> captive(p).position());
		int[] jumped = {0};
		boolean up = soon(700, p -> {
			Captive one = captive(p);
			if (one == null) return false;
			if (one.getY() > high - 3 && jumped[0] == 0) jumped[0] = isInSight(p, one) ? 2 : 1;
			return one.distanceTo(p) < 8;
		});
		check("they come up by themselves, and nobody sees how (from " + below + ", " + jumped[0] + ")", up && jumped[0] == 1);
		// Those who come from beyond the platform all of this stands on would walk about under it for ever: no real land has such an edge.
		tell(p -> foes(p).stream().filter(t -> t.getY() < high - 15).forEach(t -> t.snapTo(p.getX(), high, p.getZ() + 8, 180, 0)));
		boolean hunted = soon(500, p -> foes(p).stream().anyMatch(t -> t.getTarget() == captive(p)));
		boolean both = soon(500, p -> foes(p).stream().anyMatch(t -> t.getTarget() == p));
		if (!hunted) McuMod.LOGGER.info("[note] not after them: {}", (Object) ask(p -> captive(p).position() + " " + foes(p).stream().map(t -> t.position() + " " + t.distanceTo(captive(p)) + " " + t.hasLineOfSight(captive(p)) + " " + (t.getTarget() == p)).toList()));
		check("after them, and after the players too (" + hunted + ", " + both + ")", hunted && both);
		tell(p -> {
			HeroPowers.grantPath(p, LokiPath.PATH);
			HeroScenes.maxOut(p, LokiPath.PATH);
		});
		ctx.waitTicks(12); // on purpose: the time his magic takes to be there
		tell(this::fill);
		tell(p -> cast(p, LokiPath.VANISH));
		check("vanished, nobody finds whoever leads", soon(20, Vanish::is) && never(40, p -> Vanish.is(p) && foes(p).stream().anyMatch(t -> t.getTarget() == p)));
		tell(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW));

		// Death in the middle.
		die();
		check("whoever leads is dead: they are to be fetched (" + task() + ", " + ask(p -> Contracts.of(p) == null ? "over" : "it goes on") + ")", isOn(AGENT) && task().equals("extraction.back"));
		Vec3 waits = Vec3.atBottomCenterOf(view().current().orElseThrow().goal());
		go(waits.add(3, 1, 0));
		check("there they are, only one", soon(100, p -> captive(p) != null) && ask(p -> p.level().getEntitiesOfClass(Captive.class, EVERYWHERE).size() == 1) && soon(60, p -> Contracts.view(p).current().orElseThrow().task().endsWith("bring")));
		strike(9);

		// To the end of the way, step by step.
		BlockPos site = ask(p -> Contracts.of(p).place()), end = view().current().orElseThrow().goal();
		check("a hundred blocks from there at least (" + flat(site, end) + ")", flat(site, end) >= 99 && flat(site, end) <= 162);
		boolean behind = true;
		int more = 0;
		for (double part = 0.45; part < 0.96 && behind; part += 0.17) {
			double x = site.getX() + (end.getX() - site.getX()) * part, z = site.getZ() + (end.getZ() - site.getZ()) * part;
			go(x, y, z);
			behind = follows(900);
			McuMod.LOGGER.info("[note] at {} of the way: {} {}", part, behind, (Object) ask(p -> p.position() + " " + (captive(p) == null ? "gone" : captive(p).position() + " " + captive(p).distanceTo(p))));
			more += ask(p -> foes(p).size());
			strike(9);
		}
		check("they keep up all the way", behind);
		check("others come again on the way (" + more + ")", more >= 2);
		check("two of their own wait there", soon(400, p -> mates(p).size() == 2));
		int trust = ask(p -> Sides.of(p).trust());
		BlockPos last = settled();
		go(last.getX() + 0.5, y, last.getZ() + 0.5);
		check("brought back: over, and paid", soon(600, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		shot("e3_brought_back");
		nothingLeft("once they are safe");

		// Killed on the way.
		begin(AGENT);
		check("another", unveil(new Vec3(BASE + 28.5, high, 0.5), 500, p -> captive(p) != null) == 0 && isThere(new Vec3(BASE + 14.5, high, 0.5)));
		clearOut();
		beside(0, 1.8);
		hold(75);
		check("untied again", ask(p -> !captive(p).isBound()));
		tell(p -> captive(p).hurtServer(p.level(), p.level().damageSources().generic(), 1000));
		check("dead, it is over", soon(20, p -> Contracts.of(p) == null) && alerted("Contract lost") && ask(p -> Sides.of(p).trust()) == trust + 1);
		sweep();

		// The other side.
		i("side hydra");
		build("shield_outpost", OTHER);
		begin(CAPTAIN);
		check("an officer in an outpost of S.H.I.E.L.D.", unveil(new Vec3(OTHER + 0.5, high, 38.5), 500, p -> captive(p) != null && !foes(p).isEmpty()) >= 0 && ask(p -> captive(p).side() == Side.HYDRA && captive(p).isBound()));
		check("there", isThere(new Vec3(OTHER + 0.5, high, 20.5)));
		clearOut();
		beside(0, 2);
		picture("e4_officer", ask(p -> captive(p).position()).add(0, 0.7, 0), 2.6, 120, 0.7);
		i("contract stop");
		check("stopped, they do not stay there", soon(400, p -> captive(p) == null));

		// To be saved, on their feet.
		i("side shield");
		sweep();
		begin(AGENT);
		unveil(new Vec3(BASE + 28.5, high, 0.5), 500, p -> captive(p) != null);
		isThere(new Vec3(BASE + 14.5, high, 0.5));
		clearOut();
		beside(0, 1.8);
		hold(75);
		check("untied, to be saved", ask(p -> !captive(p).isBound()));
		claw();
	}

	/** One of the other side, with the arms of Doctor Octopus: they seize whoever they like, but not whoever is led. */
	private void claw() {
		sp.getServer().runOnServer(Doll::join);
		doll("side hydra");
		Vec3 held = ask(p -> captive(p).position());
		tell(p -> {
			ServerPlayer other = doll(p.level().getServer());
			DuoServer.kit(other, "octopus");
			other.connection.teleport(held.x, held.y, held.z + 2.5, 180, 0);
			other.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 600, 4));
		});
		ctx.waitTicks(12); // on purpose: the time the arms take to be there
		seize(p -> captive(p));
		check("a claw leaves the captive alone", never(30, p -> ClawGrab.isHeld(captive(p))));
		command("execute at " + Doll.NAME + " run summon minecraft:husk ~ ~ ~-2 {NoAI:1b}");
		ctx.waitTicks(25); // on purpose: a claw that found nobody is free again
		seize(p -> one(p, Husk.class));
		check("where it takes anybody else", soon(40, p -> ClawGrab.isHeld(one(p, Husk.class))));
		command("kill @e[type=minecraft:husk]");
		command("tp " + Doll.NAME + " " + (FAR + 0.5) + " " + y + " 600.5");
	}

	private void seize(Function<ServerPlayer, Entity> whom) {
		tell(p -> {
			ServerPlayer other = doll(p.level().getServer());
			fill(other);
			other.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			other.lookAt(EntityAnchorArgument.Anchor.EYES, whom.apply(p).getBoundingBox().getCenter());
			cast(other, Octopus.GRAB);
		});
	}

	private void extractionAgain() {
		safe();
		ctx.waitTicks(40);
		check("read again: free, and only one (" + task() + ")", isOn(AGENT) && task().equals("extraction.bring") && soon(100, p -> p.level().getEntitiesOfClass(Captive.class, EVERYWHERE).size() == 1) && ask(p -> !captive(p).isBound()));
		clearOut();
		beside(0, 1.8);
		go(BASE - 0.5, high - 12, 4.5);
		check("they still follow", follows(300));
		i("contract stop");
		check("nobody stays there", soon(500, p -> captive(p) == null && mates(p).isEmpty()));
	}

	// ------------------------------------------------------------------------------------------------ the position

	FieldBeacon beacon(ServerPlayer p) {
		return one(p, FieldBeacon.class);
	}

	boolean waveIs(int wave, String stage, int ticks) {
		return soon(ticks, p -> Contracts.view(p).current().filter(one -> one.count() == wave && one.task().endsWith(stage)).isPresent());
	}

	private double way() {
		return ask(p -> {
			BlockPos at = Contracts.of(p).place();
			Vec3 mean = foes(p).stream().map(Entity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / Math.max(1, foes(p).size()));
			return Math.atan2(mean.z - at.getZ(), mean.x - at.getX());
		});
	}

	private void defence() {
		open();
		begin(RELAY);
		check("on the way (" + task() + ")", isOn(RELAY) && task().equals("defence.go"));
		int seen = unveil(place(76, 0), 500, p -> beacon(p) != null);
		check("a transmitter, unseen (" + seen + ")", seen == 0 && ask(p -> beacon(p).holder() == Side.SHIELD && foes(p).isEmpty()));
		check("there (" + task() + ")", isThere(place(6, 0)) && task().equals("defence.there"));
		face(ask(p -> beacon(p).position().add(0, 1, 0)));
		ctx.waitTicks(12);
		shot("d1_there");
		picture("d2_transmitter", ask(p -> beacon(p).position()).add(0, 1, 0), 2.8, 60, 0.5);
		check("their own do not break it", ask(p -> !beacon(p).hurtServer(p.level(), p.damageSources().playerAttack(p), 50) && beacon(p).getHealth() == beacon(p).getMaxHealth()));
		check("the first wave", waveIs(1, "wave", 400));
		seen = unveil(null, 300, p -> foes(p).size() >= 3);
		check("three of them, unseen (" + seen + ")", seen == 0);
		double first = way();
		go(place(2, 2));
		check("they are after the transmitter", soon(100, p -> !foes(p).isEmpty() && foes(p).stream().allMatch(t -> t.getTarget() == beacon(p))));
		check("which suffers", soon(900, p -> beacon(p).getHealth() < beacon(p).getMaxHealth() - 20));
		face(ask(p -> foes(p).getFirst().getEyePosition()));
		shot("d3_wave");
		tell(p -> foes(p).getFirst().hurtServer(p.level(), p.damageSources().playerAttack(p), 1));
		check("whoever strikes them has their attention", soon(20, p -> foes(p).stream().filter(t -> t.getTarget() == p).count() >= 1 && foes(p).stream().anyMatch(t -> t.getTarget() == beacon(p))));
		strike(9);
		check("they fell: a rest", waveIs(1, "rest", 40));
		float broken = ask(p -> beacon(p).getHealth());
		go(place(2, 2));
		check("repaired by whoever stays by it", soon(100, p -> beacon(p).getHealth() > broken + 8));
		check("twenty seconds later, the second", waveIs(2, "wave", 500) && unveil(null, 300, p -> foes(p).size() >= 4) == 0);
		double turn = Math.abs(Math.atan2(Math.sin(way() - first), Math.cos(way() - first)));
		check("from elsewhere (" + Math.toDegrees(turn) + ")", turn > 1);

		// The land may leave them no way to it: here, four walls and a roof.
		Vec3 cell = place(-40, 0);
		String walls = " " + (int) (cell.x - 3) + " " + y + " " + (int) (cell.z - 3) + " " + (int) (cell.x + 3) + " " + (y + 5) + " " + (int) (cell.z + 3) + " ";
		command("fill" + walls + "minecraft:bedrock hollow");
		tell(p -> foes(p).forEach(t -> t.teleportTo(cell.x, y + 1, cell.z)));
		float whole = ask(p -> beacon(p).getHealth());
		check("with no way to it, they come from somewhere else", soon(900, p -> beacon(p).getHealth() < whole));
		command("fill" + walls + "minecraft:air");

		// Death in the middle: it does not wait for ever, nor fall while nobody is there.
		die();
		ctx.waitTicks(100); // on purpose: the time it would take to fall
		check("dead, it still stands", isOn(RELAY));
		go(place(2, 2));
		check("the same ones are there (" + ask(p -> foes(p).size()) + ")", soon(100, p -> beacon(p) != null && foes(p).size() == 4) && ask(p -> p.level().getEntitiesOfClass(FieldBeacon.class, EVERYWHERE).size() == 1));
		strike(9);
		check("the second is over", waveIs(2, "rest", 40));
		check("the third, with an officer", waveIs(3, "wave", 500) && unveil(null, 300, p -> foes(p).size() >= 4) == 0 && ask(p -> foes(p).stream().anyMatch(t -> t.getType() == StoryEntities.HYDRA_OFFICER)));
		int trust = ask(p -> Sides.of(p).trust());
		strike(9);
		check("held: over, and paid", soon(60, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		nothingLeft("once it was held");
		check("the bar neither", ctx.computeOnClient(mc -> {
			try {
				var field = mc.gui.hud.getBossOverlay().getClass().getDeclaredField("events");
				field.setAccessible(true);
				return ((java.util.Map<?, ?>) field.get(mc.gui.hud.getBossOverlay())).isEmpty();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}));

		// It falls. For HYDRA, against agents.
		i("side hydra");
		begin(FOOTHOLD);
		check("one of HYDRA", unveil(place(76, 0), 500, p -> beacon(p) != null) == 0 && ask(p -> beacon(p).holder() == Side.HYDRA) && isThere(place(6, 0)));
		picture("d4_transmitter_hydra", ask(p -> beacon(p).position()).add(0, 1, 0), 2.8, 60, 0.5);
		check("two agents", waveIs(1, "wave", 400) && unveil(null, 300, p -> foes(p).size() >= 2) == 0 && ask(p -> foes(p).stream().allMatch(t -> t instanceof ShieldAgent && t.getMaxHealth() == 36)));
		strike(9);
		check("then three", waveIs(2, "wave", 600) && unveil(null, 300, p -> foes(p).size() >= 3) == 0);
		strike(9);
		check("then somebody harder to bring down", waveIs(3, "wave", 600) && unveil(null, 300, p -> foes(p).size() >= 3) == 0 && ask(p -> foes(p).stream().filter(t -> t.getMaxHealth() == 72).count() == 1));
		tell(p -> beacon(p).setHealth(3));
		check("broken by them, it is over", soon(1200, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust() == 0));
		nothingLeft("once it was broken");

		// To be saved in the middle of a wave.
		i("side shield");
		begin(RELAY);
		unveil(place(76, 0), 500, p -> beacon(p) != null);
		isThere(place(6, 0));
		check("a wave to be saved", waveIs(1, "wave", 400) && unveil(null, 300, p -> foes(p).size() >= 3) >= 0);
		strike(1);
	}

	private void defenceAgain() {
		ctx.waitTicks(30);
		safe();
		check("read again: the same wave (" + view().current() + ")", isOn(RELAY) && waveIs(1, "wave", 40) && soon(60, p -> foes(p).size() == 2) && ask(p -> p.level().getEntitiesOfClass(FieldBeacon.class, EVERYWHERE).size() == 1));
		strike(9);
		check("then the next", waveIs(2, "wave", 600) && unveil(null, 300, p -> foes(p).size() >= 4) >= 0);
		i("contract stop");
		nothingLeft("after all that");
	}

	// ------------------------------------------------------------------------------------------------ those who were betrayed

	private void changes(Side side) {
		later(24000);
		check("over to " + side.id(), ask(p -> Sides.join(p, side) == null));
	}

	/** Goes out in the open and waits for them. @return how many were seen as they came, -1 if they did not all come */
	private int squad(int ticks, int count) {
		Set<UUID> known = new HashSet<>();
		int[] seen = {0};
		boolean all = soon(ticks, p -> {
			for (Trooper one : troops(p)) if (known.add(one.getUUID()) && isInSight(p, one)) seen[0]++;
			return troops(p).size() >= count;
		});
		return all ? seen[0] : -1;
	}

	private void betrayal() {
		command("gamerule immediate_respawn true");
		sweep();
		safe();
		move(ME, FAR + 0.5, 0.5);
		check("nobody comes for whoever joins", ask(p -> Sides.join(p, Side.SHIELD) == null));
		later(4000);
		check("no", never(100, p -> !troops(p).isEmpty()));
		later(24000);
		check("nor for whoever leaves for nobody's side", ask(p -> Sides.join(p, Side.FREE) == null));
		later(4000);
		check("no", never(100, p -> !troops(p).isEmpty()));
		i("side shield");
		i("side hydra");
		later(4000);
		check("nor when an operator says so", never(100, p -> !troops(p).isEmpty()));

		changes(Side.SHIELD);
		check("not at once", never(100, p -> !troops(p).isEmpty()));
		move(ME, 0.5, 0.5);
		later(3700);
		check("nor where the world begins", never(200, p -> !troops(p).isEmpty()));
		hush();
		move(ME, FAR + 0.5, 0.5);
		int seen = squad(600, 4);
		check("then four of HYDRA, out of sight (" + seen + ")", seen == 0 && ask(p -> troops(p).stream().allMatch(Trooper::isHydra)));
		check("who are after them", soon(400, p -> troops(p).stream().anyMatch(t -> t.getTarget() == p)));
		check("and say who sent them", alerted("HYDRA has found you"));
		face(ask(p -> troops(p).getFirst().getEyePosition()));
		shot("b1_squad");
		die();
		go(FAR + 0.5, y, 0.5);
		check("they leave once they have what they came for", soon(400, p -> troops(p).isEmpty()));
		later(4000);
		check("and do not come again", never(200, p -> !troops(p).isEmpty()));

		// One who comes back before they are there.
		changes(Side.HYDRA);
		check("called back", ask(p -> {
			Sides.trust(p, -1);
			return Sides.side(p) == Side.FREE;
		}));
		later(4000);
		check("nobody comes for whoever is not of the other side any more", never(200, p -> !troops(p).isEmpty()));

		// To be saved: one squad there, one on its way for the other.
		i("side shield");
		changes(Side.HYDRA);
		later(3700);
		check("four agents this time", squad(600, 4) == 0 && ask(p -> troops(p).stream().allMatch(t -> t instanceof ShieldAgent)));
		tell(p -> troops(p).getFirst().hurtServer(p.level(), p.damageSources().playerAttack(p), 1000));
		ctx.waitTicks(3);
		check("three are left", until(100, () -> ask(p -> troops(p).size()) == 3));
	}

	private void betrayalAgain() {
		safe();
		ctx.waitTicks(40);
		check("read again: the same three, nobody more", soon(60, p -> troops(p).size() == 3) && never(200, p -> troops(p).size() != 3));
		check("still after them", soon(400, p -> troops(p).stream().anyMatch(t -> t.getTarget() == p)));
		later(6000);
		check("gone after five minutes", soon(400, p -> troops(p).isEmpty()));
		later(24000);
		check("and never again", never(200, p -> !troops(p).isEmpty()));
	}
}
