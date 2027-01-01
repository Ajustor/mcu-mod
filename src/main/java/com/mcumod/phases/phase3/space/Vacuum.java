package com.mcumod.phases.phase3.space;

import com.mcumod.McuMod;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.cosmic.CosmicPath;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.story.item.Illusion;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Out in space: no air, and next to no weight. Only space itself is like that; one breathes on every world of the mod.
 * <p>
 * Who holds out: the Mark 50, the Mark 85, the Mark 39 and the Iron Spider, airtight; the machines Vision and Ultron; whoever has a star in the body; whoever has oxygen in a space suit or
 * a mask. The other suits of Iron Man are not airtight. An Asgardian just holds their breath far longer.
 */
public final class Vacuum {

	private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, McuMod.id("vacuum"));
	private static final Identifier WEIGHT = McuMod.id("weightless");
	/** Breath lost each tick, out of 300: eight seconds. An Asgardian loses a point every fifth tick: a minute and a half. */
	private static final int LOSS = 2, ASGARDIAN = 5;
	private static final float HURT = 3f;
	/** What is left of one's weight with an asteroid underfoot, and how far that reaches. */
	private static final double LIGHT = 0.22, PULL = 8;
	/** Bottles fill up in a minute aboard a ship. */
	private static final int REFILL = 2 * Oxygen.FULL / 1200;
	private static final int LOWEST = -200, HIGHEST = 250;

	private Vacuum() {
	}

	static void register() {
		Oxygen.bootstrap();
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Vacuum::tick));
		// What one digs out stays where it is.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ItemEntity && isAirless(level)) entity.setNoGravity(true);
		});
	}

	public static boolean isAirless(Level level) {
		return Space.isSpace(level);
	}

	/** Nothing gets in or out: nanites, or the suit Stark built to leave the atmosphere. */
	public static boolean airtight(Player player) {
		SuitDefinition nano = NanoSuit.suit(player);
		return (nano != null && Oxygen.complete(player, nano) || Oxygen.complete(player, Phase3Suits.MARK_39) || Oxygen.complete(player, Phase3Suits.IRON_SPIDER)) && Oxygen.closed(player)
				&& player.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0) == 0;
	}

	/** Needs no bottle where they are. */
	private static boolean safe(Player player) {
		return player.hasInfiniteMaterials() || player.isSpectator() || Benatar.carries(player) || SyntheticBody.is(player) || CosmicPath.isReady(player) || airtight(player);
	}

	/** Would hold out outside, at least for a while. */
	public static boolean canGoOut(Player player) {
		return player.hasInfiniteMaterials() || SyntheticBody.is(player) || CosmicPath.isReady(player) || airtight(player) || Oxygen.left(Oxygen.source(player)) > 0;
	}

	/** Suffocating right now: breath does not come back. */
	public static boolean suffocates(Player player) {
		return isAirless(player.level()) && !safe(player) && Oxygen.left(Oxygen.source(player)) <= 0;
	}

	/** Afloat in space, on one's own. */
	public static boolean floats(Player player) {
		return isAirless(player.level()) && !player.isPassenger() && !player.isSpectator() && !player.getAbilities().flying;
	}

	/** Called for each tick out of breath under water: a whole space suit gives some from its bottles. Known by both sides. */
	public static boolean breathesBottled(Player player) {
		int left = Oxygen.suited(player) ? Oxygen.left(Oxygen.source(player)) : 0;
		if (left > 0 && player instanceof ServerPlayer diver) spend(diver, left);
		return left > 0;
	}

	/** A second of oxygen each second, and a word when it runs low. */
	private static void spend(ServerPlayer player, int left) {
		if (player.tickCount % 20 != 0) return;
		Oxygen.change(player, -20);
		int now = left - 20;
		if (now <= 0) player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_out"));
		else if (now <= 1200 && (now / 20) % 20 == 0) player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_low", now / 20));
	}

	private static void tick(ServerPlayer player) {
		boolean out = isAirless(player.level());
		weigh(player, out && floats(player));
		// The mask closes by itself, unless there is a helmet in its way.
		boolean masked = out && !Benatar.carries(player) && player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && Oxygen.room(Gear.get(player, GearSlot.FACE)) > 0;
		boolean glasses = !masked && Gear.get(player, GearSlot.FACE).is(Assistants.SMART_GLASSES) && player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
		if (player.getAttachedOrElse(McuAttachments.SPECTACLED, false) != glasses) player.setAttached(McuAttachments.SPECTACLED, glasses);
		boolean horned = !masked && Gear.get(player, GearSlot.FACE).is(Illusion.helmet()) && player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
		if (player.getAttachedOrElse(McuAttachments.HORNED, false) != horned) player.setAttached(McuAttachments.HORNED, horned);
		if (player.getAttachedOrElse(McuAttachments.MASKED, false) != masked) player.setAttached(McuAttachments.MASKED, masked);
		if (!player.isAlive()) return;
		if (Benatar.carries(player)) {
			if (player.tickCount % 20 == 0) Oxygen.change(player, REFILL * 20);
			return;
		}
		if (!out) return;
		player.resetFallDistance();
		if (safe(player)) return;
		int left = Oxygen.left(Oxygen.source(player));
		if (left > 0) {
			spend(player, left);
			return;
		}
		boolean asgardian = HeroPowers.has(player, ThorAbilities.PATH);
		if (asgardian && player.tickCount % ASGARDIAN != 0) return;
		int air = player.getAirSupply() - (asgardian ? 1 : LOSS);
		if (air > -20) {
			player.setAirSupply(air);
			return;
		}
		player.setAirSupply(0);
		ServerLevel level = player.level();
		player.hurtServer(level, level.damageSources().source(DAMAGE), HURT);
	}

	/** An asteroid holds one a little; away from all of them there is no up nor down. */
	private static void weigh(ServerPlayer player, boolean floats) {
		AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
		if (!floats) {
			gravity.removeModifier(WEIGHT);
			return;
		}
		boolean held = player.onGround();
		if (!held) {
			Vec3 from = player.position();
			held = player.level().clip(new ClipContext(from, from.add(0, -PULL, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS;
		}
		double less = (held ? LIGHT : 0) - 1;
		AttributeModifier now = gravity.getModifier(WEIGHT);
		if (now == null || now.amount() != less) gravity.addOrUpdateTransientModifier(new AttributeModifier(WEIGHT, less, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	/**
	 * Small jets, on the belt of a suit or in the soles: up and down as one swims, and one comes to a stop by itself. Run by the
	 * player's own game, like every step they take.
	 */
	public static Vec3 thrust(Player player, boolean up, boolean down) {
		Vec3 v = player.getDeltaMovement();
		double y = v.y;
		if (up) y = Math.min(0.30, y + 0.045);
		else if (down && !player.onGround()) y = Math.max(-0.30, y - 0.045);
		else if (!player.onGround()) y *= 0.92;
		if (player.getY() < LOWEST) y = Math.max(y, 0.1);
		if (player.getY() > HIGHEST) y = Math.min(y, -0.1);
		return new Vec3(v.x, y, v.z);
	}
}
