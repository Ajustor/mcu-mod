package com.mcumod.phases.stark.jarvis;

import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.stark.platform.SuitRingBlockEntity;
import com.mcumod.phases.stark.platform.SuitRingBlock;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.jarvis.Fixing.Joint;
import com.mcumod.phases.stark.jarvis.Roster.Entry;
import com.mcumod.phases.stark.jarvis.Roster.Found;
import com.mcumod.phases.stark.jarvis.talk.AlertBook;
import com.mcumod.phases.stark.jarvis.talk.Departures;
import com.mcumod.phases.stark.jarvis.talk.Routines;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineBlock;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.power.CableNetworks.Reach;
import com.mcumod.phases.stark.power.MachineBuffer;
import com.mcumod.phases.stark.station.PodStationBlock;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mcumod.phases.wakanda.dome.BaseDomeBlockEntity;
import com.mcumod.phases.wakanda.dome.BaseDomeRules;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

/**
 * The assistant of a base: whose it is, who else it listens to, and what is on its network. Everything others do with a base goes through here,
 * and is looked at again whoever asks: the right, the distance, the current, and whether the thing is really there. Server side only.
 */
public class JarvisServerBlockEntity extends BlockEntity implements MachineBuffer.Owner {

	/** Put there by a command: nobody's until somebody uses it. */
	private static final UUID NOBODY = new UUID(0, 0);
	/** Ticks between two words to its devices. */
	private static final int HEED = 10;
	/** Blocks beyond one's reach from which its screen is still listened to. */
	static final double REACH = 4;

	private UUID owner = NOBODY;
	private String ownerName = "";
	private List<Friend> friends = List.of();
	private String assistant = JarvisRules.ASSISTANTS.getFirst();
	/** Game time at which it was put there; -1 until it has ticked once. */
	private long since = -1;

	private final MachineBuffer power = new MachineBuffer(StarkPower.JARVIS_CAPACITY, this::saved);
	private final Reserve reserve = new Reserve();
	private final Roster roster = new Roster();
	private final Troubles troubles = new Troubles();
	private final Routines routines = new Routines(this::saved);
	private final Departures departures = new Departures(routines, this::saved);
	private final AlertBook alerts = new AlertBook(this::saved);

	/** The older server that has this network; null if this one has it. */
	private BlockPos older;
	/** What the roster was made from: nothing is looked at again for as long as it is the same. */
	private Set<Reach> reaches;
	private boolean edge;
	private int changes;
	private long ticked = -1;

