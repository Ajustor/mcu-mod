package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.hud.AlertBanner;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.contract.Contract;
import com.mcumod.phases.contract.ContractPayload;
import com.mcumod.phases.contract.ContractPayload.Choice;
import com.mcumod.phases.contract.ContractView;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.contract.Job;
import com.mcumod.phases.contract.Sites;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.LokiPathRules;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.ability.MysticTactics;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.skull.SkullPath;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Contracts, one part for each kind: taken from what is offered, alone or with somebody ({@link Doll}), fought, and left in every way there is. */
class ContractScenes extends HydraFights {

	private static final String COURIER = "mcu:shield_courier", SCOUTS = "mcu:shield_scouts", PATROL = "mcu:hydra_patrol";
	static final String ME = "@a[name=!" + Doll.NAME + ",limit=1]";
	/** Far from where the world begins: nothing takes place around there. */
	static final int FAR = 1000;
	static final AABB EVERYWHERE = new AABB(-30000, -100, -30000, 30000, 400, 30000);

	ContractScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		String part = Played.part("");
		if (part.equals("land")) land(ctx);
		else if (part.equals("world")) WorldScenes.play(ctx);
		else if (!part.isEmpty() && !part.equals("target")) ErrandScenes.play(ctx, part);
		else twice(ctx, ContractScenes::new, ContractScenes::target, ContractScenes::targetAgain);
	}

	private void target() {
		command("gamerule immediate_respawn true");
		offers();
		alone();
		places();
		abandoned();
		dead();
		turned();
		withPowers();
		reflected();
		refused();
		together();
		late();
		interrupted();
	}

	// ------------------------------------------------------------------------------------------------ tools

	/** Whoever died is the last of the list from then on: by name. */
	static ServerPlayer me(MinecraftServer s) {
		return s.getPlayerList().getPlayers().stream().filter(p -> !p.getGameProfile().name().equals(Doll.NAME)).findFirst().orElseThrow();
	}

	static ServerPlayer doll(MinecraftServer s) {
		return s.getPlayerList().getPlayerByName(Doll.NAME);
	}

	<T> T ask(Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(me(s)));
	}

	void tell(Consumer<ServerPlayer> what) {
		sp.getServer().runOnServer(s -> what.accept(me(s)));
	}

	boolean soon(int ticks, Predicate<ServerPlayer> what) {
		for (int i = 0; i < ticks; i++) {
			if (ask(what::test)) return true;
			ctx.waitTick();
		}
		return ask(what::test);
	}

	boolean never(int ticks, Predicate<ServerPlayer> what) {
		return !soon(ticks, what);
	}

	void i(String command) {
		command("execute as " + ME + " at @s run mcu " + command);
		ctx.waitTicks(2);
	}

	void doll(String command) {
		command("execute as " + Doll.NAME + " at @s run mcu " + command);
		ctx.waitTicks(2);
	}

	void move(String who, double x, double z) {
		command("tp " + who + " " + x + " " + y + " " + z);
		ctx.waitTicks(3);
	}

	void send(Choice choice, String contract) {
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new ContractPayload(choice, contract)));
		ctx.waitTicks(4);
	}

	/** What the client knows, once it was told what the server last said. */
	ContractView view() {
		ContractView known = ctx.computeOnClient(mc -> Contracts.view(mc.player));
		for (int i = 0; i < 40 && !known.equals(ask(Contracts::view)); i++) {
			ctx.waitTick();
			known = ctx.computeOnClient(mc -> Contracts.view(mc.player));
		}
		return known;
	}

	/** Until what an operator changed is seen: once a second, by the clock of the server. */
	void looked() {
		int from = sp.getServer().computeOnServer(MinecraftServer::getTickCount);
		soon(400, p -> p.level().getServer().getTickCount() > from + 21);
	}

	boolean isOn(String contract) {
		return ask(p -> Contracts.of(p) != null) && view().current().filter(one -> one.contract().equals(contract)).isPresent();
	}

	boolean isFree() {
		return ask(p -> Contracts.of(p) == null) && view().current().isEmpty();
	}

	String told() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof Component said ? said.getString() : "";
			} catch (ReflectiveOperationException e) {
				return e.toString();
			}
		});
	}

	/** Alerts come one after the other: only those of what is being played. */
	void hush() {
		ctx.runOnClient(mc -> {
			try {
				var field = AlertBanner.class.getDeclaredField("WAITING");
				field.setAccessible(true);
				((java.util.Collection<?>) field.get(null)).clear();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	boolean alerted(String title) {
		for (int i = 0; i < 500; i++) {
			if (ctx.computeOnClient(mc -> AlertBanner.shown() != null && AlertBanner.shown().title().getString().equals(title))) return true;
			ctx.waitTick();
		}
		return false;
	}

	/** As if that many ticks had gone by. */
	void later(int ticks) {
		sp.getServer().runOnServer(s -> ((ServerLevelData) s.overworld().getLevelData()).setGameTime(s.overworld().getGameTime() + ticks));
	}

	static List<Trooper> troops(ServerPlayer p) {
		var level = p.level().getServer().overworld();
		List<Trooper> all = new ArrayList<>(level.getEntitiesOfClass(HydraAgent.class, EVERYWHERE, LivingEntity::isAlive));
		all.addAll(level.getEntitiesOfClass(ShieldAgent.class, EVERYWHERE, LivingEntity::isAlive));
		return all;
	}

	static List<Trooper> wanted(ServerPlayer p) {
		Job job = Contracts.of(p);
		return job == null ? List.of() : troops(p).stream().filter(t -> job.roster().people().stream().anyMatch(one -> one.wanted() && one.id().equals(t.getUUID()))).toList();
	}

	/** Those of the contract the player is on. One of an earlier contract may be found again where its land comes back, for the second it takes them to go. */
	static List<Trooper> theirs(ServerPlayer p) {
		Job job = Contracts.of(p);
		return job == null ? troops(p) : troops(p).stream().filter(t -> job.roster().people().stream().anyMatch(one -> one.id().equals(t.getUUID()))).toList();
	}

	int men() {
		return ask(p -> theirs(p).size());
	}

	void safe() {
		command("effect give @a minecraft:resistance infinite 4 true");
		command("effect give @a minecraft:instant_health 1 5 true");
	}

	void sweep() {
		command("kill @e[type=!minecraft:player]");
		ctx.waitTicks(2);
	}

	/** One of those the contract is about, struck down by that player from wherever they are. */
	void fell(Function<MinecraftServer, ServerPlayer> by, int count) {
		sp.getServer().runOnServer(s -> {
			ServerPlayer p = by.apply(s);
			wanted(p).stream().limit(count).forEach(t -> t.hurtServer(s.overworld(), p.damageSources().playerAttack(p), 1000));
		});
	}

	static boolean isInSight(ServerPlayer p, Entity one) {
		Vec3 eyes = p.getEyePosition(), to = one.position().add(0, 1, 0).subtract(eyes);
		if (to.length() > 70 || to.length() > 23 && to.dot(p.getLookAngle()) < 0) return false;
		return p.level().clip(new ClipContext(eyes, one.getEyePosition(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	/** Goes within sight of the place, and waits for its people. @return how many appeared before somebody's eyes, or -1 when they did not all come */
	int approach(double from) {
		Set<UUID> known = new HashSet<>(ask(p -> theirs(p).stream().map(Trooper::getUUID).toList()));
		int[] seen = {0};
		boolean[] came = {false};
		BlockPos at = null;
		// Something may stand there, which is only known from near: the contract goes elsewhere then, and whoever follows its marker too.
		for (int i = 0; i < 6 && !came[0]; i++) {
			BlockPos to = ask(p -> Contracts.of(p) == null ? null : Contracts.of(p).place());
			if (to == null || to.equals(at)) break;
			at = to;
			// Turned at once: whoever came behind their back would be before their eyes a moment later.
			command("tp @a " + (to.getX() + from) + " " + y + " " + (to.getZ() + 0.5) + " 90 0");
			ctx.waitTicks(3);
			soon(500, p -> {
				for (Trooper one : theirs(p)) if (known.add(one.getUUID()) && isInSight(p, one)) {
					seen[0]++;
					McuMod.LOGGER.info("[note] seen as it came: {} at {}, age {}, from {}", one, one.position(), one.tickCount, p.position());
				}
				ContractView.Current now = Contracts.view(p).current().orElse(null);
				came[0] = now != null && now.total() > 0 && wanted(p).size() >= now.total();
				return came[0] || Contracts.of(p) == null || Math.hypot(Contracts.of(p).place().getX() - to.getX(), Contracts.of(p).place().getZ() - to.getZ()) > 30;
			});
		}
		boolean all = came[0];
		BlockPos asked = at;
		if (!all) McuMod.LOGGER.info("[note] they did not all come: {} {}, asked at {}, now {}", men(), view().current(), asked, (Object) ask(p -> Contracts.of(p) == null ? "over" : Contracts.of(p).place() + " " + p.position()));
		return all ? seen[0] : -1;
	}

	/** On the spot, a few steps from them. */
	boolean arrive(String who) {
		BlockPos at = ask(p -> Contracts.of(p).place());
		move(who, at.getX() + 14.5, at.getZ() + 0.5);
		return soon(60, p -> Contracts.of(p) != null && Contracts.of(p).isThere());
	}

	void begin(String contract) {
		sweep();
		safe();
		hush();
		command("gamemode survival @a");
		move(ME, FAR + 0.5, 0.5);
		i("contract start " + contract + " 220");
	}

	int count(Item item) {
		return ask(p -> p.getInventory().countItem(item));
	}

	int points() {
		return ask(p -> p.totalExperience);
	}

	// ------------------------------------------------------------------------------------------------ what is offered

	private void offers() {
		move("@a", FAR + 0.5, 0.5);
		safe();
		looked();
		check("nobody offers anything to whoever met nobody", view().offers().isEmpty() && ask(p -> Contracts.offers(p).isEmpty()));
		send(Choice.ACCEPT, COURIER);
		check("nor gives it when asked (" + told() + ")", isFree() && told().contains("offers you that today"));

		command("summon mcu:nick_fury " + (FAR + 0.5) + " " + y + " -1.5");
		ctx.waitTicks(3);
		face(new Vec3(FAR + 0.5, y + 1.5, -1.5));
		use();
		ctx.waitTicks(4);
		List<ContractView.Offer> first = view().offers();
		McuMod.LOGGER.info("[note] offers: {}", first);
		check("a word with Fury, and there are three", first.size() == 3 && first.stream().map(ContractView.Offer::rank).toList().equals(List.of(0, 1, 2)));
		check("the simple one only for whoever is not known yet", first.get(0).open() && !first.get(1).open() && !first.get(2).open());
		check("all of them his", ctx.computeOnClient(mc -> first.stream().allMatch(o -> Contracts.get(mc.level.registryAccess(), o.contract()).side() == Side.SHIELD)));
		check("still on nobody's side", ask(p -> Sides.side(p) == Side.FREE));
		send(Choice.ACCEPT, first.get(1).contract());
		check("one that is locked is refused (" + told() + ")", isFree() && told().contains("not trusted enough"));
		send(Choice.ACCEPT, PATROL);
		check("and so is what was never offered (" + told() + ")", isFree() && told().contains("offers you that today"));
		send(Choice.JOIN, first.get(0).contract());
		check("nobody asked them along (" + told() + ")", isFree() && told().contains("too late"));
		send(Choice.ABANDON, first.get(0).contract());

		later(24000);
		looked();
		List<ContractView.Offer> next = view().offers();
		check("others the next day", next.size() == 3 && next.stream().noneMatch(o -> first.stream().anyMatch(b -> b.contract().equals(o.contract()))));
		i("side hydra");
		looked();
		check("nothing from HYDRA, whom they have not met", view().offers().isEmpty());
		tell(p -> Contracts.met(p, "zemo"));
		ctx.waitTicks(3);
		check("then its own", until(100, () -> view().offers().size() == 3 && ctx.computeOnClient(mc -> Contracts.view(mc.player).offers().stream().allMatch(o -> Contracts.get(mc.level.registryAccess(), o.contract()).side() == Side.HYDRA))));
		i("side trust 8");
		looked();
		check("all open for whoever is trusted", view().offers().stream().allMatch(ContractView.Offer::open));
		i("side free");

		// What cannot be is refused, and nothing is lost.
		targetDay();
		String simple = view().offers().getFirst().contract();
		command("difficulty peaceful");
		send(Choice.ACCEPT, simple);
		check("no fight in a peaceful world (" + told() + ")", isFree() && told().contains("peaceful"));
		command("difficulty normal");
		tell(p -> {
			Sides.join(p, Side.HYDRA);
			Sides.trust(p, -1);
		});
		send(Choice.ACCEPT, simple);
		check("cast out today, S.H.I.E.L.D. does not take them (" + told() + ")", isFree() && ask(p -> Sides.side(p) == Side.FREE) && told().contains("less than a day"));
		check("the offer is still there", view().offers().stream().anyMatch(o -> o.contract().equals(simple)));
		i("side free");

		// Where it may not be.
		check("nothing takes place where the world begins", ask(p -> !Sites.isClear(p.level(), 20, 20) && Sites.isClear(p.level(), FAR + 400, 0)));
		command("setblock " + (FAR + 400) + " " + y + " 20 minecraft:red_bed[part=head]");
		check("nor next to a bed", !soon(1, p -> p.level().isLoaded(new BlockPos(FAR + 400, y, 20))) || ask(p -> !Sites.isClear(p.level(), FAR + 400, 0)));
		BlockPos source = new BlockPos(FAR + 300, y, 300);
		tell(p -> EnergyDomes.raise(p.level(), EnergyDome.over(source, Vec3.atCenterOf(source), y, 0.5f, 12, 12, EnergyDome.BLUE_VIOLET, new EnergyReserve.Rules(400, 1, 100, 0.5f))));
		check("nor next to a dome", ask(p -> !Sites.isClear(p.level(), source.getX() + 60, source.getZ())));
		tell(p -> EnergyDomes.remove(p.level(), source));
		check("which is all that was in the way", ask(p -> Sites.isClear(p.level(), source.getX() + 60, source.getZ())));
	}

	// ------------------------------------------------------------------------------------------------ from its start to its end

	/** The simple contract of the day may be of any kind: here, somebody to bring down. */
	private void targetDay() {
		for (int i = 0; i < 12 && ask(p -> Contracts.get(p.registryAccess(), Contracts.offers(p).getFirst().contract()).kind() != Contract.Kind.TARGET); i++) later(24000);
		looked();
	}

	private void alone() {
		sweep();
		move(ME, FAR + 0.5, 0.5);
		tell(this::reset);
		String simple = view().offers().getFirst().contract();
		send(Choice.ACCEPT, simple);
		check("taken by one click", isOn(simple));
		check("which makes them one of S.H.I.E.L.D.", ask(p -> Sides.side(p) == Side.SHIELD));
		check("and is told", alerted(ctx.computeOnClient(mc -> Component.translatable(Contract.key(simple)).getString())));
		shot("t1_accepted");
		ContractView.Current current = view().current().orElseThrow();
		BlockPos goal = current.goal();
		double away = Math.hypot(goal.getX() - FAR, goal.getZ());
		check("neither too near nor too far (" + away + ")", away >= 200 && away <= 500);
		check("no land was made to find it", ask(p -> p.level().getChunkSource().getChunkNow(goal.getX() >> 4, goal.getZ() >> 4) == null));
		check("on the way, nobody yet", !current.there() && current.count() == 0 && men() == 0 && current.members().size() == 1);
		check("not offered again today", view().offers().size() == 2 && view().offers().stream().noneMatch(o -> o.contract().equals(simple)));
		i("contract start " + PATROL);
		check("one at a time", isOn(simple));

		int seen = approach(76);
		check("its people are there before them (" + men() + ")", seen >= 0);
		check("and nobody saw them come (" + seen + ")", seen == 0);
		double moved = ask(p -> Math.hypot(Contracts.of(p).place().getX() - FAR, Contracts.of(p).place().getZ()));
		check("the exact place is no nearer nor further (" + moved + ")", moved >= 200 && moved <= 500);
		check("not there yet", ask(p -> !Contracts.of(p).isThere()));
		int all = view().current().orElseThrow().total();
		// Somebody else's death is not theirs.
		command("summon mcu:hydra_rifleman " + (goal.getX() + 76) + " " + y + " " + (goal.getZ() + 12) + " {NoAI:1b}");
		check("arrived", arrive(ME) && alerted(ctx.computeOnClient(mc -> Component.translatable(Contract.key(simple)).getString())));
		ctx.waitTicks(4);
		face(Vec3.atCenterOf(ask(p -> Contracts.of(p).place())).add(0, 1, 0));
		shot("t2_there");
		check("the client knows", view().current().orElseThrow().there());
		tell(p -> troops(p).stream().filter(t -> t.isNoAi()).forEach(t -> t.hurtServer(p.level(), p.damageSources().playerAttack(p), 1000)));
		ctx.waitTicks(5); // on purpose: the time a fall takes to be counted
		check("a stranger's fall does not count", view().current().orElseThrow().count() == 0);
		// Some of them may still be on their way there, on foot, from up to 48 blocks on the other side.
		check("they fight", soon(600, p -> troops(p).stream().anyMatch(t -> t.getTarget() == p)));
		check("and call for help", soon(500, p -> troops(p).size() > all));
		int more = men();
		check("who are not asked for (" + more + ")", view().current().orElseThrow().total() == all);
		fell(ContractScenes::me, all - 1);
		ctx.waitTicks(5);
		check("counted one by one", until(100, () -> view().current().orElseThrow().count() == all - 1));
		command("kill @e[type=minecraft:item]");
		command("kill @e[type=minecraft:experience_orb]");
		tell(p -> p.getInventory().clearContent());
		int points = points();
		fell(ContractScenes::me, 1);
		check("over with the last of them", soon(30, p -> Contracts.of(p) == null));
		command("kill @e[type=minecraft:experience_orb]");
		ctx.waitTicks(3);
		check("the client too", until(100, () -> isFree()));
		int won = points() - points;
		check("paid in the experience of the game (" + won + ")", won >= 480 && won < 520);
		var rewards = ask(p -> Contracts.get(p.registryAccess(), simple).rewards());
		check("with what was promised", rewards.stream().allMatch(r -> count(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(r.item()))) == r.count()));
		check("and trusted a little more", ask(p -> Sides.of(p).trust() == 1));
		check("told", alerted("Contract fulfilled"));
		shot("t3_done");
		check("those who came to help are gone", soon(300, p -> troops(p).isEmpty()));
		ctx.waitTicks(40); // on purpose: the time a second payment would take
		check("paid once", rewards.stream().allMatch(r -> count(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(r.item()))) == r.count()) && ask(p -> Sides.of(p).trust() == 1));

		// With powers, theirs grow instead.
		begin(SCOUTS);
		tell(p -> HeroPowers.grantPath(p, "iron_man"));
		int before = ask(p -> HeroPowers.progress(p).xp("iron_man")), earned = points();
		i("contract finish");
		check("those with powers are paid in theirs", ask(p -> HeroPowers.progress(p).xp("iron_man")) == before + 120 && points() == earned && isFree());
		tell(this::reset);
	}

	// ------------------------------------------------------------------------------------------------ where it takes place

	private void places() {
		// Straight to the middle of it, on open ground: they do not come out of thin air for all that.
		begin(SCOUTS);
		check("nobody there yet", men() == 0);
		int seen = approach(0.5);
		check("they come from behind (" + seen + ", " + men() + ")", seen == 0 && men() == 4);
		// From up to 64 blocks away, on foot: each of them once, they do not stay put. To their post, which may be a little off by now, or to the player, whom their shots push away from it.
		Set<UUID> close = new HashSet<>(), four = new HashSet<>(ask(p -> wanted(p).stream().map(Trooper::getUUID).toList()));
		boolean joined = soon(900, p -> {
			Vec3 post = Vec3.atBottomCenterOf(Contracts.of(p).place());
			for (Trooper one : wanted(p)) if (one.distanceTo(p) < 28 || one.position().distanceTo(post) < 28) close.add(one.getUUID());
			return close.containsAll(four);
		});
		if (!joined) McuMod.LOGGER.info("[note] still away: {}", (Object) ask(p -> p.position() + " " + wanted(p).stream().map(t -> t.getClass().getSimpleName() + " " + t.position() + " " + t.distanceTo(p) + " " + (t.getTarget() != null) + " " + t.isWithinHome() + " " + t.getNavigation().isDone()).toList()));
		check("and join in", joined);
		i("contract stop");
		soon(300, p -> troops(p).isEmpty());

		// Under water after all, once one is near enough to tell.
		begin(SCOUTS);
		BlockPos first = ask(p -> Contracts.of(p).place());
		// The lake before the land awakes: it is looked at within five ticks of that.
		tell(p -> {
			for (BlockPos at : BlockPos.betweenClosed(first.getX() - 36, (int) y - 1, first.getZ() - 36, first.getX() + 36, (int) y - 1, first.getZ() + 36)) p.level().setBlock(at, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
		});
		command("forceload add " + (first.getX() - 40) + " " + (first.getZ() - 40) + " " + (first.getX() + 40) + " " + (first.getZ() + 40));
		check("the land is made", soon(400, p -> p.level().isPositionEntityTicking(first)));
		String all = "fill " + (first.getX() - 36) + " " + (y - 1) + " " + (first.getZ() - 36) + " " + (first.getX() + 36) + " " + (y - 1) + " " + (first.getZ() + 36) + " minecraft:";
		check("nowhere to stand there: a little further (" + first + ")", soon(400, p -> !Contracts.of(p).place().equals(first)));
		BlockPos other = ask(p -> Contracts.of(p).place());
		double off = Math.hypot(other.getX() - first.getX(), other.getZ() - first.getZ());
		check("not in the water (" + off + ")", off > 50 && off < 200);
		// Dry again: a later one may well fall there, from where nobody can tell that somebody dug a lake.
		command(all + "grass_block");
		command("forceload remove all");
		check("where they are", approach(76) == 0 && men() == 4);
		i("contract stop");
		soon(300, p -> troops(p).isEmpty());

		// Something else goes on.
		move(ME, FAR + 0.5, 0.5);
		i("outriders raid");
		check("nothing where a ship fell", ask(p -> !Sites.isClear(p.level(), FAR + 100, 0) && Sites.isClear(p.level(), FAR + 300, 400)));
		i("outriders stop");
		check("nothing is left of it", soon(400, p -> !com.mcumod.phases.outriders.Assaults.isActive(p.level())));
	}

	/** In a real landscape: hills, forests, water. */
	private static void land(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed("story")).create()) {
			sp.getConnection().waitForChunksRender();
			ContractScenes scenes = new ContractScenes(ctx, sp, 100);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false", "gamerule fall_damage false", "difficulty normal"}) scenes.command(command);
			scenes.safe();
			scenes.lands();
			scenes.besides();
			scenes.failures += new BunkerScenes(ctx, sp, 100).land();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	/** Next to what the world draws as wide as a camp: once its land is there, none is chosen in it, and one that was before is moved. */
	private void besides() {
		double[] least = {Double.MAX_VALUE};
		int[] found = {0, 0};
		command("gamemode spectator " + ME);
		for (String name : List.of("hydra_base", "mjolnir_crater")) {
			BlockPos middle = ask(p -> {
				var place = p.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, McuMod.id(name)));
				return p.level().getChunkSource().getGenerator().findNearestMapStructure(p.level(), net.minecraft.core.HolderSet.direct(place), new BlockPos(3000, 70, 3000), 100, false).getFirst();
			});
			tell(p -> p.connection.teleport(middle.getX() + 0.5, 150, middle.getZ() + 0.5, 0, 0));
			check(name + ": its land is there", soon(1200, p -> p.level().isPositionEntityTicking(middle) && p.level().isPositionEntityTicking(middle.offset(64, 0, 64))));
			tell(p -> {
				for (int i = 0; i < 24; i++) {
					BlockPos wild = Sites.wild(p.level(), Vec3.atCenterOf(middle), 0, 120), moved = ground(p.level(), middle.offset(i % 4 * 20, 0, i / 6 * 20));
					for (BlockPos one : new BlockPos[] {wild, moved}) if (one != null) least[0] = Math.min(least[0], Math.hypot(one.getX() - middle.getX(), one.getZ() - middle.getZ()));
					if (wild != null) found[0]++;
					if (moved != null) found[1]++;
				}
			});
		}
		command("gamemode survival " + ME);
		check("nor in a larger place, " + Math.round(least[0]) + " blocks from the middle of one at least (" + found[0] + ", " + found[1] + ")", found[0] > 12 && found[1] > 3 && least[0] >= 55);
	}

	private static BlockPos ground(ServerLevel level, BlockPos around) {
		try {
			var ground = Sites.class.getDeclaredMethod("ground", ServerLevel.class, BlockPos.class);
			ground.setAccessible(true);
			return (BlockPos) ground.invoke(null, level, around);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void lands() {
		int found = 0, made = 0;
		long worst = 0;
		for (int i = 0; i < 30; i++) {
			Vec3 from = new Vec3(i * 700 - 9000, 70, i * 450 % 4000);
			long[] took = {0};
			boolean[] is = {false, false};
			tell(p -> {
				int before = p.level().getChunkSource().getLoadedChunksCount();
				long start = System.nanoTime();
				BlockPos at = Sites.wild(p.level(), from, 200, 500);
				took[0] = (System.nanoTime() - start) / 1_000_000;
				is[0] = at != null;
				is[1] = p.level().getChunkSource().getLoadedChunksCount() > before;
			});
			if (is[0]) found++;
			if (is[1]) made++;
			worst = Math.max(worst, took[0]);
		}
		check("a place nearly everywhere (" + found + "/30)", found >= 24);
		check("without any land being made for it (" + made + ")", made == 0);
		check("in no time (" + worst + " ms at worst)", worst < 1000);
		for (int i = 0; i < 4; i++) {
			tell(p -> p.connection.teleport(p.getX(), 150, p.getZ(), 0, 0));
			tell(p -> {
				Contracts.start(p, SCOUTS, 200, 500);
			});
			ctx.waitTicks(3);
			if (ask(p -> Contracts.of(p) == null)) {
				check("a contract from here", false);
				continue;
			}
			// On foot from there on, on whatever ground there is.
			tell(p -> {
				BlockPos at = Contracts.of(p).place();
				int x = at.getX() + 76, z = at.getZ();
				p.level().getChunk(x >> 4, z >> 4);
				p.connection.teleport(x + 0.5, p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5, 90, 0);
			});
			Set<UUID> known = new HashSet<>();
			int[] seen = {0};
			boolean all = soon(1000, p -> {
				for (Trooper one : theirs(p)) if (known.add(one.getUUID()) && isInSight(p, one)) {
					seen[0]++;
					McuMod.LOGGER.info("[note] seen as it came: {} at {}, age {}, from {}", one, one.position(), one.tickCount, p.position());
				}
				return wanted(p).size() >= 4;
			});
			check("they come, unseen (" + ask(p -> Contracts.of(p).place()) + ", " + known.size() + ", " + seen[0] + ")", all && seen[0] == 0);
			check("on dry land", ask(p -> troops(p).stream().noneMatch(t -> t.isInWater() || t.isInWall())));
			tell(p -> {
				BlockPos at = Contracts.of(p).place();
				p.connection.teleport(at.getX() + 12.5, p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, at.getX() + 12, at.getZ()), at.getZ() + 0.5, 90, 10);
			});
			ctx.waitTicks(60);
			settle();
			shot("l" + i + "_there");
			Set<UUID> theirs = ask(p -> new HashSet<>(Contracts.of(p).roster().people().stream().map(one -> one.id()).toList()));
			fell(ContractScenes::me, 9);
			// There may be an outpost not far from there.
			check("and it ends", soon(60, p -> Contracts.of(p) == null) && soon(300, p -> troops(p).stream().noneMatch(t -> theirs.contains(t.getUUID()))));
		}
	}

	// ------------------------------------------------------------------------------------------------ left in every way

	private void abandoned() {
		begin(SCOUTS);
		check("started by an operator", isOn(SCOUTS));
		check("four of them", approach(76) == 0 && men() == 4 && arrive(ME));
		fell(ContractScenes::me, 1);
		ctx.waitTicks(3);
		check("one down", until(100, () -> view().current().orElseThrow().count() == 1));
		int points = points(), trust = ask(p -> Sides.of(p).trust());
		// The three that are left walk about, and may all be too far to notice anybody by now. What the first one left may lie on the way to them.
		command("kill @e[type=minecraft:experience_orb]");
		Vec3 one = ask(p -> troops(p).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElseThrow().position());
		Vec3 aside = ask(Entity::position).subtract(one).normalize().scale(10);
		move(ME, one.x + aside.x, one.z + aside.z);
		boolean after = soon(200, p -> troops(p).stream().anyMatch(t -> t.getTarget() == p));
		if (!after) McuMod.LOGGER.info("[note] nobody is after them: {}", (Object) ask(p -> p.position() + " " + Sides.of(p) + " " + p.isCreative() + " " + troops(p).stream().map(t -> t.position() + " " + t.distanceTo(p) + " " + t.canAttack(p) + " " + t.hasLineOfSight(p) + " " + t.tickCount + " " + t.isNoAi()).toList().toString()));
		check("they are after them", after);
		face(ask(p -> troops(p).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElseThrow().getEyePosition()));
		send(Choice.ABANDON, "mcu:something_else");
		check("only the one that is meant", isOn(SCOUTS));
		send(Choice.ABANDON, SCOUTS);
		check("given up (" + told() + ")", isFree() && told().contains("abandoned"));
		check("nobody fights any more", never(60, p -> troops(p).stream().anyMatch(t -> t.getTarget() != null)));
		shot("t4_they_leave");
		check("nobody is left", soon(200, p -> troops(p).isEmpty()));
		check("and nothing given", points() == points && ask(p -> Sides.of(p).trust()) == trust);

		begin(SCOUTS);
		check("taken again, from nothing", isOn(SCOUTS) && view().current().orElseThrow().count() == 0 && approach(76) == 0 && men() == 4);
		i("contract stop");
		check("stopped by an operator", isFree() && soon(200, p -> troops(p).isEmpty()));
	}

	private void dead() {
		begin(SCOUTS);
		check("another", approach(76) == 0 && arrive(ME));
		fell(ContractScenes::me, 1);
		command("kill " + ME);
		check("death ends nothing", soon(40, p -> p.isAlive() && Contracts.of(p) != null));
		looked();
		check("the client still knows (" + view().current() + ")", isOn(SCOUTS) && view().current().orElseThrow().count() == 1 && view().current().orElseThrow().there());
		check("the offers too", view().offers().size() == 2);
		safe();
		check("back among them", arrive(ME) && soon(60, p -> wanted(p).size() == 3));

		// All down while they lie dead: it waits for them, somebody has to be paid.
		command("gamerule immediate_respawn false");
		int trust = ask(p -> Sides.of(p).trust());
		command("kill " + ME);
		ctx.waitTicks(5);
		fell(ContractScenes::me, 9);
		boolean waits = never(60, p -> Contracts.of(p) == null) && ask(p -> !p.isAlive() && Sides.of(p).trust() == trust);
		if (!waits) McuMod.LOGGER.info("[check] note: {}, alive {}, trust {} for {}, the screen {}", (Object) ask(p -> String.valueOf(Contracts.of(p))), ask(ServerPlayer::isAlive), ask(p -> Sides.of(p).trust()), trust, ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen())));
		check("not over while nobody is there to see it", waits);
		ctx.runOnClient(mc -> mc.player.respawn());
		check("over as they come back", soon(60, p -> p.isAlive() && Contracts.of(p) == null && Sides.of(p).trust() == trust + 1));
		check("and paid", count(Phase1Items.TITANIUM_INGOT) == 4);
		ctx.waitTicks(5);
		command("gamerule immediate_respawn true");
		ctx.setScreen(() -> null);
	}

	private void turned() {
		begin(COURIER);
		check("on the way", approach(76) == 0 && arrive(ME));
		i("side hydra");
		check("changing sides ends it (" + told() + ")", isFree() && told().contains("changed sides"));
		check("and they leave them alone", never(60, p -> troops(p).stream().anyMatch(t -> t.getTarget() == p)));
		check("then go", soon(200, p -> troops(p).isEmpty()));

		// The other side of the same thing.
		begin(PATROL);
		check("three agents for HYDRA", isOn(PATROL) && approach(76) == 0 && ask(p -> troops(p).stream().allMatch(t -> t instanceof ShieldAgent) && troops(p).size() == 3));
		check("who shoot them", arrive(ME) && soon(300, p -> troops(p).stream().anyMatch(t -> t.getTarget() == p)));
		shot("t5_agents");
		fell(ContractScenes::me, 3);
		check("done for HYDRA too", soon(30, p -> Contracts.of(p) == null && Sides.of(p).trust() == 1));
		begin(PATROL);
		approach(76);
		tell(p -> Sides.trust(p, -5));
		check("cast out, it is over", soon(5, p -> Contracts.of(p) == null) && soon(200, p -> troops(p).isEmpty()));
		i("side shield");
		begin(PATROL);
		check("not for the other side", isFree());
	}

	// ------------------------------------------------------------------------------------------------ what else there is in this world

	/** Everybody but one out of the way, that one four blocks in front of them, at the end of their strength. */
	private UUID inFront() {
		ctx.waitTicks(2);
		tell(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			fill(p);
			for (Trooper one : wanted(p)) one.setNoAi(true);
		});
		BlockPos at = ask(p -> Contracts.of(p).place());
		tell(p -> p.connection.teleport(at.getX() + 0.5, y, at.getZ() + 40.5, 180, 18)); // at their feet: blades fall where one looks
		UUID one = ask(p -> {
			Trooper first = wanted(p).getFirst();
			first.snapTo(at.getX() + 0.5, y, at.getZ() + 36.5, 0, 0);
			first.setHealth(1);
			return first.getUUID();
		});
		ctx.waitTicks(4);
		return one;
	}

	static void cast(ServerPlayer p, AbilityId ability) {
		var result = McuCore.PIPELINE.cast(ability, new AbilityContext(new ServerPlayerCaster(p), ActionSlot.PRIMARY, AbilitySource.INNATE, 1));
		if (!result.succeeded()) McuMod.LOGGER.info("[note] {} came to nothing, {}", ability, result);
	}

	private static int kills(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS));
	}

	private void struck(String kit, String way, AbilityId ability, int fallen) {
		tell(p -> {
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			DuoServer.kit(p, kit);
			if (way == null) return;
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, kit);
			HeroPowers.addXp(p, kit, 1_000_000);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(SkillTree.get(way)));
			HeroScenes.maxOut(p, kit);
		});
		ctx.waitTicks(12); // on purpose: the arms and the magic take that long to be there
		inFront();
		int before = ask(ContractScenes::kills);
		tell(p -> cast(p, ability));
		check(ability + " counts for whoever it is", soon(60, p -> Contracts.view(p).current().orElseThrow().count() == fallen) && ask(ContractScenes::kills) == before + 1);
	}

	/** What fells them does not matter, as long as it is theirs; and whoever is turned comes back to it. */
	private void withPowers() {
		i("side shield");
		begin(SCOUTS);
		check("four for those with new powers", approach(76) == 0 && arrive(ME));
		struck("octopus", null, Octopus.STRIKE, 1);
		struck("skull", null, SkullPath.VOLLEY, 2);
		struck("loki", LokiPath.CONQUEROR, LokiPath.BLADES, 3);
		ctx.waitTicks(40); // on purpose: more blades are still to fall there
		UUID last = inFront();
		tell(p -> {
			Trooper one = wanted(p).getFirst();
			one.setNoAi(false);
			one.setHealth(one.getMaxHealth());
			MindControl.bend(one, p, LokiPathRules.BENT);
		});
		check("the last one, turned, is with them", never(LokiPathRules.BENT / 2, p -> wanted(p).getFirst().getTarget() == p || Combat.canHit(p, wanted(p).getFirst())));
		check("and the contract waits", ask(p -> Contracts.of(p) != null && wanted(p).getFirst().getUUID().equals(last)));
		check("then against them again", soon(LokiPathRules.BENT + 40, p -> Combat.canHit(p, wanted(p).getFirst())));
		fell(ContractScenes::me, 1);
		check("which ends it", soon(60, p -> Contracts.of(p) == null));
		tell(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW));
		tell(p -> Gear.set(p, GearSlot.BACK, ItemStack.EMPTY));
		tell(this::reset);
	}

	private static int inTheMirror(ServerPlayer p, Class<? extends Entity> type) {
		return p.level().getServer().getLevel(MirrorDimension.KEY).getEntitiesOfClass(type, EVERYWHERE, Entity::isAlive).size();
	}

	/** To the Mirror Dimension and back in the middle of one, with what holds enemies there. */
	private void reflected() {
		begin(SCOUTS);
		check("four of them again", approach(76) == 0 && arrive(ME));
		tell(p -> {
			HeroPowers.grantPath(p, MysticAbilities.PATH);
			HeroPowers.addXp(p, MysticAbilities.PATH, 1_000_000);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(SkillTree.get(MysticTactics.GUARDIAN)));
			HeroScenes.maxOut(p, MysticAbilities.PATH);
			for (Trooper one : wanted(p)) one.setNoAi(true);
		});
		BlockPos at = ask(p -> Contracts.of(p).place());
		tell(p -> {
			Trooper one = wanted(p).getFirst();
			p.connection.teleport(one.getX() + 5, one.getY(), one.getZ(), 90, 0);
		});
		command("execute at " + ME + " run summon minecraft:husk ~ ~ ~5 {NoAI:1b,PersistenceRequired:1b}");
		ctx.waitTicks(3);
		// Its land stays there meanwhile: whoever was gone from it would be missed after a while.
		command("forceload add " + (at.getX() - 32) + " " + (at.getZ() - 32) + " " + (at.getX() + 32) + " " + (at.getZ() + 32));
		tell(MirrorDimension::enter);
		check("a husk comes along to the mirror", soon(40, p -> MirrorDimension.isMirror(p.level()) && inTheMirror(p, Husk.class) == 1));
		check("nobody of the contract does", ask(p -> inTheMirror(p, Trooper.class) == 0 && Contracts.of(p) != null));
		ctx.waitTicks(1000); // on purpose: longer than somebody may be missing before they count as fallen
		command("execute as " + ME + " run mcu return");
		check("back, all four are where they were, and none counts as fallen", soon(100, p -> !MirrorDimension.isMirror(p.level()) && wanted(p).size() == 4) && isOn(SCOUTS) && view().current().orElseThrow().count() == 0);
		command("forceload remove all");
		check("the place too", ask(p -> Contracts.of(p).place()).equals(at));
		fell(ContractScenes::me, 4);
		check("and it ends as ever", soon(60, p -> Contracts.of(p) == null));
		command("kill @e[type=minecraft:husk]");
		tell(MirrorDimension::enter);
		check("from the mirror, none is given", soon(40, p -> MirrorDimension.isMirror(p.level())) && ask(p -> String.valueOf(Contracts.start(p, SCOUTS, 220, 220))).equals("message.mcu.contract.elsewhere") && isFree());
		command("execute as " + ME + " run mcu return");
		ctx.waitTicks(3);
		tell(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW));
	}

	/** How many more of those a contract brings the world does not let in, as another mod might. */
	private static int refuses;
	private static boolean listens;

	/** Whoever may not be there is asked for again, not counted as fallen; and not for ever. */
	private void refused() {
		if (!listens) ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, fromDisk) -> !(entity instanceof Trooper) || refuses <= 0 || --refuses < 0);
		listens = true;
		begin(SCOUTS);
		sp.getServer().runOnServer(s -> refuses = 5);
		check("five are refused, four come all the same", approach(76) >= 0 && men() == 4 && ask(p -> refuses) == 0);
		check("and nobody has fallen", ask(p -> Contracts.view(p).current().orElseThrow().count() == 0 && Contracts.of(p).roster().people().size() == 4));
		i("contract stop");
		soon(300, p -> troops(p).isEmpty());
		begin(SCOUTS);
		sp.getServer().runOnServer(s -> refuses = Integer.MAX_VALUE);
		int trust = ask(p -> Sides.of(p).trust());
		BlockPos at = ask(p -> Contracts.of(p).place());
		move(ME, at.getX() + 76, at.getZ() + 0.5);
		check("all of them, always: it cannot be done", soon(1200, p -> Contracts.of(p) == null) && alerted("Contract lost") && men() == 0 && ask(p -> Sides.of(p).trust()) == trust);
		sp.getServer().runOnServer(s -> refuses = 0);
	}

	// ------------------------------------------------------------------------------------------------ two of them

	private void bring() {
		command("tp " + Doll.NAME + " " + (FAR + 6.5) + " " + y + " 0.5");
		ctx.waitTicks(3);
	}

	String answer(String contract, boolean yes) {
		String no = sp.getServer().computeOnServer(s -> String.valueOf(Contracts.answer(doll(s), contract, yes)));
		ctx.waitTicks(3);
		return no;
	}

	private boolean invited() {
		return sp.getServer().computeOnServer(s -> Contracts.view(doll(s)).invitation().isPresent());
	}

	private boolean dollIsOn() {
		return sp.getServer().computeOnServer(s -> Contracts.of(doll(s)) != null);
	}

	private void together() {
		sp.getServer().runOnServer(Doll::join);
		i("side shield");
		doll("side hydra");
		bring();
		begin(SCOUTS);
		check("nobody of the other side is asked along", !invited());
		i("contract stop");

		doll("side free");
		command("tp " + Doll.NAME + " " + (FAR + 60.5) + " " + y + " 0.5");
		begin(SCOUTS);
		check("nor somebody too far", !invited());
		i("contract stop");
		bring();
		begin(SCOUTS);
		check("somebody on nobody's side is, and told what it means", invited() && sp.getServer().computeOnServer(s -> Contracts.view(doll(s)).invitation().orElseThrow().joins()));
		check("they may say no", answer(SCOUTS, false).equals("null") && !invited() && !dollIsOn());
		i("contract stop");

		begin(SCOUTS);
		later(600);
		check("half a minute later it is too late", answer(SCOUTS, true).endsWith("too_late") && !dollIsOn());
		i("contract stop");
		begin(SCOUTS);
		check("or once somebody is there", approach(76) == 0 && arrive(ME) && answer(SCOUTS, true).endsWith("too_late") && !dollIsOn());
		i("contract stop");
		check("nobody is left of those", soon(300, p -> troops(p).isEmpty()));

		bring();
		begin(SCOUTS);
		check("they say yes", answer(SCOUTS, true).equals("null") && dollIsOn());
		check("which makes them one of S.H.I.E.L.D. too", sp.getServer().computeOnServer(s -> Sides.side(doll(s)) == Side.SHIELD));
		check("both on it, for all to see", view().current().orElseThrow().members().size() == 2 && ask(p -> Contracts.of(p).players() == 2));
		check("five instead of four", approach(76) == 0 && men() == 5 && view().current().orElseThrow().total() == 5);
		tell(p -> p.getInventory().clearContent());
		sp.getServer().runOnServer(s -> doll(s).getInventory().clearContent());
		check("there", arrive("@a"));
		int trust = ask(p -> Sides.of(p).trust());
		fell(ContractScenes::me, 2);
		fell(ContractScenes::doll, 9);
		check("the full pay for each", soon(30, p -> Contracts.of(p) == null) && count(Phase1Items.TITANIUM_INGOT) == 4 && ask(p -> Sides.of(p).trust()) == trust + 1
				&& sp.getServer().computeOnServer(s -> doll(s).getInventory().countItem(Phase1Items.TITANIUM_INGOT) == 4 && Sides.of(doll(s)).trust() == 1));

		// One leaves in the middle, the other goes on; one is away, and comes back.
		soon(300, p -> troops(p).isEmpty());
		bring();
		begin(SCOUTS);
		check("together again", answer(SCOUTS, true).equals("null") && approach(76) == 0 && arrive("@a"));
		fell(ContractScenes::me, 1);
		send(Choice.ABANDON, SCOUTS);
		check("one gives up, the other does not", isFree() && dollIsOn() && never(40, p -> troops(p).size() < 4));
		// Those only: the officer may have called for help meanwhile.
		Set<UUID> asked = sp.getServer().computeOnServer(s -> new HashSet<>(wanted(doll(s)).stream().map(Trooper::getUUID).toList()));
		sp.getServer().runOnServer(s -> s.getPlayerList().remove(doll(s)));
		ctx.waitTicks(40);
		int here = ask(p -> (int) troops(p).stream().filter(t -> asked.contains(t.getUUID())).count());
		check("even once gone from the game (" + here + " of " + asked.size() + ", " + men() + " in all)", asked.size() == 4 && here == 4);
		// A doll forgets everything when it leaves, a player does not.
		sp.getServer().runOnServer(s -> Sides.join(Doll.join(s), Side.SHIELD));
		command("tp " + Doll.NAME + " " + ME);
		safe();
		ctx.waitTicks(40);
		check("back in time, still on it", until(100, () -> dollIsOn() && sp.getServer().computeOnServer(s -> Contracts.of(doll(s)).roster().fallen() == 1)));
		command("execute in minecraft:the_nether run tp " + Doll.NAME + " 0 100 0");
		ctx.waitTicks(40);
		check("from another world too", until(100, () -> dollIsOn() && sp.getServer().computeOnServer(s -> doll(s).level() != s.overworld())));
		int titanium = count(Phase1Items.TITANIUM_INGOT), before = ask(p -> Sides.of(p).trust());
		sp.getServer().runOnServer(s -> {
			ServerPlayer one = doll(s);
			wanted(one).forEach(t -> t.hurtServer(s.overworld(), one.damageSources().playerAttack(one), 1000));
		});
		check("done for whoever stayed", soon(40, p -> doll(p.level().getServer()) != null && Contracts.of(doll(p.level().getServer())) == null)
				&& sp.getServer().computeOnServer(s -> Sides.of(doll(s)).trust() == 1));
		check("nothing for whoever gave up", count(Phase1Items.TITANIUM_INGOT) == titanium && ask(p -> Sides.of(p).trust()) == before);
		check("nobody is left", soon(300, p -> troops(p).isEmpty()));
		command("execute in minecraft:overworld run tp " + Doll.NAME + " " + (FAR + 6.5) + " " + y + " 0.5");
		ctx.waitTicks(10);
	}

	// ------------------------------------------------------------------------------------------------ too late

	private void late() {
		doll("side free");
		begin(COURIER);
		int trust = ask(p -> Sides.of(p).trust());
		later(71000);
		looked();
		check("nearly three days to get there", isOn(COURIER));
		later(1000);
		ctx.waitTicks(5); // on purpose: the time to be counted out twice
		check("and no more", isFree() && alerted("Contract lost"));
		check("which costs nothing", ask(p -> Sides.of(p).trust()) == trust);
		begin(COURIER);
		check("one more", approach(76) == 0 && arrive(ME));
		later(23000);
		looked();
		check("a day once there", isOn(COURIER));
		later(1000);
		ctx.waitTicks(5);
		check("and no more either", isFree() && soon(200, p -> troops(p).isEmpty()));

		begin(COURIER);
		approach(76);
		command("difficulty peaceful");
		ctx.waitTicks(5); // on purpose: the time a victory would take
		check("peace is no victory", isFree() && ask(p -> Sides.of(p).trust()) == trust && men() == 0);
		command("difficulty normal");
		// Somebody of a contract nobody knows of.
		sweep();
		command("summon mcu:hydra_rifleman " + (FAR + 0.5) + " " + y + " -8.5 {\"fabric:attachments\":{\"mcu:contract_job\":[I;1,2,3,4]}}");
		check("one whose contract does not exist goes away by himself", men() == 1 && soon(200, p -> troops(p).isEmpty()));
	}

	// ------------------------------------------------------------------------------------------------ saved in the middle

	private void interrupted() {
		sp.getServer().runOnServer(s -> doll(s).getInventory().clearContent());
		bring();
		begin(SCOUTS);
		check("two of them to be saved", answer(SCOUTS, true).equals("null") && approach(76) == 0 && arrive(ME));
		fell(ContractScenes::me, 2);
		ctx.waitTicks(5);
		tell(p -> p.getInventory().clearContent());
		check("two down of five", view().current().orElseThrow().count() == 2 && ask(p -> wanted(p).size() == 3));
	}

	private void targetAgain() {
		ctx.waitTicks(40);
		safe();
		check("read again: still on it", isOn(SCOUTS));
		ContractView.Current now = view().current().orElseThrow();
		check("where it was (" + now + ")", now.there() && now.count() == 2 && now.total() == 5 && now.members().size() == 2);
		check("nobody twice, nobody less", soon(100, p -> wanted(p).size() == 3) && never(60, p -> wanted(p).size() != 3));
		check("the offers of the day as well", view().offers().size() >= 2);
		int trust = ask(p -> Sides.of(p).trust());
		arrive(ME);
		fell(ContractScenes::me, 9);
		check("and to its end", soon(40, p -> Contracts.of(p) == null) && count(Phase1Items.TITANIUM_INGOT) == 4 && ask(p -> Sides.of(p).trust()) == trust + 1);
		check("nobody is left", soon(300, p -> troops(p).isEmpty()));
		check("nothing else in the bag", count(Items.GOLD_INGOT) == 0);
	}
}
