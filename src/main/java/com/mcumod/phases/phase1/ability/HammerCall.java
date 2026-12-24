package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.HammerPlaces;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.entity.RestingMjolnir;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Mjolnir or Stormbreaker comes when its owner calls, wherever it stands: far away, in another dimension, in the void.
 * The owner is the last player it obeyed; the weapon itself remembers them ({@link Phase1Items#HAMMER_OWNER}).
 */
public final class HammerCall {

	/** Called from further, it comes into sight at this distance. */
	private static final double IN_SIGHT = 48;
	/** Ticks left to a sleeping chunk to give its hammer back. */
	private static final int PATIENCE = 200;

	private record Call(UUID hammer, GlobalPos at, int deadline) {
	}

	private static final Map<UUID, Call> CALLS = new HashMap<>();

	private HammerCall() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HammerCall::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CALLS.clear());
	}

	/** Nothing of Thor's in hand, but a weapon stands or flies somewhere and would come. Also read by the HUD. */
	public static boolean canCall(Player player) {
		return player.getAttachedOrElse(McuAttachments.HAMMER_AWAY, false) && !ThorAbilities.wields(player);
	}

	/** One is enough of each: a second Mjolnir left somewhere stays there. */
	private static boolean comes(Player player, Item weapon) {
		return weapon instanceof ThorWeaponItem thor && thor.obeys(player) && !player.getInventory().contains(s -> s.is(weapon));
	}

	/** Whoever it obeys becomes its owner by taking it. */
	public static void claim(ItemStack hammer, Player player) {
		if (!player.getUUID().equals(hammer.get(Phase1Items.HAMMER_OWNER))) hammer.set(Phase1Items.HAMMER_OWNER, player.getUUID());
	}

	/** Lights or not the call on its owner's keys. */
	public static void update(ServerPlayer player) {
		boolean away = !inFlight(player).isEmpty() || nearest(player).isPresent();
		if (away != player.getAttachedOrElse(McuAttachments.HAMMER_AWAY, false)) player.setAttached(McuAttachments.HAMMER_AWAY, away);
	}

	/** A hammer stands there. */
	public static void rests(RestingMjolnir hammer, ServerLevel level) {
		UUID owner = hammer.getItem().get(Phase1Items.HAMMER_OWNER);
		if (owner == null) return;
		HammerPlaces.Place place = new HammerPlaces.Place(owner, GlobalPos.of(level.dimension(), hammer.blockPosition()),
				BuiltInRegistries.ITEM.getKey(hammer.getItem().getItem()));
		HammerPlaces places = places(level.getServer());
		if (!place.equals(places.hammers().get(hammer.getUUID()))) save(level.getServer(), places.with(hammer.getUUID(), place));
	}

	public static void gone(UUID hammer, MinecraftServer server) {
		HammerPlaces places = places(server);
		if (places.hammers().containsKey(hammer)) save(server, places.with(hammer, null));
	}

	/** Turns it back in mid-flight, or makes it leave the place where it stands. */
	public static void call(ServerPlayer player) {
		if (CALLS.containsKey(player.getUUID())) return;
		for (ThrownMjolnir flying : inFlight(player)) {
			if (flying.isReturning()) continue;
			flying.comeBack();
			gesture(player);
			return;
		}
		Map.Entry<UUID, HammerPlaces.Place> found = nearest(player).orElse(null);
		if (found == null) return;
		MinecraftServer server = player.level().getServer();
		GlobalPos at = found.getValue().at();
		ServerLevel there = server.getLevel(at.dimension());
		if (there == null) return;
		gesture(player);
		there.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(at.pos()), 3);
		CALLS.put(player.getUUID(), new Call(found.getKey(), at, server.getTickCount() + PATIENCE));
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Call>> it = CALLS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Call> entry = it.next();
			Call call = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			ServerLevel there = server.getLevel(call.at().dimension());
			if (player == null || !player.isAlive() || there == null) {
				it.remove();
			} else if (there.getEntity(call.hammer()) instanceof RestingMjolnir hammer) {
				it.remove();
				leave(player, there, hammer);
			} else if (server.getTickCount() > call.deadline()) {
				it.remove();
				gone(call.hammer(), server); // noted again by the hammer itself, should it still stand somewhere
				player.sendOverlayMessage(Component.translatable("message.mcu.hammer_silent"));
			}
		}
	}

	private static void leave(ServerPlayer player, ServerLevel there, RestingMjolnir hammer) {
		ServerLevel here = (ServerLevel) player.level();
		Vec3 from = hammer.position().add(0, 0.4, 0);
		there.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 30, 0.3, 0.4, 0.3, 0.2);
		there.playSound(null, hammer.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 1f, 0.7f);
		Vec3 start = from;
		Vec3 eye = player.getEyePosition();
		if (there != here) {
			start = eye.add(player.getLookAngle().multiply(1, 0, 1).scale(IN_SIGHT / 2)).add(0, IN_SIGHT / 2, 0); // down from the sky
		} else if (from.distanceTo(eye) > IN_SIGHT) {
			start = eye.add(from.subtract(eye).normalize().scale(IN_SIGHT));
		}
		ThrownMjolnir flying = new ThrownMjolnir(here, player, hammer.getItem().copy());
		hammer.discard();
		flying.snapTo(start);
		flying.comeBack();
		here.addFreshEntity(flying);
	}

	private static void gesture(ServerPlayer player) {
		new ServerPlayerCaster(player).emitCastEvent(ThorAbilities.CALL, ActionSlot.SECONDARY);
	}

	private static List<ThrownMjolnir> inFlight(ServerPlayer player) {
		return ((ServerLevel) player.level()).getEntities(Phase1Entities.THROWN_MJOLNIR, h -> !h.isRemoved() && h.getOwner() == player)
				.stream().map(ThrownMjolnir.class::cast).toList();
	}

	/** Of those standing somewhere, neither carried nor on their way: in the player's dimension first. */
	private static Optional<Map.Entry<UUID, HammerPlaces.Place>> nearest(ServerPlayer player) {
		List<ThrownMjolnir> flying = inFlight(player);
		return places(player.level().getServer()).hammers().entrySet().stream()
				.filter(e -> e.getValue().owner().equals(player.getUUID()))
				.filter(e -> comes(player, BuiltInRegistries.ITEM.getValue(e.getValue().weapon())))
				.filter(e -> flying.stream().noneMatch(f -> BuiltInRegistries.ITEM.getKey(f.getItem().getItem()).equals(e.getValue().weapon())))
				.min(Comparator.comparingDouble(e -> e.getValue().at().dimension() == player.level().dimension()
						? e.getValue().at().pos().distSqr(player.blockPosition()) : Double.MAX_VALUE));
	}

	private static HammerPlaces places(MinecraftServer server) {
		return server.overworld().getAttachedOrElse(McuAttachments.HAMMERS, HammerPlaces.NONE);
	}

	private static void save(MinecraftServer server, HammerPlaces places) {
		server.overworld().setAttached(McuAttachments.HAMMERS, places);
	}
}
