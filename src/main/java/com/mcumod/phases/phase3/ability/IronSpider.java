package com.mcumod.phases.phase3.ability;

import com.mcumod.McuMod;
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
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Iron Spider: the webs and gadgets of the other suit, in nanites that mend themselves, and four legs out of the back.
 * They strike, cross in front of a blow, and hold on to walls. Everything but the plates asks for the powers of Spider-Man.
 */
public final class IronSpider {

	public static final AbilityId LEGS = AbilityId.mcu("spider_legs");
	public static final double RANGE = 4.2, ANGLE = 65;
	/** One for each target; alone, somebody gets them all, but the last ones find what the first ones left. */
	private static final float STAB = 6f, MORE = 2.5f, PLAYERS = 0.5f;
	private static final float PER_DAMAGE = 2.5f, GUARD_COS = 0.2f;
	private static final Identifier GRIP = McuMod.id("iron_spider_grip");

	private IronSpider() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Legs());
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(victim instanceof ServerPlayer player) || !parries(player, source, amount));
	}

	/** Has the legs, and the powers to move them. */
	public static boolean legs(Player player) {
		return SpiderAbilities.wears(player, Phase3Suits.IRON_SPIDER) && SpiderAbilities.spider(player);
	}

	/** Held in front. Known to everyone. */
	public static boolean guards(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(LEGS.toString());
	}

	/** Base damage somebody takes when so many legs are for them. */
	public static float stab(int legs) {
		return legs <= 0 ? 0 : STAB + MORE * (legs - 1);
	}

	/** Batched every period. */
	public static void update(ServerPlayer player) {
		boolean holds = legs(player) && WallCrawl.holds(player);
		HeroStats.set(player, Attributes.KNOCKBACK_RESISTANCE, GRIP, holds, 0.8, Operation.ADD_VALUE); // nobody shakes it off a wall
		if (player.tickCount % 40 >= 10) return;
		// The nanites close what was torn, slowly and on their own.
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (worn.getItem() instanceof MarkSuitPieceItem item && item.suit() == Phase3Suits.IRON_SPIDER && worn.getDamageValue() > 0) worn.setDamageValue(worn.getDamageValue() - 1);
		}
	}

	/** The legs take that blow, for some breath. One that costs too much goes through. */
	private static boolean parries(ServerPlayer player, DamageSource source, float damage) {
		Vec3 from = source.getSourcePosition();
		if (!guards(player) || !legs(player) || from == null || source.is(DamageTypeTags.BYPASSES_SHIELD)) return false;
		Vec3 to = from.subtract(player.position()).multiply(1, 0, 1).normalize();
		if (to.dot(Vec3.directionFromRotation(0f, player.getYRot())) < GUARD_COS) return false;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		float price = damage * PER_DAMAGE;
		boolean enough = pool.get(ResourceType.STAMINA) >= price;
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.STAMINA, -price));
		player.level().playSound(null, player.blockPosition(), enough ? SoundEvents.SHIELD_BLOCK.value() : SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1f, 1.5f);
		return enough;
	}

	/** Pressed, the four legs strike what is ahead; held, they stay crossed in front. */
	private static final class Legs extends PlayerAbility.Channeled {
		Legs() {
			super(LEGS, SpiderAbilities.PATH, SpiderAbilities.stamina(10f, 16), new AbilityCost(ResourceType.STAMINA, 0.6f, 0f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return legs(player) && PymSize.of(player) == PymSize.NORMAL;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<LivingEntity> ahead = Combat.inCone(player, RANGE, ANGLE);
			int targets = Math.min(4, ahead.size());
			for (int i = 0; i < targets; i++) {
				LivingEntity e = ahead.get(i);
				float damage = HeroPowers.damage(player, SpiderAbilities.PATH, stab(4 / targets + (i < 4 % targets ? 1 : 0)));
				Combat.burn(e, level, player.damageSources().playerAttack(player), e instanceof Player ? damage * PLAYERS : damage);
				Combat.knock(e, player.getLookAngle(), 0.45, 0.12);
			}
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return canUse(player);
		}
	}
}
