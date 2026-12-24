package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.Phase1SuitRules;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Mark 50. It flows out of the reactor and back; its nanites make a weapon out of the right arm, or mend the suit.
 * All of that comes out of one store, so one has to choose.
 */
public final class NanoSuit {

	/** What is left to build with. Kept while the suit is away. */
	public static final ResourceType NANITES = ResourceType.register(new ResourceType("nanites", 100f, 0.07f, true, false));

	/** In the order the key goes through them. */
	public enum Weapon {
		BLADE, SHIELD, CANNON, HAMMER;

		public final AbilityId id = AbilityId.mcu("nano_" + name().toLowerCase(java.util.Locale.ROOT));
		private static final Weapon[] ALL = values();

		public static Weapon of(Player player) {
			return ALL[Math.floorMod(player.getAttachedOrElse(McuAttachments.NANO_WEAPON, 0), ALL.length)];
		}
	}

	public static final AbilityId SWITCH = AbilityId.mcu("nano_switch");
	public static final AbilityId REPAIR = AbilityId.mcu("nano_repair");

	/** Ticks it takes to cover the body, and to leave it. */
	public static final int FORM = 28, FOLD = 22;
	public static final double BLADE_RANGE = 4, BLADE_ANGLE = 60, CANNON_RANGE = 40, HAMMER_RADIUS = 5;
	/** Below this the suit no longer mends itself: enough is left for a weapon. */
	private static final float SPARE = 25f;
	private static final float PER_DAMAGE = 1.2f, GUARD_COS = 0.35f;

	/** When those taking it off will be out of it. */
	private static final Map<ServerPlayer, Integer> FOLDING = new WeakHashMap<>();

	private NanoSuit() {
	}

