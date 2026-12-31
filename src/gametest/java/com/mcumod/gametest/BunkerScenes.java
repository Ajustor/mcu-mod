package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.contract.Contract;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.phase2.world.HydraBaseFeature;
import com.mcumod.phases.phase2.world.HydraBaseRooms;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.entity.Baron;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.Prisoner;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.BaseAlarm;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.SearchlightBlockEntity;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The three bunkers of HYDRA for those who are of its side, then for those a contract sends there; and one of those that stood before them. No contract
 * of ours takes place in a base of that kind: two are sent there for the occasion, as those of a data pack may be.
 */
final class BunkerScenes extends ErrandScenes {

	private static final String[] KINDS = {"garrison", "depot", "forgotten"};
	private static final int APART = 300;
	private static boolean sent, listening;
	/** Where they were built: the world is opened again by another of these. */
	private static final int[] AT = new int[3];
	private Bunker base;
	/** The one of the yard, once he was told to stay. */
	private HydraAgent sentinel;

	BunkerScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void sides(ClientGameTestContext ctx) {
		twice(ctx, BunkerScenes::new, BunkerScenes::sides, null);
	}

	static void contracts(ClientGameTestContext ctx, String part) {
		if (!listening) ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			if (sent) send(server);
		});
		listening = sent = true;
		try {
			if (part.equals("bunker")) twice(ctx, BunkerScenes::new, BunkerScenes::bunkers, BunkerScenes::bunkersAgain);
			else twice(ctx, BunkerScenes::new, BunkerScenes::old, null);
		} finally {
			sent = false;
		}
	}

	private static void send(MinecraftServer server) {
		try {
			var bind = Holder.Reference.class.getDeclaredMethod("bindValue", Object.class);
			bind.setAccessible(true);
			for (String id : List.of(RADIO, AGENT)) {
				Holder.Reference<Contract> one = server.registryAccess().lookupOrThrow(Contracts.CONTRACTS).get(Identifier.parse(id)).orElseThrow();
				Contract was = one.value();
				bind.invoke(one, new Contract(was.side(), was.giver(), was.kind(), was.rank(), Post.HYDRA_BASE.structure(), was.met(), was.experience(), was.rewards()));
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private <T> T on(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void here(Consumer<ServerLevel> what) {
		sp.getServer().runOnServer(s -> what.accept(s.overworld()));
	}

	/** The first place from there where one of that kind would stand. */
	private int find(String kind, int from) {
		long seed = on(ServerLevel::getSeed);
		for (int x = from; x < from + 100; x++) if (HydraBaseFeature.kind(new Sketch(new Ground(new int[Ground.SIDE * Ground.SIDE], Ground.Cover.GRASS), Place.seed(seed, x, 0))).equals(kind)) return x;
		throw new AssertionError("no " + kind);
	}

	private boolean raise(int kind) {
		AT[kind] = find(KINDS[kind], BASE + kind * APART);
		build("hydra_base", AT[kind]);
		base = bunker(AT[kind]);
		check(KINDS[kind] + ": it stands", base != null && on(level -> radio(level).rooms() != null));
		return base != null;
	}

	private TransmitterBlockEntity radio(ServerLevel level) {
		return (TransmitterBlockEntity) level.getBlockEntity(base.radio());
	}

	private HydraBaseRooms rooms() {
		return on(level -> radio(level).rooms());
	}

	private boolean rings() {
		return on(level -> radio(level).alarm().isOn());
	}

	private void calm() {
		here(level -> radio(level).alarm().calm(level));
		later(BaseAlarm.QUIET + 20);
	}

	/** Those who live there. */
	private List<HydraAgent> agents(ServerLevel level) {
		return level.getEntitiesOfClass(HydraAgent.class, new AABB(base.radio()).inflate(70), one -> one.isAlive() && !(one instanceof Baron));
	}

	private Prisoner prisoner(ServerLevel level) {
		return level.getEntitiesOfClass(Prisoner.class, new AABB(base.radio()).inflate(40)).stream().findFirst().orElse(null);
	}

	private void at(double x, double up, double z) {
		go(base.at(x, up, z));
	}

	/** Whether that one can walk there, whatever he wants to do. */
	private static boolean walks(Mob one, Vec3 to) {
		var way = one.getNavigation();
		way.setRequiredPathLength(120);
		way.setMaxVisitedNodesMultiplier(6);
		Path path = way.createPath(BlockPos.containing(to), 1);
		if (path == null || !path.canReach()) McuMod.LOGGER.info("[note] {} does not get to {}: {}", one, to, path == null ? "no way" : path.getEndNode());
		return path != null && path.canReach();
	}

	/** With the mouse, by the lever beside the door, then a step from whoever sits there. */
	private void enter(Vec3 cell) {
		HydraBaseRooms rooms = rooms();
		BlockPos feet = BlockPos.containing(cell), door = feet.offset(rooms.east().multiply(2)), lever = feet.offset(rooms.east().multiply(3)).offset(rooms.south()).above();
		tell(p -> p.getInventory().clearContent());
		go(cell.add(Vec3.atLowerCornerOf(rooms.east()).scale(4.4)));
		face(Vec3.atCenterOf(lever).subtract(Vec3.atLowerCornerOf(rooms.east()).scale(0.4)));
		use();
		check("the lever opens the cell", soon(20, p -> p.level().getBlockState(door).getOptionalValue(net.minecraft.world.level.block.DoorBlock.OPEN).orElse(false)));
		go(cell.add(Vec3.atLowerCornerOf(rooms.east()).scale(1.7)));
	}

	/** From the side he looks at, slightly aside. */
	private void portrait(String name, Vec3 feet, double yaw, double away, double turn, double up, int fov) {
		Vec3 back = ask(ServerPlayer::position), to = Vec3.directionFromRotation(0, (float) (yaw + turn)).scale(away);
		command("gamemode spectator " + ME);
		ctx.getInput().resizeWindow(1280, 720);
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		closeUp(name, feet.x + to.x, feet.y - y + up, feet.z + to.z, feet.x, feet.y - y + 1.1, feet.z, fov);
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		ctx.getInput().resizeWindow(854, 480);
		command("gamemode survival " + ME);
		go(back);
	}

	/** Those who live there stay where they are and do nothing. */
	private void asleep(boolean on) {
		here(level -> agents(level).forEach(agent -> {
			agent.setNoAi(on);
			agent.setTarget(null);
		}));
	}

	/** One who makes rounds, in the yard, turned to the gate; the others sleep. */
	private HydraAgent sentinel() {
		asleep(true);
		return on(level -> {
			HydraAgent one = sentinel != null ? sentinel : agents(level).stream().filter(agent -> !agent.rounds().isEmpty() && agent.rounds().getFirst().getY() >= base.at(0, 0, 0).y - 0.5).findFirst().orElseThrow();
			sentinel = one;
			Vec3 at = base.at(0, 0, 14), to = base.at(0, 0, 24);
			float yaw = (float) Math.toDegrees(Math.atan2(at.x - to.x, to.z - at.z));
			one.snapTo(at.x, at.y, at.z, yaw, 0);
			one.setYHeadRot(yaw);
			one.setYBodyRot(yaw);
			one.watches(List.of());
			return one;
		});
	}

	// ------------------------------------------------------------------------------------------------ of its side

	private void sides() {
		command("gamerule immediate_respawn true");
		i("side hydra");
		for (int kind = 0; kind < KINDS.length; kind++) if (raise(kind)) strucker(KINDS[kind]);
		base = bunker(AT[0]);
		safe();
		command("gamemode survival " + ME);
		guards();
		lamp();
		another();
		captive();
		blows();
	}

	private Baron strucker(ServerLevel level) {
		return level.getEntitiesOfClass(Baron.class, new AABB(base.radio()).inflate(70), Entity::isAlive).stream().findFirst().orElse(null);
	}

	private void strucker(String kind) {
		at(0, 0, 20);
		check(kind + ": five of them, and Strucker", soon(400, p -> strucker(p.level()) != null && strucker(p.level()).onGround() && agents(p.level()).size() == 5));
		if (on(level -> strucker(level) == null)) return;
		HydraBaseRooms rooms = rooms();
		check(kind + ": at his place, room around him", on(level -> strucker(level).position().distanceTo(Vec3.atBottomCenterOf(rooms.host())) < 1.5 && level.noCollision(strucker(level).getBoundingBox().inflate(0.6, 0, 0.6))));
		check(kind + ": one gets there from the gate, and back", on(level -> walks(strucker(level), base.at(0, 0, 22)) && agents(level).stream().anyMatch(one -> one.getY() > base.radio().getY() + 5 && walks(one, strucker(level).position()))));
		check(kind + ": nobody shoots nor rings for one of theirs", never(100, p -> rings(p.level()) || agents(p.level()).stream().anyMatch(one -> one.getTarget() != null)));
		// The officer walks about in front of him.
		aside(true);
		portrait("base_strucker_" + kind, on(level -> strucker(level).position()), rooms.facing(), 3.6, 18, 1.7, 70);
		portrait("base_strucker_" + kind + "_room", on(level -> strucker(level).position()), rooms.facing(), 5.6, -4, 2.2, 85);
		aside(false);
	}

	/** High above, where no picture is taken. */
	private void aside(boolean on) {
		here(level -> level.getEntitiesOfClass(HydraAgent.class, new AABB(base == null ? new BlockPos(BASE, high, 0) : base.radio()).inflate(70, 200, 70), one -> !(one instanceof Baron)).forEach(one -> {
			one.setNoAi(on);
			one.setPos(one.getX(), one.getY() + (on ? 100 : -100), one.getZ());
		}));
	}

	private boolean rings(ServerLevel level) {
		return radio(level).alarm().isOn();
	}

	private void guards() {
		HydraAgent guard = sentinel();
		at(0, 0, 19);
		face(on(level -> guard.getEyePosition()));
		check("one of HYDRA in his sight is nobody to hunt", ask(p -> guard.notices(p) && !radio(p.level()).hunts(p)));
		here(level -> guard.setNoAi(false));
		check("he goes on, his radio in his pocket", never(200, p -> guard.action() == Trooper.RADIO || guard.getTarget() != null || rings(p.level())));
		sentinel();
		here(level -> guard.setNoAi(false));
		i("side free");
		check("the same without a side: he rings", soon(600, p -> rings(p.level())));
		check("and they are after them", soon(200, p -> guard.getTarget() == p));
		i("side hydra");
		check("of HYDRA again: let alone, though it still rings", soon(60, p -> guard.getTarget() == null) && rings());
		calm();
	}

	private void lamp() {
		asleep(true);
		command("time set midnight");
		ctx.waitTicks(40);
		go(on(level -> HydraBaseScenes.lit(level, base, 120)));
		check("the lamp of the tower goes over them and on", never(SearchlightBlockEntity.PERIOD + 60, p -> rings(p.level())));
		i("side free");
		go(on(level -> HydraBaseScenes.lit(level, base, 120)));
		check("without a side it stops", soon(SearchlightBlockEntity.PERIOD * 3, p -> rings(p.level())) && soon(60, p -> ((SearchlightBlockEntity) p.level().getBlockEntity(base.light())).aim(0, 0).distanceTo(p.position()) < 3));
		i("side hydra");
		calm();
	}

	/** It rings for somebody else, while one of theirs is there. */
	private void another() {
		command("time set noon");
		sp.getServer().runOnServer(Doll::join);
		command("effect give " + Doll.NAME + " minecraft:resistance infinite 4 true");
		Vec3 yard = base.at(0, 0, 19);
		HydraAgent guard = sentinel();
		at(3, 0, 17);
		command("tp " + Doll.NAME + " " + yard.x + " " + yard.y + " " + yard.z);
		asleep(false);
		check("somebody else is seen: it rings", soon(600, p -> rings(p.level())));
		check("those of theirs are told why (" + told() + ")", told().contains("Somebody has been seen here"));
		check("they are after the other, not after them", soon(200, p -> guard.getTarget() == doll(p.level().getServer())) && never(200, p -> agents(p.level()).stream().anyMatch(one -> one.getTarget() == p)));
		command("tp " + Doll.NAME + " " + (FAR + 0.5) + " " + y + " 600.5");
		calm();
	}

	private void captive() {
		asleep(true);
		Prisoner man = on(this::prisoner);
		check("a man in a cell", man != null && !man.isFree());
		if (man == null) return;
		Vec3 cell = man.position(), front = cell.add(Vec3.atLowerCornerOf(rooms().east()).scale(1.7));
		double yaw = Math.toDegrees(Math.atan2(cell.x - front.x, front.z - cell.z));
		enter(cell);
		face(man.getEyePosition());
		use();
		check("he says nothing to one of HYDRA (" + told() + ")", told().equals("He says nothing. He does not trust you.") && on(level -> !man.isFree() && man.position().distanceTo(cell) < 0.5));
		check("and keeps what he has", on(level -> level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, man.getBoundingBox().inflate(6)).isEmpty()));
		shot("base_prisoner_distrusts");
		portrait("base_prisoner_held", cell, yaw, 1.7, 20, 1.4, 75);
		i("side free");
		go(front);
		face(man.getEyePosition());
		use();
		check("to anybody else he does", soon(20, p -> man.isFree()));
		// Out of his doorway.
		go(cell.add(Vec3.atLowerCornerOf(rooms().east()).scale(4)));
		face(on(level -> man.getEyePosition()));
		shot("base_prisoner_freed");
		check("and walks out", soon(400, p -> man.position().distanceTo(cell) > 5));
		portrait("base_prisoner_walks", on(level -> man.position()), on(level -> (double) man.yBodyRot), 3, 15, 1.6, 70);
		i("side hydra");
	}

	private void blows() {
		HydraAgent guard = sentinel();
		at(0, 0, 17);
		here(level -> guard.setNoAi(false));
		tell(p -> guard.hurtServer(p.level(), p.damageSources().playerAttack(p), 1));
		check("a stray blow is forgiven there too", never(80, p -> guard.getTarget() == p || rings(p.level())));
		for (int i = 0; i < 3; i++) {
			tell(p -> guard.hurtServer(p.level(), p.damageSources().playerAttack(p), 1));
			ctx.waitTicks(12);
		}
		check("three are not: they are hunted like anybody", ask(p -> Sides.shoots(Side.HYDRA, p)) && soon(400, p -> guard.getTarget() == p) && soon(400, p -> rings(p.level())));
	}

	// ------------------------------------------------------------------------------------------------ those who are sent there

	private void begin(String contract, int x) {
		safe();
		hush();
		command("gamemode survival @a");
		// Nearer to that one than to the others.
		move(ME, x + 110.5, 0.5);
		i("contract start " + contract + " 220");
	}

	/** Those who live there are knocked out: it is about those who come. */
	private void knockOut() {
		tell(p -> troops(p).stream().filter(one -> one instanceof HydraAgent).forEach(one -> one.hurtServer(p.level(), p.damageSources().playerAttack(p), 1000)));
		ctx.waitTicks(3);
	}

	private boolean below(Entity one) {
		return one.getY() < base.radio().getY() + 3;
	}

	private void bunkers() {
		sp.getServer().runOnServer(BunkerScenes::send);
		open();
		command("gamerule fall_damage false");
		i("side trust 8");
		if (raise(0)) sabotage();
		if (raise(1)) extraction();
		if (raise(2)) forgotten();
	}

	private void sabotage() {
		i("side free");
		i("side shield");
		i("side trust 8");
		begin(RADIO, AT[0]);
		check("the bunker is the one that is known", isOn(RADIO) && task().equals("sabotage.go"));
		at(0, 0, 40);
		int seen = unveil(base.at(0, 0, 36), 700, p -> foes(p).size() >= 2);
		check("more of them, unseen (" + seen + ")", seen == 0);
		check("its middle, not that of a chunk", ask(p -> flat(Contracts.of(p).place(), base.block(0, 0, 0)) < 3));
		check("they are inside, and one gets to them", soon(100, p -> foes(p).stream().allMatch(Entity::onGround)) && ask(p -> foes(p).stream().allMatch(one -> walks(one, base.at(0, 0, 20)))));
		check("those who live there are still five", on(level -> agents(level).stream().filter(one -> !crew().contains(one.getUUID())).count()) == 5);
		check("there", isThere(base.at(0, 0, 22)) && task().equals("sabotage.there"));
		check("the radio to be turned off is that of the laboratory", view().current().orElseThrow().goal().equals(base.radio()));
		check("one of their own comes along", soon(400, p -> mates(p).size() == 1));

		// Down there, with them.
		knockOut();
		at(4, -10, -7);
		Vec3 radio = base.at(3, -10, -12.6);
		boolean[] walked = {true};
		check("who follows down to it, on foot or unseen", soon(1600, p -> !mates(p).isEmpty() && mates(p).stream().allMatch(one -> {
			if (isInSight(p, one) && one.position().distanceTo(new Vec3(one.xo, one.yo, one.zo)) > 3) walked[0] = false;
			return below(one) && one.distanceTo(p) < 12;
		})) && walked[0]);
		calm();
		check("nothing rings", !rings());
		go(radio);
		tell(p -> touch(p, base.radio()));
		check("touched: it rings, and somebody is at it", soon(5, p -> rings(p.level())) && soon(40, p -> Contracts.view(p).current().orElseThrow().task().endsWith("hold")));
		seen = unveil(null, 150, p -> foes(p).size() >= 2);
		check("others come from the rooms, nobody sees how (" + seen + ")", seen == 0 && ask(p -> foes(p).stream().allMatch(one -> one.getY() < base.radio().getY() + 9)));
		shot("base_sabotage");
		int trust = ask(p -> Sides.of(p).trust());
		check("quiet: over, and paid", soon(400, p -> {
			if (Contracts.of(p) != null && p.position().distanceTo(Vec3.atBottomCenterOf(base.radio())) > 2.5) p.teleportTo(radio.x, radio.y, radio.z);
			return Contracts.of(p) == null;
		}) && ask(p -> Sides.of(p).trust()) == trust + 1);
		check("the alarm with it, and it stays so", !rings() && on(level -> {
			radio(level).alarm().raise(level, base.radio());
			return !radio(level).alarm().isOn();
		}));
		check("those who came for it are gone", soon(500, p -> left() == 0));
		later(1300);
		check("it works again", soon(80, p -> radio(p.level()).alarm().canRing()));
		at(0, 0, 60);
	}

	private Set<UUID> crew() {
		return new HashSet<>(ask(p -> Contracts.of(p) == null ? List.<UUID>of() : Contracts.of(p).roster().people().stream().map(one -> one.id()).toList()));
	}

	/** Of those who come for contracts: those who live there do not. */
	private int left() {
		return ask(p -> (int) p.level().getEntitiesOfClass(Mob.class, new AABB(base.radio()).inflate(90), one -> one instanceof Captive || one instanceof Trooper t && t.isAlive() && t.side() == Side.SHIELD && !(t instanceof Prisoner)).size());
	}

	private boolean isInCell(ServerLevel level, Entity one) {
		return radio(level).rooms().cells().stream().anyMatch(cell -> cell.closerThan(one.blockPosition(), 2));
	}

	private void extraction() {
		begin(AGENT, AT[1]);
		check("on the way to the second", isOn(AGENT) && task().equals("extraction.go"));
		int seen = unveil(base.at(0, 0, 36), 700, p -> captive(p) != null && foes(p).size() >= 2);
		check("the captive and more guards, unseen (" + seen + ")", seen == 0);
		if (seen < 0) return;
		Prisoner man = on(this::prisoner);
		check("in a cell, not that of the other", ask(p -> isInCell(p.level(), captive(p)) && captive(p).isBound() && captive(p).distanceTo(man) > 3));
		check("two faces, two names", ask(p -> Trooper.face(captive(p).getUUID()) != Trooper.face(man.getUUID()) && !captive(p).getDisplayName().getString().equals(man.getDisplayName().getString())));
		isThere(base.at(0, 0, 22));
		knockOut();
		Vec3 cell = ask(p -> captive(p).position()), out = Vec3.atLowerCornerOf(rooms().east());
		portrait("base_captive", cell, Math.toDegrees(Math.atan2(-out.x, out.z)), 1.8, 25, 1.3, 75);
		portrait("base_cells", cell.lerp(man.position(), 0.5), Math.toDegrees(Math.atan2(-out.x, out.z)), 4.6, 0, 1.9, 90);
		calm();
		enter(cell);
		face(cell.add(0, 0.7, 0));
		hold(75);
		check("untied, and it rings (" + task() + ")", ask(p -> !captive(p).isBound()) && task().equals("extraction.bring") && rings());
		check("the other stays where he is", on(level -> !man.isFree()));
		command("effect give @e[type=mcu:captive_agent] minecraft:resistance infinite 4 true");
		at(4.5, -10, -2);
		check("they come out of the cell", soon(300, p -> captive(p).position().distanceTo(cell) > 3 && captive(p).distanceTo(p) < 7));
		seen = unveil(null, 400, p -> foes(p).size() >= 2);
		check("others are after them, from other rooms (" + seen + ")", seen == 0);
		knockOut();

		// Up two flights of stairs: they are not led by the hand.
		at(0, 0, 20);
		int[] jumps = {0};
		Vec3[] last = {ask(p -> captive(p).position())};
		boolean up = soon(1600, p -> {
			Vec3 now = captive(p).position();
			if (now.distanceTo(last[0]) > 3) jumps[0]++;
			last[0] = now;
			return captive(p).distanceTo(p) < 8;
		});
		check("up and out by themselves, on foot (" + jumps[0] + " jumps)", up && jumps[0] == 0);

		// To the end of the way.
		BlockPos site = ask(p -> Contracts.of(p).place()), end = view().current().orElseThrow().goal();
		boolean behind = true;
		for (double part = 0.4; part < 0.96 && behind; part += 0.18) {
			knockOut();
			go(site.getX() + (end.getX() - site.getX()) * part, y, site.getZ() + (end.getZ() - site.getZ()) * part);
			behind = follows(900);
		}
		check("they keep up all the way", behind && soon(400, p -> mates(p).size() >= 2));
		int trust = ask(p -> Sides.of(p).trust());
		BlockPos there = settled();
		go(there.getX() + 0.5, y, there.getZ() + 0.5);
		check("brought back: over, and paid", soon(600, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		check("nothing is left once they are safe", soon(500, p -> captive(p) == null && troops(p).stream().noneMatch(one -> one.side() == Side.SHIELD && !(one instanceof Prisoner))));
	}

	/** Both again in the third: where everything is, and one that is saved in the middle. */
	private void forgotten() {
		begin(RADIO, AT[2]);
		check("the third: more of them, unseen", isOn(RADIO) && unveil(base.at(0, 0, 36), 700, p -> foes(p).size() >= 2) == 0);
		check("its radio, and a way to it", until(200, () -> view().current().filter(one -> one.goal().equals(base.radio())).isPresent()) && on(level -> agents(level).stream().anyMatch(one -> one.getY() > base.radio().getY() + 5 && walks(one, base.at(3, -10, -12.6)))));
		i("contract stop");
		check("stopped: only those who live there are left", soon(600, p -> agents(p.level()).size() <= 5));
		begin(AGENT, AT[2]);
		check("the captive too", unveil(base.at(0, 0, 36), 700, p -> captive(p) != null && foes(p).size() >= 2) == 0);
		check("in a cell of their own", ask(p -> captive(p) != null && isInCell(p.level(), captive(p)) && captive(p).distanceTo(prisoner(p.level())) > 3));
		isThere(base.at(0, 0, 22));
		knockOut();
		Vec3 cell = ask(p -> captive(p).position()), out = Vec3.atLowerCornerOf(rooms().east());
		enter(cell);
		face(cell.add(0, 0.7, 0));
		hold(75);
		check("untied, and on foot to the gate", ask(p -> !captive(p).isBound() && walks(captive(p), base.at(0, 0, 22))));
	}

	/** In a world like those of the players, where nobody has built it for the occasion. @return how much of it failed */
	int land() {
		sp.getServer().runOnServer(BunkerScenes::send);
		open();
		String no = start(RADIO);
		check("a contract in a base the world has (" + no + ")", no.equals("null"));
		if (!no.equals("null")) return failures;
		BlockPos said = ask(p -> Contracts.of(p).place());
		command("gamemode spectator " + ME);
		tell(p -> p.connection.teleport(said.getX() + 0.5, 140, said.getZ() + 0.5, 0, 0));
		check("it is there, " + said, soon(1200, p -> Bunker.near(p.level(), said) != null));
		base = on(level -> Bunker.near(level, said));
		if (base == null) return failures;
		check("where it was said to be", flat(base.block(0, 0, 0), said) < 3);
		Vec3 gate = base.at(0, 0, 36);
		int ground = on(level -> level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(gate.x), (int) Math.floor(gate.z)));
		command("gamemode survival " + ME);
		int seen = unveil(new Vec3(gate.x, ground, gate.z), 900, p -> foes(p).size() >= 2);
		check("more of them, inside and unseen (" + seen + ")", seen == 0 && soon(40, p -> flat(Contracts.of(p).place(), base.block(0, 0, 0)) < 3 && Contracts.view(p).current().orElseThrow().goal().equals(base.radio())));
		i("side hydra");
		check("over for whoever goes to them, and Strucker is at home (" + isFree() + ")", soon(600, p -> strucker(p.level()) != null && strucker(p.level()).position().distanceTo(Vec3.atBottomCenterOf(radio(p.level()).rooms().host())) < 1.5));
		portrait("base_strucker_land", on(level -> strucker(level).position()), rooms().facing(), 3.6, 18, 1.7, 70);
		return failures;
	}

	private void bunkersAgain() {
		safe();
		ctx.waitTicks(40);
		base = bunker(AT[2]);
		check("read again: free, and only one (" + task() + ")", isOn(AGENT) && task().equals("extraction.bring") && soon(100, p -> p.level().getEntitiesOfClass(Captive.class, EVERYWHERE).size() == 1));
		knockOut();
		at(4.5, -10, 0);
		check("they still follow", follows(400));
		i("contract stop");
		at(0, 30, 60);
		check("nobody stays there", soon(500, p -> captive(p) == null && mates(p).isEmpty()));
	}

	// ------------------------------------------------------------------------------------------------ one from before

	private void old() {
		sp.getServer().runOnServer(BunkerScenes::send);
		open();
		i("side hydra");
		command("gamemode creative @a");
		put(BASE + 0.5, high + 30, 40.5);
		command("forceload add " + (BASE - 40) + " -40 " + (BASE + 40) + " 40");
		settle();
		ground(BASE, 0, 34);
		BlockPos origin = new BlockPos(BASE, high, 0), radio = origin.offset(Post.HYDRA_BASE.at);
		here(level -> OldBase.build(level, RandomSource.create(3), origin));
		go(BASE + 0.5, high, 12.5);
		Function<ServerLevel, Baron> strucker = level -> level.getEntitiesOfClass(Baron.class, new AABB(origin).inflate(40), Entity::isAlive).stream().findFirst().orElse(null);
		check("an old base knows nothing of rooms, and rings for nobody", on(level -> level.getBlockEntity(radio) instanceof TransmitterBlockEntity one && one.layout() == null && one.rooms() == null && one.origin().equals(origin)));
		check("Strucker comes there all the same", soon(400, p -> strucker.apply(p.level()) != null) && on(level -> strucker.apply(level).position().distanceTo(new Vec3(BASE - 2.5, high - 10, 6.5)) < 1.5));
		aside(true);
		portrait("base_strucker_old", on(level -> strucker.apply(level).position()), 180, 3.6, 18, 1.7, 70);
		aside(false);

		i("side shield");
		begin(AGENT, BASE);
		int seen = unveil(new Vec3(BASE + 0.5, high, 30.5), 700, p -> captive(p) != null && foes(p).size() >= 2);
		check("a captive behind the bars (" + seen + ")", seen == 0 && ask(p -> captive(p).blockPosition().closerThan(origin.offset(-5, -10, 1), 1.5)));
		isThere(new Vec3(BASE + 0.5, high, 10.5));
		knockOut();
		beside(0, -1.8);
		hold(75);
		check("untied", ask(p -> !captive(p).isBound()));
		command("effect give @e[type=mcu:captive_agent] minecraft:resistance infinite 4 true");
		go(BASE + 0.5, high - 10, 4.5);
		check("they come out of it", follows(300));
		go(BASE + 0.5, high, 14.5);
		check("and up, though there is only a ladder", follows(900));
		i("contract stop");
		check("nobody stays", soon(600, p -> captive(p) == null));

		begin(RADIO, BASE);
		check("the radio as well", unveil(new Vec3(BASE + 0.5, high, 30.5), 700, p -> foes(p).size() >= 2) >= 0 && isThere(new Vec3(BASE + 0.5, high, 10.5)));
		knockOut();
		int trust = ask(p -> Sides.of(p).trust());
		for (int i = 0; i < 120 && ask(p -> Contracts.of(p) != null); i++) {
			if (ask(p -> p.position().distanceTo(Vec3.atBottomCenterOf(radio)) > 2.5)) go(radio.getX() + 0.5, radio.getY(), radio.getZ() - 0.7);
			tell(p -> touch(p, radio));
			ctx.waitTicks(4);
		}
		check("turned off: over, and paid", ask(p -> Contracts.of(p) == null && Sides.of(p).trust() == trust + 1));
	}
}
