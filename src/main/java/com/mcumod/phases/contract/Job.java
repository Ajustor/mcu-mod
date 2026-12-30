package com.mcumod.phases.contract;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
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

/** One contract that goes on: who is on it, where, for how long still. What there is to do is for its {@link Errand} to say. */
public final class Job {

	/** Seconds somebody may be nowhere to be found, though the land where they were is there, before they count as gone. */
	private static final int MISSING = 45;
	/** Looks for level ground that many times before going elsewhere. */
	private static final int GROUNDS = 30;
	/** How far its people stray from it. */
	private static final int STRAYS = 10;

	private final ServerLevel level;
	private final UUID id;
	private final String name;
	private final Contract contract;
	private final long accepted;
	private final Map<UUID, String> members = new LinkedHashMap<>();
	private final Roster roster;
	private final Errand errand;
	private final Map<UUID, Integer> missing = new HashMap<>();
	private BlockPos place;
	private boolean settled, over;
	private long arrived = ContractRules.NEVER;
	private int looked, helpers;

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
		place = state.place();
		settled = state.settled();
		helpers = state.helpers();
		for (JobState.Member member : state.members()) members.put(member.id(), member.name());
		roster = new Roster(state.people(), state.fallen());
		errand = Errand.type(contract.kind()).make(this);
		errand.load(state.errand());
	}

	JobState state() {
		return new JobState(id, name, accepted, arrived, place, settled, helpers, members.entrySet().stream().map(one -> new JobState.Member(one.getKey(), one.getValue())).toList(),
				roster.people(), roster.fallen(), errand.save());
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

	/** Whether one of them has been there. */
	public boolean isThere() {
		return arrived != ContractRules.NEVER;
	}

	public Roster roster() {
		return roster;
	}

	/** How many players are on it, those who are away too. */
	public int players() {
		return members.size();
	}

	/** Those who are in the game, wherever, dead or alive. */
	public List<ServerPlayer> online() {
		List<ServerPlayer> all = new ArrayList<>();
		for (UUID one : members.keySet()) if (level.getServer().getPlayerList().getPlayer(one) instanceof ServerPlayer player) all.add(player);
		return all;
	}

	/** Those who are alive, in this world and that close to a place, whatever its height. */
	public List<ServerPlayer> near(BlockPos at, double distance) {
		return online().stream().filter(p -> p.level() == level && Stories.takesPart(p) && Math.hypot(p.getX() - at.getX() - 0.5, p.getZ() - at.getZ() - 0.5) <= distance).toList();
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
		if (at == null || !(type.create(level, EntitySpawnReason.EVENT) instanceof Mob one)) return null;
		float yaw = level.getRandom().nextFloat() * 360;
		one.snapTo(at.x, at.y, at.z, yaw, 0);
		one.setYHeadRot(yaw);
		one.setYBodyRot(yaw);
		one.setPersistenceRequired();
		one.setHomeTo(post, strays);
		enlist(one, wanted);
		level.addFreshEntity(one);
		return one;
	}

	/** That one is there for this: gone when it is over. Whoever puts them there makes sure nobody sees them appear. */
	public void enlist(Entity one, boolean wanted) {
		roster.enlist(one.getUUID(), wanted, one.blockPosition().asLong());
		Crew.tag(level, one, id);
		Contracts.save(level);
	}

	/** Somebody of the side it is for: on nobody's list, and worth nothing to whoever kills them. @param follows whether they go along with the players */
	Mob side(BlockPos post, int strays, boolean follows, Vec3 at) {
		Mob one = put(contract.side() == Side.HYDRA ? StoryEntities.HYDRA_RIFLEMAN : StoryEntities.SHIELD_AGENT, false, at, post, strays);
		if (one != null) Crew.befriend(one, follows);
		return one;
	}

	/** Those who are there against the players, and loaded. */
	List<Mob> foes() {
		List<Mob> all = new ArrayList<>();
		for (Roster.Person person : roster.people()) if (level.getEntity(person.id()) instanceof Mob one && one.isAlive() && !Crew.isFriend(one)) all.add(one);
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
		if (members.isEmpty()) return end();
		// They are gone without a fight: that is not a victory.
		if (level.getDifficulty() == Difficulty.PEACEFUL && Errand.type(contract.kind()).fights()) return fail("peaceful");
		if (ContractRules.isLate(accepted, arrived, level.getGameTime())) return fail("late");
		boolean second = level.getGameTime() % 20 == 0;
		if (!settled) {
			// Whoever comes fast is not long out of sight.
			if (level.getGameTime() % 5 == 0) settle();
		} else {
			if (second) watch();
			if (second && !isThere() && errand.ready() && !near(place, ContractRules.REACHED).isEmpty()) arrive();
			errand.tick();
			help();
			if (errand.lost()) return fail("lost");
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

	private void arrive() {
		arrived = level.getGameTime();
		if (near(place, ContractRules.REACHED).stream().anyMatch(p -> ContractRules.isOpen(ContractRules.RANKS - 1, Sides.of(p).trust()))) helpers = ContractRules.helpers(contract.side());
		errand.arrive();
		Contracts.save(level);
		tell(title(), Component.translatable(errand.task(), errand.count(), errand.total()), Alert.HOSTILE, SoundEvents.RAID_HORN.value());
		online().forEach(Contracts::refresh);
	}

	/** Those of their side whom they are trusted with, out of sight; from then on they go where the players go. */
	private void help() {
		if (level.getGameTime() % 5 != 0) return;
		ServerPlayer with = nearest(Vec3.atCenterOf(place), 64);
		if (with == null) return;
		if (helpers > 0) {
			// Counted first: the job is saved as they come.
			helpers--;
			if (side(with.blockPosition(), 8, true, Sites.unseen(level, with.blockPosition(), 0, Math.PI, 14, 60)) == null) helpers++;
		}
		if (level.getGameTime() % 20 != 0) return;
		for (Roster.Person person : roster.people()) {
			if (level.getEntity(person.id()) instanceof Mob one && Crew.follows(one) && nearest(one.position(), 96) instanceof ServerPlayer near) one.setHomeTo(near.blockPosition(), 8);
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
		online().forEach(Contracts::refresh);
	}

	// ------------------------------------------------------------------------------------------------ the players

	void join(ServerPlayer player) {
		members.put(player.getUUID(), player.getGameProfile().name());
		Alerts.send(player, alert(title(), Component.translatable(Contract.key(name) + ".brief"), Alert.NEWS, SoundEvents.BOOK_PAGE_TURN));
	}

	boolean has(UUID player) {
		return members.containsKey(player);
	}

	/** Of their own will. The last one ends it. */
	void leave(ServerPlayer player) {
		members.remove(player.getUUID());
		if (members.isEmpty()) end();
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

	ContractView.Current view() {
		return new ContractView.Current(name, isThere(), errand.goal(), errand.task(), errand.count(), errand.total(), List.copyOf(members.values()), ContractRules.until(accepted, arrived));
	}

	private Component title() {
		return Component.translatable(Contract.key(name));
	}

	private static Alert alert(Component title, Component text, int colour, SoundEvent sound) {
		return new Alert(title, text, colour, sound, 100);
	}

	private void tell(Component title, Component text, int colour, SoundEvent sound) {
		for (ServerPlayer player : online()) Alerts.send(player, alert(title, text, colour, sound));
	}

	// ------------------------------------------------------------------------------------------------ its end

	/** Paid to those who are there to be: whoever is dead or away did not come back in time. @return false */
	boolean done() {
		List<ServerPlayer> all = online();
		end();
		for (ServerPlayer player : all) {
			if (!Stories.takesPart(player)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.contract.missed"));
				continue;
			}
			Stories.reward(player, contract.rewards(), contract.experience());
			Sides.trust(player, 1);
			Contracts.refresh(player);
			Alerts.send(player, alert(Component.translatable("alert.mcu.contract.done"), title(), Alert.NEWS, SoundEvents.PLAYER_LEVELUP));
		}
		return false;
	}

	/** @param why the end of what is told */
	private boolean fail(String why) {
		tell(Component.translatable("alert.mcu.contract.failed"), Component.translatable("alert.mcu.contract.failed." + why, title()), Alert.HOSTILE, SoundEvents.BEACON_DEACTIVATE);
		return end();
	}

	/** Nobody is paid. Its people find out by themselves: see {@link Crew}. @return false */
	boolean end() {
		if (over) return false;
		over = true;
		List<ServerPlayer> all = online();
		errand.clean();
		members.clear();
		Contracts.forget(this);
		all.forEach(Contracts::refresh);
		return false;
	}
}
