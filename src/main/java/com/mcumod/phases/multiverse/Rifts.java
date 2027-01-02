package com.mcumod.phases.multiverse;

import com.mcumod.McuMod;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.phase2.ability.PortalPlaces;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The sky tears by itself now and then: a way to another universe for a few minutes, without the machine. None outlives the game. */
public final class Rifts {

	private static final AttachmentType<Long> LAST = AttachmentRegistry.create(McuMod.id("last_rift"), b -> b.persistent(Codec.LONG));
	/** Kept in ours, for all of them: somebody snapped their fingers, with the six. */
	private static final AttachmentType<Boolean> SNAPPED = AttachmentRegistry.create(McuMod.id("snapped"), b -> b.persistent(Codec.BOOL));
	private static final double TOLD = 96;
	private static final List<Rift> OPEN = new ArrayList<>();

	private static final class Rift {
		final UUID owner = UUID.randomUUID();
		final ServerLevel level;
		final BlockPos foot;
		final float yaw;
		final int leads;
		int waited, left = RiftRules.LASTS;
		SkyRift sky;

		Rift(ServerLevel level, BlockPos foot, float yaw, int leads) {
			this.level = level;
			this.foot = foot;
			this.yaw = yaw;
			this.leads = leads;
		}
	}

	private Rifts() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> OPEN.clear());
		ServerTickEvents.END_SERVER_TICK.register(Rifts::tick);
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("rift").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
					if (open(c.getSource().getPlayerOrException())) return 1;
					c.getSource().sendFailure(Component.translatable(wasSnapped(c.getSource().getServer()) ? "message.mcu.rift_nowhere" : "message.mcu.rift_unsnapped"));
					return 0;
				}).then(Commands.literal("close").executes(c -> {
					OPEN.forEach(one -> one.left = Math.min(one.left, SkyRift.OPENS));
					return 1;
				})))));
	}

	/** From then on the sky may tear, in every universe. */
	public static void snapped(MinecraftServer server) {
		server.overworld().setAttached(SNAPPED, true);
	}

	public static boolean wasSnapped(MinecraftServer server) {
		return server.overworld().getAttachedOrElse(SNAPPED, false);
	}

	static boolean owns(SkyRift sky) {
		return OPEN.stream().anyMatch(one -> one.sky == sky);
	}

	/** Near that player, on open ground. @return false when nobody ever snapped their fingers, when there is no room, no sky, or already one */
	public static boolean open(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!wasSnapped(level.getServer()) || !Universes.is(level, Level.OVERWORLD) || OPEN.stream().anyMatch(one -> one.level == level)) return false;
		for (int i = 0; i < 24; i++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2, away = RiftRules.NEAREST + level.getRandom().nextDouble() * (RiftRules.FARTHEST - RiftRules.NEAREST);
			Vec3 at = Invasions.landing(level, player.getX() + Math.cos(angle) * away, player.getZ() + Math.sin(angle) * away);
			if (at == null || !isClear(level, BlockPos.containing(at))) continue;
			// Its front towards them.
			float yaw = (float) Math.toDegrees(Math.atan2(at.x - player.getX(), player.getZ() - at.z));
			int leads = RiftRules.leads(Universes.of(level), level.getRandom().nextInt(UniverseRules.COUNT - 1));
			OPEN.add(new Rift(level, BlockPos.containing(at), yaw, leads));
			Universes.ask(level.getServer(), leads);
			level.setAttached(LAST, level.getGameTime());
			return true;
		}
		return false;
	}

	private static boolean isClear(ServerLevel level, BlockPos foot) {
		return BlockPos.betweenClosedStream(foot.offset(-1, 0, -1), foot.offset(1, 2, 1)).allMatch(pos -> level.getBlockState(pos).getCollisionShape(level, pos).isEmpty());
	}

	private static void tick(MinecraftServer server) {
		for (Rift one : List.copyOf(OPEN)) if (!(one.sky == null ? begin(server, one) : goOn(one))) end(one);
		if (server.getTickCount() % RiftRules.MINUTE == RiftRules.MINUTE / 3) Universes.overworlds(server).forEach(Rifts::unbidden);
	}

	/** The other side first: its world may have to be made, and its land to come. */
	private static boolean begin(MinecraftServer server, Rift one) {
		if (++one.waited > BreacherRules.GIVES_UP) return false;
		ServerLevel there = server.getLevel(Universes.in(Level.OVERWORLD, one.leads));
		if (there == null) return true;
		if (one.waited % 20 == 1) PortalPlaces.prepare(there, one.foot);
		if (!PortalPlaces.isLoaded(there, one.foot)) return true;
		Optional<BlockPos> landing = PortalPlaces.landing(there, there.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, one.foot), one.yaw);
		if (landing.isEmpty() || !isClear(one.level, one.foot)) return false;
		SlingPortal.open(one.owner, SlingPortal.Look.RIFT, one.level, one.foot, one.yaw, there, landing.get(), one.yaw);
		SlingPortal.hold(one.owner);
		one.sky = new SkyRift(MultiverseModule.SKY_RIFT, one.level);
		one.sky.snapTo(one.foot.getX() + 0.5, one.foot.getY() + RiftRules.HEIGHT, one.foot.getZ() + 0.5, one.yaw, 0);
		one.level.addFreshEntity(one.sky);
		one.level.playSound(null, one.foot, SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 3f, 0.6f);
		there.setAttached(LAST, there.getGameTime()); // whoever goes has some time over there before the next
		tell(one.level, one.foot, "message.mcu.rift_opens");
		return true;
	}

	private static boolean goOn(Rift one) {
		if (!SlingPortal.isOpen(one.owner)) return false;
		if (RiftRules.warns(--one.left)) {
			tell(one.level, one.foot, "message.mcu.rift_closes");
			ServerLevel there = one.level.getServer().getLevel(Universes.in(Level.OVERWORLD, one.leads));
			if (there != null) tell(there, one.foot, "message.mcu.rift_closes");
		}
		if (one.left <= SkyRift.OPENS) one.sky.closing();
		return one.left > 0;
	}

	private static void end(Rift one) {
		OPEN.remove(one);
		SlingPortal.close(one.owner);
		if (one.sky != null) one.sky.discard();
	}

	private static void tell(ServerLevel level, BlockPos at, String what) {
		for (ServerPlayer player : level.players()) {
			if (Math.hypot(player.getX() - at.getX(), player.getZ() - at.getZ()) < TOLD) player.sendOverlayMessage(Component.translatable(what));
		}
	}

	private static void unbidden(ServerLevel level) {
		if (!level.getGameRules().get(Invasions.SPONTANEOUS)) return;
		int here = Universes.of(level);
		Long last = level.getAttached(LAST);
		long since = last == null ? Long.MAX_VALUE : level.getGameTime() - last;
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (!player.isSpectator() && RiftRules.may(wasSnapped(level.getServer()), here, since, level.getRandom().nextInt(RiftRules.rare(here))) && open(player)) return;
		}
	}
}
