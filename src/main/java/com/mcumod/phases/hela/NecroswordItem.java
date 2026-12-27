package com.mcumod.phases.hela;

import com.mcumod.phases.hela.entity.FlyingBlade;
import com.mcumod.phases.hela.entity.HelaBlade;
import com.mcumod.phases.hela.entity.HelaRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Hela's sword: right click throws a fan of blades, crouched it sends a line of them out of the ground. Both do more under her antlers. */
public class NecroswordItem extends Item {

	private static final int THROW = 22, RAISE = 60;
	private static final float THROWN = 6, RAISED = 9;

	public NecroswordItem(Properties properties) {
		super(properties);
	}

	/** Blades of one throw. */
	public static int blades(boolean crowned) {
		return crowned ? 5 : 3;
	}

	/** Blades of one line out of the ground. */
	public static int row(boolean crowned) {
		return crowned ? 8 : 5;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		boolean ground = player.isShiftKeyDown(), crowned = HelaItems.wearsHeaddress(player);
		if (level instanceof ServerLevel here) {
			if (ground ? raise(here, player, crowned) == 0 : !cast(here, player, hand, crowned)) return InteractionResult.FAIL;
			stack.hurtAndBreak(1, player, hand);
		}
		player.getCooldowns().addCooldown(stack, ground ? RAISE : THROW);
		return InteractionResult.SUCCESS;
	}

	private static boolean cast(ServerLevel level, Player player, InteractionHand hand, boolean crowned) {
		Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
		double side = hand == InteractionHand.MAIN_HAND ? 0.3 : -0.3, yaw = Math.toRadians(player.getYRot());
		Vec3 from = eye.add(look.scale(0.5)).add(-Math.cos(yaw) * side, -0.2, -Math.sin(yaw) * side);
		for (double turn : HelaRules.fan(blades(crowned), crowned ? 16 : 9)) {
			Vec3 to = eye.add(look.yRot((float) Math.toRadians(turn)).scale(24));
			FlyingBlade.cast(level, player, from, to.subtract(from).normalize(), 1.7, THROWN);
		}
		level.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.8f, 1.3f);
		return true;
	}

	/** Straight ahead along the ground, one after the other. @return how many found a place */
	private static int raise(ServerLevel level, Player player, boolean crowned) {
		Vec3 way = Vec3.directionFromRotation(0, player.getYRot());
		int done = 0;
		double y = player.getY();
		for (int i = 0; i < row(crowned); i++) {
			Vec3 at = player.position().add(way.scale(1.9 + i * 1.5));
			Vec3 floor = HelaBlade.floor(level, at.x, y, at.z);
			if (floor == null) break;
			y = floor.y; // up and down the slope
			HelaBlade.raise(level, player, floor, 5 + i * 2, 12, 1f, RAISED, null);
			done++;
		}
		if (done > 0) level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 1f, 0.7f);
		return done;
	}
}
