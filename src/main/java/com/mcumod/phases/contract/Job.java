package com.mcumod.phases.contract;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.SideRules;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Mission;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.StoryEntities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** One contract that goes on: who is on it, who is there to stop them, where, for how long still. What there is to do is for its {@link Errand} to say. */
public final class Job {

	/** Seconds somebody may be nowhere to be found, though the land where they were is there, before they count as gone. */
	private static final int MISSING = 45;
	/** Looks for level ground that many times before going elsewhere. */
	private static final int GROUNDS = 30;
	/** That many times in a row, what it cannot do without was refused by the world: then it is not asked for any more. */
	private static final int REFUSED = 40;
	/** How far its people stray from it. */
	private static final int STRAYS = 10;

	private final ServerLevel level;
	private final UUID id;
	private final String name;
	private final Contract contract;
	private final long accepted;
	/** Those it was given to; and those of the other side, there to stop them. */
	private final Map<UUID, String> members = new LinkedHashMap<>(), rivals = new LinkedHashMap<>();
	private final Roster roster;
	private final Errand errand;
	private final Map<UUID, Integer> missing = new HashMap<>();
	private BlockPos place;
	private boolean settled, over;
	private long arrived = ContractRules.NEVER, disputed = ContractRules.NEVER;
	private int looked, helpers, refused;

	Job(ServerLevel level, String name, Contract contract, BlockPos place) {
		this.level = level;
		this.id = UUID.randomUUID();
		this.name = name;
		this.contract = contract;
		this.place = place;
		accepted = level.getGameTime();
		roster = new Roster();
		errand = Errand.type(contract.kind()).make(this);
	}

	Job(ServerLevel level, Contract contract, JobState state) {
		this.level = level;
		this.contract = contract;
		id = state.id();
		name = state.contract();
		accepted = state.accepted();
		arrived = state.arrived();
		disputed = state.disputed();
		place = state.place();
		settled = state.settled();
		helpers = state.helpers();
		for (JobState.Member member : state.members()) members.put(member.id(), member.name());
		for (JobState.Member rival : state.rivals()) rivals.put(rival.id(), rival.name());
		roster = new Roster(state.people(), state.fallen());
		errand = Errand.type(contract.kind()).make(this);
		errand.load(state.errand());
	}

	JobState state() {
		return new JobState(id, name, accepted, arrived, place, settled, helpers, saved(members), roster.people(), roster.fallen(), errand.save(), saved(rivals), disputed);
	}

	private static List<JobState.Member> saved(Map<UUID, String> some) {
		return some.entrySet().stream().map(one -> new JobState.Member(one.getKey(), one.getValue())).toList();
	}

	// ------------------------------------------------------------------------------------------------ what an errand may ask

	public ServerLevel level() {
		return level;
	}

	public Contract contract() {
		return contract;
	}

	/** Where it takes place: thought of from far away, exact from the first {@link Errand#tick} on. */
	public BlockPos place() {
		return place;
	}

	/** Whether one of them has been there. The rivals do not count. */
	public boolean isThere() {
		return arrived != ContractRules.NEVER;
	}

	/** Whether one of the rivals has been there. */
	public boolean isDisputed() {
		return disputed != ContractRules.NEVER;
	}

	/** Whether anybody has, of either side: nobody joins any more. */
	boolean isReached() {
		return isThere() || isDisputed();
	}

	/** The side of the rivals, whether there are any or not. */
	Side against() {
		return contract.side() == Side.HYDRA ? Side.SHIELD : Side.HYDRA;
	}

	public Roster roster() {
		return roster;
	}

	/** Whether anybody is on it to stop the others. */
	boolean isOpposed() {
		return !rivals.isEmpty();
	}

	/** How many players are on it, those who are away too. Without the rivals. */
	public int players() {
		return members.size();
	}

	/** Those who are in the game, wherever, dead or alive. Without the rivals. */
	public List<ServerPlayer> online() {
		return online(members);
	}