	public JarvisServerBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.JARVIS_SERVER_ENTITY, pos, state);
	}

	/** Its sockets are at the back and on both sides of the lower half. */
	public static void register() {
		EnergyStorage.SIDED.registerForBlockEntity((server, side) -> side == null || server.takes(side) ? server.power : null, StarkBlocks.JARVIS_SERVER_ENTITY);
	}

	private boolean takes(Direction side) {
		return side.getAxis().isHorizontal() && side != getBlockState().getValue(JarvisServerBlock.FACING);
	}

	@Override
	public MachineBuffer power() {
		return power;
	}

	private ServerLevel here() {
		return (ServerLevel) level;
	}

	// ------------------------------------------------------------------------------------------------ whose it is

	public UUID owner() {
		return owner;
	}

	public String ownerName() {
		return ownerName;
	}

	public List<Friend> friends() {
		return friends;
	}

	/** The id of who is in it, one of {@link JarvisRules#ASSISTANTS}. */
	public String assistant() {
		return assistant;
	}

	/** What it does when a name is said. */
	public Routines routines() {
		return routines;
	}

	/** What it does when the pod of one of its stations leaves, or comes home. */
	public Departures departures() {
		return departures;
	}

	/** What it has told by itself, and what waits for somebody to be there. */
	public AlertBook alerts() {
		return alerts;
	}

	void belongTo(ServerPlayer player) {
		owner = player.getUUID();
		ownerName = player.getPlainTextName();
		saved();
	}

	public Right right(Player player) {
		return JarvisRules.right(owner, friends, player.getUUID(), BaseDomes.isOperator(player));
	}

	/** Whether the suits listen to that player when only this server hears them. */
	public boolean commandsSuits(Player player) {
		return JarvisRules.commandsSuits(owner, player.getUUID());
	}

	/** Why that player may not have that done; null if they may. */
	public Answer refuses(ServerPlayer player, Right needed) {
		if (right(player).ordinal() < needed.ordinal() || !player.isAlive() || player.isSpectator()) return Answer.NOT_ALLOWED;
		return speaker(player) != null || isWithinReach(player) || isPlugged(player) ? null : Answer.TOO_FAR;
	}

	boolean isWithinReach(Player player) {
		return player.level() == level && (player.isWithinBlockInteractionRange(worldPosition, REACH) || player.isWithinBlockInteractionRange(worldPosition.above(), REACH));
	}

	// ------------------------------------------------------------------------------------------------ how it is doing

	public ServerState state() {
		return older != null ? ServerState.SECOND : reserve.state();
	}

	/** It listens, reads and obeys. Not in land that is loaded but where nothing moves. */
	public boolean works() {
		return state().works() && ticked >= 0 && level.getGameTime() - ticked <= 2;
	}

	/** Ticks it could last without current. */
	public int reserve() {
		return reserve.left();
	}

	/** Where the older server is that has this network; null if this one has it. */
	public BlockPos older() {
		return older;
	}

	/** Relays and sensors it had no room for. */
	public int leftOut() {
		return roster.left();
	}

	private Answer down() {
		return older != null ? Answer.SECOND : works() ? null : Answer.NO_CURRENT;
	}

	void tick(ServerLevel here) {
		long now = here.getGameTime();
		if (ticked < 0) JarvisBases.came(here, this);
		ticked = now;
		if (since < 0) {
			since = now;
			saved();
			JarvisBases.changed(here); // another one may have to know which of them came first
		}
		long turn = now + (worldPosition.asLong() & 0xFF);
		if (reaches == null || turn % JarvisRules.LOOK == 0) look();
		if (older == null) live(here);
		if (turn % HEED == 0) heed();
		if (turn % JarvisRules.ROUND == 0) round();
	}

	private void live(ServerLevel here) {
		int before = reserve.left();
		Reserve.Turn turn = reserve.tick(power.getAmount());
		power.use(turn.used());
		if (turn.used() > 0 || before != reserve.left()) saved();
		light();
		switch (turn.event()) {
			case STARTED -> JarvisBases.ALERT.invoker().alert(this, new JarvisAlert(JarvisAlert.ON_RESERVE, worldPosition, null, Reading.NOTHING));
			case OUT, BACK -> {
				heed();
				round();
				here.playSound(null, worldPosition, turn.event() == Reserve.Event.BACK ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.35f, 1.7f);
			}
			case NONE -> {
			}
		}
	}

	private void light() {
		BlockState to = getBlockState().setValue(JarvisServerBlock.STATE, JarvisServerBlock.Lamps.of(state()));
		if (to != getBlockState()) level.setBlock(worldPosition, to, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	// ------------------------------------------------------------------------------------------------ what is on its network

	/** The older server has all of it: this one knows of nothing. */
	public List<Device> devices() {
		look();
		return older != null ? List.of() : roster.entries().stream().filter(entry -> entry.kind() != DeviceKind.SERVER).map(Entry::device).toList();
	}

	/** What stands there, if it is on this network; null otherwise. */
	public Device device(BlockPos pos) {
		return devices().stream().filter(device -> device.pos().equals(pos)).findFirst().orElse(null);
	}

	/** The relay or the sensor of that name, however it is written; null if none. */
	public Device named(String name) {
		look();
		Entry entry = older != null ? null : roster.named(name);
		return entry == null ? null : entry.device();
	}

	/** Whether a device there is one of its own. */
	boolean has(BlockPos pos) {
		return older == null && roster.at(pos) != null;
	}

	/** The block entity of a device that is there. */
	private JarvisDeviceBlockEntity there(BlockPos pos) {
		return CableNetworks.isThere(level, pos) && level.getBlockEntity(pos) instanceof JarvisDeviceBlockEntity device && !device.isRemoved() ? device : null;
	}

	/** Whatever its owner gives a name to there. */
	private NamedMachine hasName(BlockPos pos) {
		return CableNetworks.isThere(level, pos) && level.getBlockEntity(pos) instanceof NamedMachine machine ? machine : null;
	}

	private void look() {
		ServerLevel here = here();
		Set<Reach> now = new HashSet<>();
		boolean beyond = false;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (!takes(side)) continue;
			BlockPos cable = worldPosition.relative(side);
			if (!CableNetworks.isThere(here, cable)) beyond = true;
			else if (CableNetworks.reach(here, cable) instanceof Reach reach) now.add(reach);
		}
		int changed = JarvisBases.changes(here);
		if (now.equals(reaches) && beyond == edge && changed == changes) return;
		reaches = now;
		edge = beyond;
		changes = changed;
		search(here);
	}

	private void search(ServerLevel here) {
		Map<BlockPos, Found> found = new LinkedHashMap<>();
		Set<BlockPos> servers = new HashSet<>(Set.of(worldPosition));
		for (Reach reach : reaches) {
			for (BlockPos machine : reach.machines()) {
				if (machine.equals(worldPosition) || !CableNetworks.isThere(here, machine)) continue;
				BlockEntity there = here.getBlockEntity(machine);
				if (SuitPlatformBlock.of(here, machine) instanceof SuitPlatformBlockEntity platform) found.put(platform.getBlockPos(), new Found(DeviceKind.PLATFORM, machine, platform.name(), 0));
				else if (SuitRingBlock.of(here, machine) instanceof SuitRingBlockEntity ring) found.put(ring.getBlockPos(), new Found(DeviceKind.RING, machine, ring.name(), 0));
				else if (PodStationBlock.of(here, machine) instanceof PodStationBlockEntity ramp) found.put(ramp.getBlockPos(), new Found(DeviceKind.POD_STATION, machine, "", 0));
				else if (ProductionLineBlock.of(here, machine) instanceof ProductionLineBlockEntity line) found.put(line.getBlockPos(), new Found(DeviceKind.LINE, machine, "", 0));
				else if (there instanceof WorkshopBlockEntity) found.put(machine, new Found(DeviceKind.WORKSHOP, machine, "", 0));
				else if (there instanceof SuitStationBlockEntity) found.put(machine, new Found(DeviceKind.STATION, machine, "", 0));
				else if (there instanceof JarvisServerBlockEntity server) {
					servers.add(machine);
					found.put(machine, new Found(DeviceKind.SERVER, machine, "", server.since < 0 ? here.getGameTime() : server.since));
				}
			}
		}
		Set<BlockPos> places = new LinkedHashSet<>(JarvisBases.devices(here));
		roster.entries().forEach(entry -> places.add(entry.pos()));
		for (BlockPos pos : places) {
			if (!(there(pos) instanceof JarvisDeviceBlockEntity device)) continue;
			Joint joint = Wiring.joint(here, device);
			if (isMine(here, joint, servers)) found.put(pos, new Found(device.kind(), joint.at(), device.name(), 0));
		}
		Map<BlockPos, Found> nearest = new LinkedHashMap<>();
		found.entrySet().stream().sorted(Comparator.comparingDouble((Map.Entry<BlockPos, Found> one) -> one.getKey().distSqr(worldPosition)).thenComparingLong(one -> one.getKey().asLong()))
				.forEach(one -> nearest.put(one.getKey(), one.getValue()));

		List<Entry> before = roster.entries();
		Map<BlockPos, String> renamed = roster.update(nearest, entry -> maybe(here, entry, servers));
		JarvisRules.Claim holder = roster.holder(new JarvisRules.Claim(worldPosition, since));
		older = holder.pos().equals(worldPosition) ? null : holder.pos();
		if (older == null) renamed.forEach((pos, name) -> {
			if (hasName(pos) instanceof NamedMachine device) device.rename(name);
		});
		for (Entry entry : before) {
			if ((older != null || roster.at(entry.pos()) == null) && there(entry.pos()) instanceof JarvisDeviceBlockEntity device) device.leave(worldPosition);
		}
		troubles.keep(pos -> roster.at(pos) != null);
		departures.keep(pos -> !here.isLoaded(pos) || here.getBlockEntity(pos) instanceof PodStationBlockEntity); // off the network for a moment, it keeps what it starts
		light();
		heed();
		saved();
	}

	private boolean isMine(ServerLevel here, Joint joint, Set<BlockPos> servers) {
		return switch (joint.kind()) {
			case CABLE -> CableNetworks.reach(here, joint.at()) instanceof Reach reach && reaches.contains(reach);
			case SERVER -> servers.contains(joint.at());
			case NONE, UNSURE -> false;
		};
	}

	/** The network goes on where nothing is loaded. */
	private boolean isOpen() {
		return edge || reaches.stream().anyMatch(Reach::open);
	}

	/** Something it knew is not reached. Cut off, gone, or only out of sight? */
	private boolean maybe(ServerLevel here, Entry entry, Set<BlockPos> servers) {
		BlockPos via = entry.via();
		if (CableNetworks.isThere(here, entry.pos())) {
			BlockEntity there = here.getBlockEntity(entry.pos());
			if (there instanceof JarvisDeviceBlockEntity device) {
				Joint joint = Wiring.joint(here, device);
				if (device.kind() != entry.kind() || joint.kind() == Fixing.Kind.NONE) return false;
				if (joint.kind() != Fixing.Kind.UNSURE) via = joint.at();
			} else if (!switch (entry.kind()) {
				case STATION -> there instanceof SuitStationBlockEntity && !(there instanceof PodStationBlockEntity);
				case POD_STATION -> there instanceof PodStationBlockEntity;
				case PLATFORM -> there instanceof SuitPlatformBlockEntity;
				case RING -> there instanceof SuitRingBlockEntity;
				case LINE -> there instanceof ProductionLineBlockEntity;
				case WORKSHOP -> there instanceof WorkshopBlockEntity;
				case SERVER -> there instanceof JarvisServerBlockEntity;
				case SPEAKER, RELAY, SENSOR -> false;
			}) return false;
		}
		if (!CableNetworks.isThere(here, via)) return isOpen();
		if (servers.contains(via)) return true;
		if (CableNetworks.reach(here, via) instanceof Reach reach) return reaches.contains(reach) || isOpen() && reach.open();
		return isOpen() && Wiring.isOpen(here, via); // a machine: by the cables around it
	}

	/** Tells its devices that it is there. */
	private void heed() {
		if (older != null) return;
		boolean works = works();
		for (Entry entry : roster.entries()) if (entry.here() && there(entry.pos()) instanceof JarvisDeviceBlockEntity device) device.heed(worldPosition, works);
	}

	/** It was taken away: they need not wait to know it. */
	private void letGo() {
		for (Entry entry : roster.entries()) if (there(entry.pos()) instanceof JarvisDeviceBlockEntity device) device.leave(worldPosition);
	}

	// ------------------------------------------------------------------------------------------------ what it hears and says

	private Vec3 mouth() {
		return Vec3.atBottomCenterOf(worldPosition).add(0, 1, 0);
	}

	/** The nearest of its speakers that hears that player, itself being one; null if none does. Whether they may be listened to is another matter. */
	public BlockPos speaker(Player player) {
		if (!works() || player.level() != level) return null;
		look();
		if (older != null) return null;
		Vec3 who = player.getEyePosition();
		BlockPos nearest = JarvisRules.hears(mouth(), who) ? worldPosition : null;
		double best = nearest == null ? Double.MAX_VALUE : mouth().distanceToSqr(who);
		for (Entry entry : roster.entries()) {
			if (entry.kind() != DeviceKind.SPEAKER || !entry.here()) continue;
			Vec3 at = Vec3.atCenterOf(entry.pos());
			if (!JarvisRules.hears(at, who) || at.distanceToSqr(who) >= best) continue;
			nearest = entry.pos();
			best = at.distanceToSqr(who);
		}
		return nearest;
	}

	/** Its owner, in a synthetic body: one machine speaks to the other, however far. */
	boolean isPlugged(Player player) {
		if (!SyntheticBody.is(player) || !owner.equals(player.getUUID()) || !works()) return false;
		look();
		return older == null;
	}

	/** Shows that this speaker speaks, for so many ticks. */
	public void speak(BlockPos speaker, int ticks) {
		if (works() && has(speaker) && there(speaker) instanceof JarvisSpeakerBlockEntity one) one.speak(ticks);
	}

	Hearing hearing(Player player, BlockPos speaker) {
		return new Hearing(worldPosition, speaker, assistant, commandsSuits(player), roster.entries().stream().anyMatch(entry -> entry.kind() == DeviceKind.WORKSHOP), roster.entries().stream().map(Entry::name).filter(name -> !name.isEmpty()).limit(JarvisRules.DEVICES).toList());
	}

	// ------------------------------------------------------------------------------------------------ reading

	/** What that sensor or that station says at this very moment. Who may know is up to the caller: see {@link #refuses}. */
	public Reading read(BlockPos pos) {
		look();
		if (!works()) return Reading.OFF;
		Entry entry = roster.at(pos);
		return entry == null || !entry.kind().isRead() ? Reading.NOTHING : read(entry);
	}

	private Reading read(Entry entry) {
		if (!entry.here() || !CableNetworks.isThere(level, entry.pos())) return Reading.UNKNOWN;
		if (entry.kind().holdsSuit() || entry.kind() == DeviceKind.WORKSHOP) return Probes.read(here(), entry.pos(), null);
		return there(entry.pos()) instanceof JarvisSensorBlockEntity sensor ? sensor.read(here()) : Reading.UNKNOWN;
	}

	/** Looks at everything, and tells what has just gone wrong. */
	private void round() {
		if (!works()) return;
		Set<List<Object>> said = new HashSet<>();
		for (Entry entry : roster.entries()) {
			if (!entry.kind().isRead()) continue;
			Reading reading = read(entry);
			BlockPos source = entry.pos();
			if (there(entry.pos()) instanceof JarvisSensorBlockEntity sensor) {
				sensor.sensed(reading);
				source = Wiring.machine(here(), sensor.source());
			}
			if (!reading.isKnown()) continue;
			for (Identifier what : troubles.look(entry.pos(), reading.troubles())) {
				// A machine may be seen by several sensors.
				if (said.add(List.of(what, source))) JarvisBases.ALERT.invoker().alert(this, new JarvisAlert(what, source, entry.device(), reading));
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ orders

	/** Has a relay do that. For whoever may command. */
	public Answer command(ServerPlayer player, BlockPos pos, RelayCommand command) {
		Answer refused = refuses(player, Right.COMMAND);
		return refused != null ? refused : relay(pos, true, relay -> relay.obey(command));
	}

	/** The same by itself, with the rights of its owner. */
	public Answer command(BlockPos pos, RelayCommand command) {
		return relay(pos, true, relay -> relay.obey(command));
	}

	private Answer relay(BlockPos pos, boolean needsCurrent, java.util.function.Predicate<JarvisRelayBlockEntity> what) {
		look();
		if (older != null || needsCurrent && !works()) return down();
		Entry entry = roster.at(pos);
		if (entry == null || entry.kind() != DeviceKind.RELAY) return Answer.GONE;
		if (!entry.here() || !(there(pos) instanceof JarvisRelayBlockEntity relay)) return Answer.NOT_LOADED;
		return what.test(relay) ? Answer.DONE : Answer.ALREADY;
	}

	/** How a relay works from now on. This and what follows is for whoever manages the base, and needs no current. */
	public Answer setMode(ServerPlayer player, BlockPos pos, RelayMode mode) {
		Answer refused = refuses(player, Right.MANAGE);
		return refused != null ? refused : relay(pos, false, relay -> relay.become(relay.signal().with(mode)));
	}

	/** The next routine, or the one before, for when the pod of that station leaves, or comes home. */
	public Answer setRoutine(ServerPlayer player, BlockPos pos, boolean leaving, boolean next) {
		Answer refused = refuses(player, Right.MANAGE);
		if (refused != null) return refused;
		look();
		if (older != null) return Answer.SECOND;
		return roster.at(pos) instanceof Entry entry && entry.kind() == DeviceKind.POD_STATION ? departures.step(pos, leaving, next) : Answer.GONE;
	}

	/** How long its pulses last, in ticks. */
	public Answer setPulse(ServerPlayer player, BlockPos pos, int ticks) {
		Answer refused = refuses(player, Right.MANAGE);
		return refused != null ? refused : relay(pos, false, relay -> relay.become(relay.signal().lasting(ticks)));
	}

	/** Gives a relay or a sensor that name, once cleaned; none for an empty one. */
	public Answer rename(ServerPlayer player, BlockPos pos, String asked) {
		Answer refused = refuses(player, Right.MANAGE);
		if (refused != null) return refused;
		look();
		if (older != null) return Answer.SECOND;
		Entry entry = roster.at(pos);
		if (entry == null || !entry.kind().isNamed()) return Answer.GONE;
		if (!entry.here() || !(hasName(pos) instanceof NamedMachine device)) return Answer.NOT_LOADED;
		String name = DeviceNames.clean(asked);
		if (name.isEmpty() && !asked.isBlank()) return Answer.NAME_BAD;
		if (name.equals(entry.name())) return Answer.ALREADY;
		if (roster.named(name) instanceof Entry other && !other.pos().equals(pos) || routines.named(name) != null) return Answer.NAME_TAKEN;
		device.rename(name);
		roster.rename(pos, name);
		saved();
		return Answer.DONE;
	}

	/** Who is in it from now on: one of {@link JarvisRules#ASSISTANTS}. */
	public Answer setAssistant(ServerPlayer player, String id) {
		Answer refused = refuses(player, Right.MANAGE);
		if (refused != null) return refused;
		if (!JarvisRules.ASSISTANTS.contains(id)) return Answer.GONE;
		if (id.equals(assistant)) return Answer.ALREADY;
		assistant = id;
		saved();
		return Answer.DONE;
	}

	/** Lets a player who is there command the base. */
	public Answer invite(ServerPlayer player, String name) {
		Answer refused = refuses(player, Right.MANAGE);
		if (refused != null) return refused;
		ServerPlayer friend = here().getServer().getPlayerList().getPlayers().stream().filter(p -> p.getPlainTextName().equalsIgnoreCase(name.strip())).findFirst().orElse(null);
		if (friend == null) return Answer.NOBODY;
		List<Friend> more = BaseDomeRules.with(owner, friends, new Friend(friend.getUUID(), friend.getPlainTextName()));
		if (more == friends) return friends.size() >= BaseDomeRules.FRIENDS ? Answer.FULL : Answer.KNOWN;
		friends = more;
		saved();
		return Answer.DONE;
	}

	public Answer dismiss(ServerPlayer player, String name) {
		Answer refused = refuses(player, Right.MANAGE);
		if (refused != null) return refused;
		List<Friend> less = friends.stream().filter(friend -> !friend.name().equals(name)).toList();
		if (less.size() == friends.size()) return Answer.NOBODY;
		friends = less;
		saved();
		return Answer.DONE;
	}

	// ------------------------------------------------------------------------------------------------ its screen

	/** By hand. */
	void open(ServerPlayer player) {
		if (owner.equals(NOBODY)) belongTo(player);
		if (!right(player).mayCommand()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.jarvis_server.theirs", ownerName));
			return;
		}
		show(player, true, null);
	}

	/** Everything its screen shows, for whoever may command. */
	void show(ServerPlayer player, boolean open, Answer answer) {
		Right right = right(player);
		if (!right.mayCommand()) return;
		List<JarvisPayloads.Entry> all = new ArrayList<>();
		for (Device device : devices()) {
			Optional<RelaySignal> relay = device.here() && there(device.pos()) instanceof JarvisRelayBlockEntity one ? Optional.of(one.signal()) : Optional.empty();
			all.add(new JarvisPayloads.Entry(device, relay, device.kind().isRead() ? read(device.pos()) : Reading.NOTHING,
					device.kind() == DeviceKind.POD_STATION ? Optional.of(departures.chosen(device.pos())) : Optional.empty()));
		}
		ServerPlayNetworking.send(player, new JarvisPayloads.View(worldPosition, ownerName, right, state(), reserve.left(), Optional.ofNullable(older), assistant, roster.left(), friends, all, open, Optional.ofNullable(answer)));
	}

	// ------------------------------------------------------------------------------------------------ taken away, saved

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level instanceof ServerLevel) letGo();
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (ticked >= 0 && level instanceof ServerLevel here) JarvisBases.left(here, this);
		ticked = -1;
		reaches = null;
	}

	/** To be saved, with nobody to tell. */
	private void saved() {
		if (level != null) level.blockEntityChanged(worldPosition);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		power.write(out);
		reserve.write(out);
		out.store("owner", UUIDUtil.CODEC, owner);
		out.putString("owner_name", ownerName);
		out.store("friends", BaseDomeBlockEntity.FRIEND.listOf(), friends);
		out.putString("assistant", assistant);
		out.putLong("since", since);
		out.store("devices", Entry.CODEC.listOf(), roster.entries().stream().toList());
		out.store("troubles", Troubles.Saved.CODEC.listOf(), troubles.save());
		routines.write(out);
		departures.write(out);
		alerts.write(out);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		power.read(in);
		reserve.read(in);
		owner = in.read("owner", UUIDUtil.CODEC).orElse(NOBODY);
		ownerName = in.getStringOr("owner_name", "");
		friends = in.read("friends", BaseDomeBlockEntity.FRIEND.listOf()).orElse(List.of());
		String who = in.getStringOr("assistant", "");
		assistant = JarvisRules.ASSISTANTS.contains(who) ? who : JarvisRules.ASSISTANTS.getFirst();
		since = in.getLongOr("since", -1);
		roster.load(in.read("devices", Entry.CODEC.listOf()).orElse(List.of()));
		troubles.load(in.read("troubles", Troubles.Saved.CODEC.listOf()).orElse(List.of()));
		routines.read(in);
		departures.read(in);
		alerts.read(in);
		reaches = null;
	}
}
