package com.mcumod.phases.phase2.ability;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.DestinationPayload;
import com.mcumod.core.portal.Destinations;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.world.MirrorDimension;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** Rules of the far destinations of portals: saving and choosing them, what they cost, where one can set foot. */
public final class PortalPlaces {

	/** Skill allowing any coordinates. */
	public static final String COORDINATES = "portal_coordinates";
	private static final float SAVE_COST = 20f;
	private static final int SEARCH = 48;

	private PortalPlaces() {
	}

	/** The player's places. A place remembered before there was a list becomes its first entry. */
	public static Destinations of(ServerPlayer player) {
		PortalMark old = player.getAttached(McuAttachments.PORTAL_MARK);
		Destinations places = player.getAttachedOrElse(McuAttachments.DESTINATIONS, Destinations.NONE);
		if (old == null) return places;
		player.removeAttached(McuAttachments.PORTAL_MARK);
		places = places.add("", old);
		player.setAttached(McuAttachments.DESTINATIONS, places);
		return places;
	}

	public static void handle(ServerPlayer player, DestinationPayload request) {
		if (!player.isAlive() || HeroPowers.rank(player, "sling_mark") == 0) return;
		Destinations before = of(player);
		Destinations after = switch (request.action()) {
			case DestinationPayload.SAVE -> save(player, before, request.name());
			case DestinationPayload.CHOOSE -> before.choose(request.index());
			case DestinationPayload.REMOVE -> before.remove(request.index());
			case DestinationPayload.AIM -> aim(player, before, request);
			default -> before;
		};
		if (!after.equals(before)) player.setAttached(McuAttachments.DESTINATIONS, after);
	}

	private static Destinations save(ServerPlayer player, Destinations places, String name) {
		if (MirrorDimension.isMirror(player.level())) return refuse(player, places, "message.mcu.not_here");
		if (places.places().size() >= Destinations.MAX_PLACES) return refuse(player, places, "message.mcu.too_many_places");
		if (!pay(player, SAVE_COST)) return refuse(player, places, "message.mcu.cast.not_enough_resource");
		return places.add(name, new PortalMark(GlobalPos.of(player.level().dimension(), player.blockPosition()), player.getYRot()));
	}

	private static Destinations aim(ServerPlayer player, Destinations places, DestinationPayload request) {
		if (HeroPowers.rank(player, COORDINATES) == 0) return places;
		ServerLevel level = player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, request.dimension()));
		if (level == null || MirrorDimension.isMirror(level) || !level.getWorldBorder().isWithinBounds(request.pos())
				|| level.isOutsideBuildHeight(request.pos().getY())) {
			return refuse(player, places, "message.mcu.out_of_world");
		}
		return places.aim(new PortalMark(GlobalPos.of(level.dimension(), request.pos()), player.getYRot()));
	}

	private static Destinations refuse(ServerPlayer player, Destinations unchanged, String why) {
		player.sendSystemMessage(Component.translatable(why));
		return unchanged;
	}

	/** Mana on top of the portal's own: the further, the harder. */
	public static float distanceCost(ResourceKey<Level> from, BlockPos here, GlobalPos there) {
		if (!there.dimension().equals(from)) return 100f;
		double away = Math.sqrt(here.distSqr(there.pos()));
		return (float) Math.min(160, away / 40);
	}

	static boolean canPay(ServerPlayer player, float amount) {
		return player.isCreative() || player.getAttachedOrCreate(McuAttachments.RESOURCES).canAfford(ResourceType.MYSTIC_MANA, amount);
	}

	static boolean pay(ServerPlayer player, float amount) {
		if (!canPay(player, amount)) return false;
		if (player.isCreative()) return true;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.MYSTIC_MANA, -amount));
		return true;
	}

	/** Starts loading the far end, without making the server wait for it. */
	static void prepare(ServerLevel level, BlockPos pos) {
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(pos), 3);
	}

	static boolean isLoaded(ServerLevel level, BlockPos pos) {
		ChunkPos center = ChunkPos.containing(pos);
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				if (level.getChunkSource().getChunkNow(center.x() + x, center.z() + z) == null) return false;
			}
		}
		return true;
	}

	/** The nearest spot straight above or below where a portal fits on solid ground, clear of water and lava. */
	static Optional<BlockPos> landing(ServerLevel level, BlockPos wanted) {
		int top = Math.min(level.getMaxY(), level.getMinY() + level.dimensionType().logicalHeight() - 1) - 3;
		for (int away = 0; away <= SEARCH; away++) {
			for (int side = 1; side >= (away == 0 ? 1 : -1); side -= 2) {
				BlockPos pos = wanted.above(away * side);
				if (pos.getY() <= level.getMinY() || pos.getY() > top) continue;
				BlockPos below = pos.below();
				if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) continue;
				if (isFree(level, pos) && isFree(level, pos.above()) && isFree(level, pos.above(2))) return Optional.of(pos);
			}
		}
		return Optional.empty();
	}

	private static boolean isFree(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
	}
}
