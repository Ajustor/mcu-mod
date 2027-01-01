package com.mcumod.phases.hawkeye;

import com.mcumod.core.McuCore;
import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.entity.Trooper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What an agent does with the bow of Hawkeye in hand: one key lets an arrow go, another chooses which, a third lets three go at once. Every arrow looks for
 * whoever was ahead. Ids are frozen.
 */
public final class Hawkeye {

	public static final AbilityId SWITCH = AbilityId.mcu("arrow_switch");
	public static final AbilityId VOLLEY = AbilityId.mcu("arrow_volley");
	public static final double RANGE = 48;
	/** How far from where they look somebody may be, in degrees: for an arrow, for three, and for whoever is no enemy. */
	private static final double WIDE = 25, VOLLEY_WIDE = 40, SURE = 3;
	private static final int THREE = 3;
	private static final int HELD = 211; // a little before what other things in the hand do

	/** Which arrow comes next, by ordinal. Never saved. */
	public static final AttachmentType<Integer> CHOSEN = AttachmentRegistry.create(McuMod.id("hawkeye_arrow"),
			b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	private Hawkeye() {
	}

	static void register() {
		for (ArrowKind kind : ArrowKind.ALL) McuCore.ABILITIES.register(new Shot(kind));
		McuCore.ABILITIES.register(new Switch());
		McuCore.ABILITIES.register(new Volley());
		McuCore.INPUT_ROUTER.register(HELD, (caster, slot) -> caster.handle(Player.class).filter(Hawkeye::isArcher).map(player -> switch (slot) {
			case PRIMARY -> chosen(player).id;
			case SECONDARY -> SWITCH;
			case UTILITY -> VOLLEY;
			default -> null;
		}).map(Hawkeye::grant));
	}

	private static AbilityProvider.Grant grant(AbilityId id) {
		return new AbilityProvider.Grant(id, AbilitySource.ITEM, 1);
	}

	/** Whether that power lets arrows go. */
	public static boolean isShot(String power) {
		if (power.equals(VOLLEY.toString())) return true;
		for (ArrowKind kind : ArrowKind.ALL) if (power.equals(kind.id.toString())) return true;
		return false;
	}

	public static boolean holds(Player player) {
		return SoldierAbilities.handHolding(player, HawkeyeItems.BOW) != null;
	}

	/** An agent, with the bow in hand. Both sides. */
	public static boolean isArcher(Player player) {
		return holds(player) && HeroPowers.has(player, AgentAbilities.PATH) && player.isAlive() && !player.isSpectator();
	}

	/** How many of them are left; plain ones never run out with the quiver on the back. */
	static int left(Player player, ArrowKind kind) {
		if (kind == ArrowKind.PLAIN && Gear.wears(player, HawkeyeItems.QUIVER) || player.hasInfiniteMaterials()) return Integer.MAX_VALUE;
		return player.getInventory().countItem(kind.item());
	}

	/** The one that comes next: a plain one when there is none left of what was chosen. */
	public static ArrowKind chosen(Player player) {
		ArrowKind kind = ArrowKind.at(player.getAttachedOrElse(CHOSEN, 0));
		return left(player, kind) > 0 ? kind : ArrowKind.PLAIN;
	}

	private static void take(ServerPlayer player, ArrowKind kind) {
		int left = left(player, kind);
		if (left == Integer.MAX_VALUE) return;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.is(kind.item())) continue;
			stack.shrink(1);
			break;
		}
		if (kind != ArrowKind.PLAIN) tell(player, kind);
	}

	private static void tell(ServerPlayer player, ArrowKind kind) {
		int left = left(player, kind);
		Component name = Component.translatable("skill.mcu." + kind.id.path());
		player.sendOverlayMessage(left == Integer.MAX_VALUE ? name : Component.translatable("message.mcu.hawkeye.left", name, left));
	}

	// ------------------------------------------------------------------------------------------------ whom it is for

	/** Whoever it may look for, the one closest to the middle of the view first. Both sides ask: the client shows the first. */
	public static List<Entity> aimed(Player player, double wide, int most) {
		Vec3 look = player.getLookAngle(), eye = player.getEyePosition();
		record Seen(Entity who, double off) {
		}
		List<Seen> seen = new ArrayList<>();
		for (Entity one : player.level().getEntities(player, player.getBoundingBox().inflate(RANGE), one -> one instanceof Clay || Combat.canHit(player, one) && !isComrade(player, one))) {
			Vec3 to = one.getBoundingBox().getCenter().subtract(eye);
			double away = to.length();
			if (away > RANGE || away < 0.1) continue;
			double off = Math.toDegrees(Math.acos(Math.clamp(to.scale(1 / away).dot(look), -1, 1)));
			if (off > (isFoe(player, one) ? wide : Math.max(SURE, Math.toDegrees(Math.atan(one.getBbWidth() / away)))) || !player.hasLineOfSight(one)) continue;
			seen.add(new Seen(one, off));
		}
		return seen.stream().sorted(Comparator.comparingDouble(Seen::off)).limit(most).map(Seen::who).toList();
	}

	/** Somebody worth an arrow without being asked: nobody's cow, and another player only if they are on the other side. */
	private static boolean isFoe(Player player, Entity one) {
		if (one instanceof Player other) return !Combat.isFriend(player, other);
		return one instanceof Clay || one instanceof Enemy || one instanceof Trooper || one instanceof Mob mob && mob.getTarget() == player;
	}

	/** The agents and the heroes one fights along with. */
	private static boolean isComrade(Player player, Entity one) {
		return Sides.areComrades(one, player) || one instanceof Trooper soldier && !(one instanceof Enemy) && !Sides.areFoes(soldier, player);
	}

	/** What the client shows: whom the next arrow is for, or null. */
	public static Entity next(Player player) {
		List<Entity> first = aimed(player, WIDE, 1);
		return first.isEmpty() ? null : first.getFirst();
	}

	// ------------------------------------------------------------------------------------------------ the keys

	/** Says why one of its keys does nothing. */
	public static void explain(ServerPlayer player, ActionSlot slot, CastResult result) {
		if (!holds(player) || slot != ActionSlot.PRIMARY && slot != ActionSlot.UTILITY) return;
		if (!HeroPowers.has(player, AgentAbilities.PATH)) player.sendOverlayMessage(Component.translatable("message.mcu.hawkeye.agent"));
		else if (result == CastResult.PREREQUISITE_FAILED && left(player, ArrowKind.PLAIN) == 0) player.sendOverlayMessage(Component.translatable("message.mcu.hawkeye.none"));
	}

	private static AbilityCost stamina(float amount, int cooldown) {
		return new AbilityCost(ResourceType.STAMINA, amount, 0f, cooldown);
	}

	private static void loose(ServerPlayer player, ServerLevel level, ArrowKind kind, Entity target, float turned) {
		HawkArrow arrow = new HawkArrow(level, player, kind, target, HeroPowers.damage(player, AgentAbilities.PATH, kind.damage));
		Vec3 way = Vec3.directionFromRotation(player.getXRot(), player.getYRot() + turned);
		arrow.shoot(way.x, way.y, way.z, (float) HomingRules.SPEED, 0);
		level.addFreshEntity(arrow);
	}

	private static final class Shot extends PlayerAbility {
		private final ArrowKind kind;

		Shot(ArrowKind kind) {
			super(kind.id, AgentAbilities.PATH, stamina(kind == ArrowKind.PLAIN ? 4f : 8f, kind.reload));
			this.kind = kind;
		}

		@Override
		protected boolean canUse(Player player) {
			return isArcher(player) && left(player, kind) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			loose(player, level, kind, next(player), 0);
			take(player, kind);
			return true;
		}
	}

	/** Three plain ones at once, each for somebody else as long as there are enough of them. */
	private static final class Volley extends PlayerAbility {
		Volley() {
			super(VOLLEY, AgentAbilities.PATH, stamina(22f, 100));
		}

		@Override
		protected boolean canUse(Player player) {
			return isArcher(player) && left(player, ArrowKind.PLAIN) >= THREE;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<Entity> targets = aimed(player, VOLLEY_WIDE, THREE);
			for (int i = 0; i < THREE; i++) {
				loose(player, level, ArrowKind.PLAIN, targets.isEmpty() ? null : targets.get(i % targets.size()), (i - 1) * 12);
				take(player, ArrowKind.PLAIN);
			}
			return true;
		}
	}

	/** The next one they have; the one before when crouching. */
	private static final class Switch extends PlayerAbility {
		Switch() {
			super(SWITCH, AgentAbilities.PATH, AbilityCost.free(4));
		}

		@Override
		protected boolean canUse(Player player) {
			return isArcher(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			int way = player.isShiftKeyDown() ? -1 : 1, from = chosen(player).ordinal();
			ArrowKind next = ArrowKind.PLAIN;
			for (int i = 1; i <= ArrowKind.ALL.length; i++) {
				next = ArrowKind.at(from + way * i);
				if (next == ArrowKind.PLAIN || left(player, next) > 0) break;
			}
			player.setAttached(CHOSEN, next.ordinal());
			tell(player, next);
			level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.5f);
			return true;
		}
	}
}