	/** Of the rivals. */
	List<ServerPlayer> rivals() {
		return online(rivals);
	}

	private List<ServerPlayer> online(Map<UUID, String> some) {
		List<ServerPlayer> all = new ArrayList<>();
		for (UUID one : some.keySet()) if (level.getServer().getPlayerList().getPlayer(one) instanceof ServerPlayer player) all.add(player);
		return all;
	}

	/** Both sides see something else than before. */
	void refresh() {
		online().forEach(Contracts::refresh);
		rivals().forEach(Contracts::refresh);
	}

	/** Those who are alive, in this world and that close to a place, whatever its height. */
	public List<ServerPlayer> near(BlockPos at, double distance) {
		return near(online(), at, distance);
	}

	/** Of the rivals. */
	List<ServerPlayer> rivalsNear(BlockPos at, double distance) {
		return near(rivals(), at, distance);
	}

	private List<ServerPlayer> near(List<ServerPlayer> some, BlockPos at, double distance) {
		return some.stream().filter(p -> p.level() == level && Stories.takesPart(p) && Math.hypot(p.getX() - at.getX() - 0.5, p.getZ() - at.getZ() - 0.5) <= distance).toList();
	}

	/** Somebody comes to the place, where nobody sees it. @param wanted see {@link Roster} @return null when that cannot be now: ask again later */
	public Mob send(EntityType<?> type, boolean wanted) {
		return send(type, wanted, place, STRAYS);
	}

	/** The same for another place, out in the open. */
	public Mob send(EntityType<?> type, boolean wanted, BlockPos post, int strays) {
		return level.isPositionEntityTicking(post) ? put(type, wanted, Sites.unseen(level, post), post, strays) : null;
	}

	/** Exactly there: whoever asks made sure that nobody sees it. @param at null for nobody @param post what they stay around */
	Mob put(EntityType<?> type, boolean wanted, Vec3 at, BlockPos post, int strays) {
		return make(type, at, post, strays) instanceof Mob one && bring(one, wanted) ? one : null;
	}

	/** Into the world and onto its list, or neither: whoever may not be there is not to be counted as fallen later. @return whether it is there */
	boolean bring(Entity one, boolean wanted) {
		refused = level.addFreshEntity(one) ? 0 : refused + 1;
		if (refused == 0) enlist(one, wanted);
		return refused == 0;
	}

	private Mob make(EntityType<?> type, Vec3 at, BlockPos post, int strays) {
		if (at == null || !(type.create(level, EntitySpawnReason.EVENT) instanceof Mob one)) return null;
		float yaw = level.getRandom().nextFloat() * 360;
		one.snapTo(at.x, at.y, at.z, yaw, 0);
		one.setYHeadRot(yaw);
		one.setYBodyRot(yaw);
		one.setPersistenceRequired();
		one.setHomeTo(post, strays);
		return one;
	}

	/** That one is there for this: gone when it is over. Whoever puts them there makes sure nobody sees them appear. */
	public void enlist(Entity one, boolean wanted) {
		roster.enlist(one.getUUID(), wanted, one.blockPosition().asLong());
		Crew.tag(level, one, id);
		Contracts.save(level);
	}

	/** Somebody who waits for the players of that side, or helps them: on nobody's list, and worth nothing to whoever kills them. It goes on without them. @param follows whether they go along with the players */
	Mob side(Side side, BlockPos post, int strays, boolean follows, Vec3 at) {
		Mob one = make(side == Side.HYDRA ? StoryEntities.HYDRA_RIFLEMAN : StoryEntities.SHIELD_AGENT, at, post, strays);
		if (one == null || !level.addFreshEntity(one)) return null;
		enlist(one, false);
		Crew.befriend(one, follows);
		return one;
	}

