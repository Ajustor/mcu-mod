package com.mcumod.phases.story.world;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.falcon.FalconItems;
import com.mcumod.phases.invasion.InvasionBlocks;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.loki.BorrowedFace;
import com.mcumod.phases.loki.Vanish;
import com.mcumod.phases.phase2.world.HydraBaseRooms;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.LogPayload;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.Loki;
import com.mcumod.phases.story.entity.LokiDouble;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Thrall;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.InsigniaItem;
import com.mcumod.phases.ultron.block.AssemblerBlock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps a base manned. Its people come when a player who has never been here does, so that whoever is second on a server does not
 * find it empty; and again after a few days, unless the radio was turned off. A player of its own side counts like any other, but nobody
 * comes for them while somebody else attacks it, and with them the radio is on again after those few days.
 */
public class TransmitterBlockEntity extends BlockEntity {

	private static final int PERIOD = 20, DAYS = 24000 * 3, AGENTS_BACK = 6000, AGAIN = 1200, OPENS = 60;
	/** How far a visitor is noticed, and how far from the players the missing ones appear. */
	private static final double UNSEEN = 14, REACHED = 26;

	/** The log of Pegasus, as those of HYDRA take it away. */
	private static final String COPY = "mcu:pegasus_copy", PLANS = Goal.deed(Goal.Kind.OBTAIN, "mcu:falcon_plans");

	private final Set<UUID> known = new HashSet<>(), winners = new HashSet<>();
	/** Those who were sent here for the plans of the wings since they had been here before. */
	private final Set<UUID> sent = new HashSet<>();
	private long manned = Long.MIN_VALUE / 2;
	/** When the machine of the tower starts, after Loki fell. 0 for not at all. */
	private long opens;
	/** The contract that is about this radio, or null: what is seen of it is the contract's then, and what it was goes on in here. */
	private UUID lent;
	private boolean kept;
	/** Off until then for a contract, even one that is over. */
	private long hushed;
	/** Where everything is, for a base that follows its land; null for the others. */
	private Layout layout;
	private final BaseAlarm alarm = new BaseAlarm(this);

	public TransmitterBlockEntity(BlockPos pos, BlockState state) {
		super(StoryBlocks.TRANSMITTER_ENTITY, pos, state);
	}

	public Post post() {
		return getBlockState().getValue(TransmitterBlock.POST);
	}

	public Layout layout() {
		return layout;
	}

	/** Its rooms, or null where nobody drew any: see {@link Layout}. */
	public HydraBaseRooms rooms() {
		return HydraBaseRooms.of(worldPosition, layout);
	}

	/** Told once, with the place. */
	public void laid(Layout layout) {
		this.layout = layout;
		setChanged();
	}

	public BaseAlarm alarm() {
		return alarm;
	}

	/** Where those who keep it stand, from here. */
	public List<Layout.Stand> stands() {
		return layout != null ? layout.stands() : post().stations.stream().map(one -> new Layout.Stand(one.guard(), one.at().subtract(post().at), one.radius(), List.of())).toList();
	}

	/** From here. */
	private List<Post.Cache> caches() {
		return layout != null ? layout.caches() : post().caches.stream().map(one -> new Post.Cache(one.at().subtract(post().at), one.table())).toList();
	}

	/** Whether those who keep it are after that player, and so whether anything here is said of them: its lamp and its alarm are theirs. Nobody is after whom they cannot see, or take for one of their own. */
	public boolean hunts(Player player) {
		return post().isHostileTo(player) && !(post() == Post.HYDRA_BASE && InsigniaItem.isGuest(player)) && !Vanish.is(player) && !BorrowedFace.passes(player, post().side());
	}

	private boolean silent() {
		return lent == null ? isOff() : kept;
	}

	/** As it is seen and heard: with a contract that is about it, not what it was. */
	boolean isOff() {
		return getBlockState().getValue(TransmitterBlock.SILENT);
	}

	private void silent(boolean silent) {
		if (lent == null) show(silent);
		else {
			kept = silent;
			setChanged();
		}
		if (post() == Post.DRONE_FACTORY && level instanceof ServerLevel here) AssemblerBlock.run(here, origin().offset(Post.ASSEMBLER), !silent);
	}

