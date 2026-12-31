package com.mcumod.phases.octopus;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.octopus.ArmTasks.Job;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The way of whoever would rather build: claws that dig wide, bring back what falls, fight on their own for a while, and mend. */
final class Engineer {

	/** How long two arms fight, what each rank adds, and between two blows; how far, and how hard. */
	private static final int FREE = 240, LONGER = 40, RHYTHM = 8, ARMS = 2;
	private static final double AROUND = 6;
	private static final float BLOW = 4f;
	/** Something that lies there is brought back from that far, a claw at a time. */
	private static final double FETCH = 6, NEAR = 1.2, HEAP = 1.5;
	private static final int LOOKS = 6, CARRIES = 24;
	/** Ticks between two times they mend, how long a claw stays, and how far friends may be. */
	private static final int MENDS = 40, STAYS = 16;
	private static final double FRIENDS = 4;
	private static final int PLATES = 2;
	private static final int[] ANY = {1, 3, 0, 2};

	private Engineer() {
	}

	static void tick(Rig rig, long now) {
		ServerPlayer player = rig.player;
		if (now < rig.free) fight(rig, now);
		if (HeroPowers.rank(player, Octopus.ENGINEER) > 0) fetch(rig, now);
		if (now % MENDS == 0 && HeroPowers.rank(player, Octopus.MENDER) > 0) mend(rig, now);
	}

	// ------------------------------------------------------------------------------------------------ on their own

	private static void fight(Rig rig, long now) {
		if (now < rig.nextFree || rig.tasks.count(Job.FIGHT) >= ARMS) return;
		LivingEntity threat = threat(rig.player);
		if (threat == null) return;
		int arm = rig.tasks.take(Job.FIGHT, now, now + ArmMotion.STRIKE, rig.tasks.inTurn());
		if (arm == ArmTasks.NONE) return;
		rig.nextFree = now + RHYTHM;
		ClawStrikes.send(rig, arm, Job.FIGHT, now, threat, threat.getBoundingBox().getCenter(), BLOW);
	}

	/** The nearest of those who are after them. */
	private static LivingEntity threat(ServerPlayer player) {
		return Combat.around(player, player.getBoundingBox().inflate(AROUND)).stream()
				.filter(e -> e instanceof Mob mob && mob.getTarget() == player || player.getLastHurtByMob() == e && player.tickCount - player.getLastHurtByMobTimestamp() < 100)
				.filter(e -> e.distanceTo(player) <= ClawStrikes.REACH + 1 && player.hasLineOfSight(e)).min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
	}

	static final class FreeArms extends Octopus.Power {
		FreeArms() {
			super(Octopus.FREE, 600);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Rig rig = OctopusPowers.of(player);
			if (rig == null || !rig.isOut(id(), ctx) || !OctopusPowers.buy(rig, ArmsCost.FREE)) return false;
			rig.free = rig.now() + FREE + (long) LONGER * HeroPowers.rank(player, Octopus.OVERTIME);
			OctopusPowers.sound(player, SoundEvents.BEACON_ACTIVATE, 0.7f, 1.7f);
			OctopusPowers.sound(player, SoundEvents.CHAIN_PLACE, 1f, 0.6f);
			return true;
		}
	}

	// ------------------------------------------------------------------------------------------------ what fell

	private static void fetch(Rig rig, long now) {
		ServerPlayer player = rig.player;
		if (rig.fetched != null) {
			int arm = rig.tasks.first(Job.FETCH);
			if (arm != ArmTasks.NONE && !rig.fetched.isRemoved() && rig.fetched.level() == rig.level) {
				if (now >= rig.pullsItem) for (ItemEntity item : rig.level.getEntitiesOfClass(ItemEntity.class, rig.fetched.getBoundingBox().inflate(HEAP), item -> isWanted(player, item))) ClawGrab.pull(player, item);
				return;
			}
			rig.release(Job.FETCH);
			rig.fetched = null;
		}
		if (now % LOOKS != 0 || rig.tasks.available(Job.FETCH, now) == 0) return;
		ItemEntity nearest = rig.level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(FETCH), item -> isWanted(player, item) && item.distanceTo(player) > NEAR && player.hasLineOfSight(item))
				.stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
		if (nearest == null) return;
		int arm = rig.tasks.take(Job.FETCH, now, now + CARRIES, ANY);
		if (arm == ArmTasks.NONE) return;
		if (!OctopusPowers.pay(rig, ArmsCost.FETCH)) {
			rig.release(arm);
			return;
		}
		OctopusArms.reach(player, arm, nearest);
		rig.fetched = nearest;
		rig.pullsItem = now + ArmMotion.flight(nearest.distanceTo(player));
	}

	/** Free for anybody to take, not something they have just thrown away, and there is room for it. */
	private static boolean isWanted(ServerPlayer player, ItemEntity item) {
		if (item.hasPickUpDelay() || item.getOwner() == player || item.isRemoved()) return false;
		return player.getInventory().getFreeSlot() >= 0 || player.getInventory().getSlotWithRemainingSpace(item.getItem()) >= 0;
	}

	// ------------------------------------------------------------------------------------------------ what is broken

	private static void mend(Rig rig, long now) {
		ServerPlayer player = rig.player;
		if (rig.tasks.available(Job.MEND, now) == 0) return;
		mend(rig, player);
		List<LivingEntity> friends = rig.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(FRIENDS), e -> e != player && e.isAlive() && Combat.isFriend(player, e) && needs(e) && player.hasLineOfSight(e));
		LivingEntity worst = friends.stream().min(Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth())).orElse(null);
		if (worst == null || !mend(rig, worst)) return;
		int arm = rig.tasks.take(Job.MEND, now, now + STAYS, ANY);
		if (arm != ArmTasks.NONE) OctopusArms.reach(player, arm, worst);
	}

	private static boolean needs(LivingEntity who) {
		return who.getHealth() < who.getMaxHealth() || worn(who) != null;
	}

	/** A piece of a suit made of metal that is not whole, or null. */
	private static ItemStack worn(LivingEntity who) {
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			ItemStack piece = slot.isArmor() ? who.getItemBySlot(slot) : ItemStack.EMPTY;
			if (piece.getItem() instanceof MarkSuitPieceItem && piece.getDamageValue() > 0 && isMetal(piece)) return piece;
		}
		return null;
	}

	private static boolean isMetal(ItemStack piece) {
		return piece.isValidRepairItem(new ItemStack(Phase1Items.GOLD_TITANIUM_INGOT)) || piece.isValidRepairItem(new ItemStack(Phase1Items.TITANIUM_INGOT)) || piece.isValidRepairItem(new ItemStack(Items.IRON_INGOT));
	}

	/** Half a heart, and a little of one piece. False when nothing could be done. */
	private static boolean mend(Rig rig, LivingEntity who) {
		boolean done = who.getHealth() < who.getMaxHealth() && OctopusPowers.pay(rig, ArmsCost.MEND);
		if (done) who.heal(1);
		ItemStack piece = worn(who);
		if (piece != null && OctopusPowers.pay(rig, ArmsCost.REPAIR)) {
			piece.setDamageValue(piece.getDamageValue() - PLATES);
			done = true;
		}
		if (!done) return false;
		rig.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, who.getX(), who.getY() + who.getBbHeight() * 0.6, who.getZ(), 6, 0.3, 0.35, 0.3, 0.05);
		OctopusPowers.sound(rig.player, SoundEvents.SMITHING_TABLE_USE, 0.25f, 1.6f);
		return true;
	}
}
