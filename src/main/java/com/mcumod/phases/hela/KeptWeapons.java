package com.mcumod.phases.hela;

import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.phases.hela.entity.Hela;
import com.mcumod.phases.hela.entity.HelaBlade;
import com.mcumod.phases.phase1.ability.HammerCall;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The weapons Hela caught out of the air, and what she leaves to those who beat her. She only ever shows a picture of them: from the
 * moment she closes her hand the real one is kept with its owner, saved with them and through death, and goes back to them as soon as
 * she no longer holds it, whatever the reason. Without a free place it waits for one; it is never dropped, copied or lost.
 */
public final class KeptWeapons {

	/** Who has theirs in her hand. Anybody else whose weapon is kept gets it back at once: that is all a restart needs. */
	private static final Map<UUID, Hela> HELD = new HashMap<>();
	private static final int REMINDS = 60;

	private KeptWeapons() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(KeptWeapons::tick));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> HELD.remove(handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> HELD.clear());
	}

	/** Out of the air, and into the keeping of its owner, in the same tick. @return false when it is nobody's who is there */
	public static boolean take(Hela by, ReturningWeapon weapon) {
		ItemStack stack = weapon.getItem().copy();
		if (!(weapon.getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.level() != by.level() || weapon.isRemoved() || stack.isEmpty()) return false;
		weapon.discard();
		owe(owner, stack);
		HELD.put(owner.getUUID(), by);
		HammerCall.update(owner);
		owner.sendOverlayMessage(Component.translatable("message.mcu.hela_catches", stack.getHoverName()));
		return true;
	}

	/** Theirs, whatever happens to them until they have it. */
	public static void owe(ServerPlayer player, ItemStack stack) {
		List<ItemStack> kept = new ArrayList<>(of(player));
		kept.add(stack);
		player.setAttached(HelaModule.KEPT, List.copyOf(kept));
	}

	public static List<ItemStack> of(ServerPlayer player) {
		return player.getAttachedOrElse(HelaModule.KEPT, List.of());
	}

	private static void tick(ServerPlayer player) {
		List<ItemStack> kept = of(player);
		if (kept.isEmpty() || !player.isAlive() || player.hasDisconnected()) return;
		Hela by = HELD.get(player.getUUID());
		if (by != null && by.isAlive() && !by.isRemoved() && by.level() == player.level() && by.keepsFrom(player)) return;
		HELD.remove(player.getUUID());
		List<ItemStack> left = new ArrayList<>();
		for (ItemStack stack : kept) if (!give(player, stack.copy())) left.add(stack);
		if (left.size() < kept.size()) {
			player.setAttached(HelaModule.KEPT, left.isEmpty() ? null : List.copyOf(left));
			back(player, by);
		} else if (player.tickCount % REMINDS == 0) player.sendOverlayMessage(Component.translatable("message.mcu.hela_no_room", kept.getFirst().getHoverName()));
	}

	/** Not {@code Inventory.add}, which makes it vanish for whoever builds with a full inventory. */
	private static boolean give(ServerPlayer player, ItemStack stack) {
		if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		else {
			int slot = player.getInventory().getFreeSlot();
			if (slot >= 0) player.getInventory().setItem(slot, stack);
			else if (player.getOffhandItem().isEmpty()) player.setItemInHand(InteractionHand.OFF_HAND, stack);
			else return false;
		}
		return true;
	}

	/** The way it came, for whoever looks. */
	private static void back(ServerPlayer player, Hela from) {
		ServerLevel level = player.level();
		Vec3 to = player.getEyePosition().add(0, -0.5, 0);
		if (from != null && from.level() == level && from.distanceTo(player) < 48) {
			Vec3 hand = from.position().add(0, 1.4, 0);
			for (int i = 0; i <= 24; i++) {
				Vec3 at = hand.lerp(to, i / 24.0);
				level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, 1.1f), at.x, at.y + Math.sin(Math.PI * i / 24) * 0.6, at.z, 1, 0.04, 0.04, 0.04, 0);
			}
		}
		level.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 10, 0.3, 0.3, 0.3, 0.1);
		level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1f, 0.9f);
		HammerCall.update(player);
	}
}
