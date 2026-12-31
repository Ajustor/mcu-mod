package com.mcumod.phases.story.entity;

import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.winter.WinterSerum;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Bucky Barnes, once somebody has given him his name back: at the outposts of whoever did, beside his friend. */
public class Barnes extends OutpostHero {

	/** What brings him. */
	public static final String AFTER = "mcu:ghost/friend";
	private static final int LINES = 4;
	private static final float SHOT = 7;

	public Barnes(EntityType<? extends Barnes> type, Level level) {
		super(type, level);
		hold(StoryItems.HYDRA_RIFLE);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 140).add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, 0.33)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.FOLLOW_RANGE, 28);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(2, new ShootGoal(this, AIM, 14, 16, 1.05, 24));
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (!(level() instanceof ServerLevel level)) return;
		EnergyBolt.fire(level, this, muzzle(), at, 2.4, SHOT, 0, EnergyBolt.TESSERACT);
		playSound(SoundEvents.SHULKER_SHOOT, 1f, 1.6f);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
		if (Sides.side(player) != Side.HYDRA && WinterSerum.owed(visitor) && WinterSerum.give(visitor)) {
			Stories.hear(visitor, getDisplayName(), "story.mcu.barnes.serum");
			return InteractionResult.SUCCESS;
		}
		String line = Sides.side(player) == Side.HYDRA ? "hydra" : "idle." + random.nextInt(LINES);
		Stories.hear(visitor, getDisplayName(), "story.mcu.barnes." + line);
		return InteractionResult.SUCCESS;
	}
}