	/** Those who are there against the players, and loaded. Not whoever somebody has turned: they mind the others, and come back to it by themselves. */
	List<Mob> foes() {
		List<Mob> all = new ArrayList<>();
		for (Roster.Person person : roster.people()) if (level.getEntity(person.id()) instanceof Mob one && one.isAlive() && !Crew.isFriend(one) && MindControl.masterOf(one) == null) all.add(one);
		return all;
	}

	/** The one nearest to a place, or null. */
	ServerPlayer nearest(Vec3 at, double within) {
		return online().stream().filter(p -> p.level() == level && Stories.takesPart(p) && p.position().distanceTo(at) <= within).min(Comparator.comparingDouble(p -> p.position().distanceToSqr(at))).orElse(null);
	}

	/** The real place, a few steps from where it was thought to be. */
	void move(BlockPos exact) {
		place = exact;
		Contracts.save(level);
	}

	/** Everybody looks at it before anything is there: it is a little further, then. Only in the wild, and before anybody has arrived. */
	void elsewhere() {
		if (isThere() || !contract.where().equals(Contract.WILD) || !(Sites.wild(level, Vec3.atCenterOf(place), 60, 160, this) instanceof BlockPos other)) return;
		settled = false;
		move(other);
	}

	Errand errand() {
		return errand;
	}

	// ------------------------------------------------------------------------------------------------ its course

	/** @return false once it is over */
	boolean tick() {
		if (over) return false;
		for (ServerPlayer player : online()) if (Sides.side(player) != contract.side()) {
			members.remove(player.getUUID());
			player.sendOverlayMessage(Component.translatable("message.mcu.contract.left_side"));
			Contracts.refresh(player);
		}
		for (ServerPlayer player : rivals()) if (!SideRules.areFoes(contract.side(), Sides.side(player))) {
			rivals.remove(player.getUUID());
			player.sendOverlayMessage(Component.translatable("message.mcu.contract.left_side"));
			Contracts.refresh(player);
		}
		if (members.isEmpty()) return givenUp();
		// They are gone without a fight: that is not a victory.
		if (level.getDifficulty() == Difficulty.PEACEFUL && Errand.type(contract.kind()).fights()) return fail("peaceful");
		if (ContractRules.isLate(accepted, arrived, level.getGameTime())) return fail("late");
		boolean second = level.getGameTime() % 20 == 0;
		if (!settled) {
			// Whoever comes fast is not long out of sight.
			if (level.getGameTime() % 5 == 0) settle();
		} else {
			if (second) watch();
			if (second && errand.ready()) {
				if (!isThere() && isReached(online())) arrive();
				if (!isDisputed() && isReached(rivals())) dispute();
			}
			errand.tick();
			help();
			if (errand.stopped() && isDisputed() && !rivals.isEmpty()) {
				// As for the others: one of them has to be alive to be paid, if any is in the game.
				List<ServerPlayer> all = rivals();
				if (all.isEmpty() || all.stream().anyMatch(Stories::takesPart)) return stopped();
				return true;
			}
			if (errand.lost() || refused >= REFUSED) return fail("lost");
			if (isThere() && errand.finished() && online().stream().anyMatch(Stories::takesPart)) return done();
		}
		if (second) Contracts.save(level);
		return true;
	}

	private void settle() {
		if (!level.isPositionEntityTicking(place)) return;
		if (contract.where().equals(Contract.WILD)) {
			BlockPos ground = Sites.ground(level, place);
			if (ground == null) {
				// No ground there after all, or something goes on: a little further, not to have come for nothing.
				if (++looked % GROUNDS == 0 && Sites.wild(level, Vec3.atCenterOf(place), 60, 160, this) instanceof BlockPos other) place = other;
				return;
			}
			place = ground;
		}
		settled = true;
	}

	/** Whether one of those is where it takes place, or where what it is about was brought since. */
	private boolean isReached(List<ServerPlayer> some) {
		return !near(some, place, ContractRules.REACHED).isEmpty() || !near(some, errand.heart(), ContractRules.REACHED).isEmpty();
	}

