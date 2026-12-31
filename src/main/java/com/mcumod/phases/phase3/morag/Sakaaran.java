package com.mcumod.phases.phase3.morag;

import com.mcumod.phases.phase3.entity.Outworlder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** One of those Korath brings along: a shell, a light rifle, and one of three helmets. */
public class Sakaaran extends Outworlder {

	/** How many helmets they have between them. */
	public static final int LOOKS = 3;

	public Sakaaran(EntityType<? extends Sakaaran> type, Level level) {
		super(type, level);
		xpReward = 6;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.ATTACK_DAMAGE, 4)
				.add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1);
	}

	/** Which of these helmets: like {@link #face}, nothing to save nor to send. */
	public int look() {
		return (int) Math.floorMod(getUUID().getLeastSignificantBits(), (long) LOOKS);
	}

	@Override
	protected boolean isKin(Entity other) {
		return other instanceof Korath || other instanceof Sakaaran;
	}
}
