package com.mcumod.phases.story.world;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps a base manned. Its people come when a player who has never been here does, so that whoever is second on a server does not
 * find it empty; and again after a few days, unless the radio was turned off.
 */
public class TransmitterBlockEntity extends BlockEntity {

	private static final int PERIOD = 20, DAYS = 24000 * 3, AGENTS_BACK = 6000;
	/** How far a visitor is noticed, and how far from the players the missing ones appear. */
	private static final double SIGHT = 48, UNSEEN = 14, REACHED = 26;

	private final Set<UUID> known = new HashSet<>(), winners = new HashSet<>();
	private long manned = Long.MIN_VALUE / 2;

	public TransmitterBlockEntity(BlockPos pos, BlockState state) {
		super(StoryBlocks.TRANSMITTER_ENTITY, pos, state);
	}

	public Post post() {
		return getBlockState().getValue(TransmitterBlock.POST);
	}

	private boolean silent() {
		return getBlockState().getValue(TransmitterBlock.SILENT);
	}

	private void silent(boolean silent) {
		if (silent() != silent) level.setBlock(worldPosition, getBlockState().setValue(TransmitterBlock.SILENT, silent), 3);
	}

	private BlockPos origin() {
		return worldPosition.subtract(post().at);
	}

	void tick() {
		if (!(level instanceof ServerLevel here) || Math.floorMod(here.getGameTime() + worldPosition.asLong(), PERIOD) != 0) return;
		Vec3 middle = Vec3.atCenterOf(worldPosition);
		List<ServerPlayer> near = here.players().stream().filter(p -> Stories.takesPart(p) && p.position().distanceTo(middle) < SIGHT).toList();
		if (near.isEmpty() || !everythingLoaded(here)) return;
		// From the middle of the place, wherever its transmitter is hidden.
		Vec3 heart = Vec3.atCenterOf(origin());
		for (ServerPlayer player : near) if (player.position().distanceTo(heart) < REACHED) Stories.reached(player, post().structure(), worldPosition);
		if (!post().isHydra()) {
			// Whoever comes finds somebody to talk to. Agents who fell are replaced, later.
			boolean all = here.getGameTime() - manned > AGENTS_BACK;
			man(here, near, all);
			if (all) manned = here.getGameTime();
			setChanged();
			return;
		}
		if (here.getDifficulty() == Difficulty.PEACEFUL) return;
		List<ServerPlayer> strangers = near.stream().filter(p -> !known.contains(p.getUUID())).toList();
		boolean back = !silent() && here.getGameTime() - manned > DAYS;
		if (!strangers.isEmpty() || back) {
			strangers.forEach(p -> known.add(p.getUUID()));
			manned = here.getGameTime();
			if (!strangers.isEmpty()) {
				silent(false);
				restock(here);
			}
			man(here, near, true);
			setChanged();
		}
		awaken(here, near);
	}

	/** Somebody not yet loaded would be counted as missing, and doubled. */
	private boolean everythingLoaded(ServerLevel here) {
		BlockPos origin = origin();
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			if (!here.areEntitiesLoaded(ChunkPos.pack(origin.offset(x * 16, 0, z * 16)))) return false;
		}
		return true;
	}

	private void man(ServerLevel here, List<ServerPlayer> near, boolean all) {
		BlockPos origin = origin();
		List<Trooper> present = here.getEntitiesOfClass(Trooper.class, new AABB(origin).inflate(48), t -> t.isAlive() && worldPosition.equals(t.base()));
		for (Post.Guard guard : Post.Guard.values()) {
			if (!all && guard != Post.Guard.FURY) continue;
			long left = present.stream().filter(t -> t.getType() == Garrison.type(guard)).count();
			for (Post.Station station : post().stations) {
				if (station.guard() != guard || left-- > 0) continue;
				BlockPos at = origin.offset(station.at());
				// Not in front of somebody, save for the one they come to see.
				if (guard != Post.Guard.FURY && near.stream().anyMatch(p -> p.position().distanceTo(Vec3.atBottomCenterOf(at)) < UNSEEN && p.level().clip(new net.minecraft.world.level.ClipContext(
						p.getEyePosition(), Vec3.atCenterOf(at.above()), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType()
						== net.minecraft.world.phys.HitResult.Type.MISS)) continue;
				Garrison.enlist(here, guard, Vec3.atBottomCenterOf(at), worldPosition, at, station.radius());
			}
		}
	}

	/** A chest somebody else emptied is full again for the next one. Whatever was put in it stays. */
	private void restock(ServerLevel here) {
		for (Post.Cache cache : post().caches) {
			if (here.getBlockEntity(origin().offset(cache.at())) instanceof RandomizableContainerBlockEntity chest && chest.getLootTable() == null && chest.isEmpty()) {
				chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/" + cache.table())));
				chest.setLootTableSeed(here.getRandom().nextLong());
				chest.setChanged();
			}
		}
	}

	private void awaken(ServerLevel here, List<ServerPlayer> near) {
		BlockPos origin = origin();
		if (near.stream().noneMatch(p -> !p.isCreative() && !hasWon(p) && post().isInHall(origin, p.position()))) return;
		if (!here.getEntitiesOfClass(RedSkull.class, new AABB(origin).inflate(48), RedSkull::isAlive).isEmpty()) return;
		RedSkull skull = new RedSkull(StoryEntities.RED_SKULL, here);
		BlockPos throne = origin().offset(Post.THRONE);
		skull.snapTo(throne.getX() + 0.5, throne.getY(), throne.getZ() + 0.5, 0, 0);
		skull.station(worldPosition, origin().offset(0, Post.HALL_FLOOR + 1, 0), Post.HALL_WIDE);
		here.addFreshEntity(skull);
		skull.awaken();
		Alerts.around(here, skull.position(), SIGHT, new Alert(Component.translatable("alert.mcu.red_skull"), Component.translatable("alert.mcu.red_skull.text"),
				Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 100));
	}

	/** Beaten here, unless their story began again since: it would ask for a fight nobody offers. */
	private boolean hasWon(ServerPlayer player) {
		return winners.contains(player.getUUID()) && !Stories.stillAsks(player, Goal.deed(Goal.Kind.DEFEAT, McuMod.id("red_skull").toString()));
	}

	/** Its master fell to them: he will not rise again for them here. */
	public void won(List<ServerPlayer> players) {
		players.forEach(p -> winners.add(p.getUUID()));
		setChanged();
	}

	void silence(ServerPlayer player) {
		ServerLevel here = player.level();
		Stories.used(player, post().structure());
		player.sendOverlayMessage(Component.translatable(silent() ? "message.mcu.transmitter_silent" : "message.mcu.transmitter_off"));
		if (silent()) return;
		silent(true);
		here.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 1.4f);
		here.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, 24, 0.3, 0.3, 0.3, 0.1);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		known.clear();
		winners.clear();
		input.read("known", UUIDUtil.CODEC.listOf()).ifPresent(known::addAll);
		input.read("winners", UUIDUtil.CODEC.listOf()).ifPresent(winners::addAll);
		manned = input.getLongOr("manned", Long.MIN_VALUE / 2);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("known", UUIDUtil.CODEC.listOf(), List.copyOf(known));
		output.store("winners", UUIDUtil.CODEC.listOf(), List.copyOf(winners));
		output.putLong("manned", manned);
	}
}