	private void arrive() {
		arrived = level.getGameTime();
		if (near(place, ContractRules.REACHED).stream().anyMatch(p -> ContractRules.isOpen(ContractRules.RANKS - 1, Sides.of(p).trust()))) helpers = ContractRules.helpers(contract.side());
		errand.arrive();
		Contracts.save(level);
		tell(online(), title(), Component.translatable(errand.task(), errand.count(), errand.total()), Alert.HOSTILE, SoundEvents.RAID_HORN.value());
		refresh();
	}

	/** A rival is there: from then on there is more to win, and to lose. */
	private void dispute() {
		disputed = level.getGameTime();
		Contracts.save(level);
		tell(rivals(), title(), Component.translatable(errand.rivalTask(), errand.count(), errand.total()), Alert.HOSTILE, SoundEvents.RAID_HORN.value());
		tell(online(), title(), Component.translatable("alert.mcu.contract.disputed"), Alert.HOSTILE, SoundEvents.RAID_HORN.value());
		refresh();
	}

	/** Those of their side whom they are trusted with, out of sight; from then on they go where the players go. */
	private void help() {
		if (level.getGameTime() % 5 != 0) return;
		ServerPlayer with = nearest(Vec3.atCenterOf(place), 64);
		if (with == null) return;
		if (helpers > 0 && Sites.unseen(level, with.blockPosition(), 0, Math.PI, 14, 60) instanceof Vec3 at) {
			// Counted first: the job is saved as they come. And once: it goes on without whoever may not.
			helpers--;
			side(contract.side(), with.blockPosition(), 8, true, at);
		}
		if (level.getGameTime() % 20 != 0) return;
		for (Roster.Person person : roster.people()) {
			if (level.getEntity(person.id()) instanceof Mob one && Crew.follows(one) && nearest(one.position(), 96) instanceof ServerPlayer near) Crew.goAlong(level, one, near);
		}
	}

	/** Where they all are, and whether one vanished. */
	private void watch() {
		for (Roster.Person person : roster.people()) {
			Entity one = level.getEntity(person.id());
			BlockPos last = BlockPos.of(person.at());
			if (one != null) {
				missing.remove(person.id());
				roster.seen(person.id(), one.blockPosition().asLong());
			} else if (level.isPositionEntityTicking(last) && level.areEntitiesLoaded(ChunkPos.pack(last)) && missing.merge(person.id(), 1, Integer::sum) >= MISSING) fell(person.id());
		}
	}

	void fell(UUID one) {
		missing.remove(one);
		if (!roster.has(one)) return;
		roster.fell(one);
		errand.fell(one);
		Contracts.save(level);
		refresh();
	}

	// ------------------------------------------------------------------------------------------------ the players

	void join(ServerPlayer player) {
		members.put(player.getUUID(), player.getGameProfile().name());
		Alerts.send(player, alert(title(), Component.translatable(Contract.key(name) + ".brief"), Alert.NEWS, SoundEvents.BOOK_PAGE_TURN));
	}

	/** To stop it. */
	void oppose(ServerPlayer player) {
		rivals.put(player.getUUID(), player.getGameProfile().name());
		Alerts.send(player, alert(title(), Component.translatable(Contract.rivalKey(contract)), Alert.NEWS, SoundEvents.BOOK_PAGE_TURN));
	}

	/** Without the rivals. */
	boolean has(UUID player) {
		return members.containsKey(player);
	}

	boolean isRival(UUID player) {
		return rivals.containsKey(player);
	}

	/** On whichever side. */
	boolean isOn(UUID player) {
		return has(player) || isRival(player);
	}

	/** Of their own will. The last one ends it; the rivals never do. */
	void leave(ServerPlayer player) {
		rivals.remove(player.getUUID());
		members.remove(player.getUUID());
		if (members.isEmpty()) givenUp();
	}

	UUID id() {
		return id;
	}

	String name() {
		return name;
	}

