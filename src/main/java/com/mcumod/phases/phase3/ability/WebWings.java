package com.mcumod.phases.phase3.ability;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase3.item.Phase3Suits;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The sails between the arms and the flanks of Spider-Man's suit: jump while falling to open them, land or touch a wall to
 * close them. The game's own gliding, without an elytra to wear out: they brake a fall and carry far, they never climb.
 */
public final class WebWings {

	/** Below this there is no room to open them, and jumping there means something else. */
	private static final double ROOM = 2;
	private static final double DRAG = 0.985, RISE = 0.8, FASTEST = 1.15;

	/** This game's own player has just leapt off a wall, or hangs from a line: that jump does not open them. */
	public static boolean busy;

	private WebWings() {
	}

	static void register() {
		EntityElytraEvents.CUSTOM.register((entity, tick) -> entity instanceof Player player && worn(player)
				&& (player.isFallFlying() || !player.level().isClientSide() || mayOpen(player)));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !source.is(DamageTypes.FLY_INTO_WALL) || !(victim instanceof Player player) || !worn(player));
		// Not made for rockets.
		UseItemCallback.EVENT.register((player, level, hand) -> player.getItemInHand(hand).is(Items.FIREWORK_ROCKET) && glides(player) ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	/** Sewn into that suit alone. */
	public static boolean worn(Player player) {
		return SpiderAbilities.wears(player, Phase3Suits.SPIDER_MAN) && SpiderAbilities.spider(player) && player.isAlive() && !player.isInWater()
				&& PymSize.of(player) == PymSize.NORMAL && !player.hasAttached(McuAttachments.WEB_LINE);
	}

	/** Open, and carrying them. */
	public static boolean glides(LivingEntity entity) {
		return entity.isFallFlying() && entity instanceof Player player && worn(player);
	}

	private static boolean mayOpen(Player player) {
		return !busy && player.getDeltaMovement().y < 0 && WallCrawl.known(player) == WallCrawl.NONE
				&& player.level().noCollision(player, player.getBoundingBox().expandTowards(0, -ROOM, 0));
	}

	/** Their share in one tick of gliding: cloth is no elytra. */
	public static Vec3 brake(Vec3 speed) {
		Vec3 out = new Vec3(speed.x * DRAG, speed.y > 0 ? speed.y * RISE : speed.y, speed.z * DRAG);
		return out.length() > FASTEST ? out.normalize().scale(FASTEST) : out;
	}
}
