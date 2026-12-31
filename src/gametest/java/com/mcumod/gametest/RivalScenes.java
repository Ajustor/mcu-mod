package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.contract.ContractPayload.Choice;
import com.mcumod.phases.contract.ContractView;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.contract.entity.Crate;
import com.mcumod.phases.contract.entity.FieldBeacon;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.Trooper;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** One contract for both sides: who is called to stop it, then the crate and the transmitter won by either, what it is worth to each; and what beating a player of the other side is. */
final class RivalScenes extends ErrandScenes {

	/** What a point is worth to whoever has no power, in the experience of the game. */
	private static final int HUMAN = 4;

	RivalScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void rival() {
		open();
		command("gamerule pvp true");
		sp.getServer().runOnServer(Doll::join);
		doll("side hydra");
		called();
		dollTakesIt();
		sentFar();
		withoutThem();
		duels();
		beacon();
		saved();
	}

	// ------------------------------------------------------------------------------------------------ tools

	private <T> T doll(Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(doll(s)));
	}

	private void dolls(Consumer<ServerPlayer> what) {
		sp.getServer().runOnServer(s -> what.accept(doll(s)));
		ctx.waitTicks(2);
	}

	private boolean dollSoon(int ticks, Predicate<ServerPlayer> what) {
		return soon(ticks, p -> what.test(doll(p.level().getServer())));
	}

	private void put(double x, double z) {
		command("tp " + Doll.NAME + " " + x + " " + y + " " + z);
		dolls(d -> d.level().getChunkSource().move(d)); // its own game would say so: without that, the land around it is not there
		ctx.waitTicks(1);
	}

	private void put(Vec3 at) {
		put(at.x, at.z);
	}

	/** Close to that place and with one's back to it, looking north as whenever one has just taken the crate: whoever comes there is not at the edge of what is seen. */
	private Vec3 behind(BlockPos at) {
		return new Vec3(at.getX() + 0.5, y, at.getZ() - 39.5);
	}

	/** Once the click has reached the world, which is slow at times. */
	private boolean takes() {
		return soon(40, p -> Crate.onBack(p) != null) && isWorn();
	}

	private boolean putsDown() {
		return soon(40, p -> Crate.onBack(p) == null) && !isWorn();
	}

	/** They are told once a second at most. */
	private boolean isCalled() {
		ctx.waitTicks(21);
		return doll(d -> Contracts.view(d).invitation().filter(ContractView.Invitation::rival).isPresent());
	}

	/** What the doll has to do. */
	private String dollTask() {
		ctx.waitTicks(21);
		return doll(d -> Contracts.view(d).current().map(ContractView.Current::task).orElse("none")).replace("contract.mcu.task.", "");
	}

	/** Those of it who are there against the ones it was given to are after that one. */
	private static boolean hunts(ServerPlayer p) {
		return foes(p).stream().anyMatch(t -> t.getTarget() == p);
	}

	/** Those who hold it or come for it. Not those who wait for the rivals: they are of the same side, and it may be close enough for them to be there already. */
	static List<Trooper> foes(ServerPlayer p) {
		return ErrandScenes.foes(p).stream().filter(t -> !t.wasExperienceConsumed()).toList();
	}

	@Override
	void strike(int count) {
		tell(p -> foes(p).stream().limit(count).forEach(t -> t.hurtServer(p.level().getServer().overworld(), p.damageSources().playerAttack(p), 1000)));
		ctx.waitTicks(2);
	}

	/** Who stands where that one is to bring it. */
	private static List<Trooper> waiting(ServerPlayer p) {
		BlockPos goal = Contracts.view(p).current().map(ContractView.Current::goal).orElse(BlockPos.ZERO);
		return troops(p).stream().filter(t -> t.hasHome() && flat(t.getHomePosition(), goal) < 1).toList();
	}

	/** Whoever it was given to knows that somebody came to stop them. */
	private boolean warned(int ticks) {
		for (int i = 0; i < ticks; i++) {
			if (ctx.computeOnClient(mc -> com.mcumod.client.hud.AlertBanner.shown() != null && com.mcumod.client.hud.AlertBanner.shown().text().getString().contains("more to win"))) return true;
			ctx.waitTick();
		}
		return false;
	}

	/** What one has, to compare with later. */
	private record Purse(int points, int trust) {
		static Purse of(ServerPlayer p) {
			return new Purse(p.totalExperience, Sides.of(p).trust());
		}

		String gained(ServerPlayer p) {
			return p.totalExperience - points + " " + (Sides.of(p).trust() - trust);
		}
	}

	private void empty() {
		command("kill @e[type=minecraft:item]");
		command("kill @e[type=minecraft:experience_orb]");
		tell(p -> p.getInventory().clearContent());
		dolls(d -> d.getInventory().clearContent());
	}

	/** Whether that one has what the contract promises, half as much again and rounded up when it was disputed, and nothing else. */
	private static boolean isPaid(ServerPlayer p, String contract, boolean disputed) {
		return Contracts.get(p.registryAccess(), contract).rewards().stream().allMatch(r -> p.getInventory().countItem(BuiltInRegistries.ITEM.getValue(Identifier.parse(r.item()))) == (disputed ? (r.count() * 3 + 1) / 2 : r.count()));
	}

	/** Struck down by the other one's own hand, and back on their feet. */
	private void slay() {
		dolls(ServerPlayer::removeAllEffects);
		tell(p -> {
			ServerPlayer d = doll(p.level().getServer());
			d.damageCooldownTime = 0;
			d.hurtServer(d.level(), p.damageSources().playerAttack(p), 1000);
		});
		ctx.waitTicks(3);
	}

	private void raise() {
		sp.getServer().runOnServer(s -> {
			if (!doll(s).isAlive()) doll(s).connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
		});
		ctx.waitTicks(65); // the game protects whoever has just come back, for three seconds
		safe();
	}

	// ------------------------------------------------------------------------------------------------ who is called

	private void called() {
		put(FAR + 6.5, 0.5);
		begin(SAMPLES);
		check("not whoever never met anybody who gives work", !isCalled());
		i("contract stop");
		dolls(d -> Contracts.met(d, "zemo"));
		begin(SAMPLES);
		check("somebody of the other side is called to stop it", isCalled() && doll(d -> !Contracts.view(d).invitation().orElseThrow().joins() && Contracts.view(d).invitation().orElseThrow().contract().equals(SAMPLES)));
		check("they may say no", answer(SAMPLES, false).equals("null") && !isCalled() && doll(d -> Contracts.of(d) == null) && isOn(SAMPLES));
		i("contract stop");

		begin("mcu:shield_scouts");
		check("not for every kind", !isCalled());
		i("contract stop");
		put(FAR + 290.5, 0.5);
		begin(SAMPLES);
		check("from further than one's own", isCalled());
		i("contract stop");
		put(FAR + 310.5, 0.5);
		begin(SAMPLES);
		check("but not from anywhere", !isCalled());
		i("contract stop");
		put(FAR + 6.5, 0.5);
		doll("side free");
		begin(SAMPLES);
		check("whoever is on nobody's side is asked along, not against", !isCalled() && doll(d -> Contracts.view(d).invitation().isPresent()));
		i("contract stop");
		doll("side hydra");

		command("gamerule pvp false");
		begin(SAMPLES);
		check("nobody where players may not fight", !isCalled());
		i("contract stop");
		command("gamerule pvp true");
		command("team add both");
		command("team join both @a");
		begin(SAMPLES);
		check("nor in the same team", !isCalled());
		i("contract stop");
		command("team remove both");

		begin(SAMPLES);
		later(600);
		check("half a minute later it is too late", answer(SAMPLES, true).endsWith("too_late") && doll(d -> Contracts.of(d) == null));
		i("contract stop");
		nothingLeft("of those");
	}

	// ------------------------------------------------------------------------------------------------ the crate, for the other side

	private boolean dollTakes() {
		Vec3 at = ask(p -> one(p, Crate.class).position());
		put(at);
		return doll(d -> Contracts.use(d, one(d, Crate.class)) && Crate.onBack(d) != null);
	}

	private void dollTakesIt() {
		begin(SAMPLES);
		check("they say yes", answer(SAMPLES, true).equals("null") && doll(d -> Contracts.of(d) != null && Contracts.view(d).current().orElseThrow().rival()));
		check("which does not make them one of those who are on it", view().current().filter(now -> !now.rival() && now.members().size() == 1).isPresent() && ask(p -> Contracts.of(p).players() == 1)
				&& doll(d -> Sides.side(d) == Side.HYDRA && Contracts.view(d).current().orElseThrow().members().equals(List.of(Doll.NAME))));
		check("they are busy", doll(d -> String.valueOf(Contracts.start(d, ARMS, 220, 220)).endsWith("busy")));
		check("and have something else to do (" + dollTask() + ")", dollTask().equals("retrieve.rival.go"));
		check("as many as against one", unveil(place(76, 0), 500, p -> one(p, Crate.class) != null && foes(p).size() >= 3) == 0 && ask(p -> foes(p).size() == 3));

		check("the others are told nothing while they are only on their way", !warned(60));

		// There first.
		put(place(3, 0));
		check("there before the others (" + dollTask() + ")", dollSoon(200, d -> Contracts.of(d).isDisputed() && !Contracts.of(d).isThere()) && dollTask().equals("retrieve.rival.there"));
		check("the others are told that there is somebody else", warned(500));
		check("their own soldiers leave them alone", !dollSoon(100, RivalScenes::hunts));
		check("they may take it", dollTakes() && ask(p -> one(p, Crate.class).isCarried()));
		check("without anybody minding", !dollSoon(60, RivalScenes::hunts));
		check("and are to bring it somewhere (" + dollTask() + ")", dollTask().equals("retrieve.rival.bring"));
		check("the others arrive: it is gone (" + task() + ")", isThere(place(14, 0)) && task().equals("retrieve.taken") && ask(p -> flat(Contracts.view(p).current().orElseThrow().goal(), one(p, Crate.class).blockPosition()) < 3));
		check("and they are shot at", soon(200, RivalScenes::hunts));
		check("nobody more comes for a rival", never(300, p -> foes(p).size() > 3 || hunts(doll(p.level().getServer()))));
		shot("v1_they_have_it");

		// Struck down with it.
		Purse mine = ask(Purse::of), theirs = doll(Purse::of);
		slay();
		check("killed, they drop it (" + task() + ", " + dollTask() + ")", ask(p -> !one(p, Crate.class).isCarried()) && task().equals("retrieve.again") && dollTask().equals("retrieve.rival.again"));
		check("beating them is worth something (" + ask(mine::gained) + ")", ask(mine::gained).equals(60 * HUMAN + " 1"));
		check("and is said (" + told() + ")", told().equals("You have beaten " + Doll.NAME + ": experience and trust earned"));
		raise();
		check("the beaten one loses nothing (" + doll(theirs::gained) + ")", doll(theirs::gained).equals("0 0") && doll(d -> Contracts.of(d) != null));

		strike(9);
		take();
		check("the others take it back (" + task() + ", " + dollTask() + ")", takes() && task().equals("retrieve.bring") && dollTask().equals("retrieve.rival.taken"));
		BlockPos ours = view().current().orElseThrow().goal();
		int more = unveil(null, 500, p -> foes(p).size() >= 2);
		check("somebody comes after them (" + more + ")", more == 0 && soon(400, RivalScenes::hunts));
		crouchClick();
		check("put down (" + task() + ")", putsDown() && task().equals("retrieve.again"));
		check("the rival has it again", dollTakes());
		check("those who came for it do not mind", !dollSoon(100, RivalScenes::hunts));
		check("to be brought (" + dollTask() + ")", dollTask().equals("retrieve.rival.bring"));
		BlockPos other = doll(d -> Contracts.view(d).current().orElseThrow().goal()), site = ask(p -> Contracts.of(p).place());
		check("elsewhere, far from where the others would (" + flat(ours, other) + ", " + flat(site, other) + ")", flat(ours, other) >= 100 && flat(site, other) >= 119);
		check("two of theirs wait there", unveil(behind(other), 500, p -> waiting(doll(p.level().getServer())).size() == 2) == 0);
		check("who are of HYDRA", doll(d -> waiting(d).stream().allMatch(t -> t.side() == Side.HYDRA)));

		put(site.getX() + 0.5, site.getZ() + 0.5);
		ctx.waitTicks(30);
		empty();
		hush();
		Purse me = ask(Purse::of), they = doll(Purse::of);
		BlockPos end = doll(d -> Contracts.view(d).current().orElseThrow().goal());
		put(end.getX() + 3.5, end.getZ() + 0.5);
		check("brought: over for both", dollSoon(200, d -> Contracts.of(d) == null) && isFree());
		check("won: half as much again (" + doll(they::gained) + ")", doll(they::gained).equals(180 * HUMAN + " 2") && doll(d -> isPaid(d, SAMPLES, true)));
		check("lost: a quarter, nothing else (" + ask(me::gained) + ")", ask(me::gained).equals(30 * HUMAN + " 0") && ask(p -> p.getInventory().isEmpty()));
		check("off their back", doll(d -> Crate.onBack(d) == null));
		check("told", alerted("Contract lost"));
		shot("v2_the_other_side_was_faster");
		nothingLeft("once they won");
	}

	/** The world is quicker than the contract: whoever has the crate is far away, and what was around them unloaded, before it knows. @param fallen whether they have to let go of it as well */
	private boolean landGoes(boolean fallen) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer d = doll(s);
			var level = d.level();
			UUID crate = one(d, Crate.class).getUUID();
			d.teleportTo(FAR + (fallen ? -2400.5 : -1200.5), y, 700.5);
			level.getChunkSource().move(d);
			for (int i = 0; i < 400 && level.getEntity(crate) != null; i++) {
				level.getChunkSource().tick(() -> true, false);
				while (level.getChunkSource().pollTask()) ;
			}
			if (fallen) d.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
			return level.getEntity(crate) == null;
		});
	}

	/** Who may hold that land: where the crate is, and where everybody is, for the server and for the land it keeps around them. */
	private String holds() {
		return sp.getServer().computeOnServer(s -> {
			var crate = one(doll(s), Crate.class);
			return (crate == null ? "no crate" : "crate at " + crate.position() + ", seen from " + doll(s).level().getChunkSource().chunkMap.getPlayers(crate.chunkPosition(), false).stream().map(ServerPlayer::getPlainTextName).toList()) + ", "
					+ s.getPlayerList().getPlayers().stream().map(p -> p.getPlainTextName() + " at " + p.position() + ", land around " + p.getLastSectionPos()).toList();
		});
	}

	/** Sent far away at once, again and again, with nobody else around: the land where the crate was goes away before it could follow. */
	private void sentFar() {
		put(FAR + 6.5, 0.5); // wherever they brought the last one, that may be too far to be called
		begin(SAMPLES);
		check("one more, against somebody", answer(SAMPLES, true).equals("null") && unveil(place(76, 0), 500, p -> one(p, Crate.class) != null) == 0);
		put(place(3, 0));
		check("taken from them", dollSoon(60, d -> Contracts.of(d).isDisputed()) && dollTakes());
		move(ME, FAR + 0.5, 3000.5);
		for (boolean fallen : new boolean[]{false, true}) {
			// Whoever has not said yet that they are where they were sent still holds the land they were on.
			soon(200, p -> p.getLastSectionPos().equals(net.minecraft.core.SectionPos.of(p)));
			String when = fallen ? "and if they cannot have it any more by then, " : "if its land goes away before it could follow, ";
			String held = holds();
			boolean gone = landGoes(fallen);
			if (!gone) McuMod.LOGGER.info("[check] note: its land is still there; before: {}; after: {}", held, holds());
			check(when + "it is not there for a while", gone);
			if (fallen) {
				check("it is where they were, and may be taken", dollSoon(40, d -> Contracts.view(d).current().orElseThrow().task().endsWith("rival.again")));
				dolls(d -> d.setGameMode(net.minecraft.world.level.GameType.SURVIVAL));
				BlockPos lies = doll(d -> Contracts.view(d).current().orElseThrow().goal());
				put(lies.getX() + 0.5, lies.getZ() + 0.5);
				later(20); // whoever has just let go of it waits a second
				check("by whoever comes", dollSoon(300, d -> one(d, Crate.class) != null && !one(d, Crate.class).isCarried()) && dollTakes());
			} else check("it comes to them all the same", dollSoon(300, d -> one(d, Crate.class) != null && one(d, Crate.class).distanceTo(d) < 3 && one(d, Crate.class).isCarried() && Crate.onBack(d) != null));
		}
		int lost = 0;
		for (int k = 1; k <= 6; k++) {
			put(FAR + 0.5 + 600 * k, k % 2 == 0 ? 900.5 : -900.5);
			if (!dollSoon(300, d -> one(d, Crate.class) != null && one(d, Crate.class).distanceTo(d) < 3 && Crate.onBack(d) != null)) lost++;
		}
		check("it goes where they go, however far (" + lost + " times lost)", lost == 0 && ask(p -> p.level().getEntitiesOfClass(Crate.class, EVERYWHERE).size() == 1));
		move(ME, FAR + 0.5, 0.5);
		i("contract stop");
		nothingLeft("of that one");
	}

	// ------------------------------------------------------------------------------------------------ those who do not come, or leave

	private boolean opposed(String contract) {
		put(FAR + 6.5, 0.5);
		begin(contract);
		return isCalled() && answer(contract, true).equals("null") && doll(d -> Contracts.of(d) != null);
	}

	private void withoutThem() {
		check("a rival who does not come", opposed(SAMPLES));
		empty();
		Purse me = ask(Purse::of), they = doll(Purse::of);
		i("contract finish");
		check("then it is worth what it says (" + ask(me::gained) + ")", ask(me::gained).equals(120 * HUMAN + " 1") && ask(p -> isPaid(p, SAMPLES, false)));
		check("and nothing to them (" + doll(they::gained) + ")", doll(they::gained).equals("0 0") && doll(d -> Contracts.of(d) == null && d.getInventory().isEmpty()));

		check("another", opposed(SAMPLES));
		check("they give up, the others do not", doll(d -> String.valueOf(Contracts.abandon(d))).equals("null") && doll(d -> Contracts.of(d) == null) && isOn(SAMPLES));
		i("contract stop");

		check("another", opposed(SAMPLES));
		Purse before = doll(Purse::of);
		send(Choice.ABANDON, SAMPLES);
		check("given up before anybody came: over, for nothing", isFree() && doll(d -> Contracts.of(d) == null) && doll(before::gained).equals("0 0"));

		check("another", opposed(SAMPLES) && unveil(place(76, 0), 2000, p -> one(p, Crate.class) != null) == 0);
		put(place(3, 0));
		check("a rival is there", dollSoon(60, d -> Contracts.of(d).isDisputed()));
		send(Choice.ABANDON, SAMPLES);
		check("given up before a rival: they have won (" + doll(before::gained) + ")", isFree() && doll(d -> Contracts.of(d) == null) && doll(before::gained).equals(180 * HUMAN + " 2"));

		check("one more", opposed(SAMPLES));
		doll("side free");
		check("whoever changes sides is no rival any more", dollSoon(10, d -> Contracts.of(d) == null) && isOn(SAMPLES));
		i("contract stop");
		doll("side hydra");
		nothingLeft("of any");
	}

	// ------------------------------------------------------------------------------------------------ one against the other

	private void duels() {
		move(ME, FAR + 0.5, 0.5);
		dolls(d -> d.setExperienceLevels(0)); // or it leaves some behind
		put(FAR + 3.5, 0.5);
		Purse before = ask(Purse::of);
		slay();
		check("twice the same day is worth nothing (" + ask(before::gained) + ")", doll(d -> !d.isAlive()) && ask(before::gained).equals("0 0"));
		raise();
		later(24000);
		put(FAR + 3.5, 0.5);
		dolls(ServerPlayer::removeAllEffects);
		command("kill " + Doll.NAME);
		ctx.waitTicks(3); // on purpose: the time it would take to be counted
		check("nor when something else kills them", ask(before::gained).equals("0 0"));
		raise();
		put(FAR + 3.5, 0.5);
		command("gamemode creative " + ME);
		slay();
		check("nor in creative (" + ask(before::gained) + ")", doll(d -> !d.isAlive()) && ask(before::gained).equals("0 0"));
		raise();
		command("gamemode survival " + ME);
		put(FAR + 3.5, 0.5);
		doll("side free");
		slay();
		check("nor those on nobody's side", doll(d -> !d.isAlive()) && ask(before::gained).equals("0 0"));
		raise();
		doll("side hydra");
		put(FAR + 3.5, 0.5);
		slay();
		check("the next day it is, again (" + ask(before::gained) + ")", ask(before::gained).equals(60 * HUMAN + " 1"));
		raise();
		tell(p -> p.setExperienceLevels(0));
		command("kill " + ME);
		check("back", soon(60, ServerPlayer::isAlive));
		ctx.setScreen(() -> null);
		safe();
		move(ME, FAR + 0.5, 0.5);
		put(FAR + 3.5, 0.5);
		Purse after = ask(Purse::of);
		slay();
		check("death does not make them forget (" + ask(after::gained) + ")", ask(after::gained).equals("0 0"));
		raise();
	}

	// ------------------------------------------------------------------------------------------------ the transmitter, against the doll

	/** The doll takes one, and whoever plays is called. */
	private boolean against(String contract) {
		sweep();
		safe();
		hush();
		move(ME, FAR + 0.5, 0.5);
		put(FAR + 20.5, 0.5);
		doll("contract start " + contract + " 220");
		return view().invitation().filter(ContractView.Invitation::rival).isPresent();
	}

	private boolean seesBar() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = mc.gui.hud.getBossOverlay().getClass().getDeclaredField("events");
				field.setAccessible(true);
				return !((java.util.Map<?, ?>) field.get(mc.gui.hud.getBossOverlay())).isEmpty();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private static float life(ServerPlayer p) {
		return one(p, FieldBeacon.class).getHealth();
	}

	private void beacon() {
		tell(p -> Contracts.met(p, "nick_fury"));
		check("called in turn (" + told() + ")", against(FOOTHOLD) && told().contains("stop them"));
		ctx.waitTicks(20);
		shot("v3_called");
		send(Choice.JOIN, FOOTHOLD);
		check("on it, against them (" + task() + ")", isOn(FOOTHOLD) && view().current().orElseThrow().rival() && task().equals("defence.rival.go") && ask(p -> Sides.side(p) == Side.SHIELD));
		check("a transmitter", unveil(place(76, 0), 500, p -> one(p, FieldBeacon.class) != null) == 0);
		go(place(2, 2));
		check("there (" + task() + ")", soon(60, p -> Contracts.of(p).isDisputed()) && task().equals("defence.rival.there"));
		ctx.waitTicks(15);
		check("its bar is seen", until(100, () -> seesBar()));
		check("nobody attacks before those who hold it are there", never(260, p -> !foes(p).isEmpty()));
		check("a rival may break it", ask(p -> one(p, FieldBeacon.class).hurtServer(p.level(), p.damageSources().playerAttack(p), 60) && life(p) == 240));
		put(place(14, 0));
		check("they arrive", dollSoon(60, d -> Contracts.of(d).isThere()));
		check("who cannot", doll(d -> !one(d, FieldBeacon.class).hurtServer(d.level(), d.damageSources().playerAttack(d), 60) && life(d) == 240));
		check("a rival does not repair it", never(60, p -> life(p) > 240));
		put(place(2, -1));
		check("they do", soon(60, p -> life(p) > 240));
		put(place(14, 0));
		check("a wave comes, of two (" + view().current() + ")", waveIs(1, "there", 400) && unveil(null, 300, p -> foes(p).size() >= 2) == 0 && ask(p -> foes(p).size() == 2 && foes(p).stream().allMatch(t -> t instanceof ShieldAgent)));
		check("who are not after the rival", never(100, RivalScenes::hunts));
		// The last blow is to be the player's: the two agents are after it as well.
		tell(p -> foes(p).forEach(t -> t.setNoAi(true)));
		check("their last shots are over", soon(200, p -> p.level().getEntitiesOfClass(EnergyBolt.class, p.getBoundingBox().inflate(64)).isEmpty()));
		empty();
		hush();
		Purse me = ask(Purse::of), they = doll(Purse::of);
		tell(p -> one(p, FieldBeacon.class).setHealth(1));
		for (int k = 0; k < 20 && ask(p -> Contracts.of(p) != null); k++) {
			go(ask(p -> one(p, FieldBeacon.class) == null ? p.position() : one(p, FieldBeacon.class).position().add(0, 0, 2)));
			face(ask(p -> one(p, FieldBeacon.class) == null ? p.getEyePosition().add(0, 0, -1) : one(p, FieldBeacon.class).getEyePosition()));
			hit();
			ctx.waitTicks(10);
		}
		check("broken: over for both", isFree() && doll(d -> Contracts.of(d) == null));
		tell(p -> troops(p).forEach(t -> t.setNoAi(false)));
		check("won (" + ask(me::gained) + ")", ask(me::gained).equals(360 * HUMAN + " 2") && ask(p -> isPaid(p, FOOTHOLD, true)));
		check("lost (" + doll(they::gained) + ")", doll(they::gained).equals(60 * HUMAN + " 0") && doll(d -> d.getInventory().isEmpty()));
		check("told", alerted("You stopped them"));
		shot("v4_stopped");
		nothingLeft("once it was broken");
		check("the bar neither", !seesBar());
	}

	// ------------------------------------------------------------------------------------------------ saved in the middle

	private void journal(String name) {
		tap(Keys.JOURNAL, 6);
		shot(name);
		tap(Keys.JOURNAL, 4);
	}

	private void saved() {
		check("called for a crate", against(ARMS));
		journal("v5_journal_called");
		send(Choice.JOIN, ARMS);
		check("against them (" + task() + ")", isOn(ARMS) && task().equals("retrieve.rival.go"));
		check("its guards, of one's own", unveil(place(76, 0), 500, p -> one(p, Crate.class) != null && foes(p).size() >= 2) == 0 && ask(p -> foes(p).stream().allMatch(t -> t instanceof ShieldAgent)));
		go(place(14, 0));
		check("there (" + task() + ")", soon(60, p -> Contracts.of(p).isDisputed()) && task().equals("retrieve.rival.there"));
		check("nobody shoots", never(100, RivalScenes::hunts));
		double before = ask(ErrandScenes::pace);
		take();
		check("taken with a click (" + task() + ")", takes() && task().equals("retrieve.rival.bring") && Math.abs(ask(ErrandScenes::pace) / before - 0.85) < 0.001);
		ctx.waitTicks(20);
		shot("v6_bring_it");
		journal("v7_journal_rival");
		crouchClick();
		check("put down (" + task() + ")", putsDown() && task().equals("retrieve.rival.again"));
		ctx.waitTicks(60); // not to be had again at once by whoever put it down
		take();
		check("saved with it on the back", takes());
	}

	/** Without the doll, who is on it all the same. */
	void rivalAgain() {
		ctx.waitTicks(40);
		safe();
		check("read again: still against them (" + task() + ")", isOn(ARMS) && view().current().orElseThrow().rival() && view().current().orElseThrow().there() && putsDown() && task().equals("retrieve.rival.again"));
		check("those who are away are still on it", ask(p -> Contracts.of(p).players() == 1));
		take();
		check("taken again", takes());
		ctx.waitTicks(25);
		BlockPos end = view().current().orElseThrow().goal();
		check("somebody waits for it", unveil(behind(end), 500, p -> waiting(p).size() == 2) == 0 && ask(p -> waiting(p).stream().allMatch(t -> t instanceof ShieldAgent)));
		BlockPos last = settled();
		command("kill @e[type=minecraft:item]");
		tell(p -> p.getInventory().clearContent());
		Purse me = ask(Purse::of);
		go(last.getX() + 3.5, y, last.getZ() + 0.5);
		boolean over = soon(200, p -> Contracts.of(p) == null);
		McuMod.LOGGER.info("[note] at the end: {}", (Object) ask(me::gained));
		check("and to its end (" + ask(me::gained) + ")", over && ask(me::gained).equals(180 * HUMAN + " 2") && ask(p -> isPaid(p, ARMS, true)));
		nothingLeft("after all that");
	}
}