	long accepted() {
		return accepted;
	}

	long arrived() {
		return arrived;
	}

	/** @param player one of those who are on it */
	ContractView.Current view(ServerPlayer player) {
		boolean rival = isRival(player.getUUID());
		return new ContractView.Current(name, rival ? isDisputed() : isThere(), rival ? errand.rivalGoal() : errand.goal(), rival ? errand.rivalTask() : errand.task(), errand.count(), errand.total(),
				List.copyOf((rival ? rivals : members).values()), ContractRules.until(accepted, arrived), rival);
	}

	private Component title() {
		return Component.translatable(Contract.key(name));
	}

	private static Alert alert(Component title, Component text, int colour, SoundEvent sound) {
		return new Alert(title, text, colour, sound, 100);
	}

	private void tell(List<ServerPlayer> some, Component title, Component text, int colour, SoundEvent sound) {
		for (ServerPlayer player : some) Alerts.send(player, alert(title, text, colour, sound));
	}

	// ------------------------------------------------------------------------------------------------ its end

	/** Paid to those who are there to be: whoever is dead or away did not come back in time. @return false */
	boolean done() {
		return won(online(), rivals(), "done");
	}

	/** The same for the rivals, who kept the others from it. @return false */
	boolean stopped() {
		return won(rivals(), online(), "stopped");
	}

	/** @param how the end of what the winners are told */
	private boolean won(List<ServerPlayer> winners, List<ServerPlayer> others, String how) {
		boolean disputed = isDisputed();
		end();
		List<Mission.Reward> rewards = contract.rewards().stream().map(one -> new Mission.Reward(one.item(), ContractRules.items(one.count(), disputed))).toList();
		for (ServerPlayer player : winners) {
			if (!Stories.takesPart(player)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.contract.missed"));
				continue;
			}
			Stories.reward(player, rewards, ContractRules.experience(contract.experience(), disputed, true));
			Sides.trust(player, ContractRules.trusted(disputed));
			Contracts.refresh(player);
			Alerts.send(player, alert(Component.translatable("alert.mcu.contract." + how), disputed ? Component.translatable("alert.mcu.contract.won", title()) : title(), Alert.NEWS, SoundEvents.PLAYER_LEVELUP));
		}
		// Often dead at that moment: that takes nothing from them.
		for (ServerPlayer player : others) {
			if (!player.isSpectator()) Stories.reward(player, List.of(), ContractRules.experience(contract.experience(), disputed, false));
		}
		tell(others, Component.translatable("alert.mcu.contract.failed"), Component.translatable("alert.mcu.contract.failed.faster", title()), Alert.HOSTILE, SoundEvents.BEACON_DEACTIVATE);
		return false;
	}

	/** None of those it was given to is left: the rivals who came have won, the others came for nothing. @return false */
	private boolean givenUp() {
		if (over) return false;
		if (isDisputed() && !rivals.isEmpty()) return stopped();
		tell(rivals(), Component.translatable("alert.mcu.contract.over"), Component.translatable("alert.mcu.contract.over.text", title()), Alert.NEWS, SoundEvents.BOOK_PAGE_TURN);
		return end();
	}

	/** @param why the end of what is told */
	private boolean fail(String why) {
		for (List<ServerPlayer> some : List.of(online(), rivals())) {
			tell(some, Component.translatable("alert.mcu.contract.failed"), Component.translatable("alert.mcu.contract.failed." + why, title()), Alert.HOSTILE, SoundEvents.BEACON_DEACTIVATE);
		}
		return end();
	}

	/** Nobody is paid. Its people find out by themselves: see {@link Crew}. @return false */
	boolean end() {
		if (over) return false;
		over = true;
		List<ServerPlayer> all = online();
		all.addAll(rivals());
		errand.clean();
		members.clear();
		rivals.clear();
		Contracts.forget(this);
		all.forEach(Contracts::refresh);
		return false;
	}
}