	/** Off, it has nothing more to ring with. */
	private void show(boolean silent) {
		if (getBlockState().getValue(TransmitterBlock.SILENT) != silent) level.setBlock(worldPosition, getBlockState().setValue(TransmitterBlock.SILENT, silent), 3);
		if (silent && level instanceof ServerLevel here) alarm.calm(here);
	}

	/** It works, for a contract to turn it off: nobody else is any the wiser. It is what it was again by itself once that contract is over. */
	public void lend(UUID job) {
		if (job.equals(lent)) return;
		kept = silent();
		lent = job;
		hushed = 0;
		show(false);
		setChanged();
	}

	/** Turned off for the contract it was lent to. @param until the game time at which it works again, if it did */
	public void hush(long until) {
		hushed = until;
		show(true);
		setChanged();
	}

	/** The middle of the place, where its structure was built from. */
	public BlockPos origin() {
		return layout != null ? worldPosition.offset(layout.origin()) : worldPosition.subtract(post().at);
	}

	void tick() {
		if (!(level instanceof ServerLevel here) || Math.floorMod(here.getGameTime() + worldPosition.asLong(), PERIOD) != 0) return;
		if (MirrorDimension.isMirror(here)) return; // its reflection keeps nothing, and calls nobody
		if (lent != null && here.getGameTime() >= hushed && !Contracts.goesOn(here.getServer(), lent)) {
			boolean was = kept;
			lent = null;
			show(was);
			setChanged();
		}
		if (opens > 0 && here.getGameTime() >= opens) {
			opens = 0;
			open(here);
		}
		alarm.tick(here, alarm.isOn() ? people(here) : List.of());
		List<ServerPlayer> near = here.players().stream().filter(p -> Stories.takesPart(p) && post().notices(origin(), p.position())).toList();
		if (near.isEmpty() || !everythingLoaded(here)) return;
		// From the middle of the place, wherever its transmitter is hidden.
		Vec3 heart = Vec3.atCenterOf(origin());
		for (ServerPlayer player : near) if (Math.hypot(player.getX() - heart.x, player.getZ() - heart.z) < REACHED) Stories.reached(player, post().structure(), worldPosition);
		Hosts.tend(here, this, origin(), near, manned);
		List<ServerPlayer> seekers = post() != Post.HYDRA_BASE ? List.of() : near.stream().filter(p -> Stories.seeks(p, PLANS) && sent.add(p.getUUID())).toList();
		seekers.forEach(p -> known.remove(p.getUUID())); // its people are back, as for somebody new
		if (!seekers.isEmpty()) leavePlans(here);
		if (post().isHostile() && here.getDifficulty() == Difficulty.PEACEFUL) return;
		List<ServerPlayer> foes = near.stream().filter(p -> post().isHostileTo(p)).toList();
		if (foes.isEmpty() && !post().isHostile()) {
			// Whoever comes finds somebody to talk to. Agents who fell are replaced, later.
			boolean all = here.getGameTime() - manned > AGENTS_BACK;
			man(here, near, all);
			if (all) manned = here.getGameTime();
			// Should they turn against them, nobody comes back for that.
			near.forEach(p -> known.add(p.getUUID()));
			setChanged();
			return;
		}
		List<ServerPlayer> strangers = (foes.isEmpty() ? near : foes).stream().filter(p -> !known.contains(p.getUUID())).toList();
		// Those still to be freed come back sooner, for whoever has not freed enough of them.
		boolean back = (foes.isEmpty() || !silent()) && here.getGameTime() - manned > DAYS || post() == Post.PEGASUS && here.getGameTime() - manned > AGAIN
				&& near.stream().anyMatch(p -> Stories.needs(p, Goal.deed(Goal.Kind.USE, Thrall.FREED))) && people(here).isEmpty()
				// And S.H.I.E.L.D. does not leave its outposts empty for long, for those of HYDRA who were sent there.
				|| post() == Post.SHIELD_OUTPOST && here.getGameTime() - manned > AGAIN && people(here).stream().noneMatch(ShieldAgent.class::isInstance)
				&& foes.stream().anyMatch(p -> Stories.needs(p, Goal.deed(Goal.Kind.DEFEAT, "mcu:shield_agent")));
		if (!strangers.isEmpty() || back) {
			strangers.forEach(p -> known.add(p.getUUID()));
			long before = manned;
			manned = here.getGameTime();
			if (!strangers.isEmpty()) {
				// Not while what Loki opened goes on: he would rise in the middle of it.
				if (post() != Post.GLASS_TOWER || !Invasions.isActive(here)) silent(false);
				restock(here);
			} else if (foes.isEmpty()) silent(false);
			man(here, near, true);
			// None could come without being seen: as soon as whoever waits steps back, and no later than they would have for the others.
			if (post() == Post.SHIELD_OUTPOST && people(here).stream().noneMatch(ShieldAgent.class::isInstance)) manned = Math.min(before, manned - AGAIN);
			setChanged();
		} else if (!post().isHostile()) man(here, near, false);
		if (post() == Post.DRONE_FACTORY && near.stream().anyMatch(p -> p.getY() < origin().getY() + Post.HALL_CEILING)) AssemblerBlock.work(here, origin().offset(Post.ASSEMBLER), worldPosition);
		awaken(here, foes);
	}