	static void register(AbilityRegistry registry) {
		HeroHealth.add("mark50", 28);
		SuitTraits.add("mark50", SuitTraits.flight(0.085f, 0.45f, true, 0.1));
		registry.register(new Blade());
		registry.register(new Shield());
		registry.register(new Cannon());
		registry.register(new Hammer());
		registry.register(new Switch());
		registry.register(new Repair());
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(victim instanceof ServerPlayer player) || !guards(player, source, amount));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(FOLDING.keySet())) folding(player);
		});
	}

	public static boolean wears(Player player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn && worn.suit() == Phase3Suits.MARK_50;
	}

	/** Its weapons answer. */
	public static boolean armed(Player player) {
		return HeroPowers.has(player, IronManAbilities.PATH) && wears(player, SuitPiece.CHEST) && !player.getAttachedOrElse(McuAttachments.NANO_FOLDING, false);
	}

	// ------------------------------------------------------------------------------------------------ on and off

	/** All of it at once, over whatever is worn. Clients see it spread. */
	public static void form(ServerPlayer player, List<ItemStack> pieces) {
		for (ItemStack stack : pieces) {
			if (!(stack.getItem() instanceof MarkSuitPieceItem item)) continue;
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(item.piece());
			ItemStack before = player.getItemBySlot(slot).copy();
			player.setItemSlot(slot, stack.copy());
			if (before.isEmpty() || UnderSuit.keep(player, item.piece(), before)) continue;
			if (!player.getInventory().add(before)) player.drop(before, true, Prediction.SERVER_ONLY);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.9f);
	}

	/** Starts taking it off. False when nothing of it is worn. */
	public static boolean fold(ServerPlayer player) {
		boolean any = false;
		for (SuitPiece piece : SuitPiece.values()) any |= wears(player, piece);
		if (!any) return false;
		if (FOLDING.putIfAbsent(player, player.level().getServer().getTickCount() + FOLD) == null) {
			player.setAttached(McuAttachments.NANO_FOLDING, true);
			player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7f, 1.9f);
		}
		return true;
	}

	private static void folding(ServerPlayer player) {
		boolean gone = player.isRemoved() || !player.isAlive();
		if (!gone && player.level().getServer().getTickCount() < FOLDING.get(player)) return;
		FOLDING.remove(player);
		// Without its housing it stays on.
		if (!gone) SuitCarrierItem.storeNow(player, Phase3Suits.MARK_50);
		player.setAttached(McuAttachments.NANO_FOLDING, false);
	}

	/** Batched every period. */
	public static void update(ServerPlayer player) {
		boolean on = wears(player, SuitPiece.CHEST) && HeroPowers.has(player, IronManAbilities.PATH);
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (pool.isEnabled(NANITES) != on) player.setAttached(McuAttachments.RESOURCES, pool = pool.setEnabled(NANITES, on));
		if (!on || player.tickCount % 20 >= Phase1SuitRules.PERIOD || pool.get(NANITES) < SPARE) return;
		ItemStack worst = worst(player);
		if (worst.isEmpty()) return;
		worst.setDamageValue(worst.getDamageValue() - 4);
		player.setAttached(McuAttachments.RESOURCES, pool.add(NANITES, -0.8f));
	}

	/** The most worn piece of the suit; empty when it is as new. */
	private static ItemStack worst(Player player) {
		ItemStack worst = ItemStack.EMPTY;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (wears(player, piece) && worn.getDamageValue() > (worst.isEmpty() ? 0 : worst.getDamageValue())) worst = worn;
		}
		return worst;
	}

	private static AbilityCost nanites(float amount, float heat, int cooldown) {
		return new AbilityCost(NANITES, amount, heat, cooldown);
	}

	// ------------------------------------------------------------------------------------------------ weapons

	private abstract static class Made extends PlayerAbility {
		private final Weapon weapon;

		Made(Weapon weapon, AbilityCost cost) {
			super(weapon.id, IronManAbilities.PATH, cost);
			this.weapon = weapon;
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player) && Weapon.of(player) == weapon;
		}
	}

	private static final class Blade extends Made {
		Blade() {
			super(Weapon.BLADE, nanites(4f, 0f, 9));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inCone(player, BLADE_RANGE, BLADE_ANGLE)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, 11f, 0.55f));
				Combat.knock(e, player.getLookAngle(), 0.25, 0.08);
			}
			return true;
		}
	}

	/** Held up, it stops everything from the front and pays for it in nanites. */
	private static final class Shield extends PlayerAbility.Channeled {
		Shield() {
			super(Weapon.SHIELD.id, IronManAbilities.PATH, nanites(3f, 0f, 15), nanites(0.2f, 0f, 0), 0, 400);
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player) && Weapon.of(player) == Weapon.SHIELD;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return canUse(player); // lowered when the weapon changes or the suit leaves
		}
	}

	/** The shield takes that blow. One it cannot pay for goes through, and there is no shield left. */
	private static boolean guards(ServerPlayer player, DamageSource source, float damage) {
		ChannelState held = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
		Vec3 from = source.getSourcePosition();
		if (!held.ability().equals(Weapon.SHIELD.id.toString()) || from == null || source.is(DamageTypeTags.BYPASSES_SHIELD)) return false;
		Vec3 to = from.subtract(player.position()).multiply(1, 0, 1).normalize();
		if (to.dot(Vec3.directionFromRotation(0f, player.getYRot())) < GUARD_COS) return false;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		float price = damage * PER_DAMAGE;
		player.setAttached(McuAttachments.RESOURCES, pool.add(NANITES, -price));
		boolean enough = pool.get(NANITES) >= price;
		player.level().playSound(null, player.blockPosition(), enough ? SoundEvents.SHIELD_BLOCK.value() : SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1f, 1.3f);
		return enough;
	}

	private static final class Cannon extends Made {
		Cannon() {
			super(Weapon.CANNON, nanites(14f, 12f, 35));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.alongBeam(player, Combat.lookEnd(player, CANNON_RANGE), 0.8)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, 18f, 0.38f));
				Combat.knock(e, player.getLookAngle(), 1.1, 0.25);
			}
			IronManAbilities.recoil(player, 0.3);
			return true;
		}
	}

	private static final class Hammer extends Made {
		Hammer() {
			super(Weapon.HAMMER, nanites(12f, 4f, 45));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inRadius(player, hammerFalls(player), HAMMER_RADIUS)) {
				e.hurtServer(level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, 14f, 0.55f));
				Combat.knock(e, e.position().subtract(player.position()), 0.7, 0.55);
			}
			return true;
		}
	}

	public static Vec3 hammerFalls(Player player) {
		return player.position().add(Vec3.directionFromRotation(0f, player.getYRot()).scale(1.8));
	}

	/** Next weapon; the one before when crouching. */
	private static final class Switch extends PlayerAbility {
		Switch() {
			super(SWITCH, IronManAbilities.PATH, AbilityCost.free(4));
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			int next = Math.floorMod(Weapon.of(player).ordinal() + (player.isShiftKeyDown() ? -1 : 1), Weapon.ALL.length);
			player.setAttached(McuAttachments.NANO_WEAPON, next);
			player.sendOverlayMessage(Component.translatable("skill.mcu." + Weapon.ALL[next].id.path()));
			return true;
		}
	}

	private static final class Repair extends PlayerAbility {
		Repair() {
			super(REPAIR, IronManAbilities.PATH, nanites(45f, 0f, 400));
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (worst(player).isEmpty() && player.getHealth() >= player.getMaxHealth()) {
				player.sendOverlayMessage(Component.translatable("message.mcu.nothing_to_repair"));
				return false;
			}
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
				if (wears(player, piece)) worn.setDamageValue(Math.max(0, worn.getDamageValue() - Math.round(worn.getMaxDamage() * 0.3f)));
			}
			player.heal(8f);
			return true;
		}
	}
}
