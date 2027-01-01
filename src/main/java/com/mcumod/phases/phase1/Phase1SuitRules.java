package com.mcumod.phases.phase1;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.ReactorCells;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.Worthiness;
import com.mcumod.phases.phase1.ability.ShieldGuard;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.stark.SuitCharge;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Prediction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side rules ticked every {@link #PERIOD} ticks:
 * <ul>
 *   <li>STATION_ONLY: a Mark piece in an armour slot not sealed by a suit-up platform is moved back to the inventory
 *       (or dropped at the player's feet if full) — never deleted. Creative players are exempt (debug override).</li>
 *   <li>Seals whose slot no longer holds a Mark piece are cleared (piece taken off, died...).</li>
 *   <li>Held abilities tick every tick; hero bodies (serum, Hulk) and Mjolnir's judgement every period.</li>
 *   <li>Resource pools regenerate (batched to limit sync traffic); suit flight and shield guard drain them.</li>
 * </ul>
 */
public final class Phase1SuitRules {

	public static final int PERIOD = 10;

	private Phase1SuitRules() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Phase1SuitRules::tick);
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			McuCore.PIPELINE.channels().tick(new ServerPlayerCaster(player));
		}
		if (server.getTickCount() % PERIOD != 0) return;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			enforceStationOnly(player);
			SuitCharge.enter(player);
			ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
			ResourcePool next = Artillery.cool(player, pool, pool.tick(PERIOD), PERIOD);
			float refill = player.getAttachedOrElse(McuAttachments.REACTOR_CELLS, ReactorCells.NONE)
					.refill(ArcReactor.of(player), ArcReactor.worth(player), ArmorGantryBlockEntity.needsReactor(player), player.getAbilities().flying, FlightBoost.push(player));
			if (HeroPowers.has(player, HeroProfile.IRON_MAN) && next.ratio(ResourceType.ARC_ENERGY) < 1) next = next.add(ResourceType.ARC_ENERGY, refill * PERIOD);
			if (next != pool) player.setAttached(McuAttachments.RESOURCES, next);
			HoverFlight.update(player, PERIOD);
			ShieldGuard.update(player, PERIOD);
			HulkAbilities.update(player, PERIOD);
			Worthiness.enforce(player);
			HeroHealth.update(player, () -> HeroStats.update(player));
			SuitTraits.update(player);
			SuitReport.update(player);
			if (server.getTickCount() % SuitCharge.PERIOD == 0) SuitCharge.regain(player);
		}
	}

	private static void enforceStationOnly(ServerPlayer player) {
		SuitLock lock = player.getAttachedOrCreate(McuAttachments.SUIT_LOCK);
		SuitLock next = lock;
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			ItemStack worn = player.getItemBySlot(slot);
			boolean isStationOnly = MarkSuitPieceItem.isStationOnly(worn);
			if (!isStationOnly) {
				next = next.unseal(piece.ordinal());
			} else if (!lock.isSealed(piece.ordinal()) && !player.isCreative()) {
				player.setItemSlot(slot, ItemStack.EMPTY);
				player.getInventory().placeItemBackInInventory(worn, Prediction.SERVER_ONLY);
			}
		}
		if (next != lock && next.sealedMask() != lock.sealedMask()) player.setAttached(McuAttachments.SUIT_LOCK, next);
	}
}