	/** Nobody comes back, and nothing is made here any more. */
	public void stop() {
		silent(true);
	}

	/** Somebody not yet loaded would be counted as missing, and doubled. */
	private boolean everythingLoaded(ServerLevel here) {
		BlockPos origin = origin();
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			if (!here.areEntitiesLoaded(ChunkPos.pack(origin.offset(x * 16, 0, z * 16)))) return false;
		}
		return true;
	}

	List<Trooper> people(ServerLevel here) {
		return here.getEntitiesOfClass(Trooper.class, post().grounds(origin()), t -> t.isAlive() && worldPosition.equals(t.base()));
	}

	private void man(ServerLevel here, List<ServerPlayer> near, boolean all) {
		List<Trooper> present = people(here);
		for (Post.Guard guard : Post.Guard.values()) {
			if (!all && guard != Post.Guard.FURY) continue;
			long left = present.stream().filter(t -> t.getType() == Garrison.type(guard)).count();
			for (Layout.Stand station : stands()) {
				if (station.guard() != guard || left-- > 0) continue;
				BlockPos at = worldPosition.offset(station.at());
				// Not in front of somebody, save for the one they come to see.
				if (guard != Post.Guard.FURY && near.stream().anyMatch(p -> p.position().distanceTo(Vec3.atBottomCenterOf(at)) < UNSEEN && p.level().clip(new net.minecraft.world.level.ClipContext(
						p.getEyePosition(), Vec3.atCenterOf(at.above()), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType()
						== net.minecraft.world.phys.HitResult.Type.MISS)) continue;
				Trooper one = Garrison.enlist(here, guard, Vec3.atBottomCenterOf(at), worldPosition, at, station.radius());
				if (layout != null && one instanceof HydraAgent agent) agent.watches(station.rounds().stream().map(worldPosition::offset).toList());
			}
		}
	}

	/** A chest somebody else emptied is full again for the next one. Whatever was put in it stays. */
	private void restock(ServerLevel here) {
		for (Post.Cache cache : caches()) {
			if (here.getBlockEntity(worldPosition.offset(cache.at())) instanceof RandomizableContainerBlockEntity chest && chest.getLootTable() == null && chest.isEmpty()) {
				chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/" + cache.table())));
				chest.setLootTableSeed(here.getRandom().nextLong());
				chest.setChanged();
			}
		}
	}

	/** In the chest they emptied, or beside it. Untouched, it has them already. */
	private void leavePlans(ServerLevel here) {
		setChanged();
		for (Post.Cache cache : caches()) {
			BlockPos at = worldPosition.offset(cache.at());
			if (!(here.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest) || chest.getLootTable() != null || chest.isEmpty() && here.getDifficulty() != Difficulty.PEACEFUL) continue;
			if (chest.hasAnyMatching(stack -> stack.is(FalconItems.PLANS))) return;
			for (int i = 0; i < chest.getContainerSize(); i++) {
				if (!chest.getItem(i).isEmpty()) continue;
				chest.setItem(i, new ItemStack(FalconItems.PLANS));
				return;
			}
			Block.popResource(here, at.above(), new ItemStack(FalconItems.PLANS));
			return;
		}
	}

	private void awaken(ServerLevel here, List<ServerPlayer> near) {
		BlockPos origin = origin();
		if (near.stream().noneMatch(p -> !p.isCreative() && !hasWon(p) && post().isInHall(origin, p.position()))) return;
		if (!here.getEntitiesOfClass(StoryBoss.class, post().grounds(origin), StoryBoss::isAlive).isEmpty()) return;
		boolean tower = post() == Post.GLASS_TOWER;
		// Not while the sky he opened is: he had his turn. An invasion elsewhere is no concern of his.
		if (tower && (opens > 0 || silent() && Invasions.isActive(here))) return;
		StoryBoss boss = tower ? new Loki(StoryEntities.LOKI, here) : new RedSkull(StoryEntities.RED_SKULL, here);
		BlockPos waits = origin.offset(tower ? Post.WAITS : Post.THRONE);
		boss.snapTo(waits.getX() + 0.5, waits.getY(), waits.getZ() + 0.5, 0, 0);
		boss.station(worldPosition, origin.offset(0, tower ? Post.TERRACE : Post.HALL_FLOOR + 1, 0), Post.HALL_WIDE);
		if (!here.addFreshEntity(boss)) return;
		boss.awaken();
		announce(here, boss, master().getPath());
	}

	/** The master of the place is up. */
	public static void announce(ServerLevel here, StoryBoss boss, String name) {
		String key = "alert.mcu." + name;
		Alerts.around(here, boss.position(), 48, new Alert(Component.translatable(key), Component.translatable(key + ".text"),
				Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 100));
	}

	/** Beaten here, unless their story began again since: it would ask for a fight nobody offers. */
	private Identifier master() {
		return McuMod.id(post() == Post.GLASS_TOWER ? "loki" : "red_skull");
	}

	private boolean hasWon(ServerPlayer player) {
		return winners.contains(player.getUUID()) && !Stories.stillAsks(player, Goal.deed(Goal.Kind.DEFEAT, master().toString()));
	}

	/** Its master fell to them: he will not rise again for them here. */
	public void won(List<ServerPlayer> players) {
		players.forEach(p -> winners.add(p.getUUID()));
		// The last thing Loki does; not for those who closed the portal long ago.
		if (post() == Post.GLASS_TOWER) {
			silent(true);
			if (players.stream().anyMatch(TransmitterBlockEntity::needsPortal)) opens = level.getGameTime() + OPENS;
		}
		setChanged();
	}

	// ------------------------------------------------------------------------------------------------ the log of Pegasus

	void read(ServerPlayer player) {
		ServerLevel here = player.level();
		boolean first = Stories.stillAsks(player, Goal.deed(Goal.Kind.USE, post().structure()));
		Stories.used(player, post().structure());
		// Read before for Fury, it is still to be read for Zemo.
		if (post() == Post.PEGASUS && Sides.side(player) == Side.HYDRA) Stories.used(player, COPY);
		ServerPlayNetworking.send(player, new LogPayload(post().getSerializedName()));
		here.playSound(null, worldPosition, SoundEvents.UI_STONECUTTER_SELECT_RECIPE, SoundSource.BLOCKS, 1f, 1.4f);
		if (post() != Post.PEGASUS) return;
		silent(true);
		if (!first) return;
		// He had been waiting for somebody to read it.
		Vec3 at = Garrison.spot(here, Vec3.atBottomCenterOf(worldPosition.offset(0, 0, 5)), 0, 2.5, 30);
		if (at != null) LokiDouble.visit(here, at, player);
	}

	// ------------------------------------------------------------------------------------------------ the console of the tower

	/** Whether the invasion still has something for them to do. */
	private static boolean needsPortal(ServerPlayer player) {
		return Stories.needs(player, Goal.deed(Goal.Kind.USE, "mcu:portal_device")) || Stories.needs(player, Goal.deed(Goal.Kind.DEFEAT, "mcu:leviathan"))
				|| Stories.needs(player, Goal.deed(Goal.Kind.DEFEAT, "#mcu:chitauri"));
	}

	/** @return false when there was one */
	private boolean placeDevice(ServerLevel here) {
		BlockPos device = origin().offset(Post.DEVICE);
		return !here.getBlockState(device).is(InvasionBlocks.PORTAL_DEVICE) && here.setBlock(device, InvasionBlocks.PORTAL_DEVICE.defaultBlockState(), 3);
	}

	private boolean open(ServerLevel here) {
		placeDevice(here);
		if (Invasions.start(here, origin().offset(Post.DEVICE))) {
			silent(true);
			return true;
		}
		for (ServerPlayer player : here.players()) {
			if (post().notices(origin(), player.position())) player.sendOverlayMessage(Component.translatable("message.mcu.portal_refused"));
		}
		return false;
	}

	/** An invasion that was lost or left can be taken up again, by whoever beat Loki. */
	void start(ServerPlayer player) {
		ServerLevel here = player.level();
		boolean beaten = winners.contains(player.getUUID()) || !Stories.stillAsks(player, Goal.deed(Goal.Kind.DEFEAT, master().toString()));
		String answer = Invasions.isActive(here) || opens > 0 ? "message.mcu.portal_open" : !beaten ? "message.mcu.portal_locked"
				: !needsPortal(player) ? spare(player) ? "message.mcu.portal_spare" : "message.mcu.portal_over" : open(here) ? "message.mcu.portal_again" : null;
		if (answer != null) player.sendOverlayMessage(Component.translatable(answer));
	}

	/** Somebody took the machine away: whoever closed the portal may have one all the same, once. */
	private boolean spare(ServerPlayer player) {
		return !player.level().getBlockState(origin().offset(Post.DEVICE)).is(InvasionBlocks.PORTAL_DEVICE) && Stories.giveOnce(player, "mcu:portal_device") && placeDevice(player.level());
	}

	void silence(ServerPlayer player) {
		ServerLevel here = player.level();
		Stories.used(player, post().structure());
		player.sendOverlayMessage(Component.translatable(silent() ? "message.mcu.transmitter_silent" : "message.mcu.transmitter_off"));
		if (silent()) return;
		silent(true);
		// Lent, it goes on for the others; but whoever turns it off has seen to that too.
		alarm.calm(here);
		here.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 1.4f);
		here.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, 24, 0.3, 0.3, 0.3, 0.1);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		known.clear();
		winners.clear();
		sent.clear();
		input.read("sent", UUIDUtil.CODEC.listOf()).ifPresent(sent::addAll);
		input.read("known", UUIDUtil.CODEC.listOf()).ifPresent(known::addAll);
		input.read("winners", UUIDUtil.CODEC.listOf()).ifPresent(winners::addAll);
		manned = input.getLongOr("manned", Long.MIN_VALUE / 2);
		lent = input.read("lent", UUIDUtil.CODEC).orElse(null);
		kept = input.getBooleanOr("kept", false);
		hushed = input.getLongOr("hushed", 0);
		layout = input.read("layout", Layout.CODEC).orElse(null);
		alarm.load(input.getLongOr("alarm", 0), input.read("seen", BlockPos.CODEC).orElse(worldPosition));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("known", UUIDUtil.CODEC.listOf(), List.copyOf(known));
		if (!sent.isEmpty()) output.store("sent", UUIDUtil.CODEC.listOf(), List.copyOf(sent));
		output.store("winners", UUIDUtil.CODEC.listOf(), List.copyOf(winners));
		output.putLong("manned", manned);
		output.storeNullable("lent", UUIDUtil.CODEC, lent);
		output.putBoolean("kept", kept);
		output.putLong("hushed", hushed);
		output.storeNullable("layout", Layout.CODEC, layout);
		if (!alarm.isOn()) return;
		output.putLong("alarm", alarm.until());
		output.store("seen", BlockPos.CODEC, alarm.seen());
	}
}
