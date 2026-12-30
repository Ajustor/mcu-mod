package com.mcumod.phases.phase2.ability;

import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase2.entity.Restraint;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.SuitParts;
import net.minecraft.world.item.ItemStack;
import com.mcumod.phases.phase2.item.Phase2Suits;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;

/** The Mark 44: a frame the size of the Hulk, and the piston fist that goes with it. */
public final class Hulkbuster {

	public static final AbilityId JACKHAMMER = AbilityId.mcu("jackhammer");
	public static final AbilityId GRIP = AbilityId.mcu("iron_grip");
	public static final AbilityId CAGE = AbilityId.mcu("veronica_cage");
	public static final double REACH = 6, CAGE_RANGE = 32;
	/** Ticks the hand stays closed, and the time between two squeezes. */
	public static final int GRIP_TICKS = 70, SQUEEZE = 10;
	private static final int CAGED = 240;
	private static final double THROW = 1.8;
	/** Who is in whose hand. Server only. */
	private static final Map<UUID, LivingEntity> GRIPPED = new HashMap<>();
	/** Ticks between two blows. */
	public static final int RHYTHM = 5;
	/** Ten blows on someone with their back to a wall take about half their hearts, like a full salvo of missiles. */
	private static final float AGAINST_PLAYERS = 0.15f;
	private static final Identifier FRAME = McuMod.id("hulkbuster");

	/** How much bigger than its wearer. */
	public static final double GROWTH = 0.65;

	private Hulkbuster() {
	}

	/** How much bigger a piece is than the body it closes on. @param body null for one that is on nobody */
	public static float size(ItemStack piece, Player body) {
		return piece.getItem() instanceof MarkSuitPieceItem it && it.suit() == Phase2Suits.HULKBUSTER ? missing(body) : 1f;
	}

	/** How much that body still has to grow to be as big as its frame: it only does once it has all of it. */
	public static float missing(Player body) {
		return body != null && body.getAttribute(Attributes.SCALE).hasModifier(FRAME) ? 1f : (float) (1 + GROWTH);
	}

	/** Where that part of a piece is on somebody. */
	public static Vec3 place(SuitPart part, ItemStack piece, Player player) {
		float size = size(piece, player);
		return part.place(player.position(), player.yBodyRot, player.getBbHeight() * size, player.getScale() * size);
	}

	/** Every piece of that suit is on. */
	public static boolean wearsAll(Player player, SuitDefinition suit) {
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (!worn.is(Phase1Items.piece(suit, piece)) || SuitParts.isShare(worn)) return false;
		}
		return true;
	}

	/** The body only grows once the frame is complete. */
	public static void update(ServerPlayer player) {
		boolean on = wearsAll(player, Phase2Suits.HULKBUSTER);
		HeroStats.set(player, Attributes.SCALE, FRAME, on, GROWTH, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, FRAME, on, 9, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ATTACK_KNOCKBACK, FRAME, on, 1.5, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.KNOCKBACK_RESISTANCE, FRAME, on, 1, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, FRAME, on, -0.1, Operation.ADD_MULTIPLIED_BASE);
		HeroStats.set(player, Attributes.STEP_HEIGHT, FRAME, on, 0.6, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ENTITY_INTERACTION_RANGE, FRAME, on, 1.5, Operation.ADD_VALUE);
	}

	private static boolean worn(Player player) {
		return HeroPowers.has(player, IronManAbilities.PATH) && wearsAll(player, Phase2Suits.HULKBUSTER);
	}

	/** In the hand of somebody. */
	public static boolean isGripped(LivingEntity who) {
		return GRIPPED.containsValue(who);
	}

	static void register(AbilityRegistry registry) {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> GRIPPED.clear());
		registry.register(new Jackhammer());
		registry.register(new Grip());
		registry.register(new Cage());
	}

	/** Held: the hand closes on somebody, lifts and squeezes them. Let go, it throws them that way. */
	private static final class Grip extends PlayerAbility.Channeled {
		Grip() {
			super(GRIP, IronManAbilities.PATH, SuitWeapons.arc(70f, 8f, 160), SuitWeapons.arc(2f, 0.3f, 0), 0, GRIP_TICKS);
		}

		@Override
		protected boolean canUse(Player player) {
			return worn(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity caught = Combat.inCone(player, REACH, 30).stream().filter(e -> e.getBbWidth() <= 3 && !e.isPassenger())
					.min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
			if (caught == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			GRIPPED.put(player.getUUID(), caught);
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			LivingEntity caught = GRIPPED.get(player.getUUID());
			if (caught == null || !caught.isAlive() || caught.level() != level || caught.distanceTo(player) > REACH * 1.6 || !worn(player)) return false;
			Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(2.2 + caught.getBbWidth() / 2)).add(0, -0.6 * caught.getBbHeight(), 0);
			Vec3 pull = hand.subtract(caught.position()).scale(0.5);
			push(caught, pull.length() > 1.4 ? pull.normalize().scale(1.4) : pull);
			caught.resetFallDistance();
			if (tick % SQUEEZE == 0) Combat.burn(caught, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, caught, 5f, 0.3f));
			return true;
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			LivingEntity caught = player == null ? null : GRIPPED.remove(player.getUUID());
			if (caught == null || !caught.isAlive() || caught.level() != player.level() || caught.distanceTo(player) > REACH * 1.6) return;
			push(caught, player.getLookAngle().scale(THROW).add(0, 0.3, 0));
			Combat.burn(caught, player.level(), player.damageSources().playerAttack(player), SuitWeapons.damage(player, caught, 8f, 0.4f));
		}

		private static void push(LivingEntity target, Vec3 motion) {
			target.setDeltaMovement(motion);
			target.syncVelocity = true;
		}
	}

	/** Veronica drops a cell around whoever one looks at. Its prisoner beats against it, and gets out in the end. */
	private static final class Cage extends PlayerAbility {
		Cage() {
			super(CAGE, IronManAbilities.PATH, SuitWeapons.arc(160f, 0f, 500));
		}

		@Override
		protected boolean canUse(Player player) {
			return worn(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = Restraint.aimed(player, CAGE_RANGE);
			if (target == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			Restraint.hold(level, target, true, CAGED);
			return true;
		}
	}

	/** Held: one blow after another, each hand in turn. */
	static final class Jackhammer extends PlayerAbility.Channeled {
		Jackhammer() {
			super(JACKHAMMER, IronManAbilities.PATH, SuitWeapons.arc(60f, 6f, 120), SuitWeapons.arc(4f, 0.8f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return worn(player);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % RHYTHM != 1) return true;
			player.swing(tick / RHYTHM % 2 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
			float damage = HeroPowers.damage(player, IronManAbilities.PATH, 5f);
			for (LivingEntity e : Combat.inCone(player, REACH, 40)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), e instanceof Player ? damage * AGAINST_PLAYERS : damage);
				Combat.knock(e, player.getLookAngle(), 0.12, 0.02);
			}
			return true;
		}
	}
}
