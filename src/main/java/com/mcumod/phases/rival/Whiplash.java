package com.mcumod.phases.rival;

import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ivan Vanko, for whoever wears a suit: two whips of lightning that empty it, and once in a fight tear a piece of it off. */
public class Whiplash extends Rival {

	private static final int SWEEP = 14, LASH = 18, SPIN = 20, SPINS = 26;
	private static final double LONG = 9.5;
	/** What a whip takes from the energy of a suit, of all it can hold. */
	private static final float DRAIN = 0.08f;
	private static final EquipmentSlot[] TORN = {EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private boolean tore;

	public Whiplash(EntityType<? extends Whiplash> type, Level world) {
		super(type, world, RivalKind.WHIPLASH);
	}

	@Override
	protected void strike(double away) {
		if (away > 6 && away < LONG && before != THROW) begin(THROW);
		else if (away < 6.2) begin(second && before != BURST && random.nextInt(3) == 0 ? BURST : VOLLEY);
		else if (rest < -60) begin(THROW);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case VOLLEY -> sweep(level, target);
			case THROW -> lash(level, target);
			case BURST -> spin(level);
			default -> end();
		}
	}

	private void sweep(ServerLevel level, LivingEntity target) {
		sight(target, SWEEP);
		if (clock < SWEEP) return;
		crack(clock % 2 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
		for (int i = -4; i <= 4; i++) trail(level, Vec3.directionFromRotation(0, getYHeadRot() + i * 15), 6);
		for (LivingEntity one : strike(level, 6.5, 65, 6, 0.5)) drain(one);
		end();
	}

	/** One whip, straight ahead: whoever it catches is pulled in. */
	private void lash(ServerLevel level, LivingEntity target) {
		sight(target, LASH);
		if (clock < LASH) return;
		crack(InteractionHand.MAIN_HAND);
		Vec3 way = Vec3.directionFromRotation(getXRot(), getYHeadRot());
		trail(level, way, LONG);
		for (LivingEntity one : Combat.alongBeam(this, getEyePosition().add(way.scale(LONG)), 0.7)) {
			boolean held = one.isBlocking();
			if (!one.hurtServer(level, damageSources().mobAttack(this), blow(5)) || held) continue;
			drain(one);
			Combat.knock(one, position().subtract(one.position()), 1.1, 0.3);
			if (one instanceof ServerPlayer player) tear(level, player);
		}
		end();
	}

	private void spin(ServerLevel level) {
		getNavigation().stop();
		if (clock < SPIN) return;
		setYRot(getYRot() + 45);
		setYHeadRot(getYRot());
		trail(level, Vec3.directionFromRotation(0, getYRot()), 5);
		trail(level, Vec3.directionFromRotation(0, getYRot() + 180), 5);
		if (clock % 7 == 0) {
			crack(InteractionHand.MAIN_HAND);
			for (LivingEntity one : Combat.inRadius(this, position(), 5.2)) if (one.hurtServer(level, damageSources().mobAttack(this), blow(4))) drain(one);
		}
		if (clock > SPIN + SPINS) end();
	}

	private void crack(InteractionHand hand) {
		swing(hand, SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.35f, 1.9f);
		playSound(SoundEvents.FISHING_BOBBER_THROW, 1.2f, 0.5f);
	}

	private void trail(ServerLevel level, Vec3 way, double length) {
		Vec3 from = position().add(0, 1.1, 0);
		for (double d = 1; d < length; d += 0.45) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x + way.x * d, from.y + way.y * d + Math.sin(d * 1.4) * 0.18, from.z + way.z * d, 1, 0.04, 0.04, 0.04, 0);
	}

	private static void drain(LivingEntity one) {
		if (one instanceof ServerPlayer player) player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.ARC_ENERGY, -DRAIN * ResourceType.ARC_ENERGY.max()));
	}

	/** Lies there for them, and for nobody else, as long as it takes. Never the chest: there is the reactor. */
	private void tear(ServerLevel level, ServerPlayer player) {
		if (tore) return;
		for (EquipmentSlot slot : TORN) {
			ItemStack piece = player.getItemBySlot(slot);
			if (!(piece.getItem() instanceof MarkSuitPieceItem) || com.mcumod.phases.stark.ward.Lent.is(piece)) continue;
			tore = true;
			player.setItemSlot(slot, ItemStack.EMPTY);
			ItemEntity lies = new ItemEntity(level, player.getX(), player.getY() + 1, player.getZ(), piece);
			Vec3 away = player.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.25);
			lies.setDeltaMovement(away.x, 0.3, away.z);
			lies.setPickUpDelay(20);
			lies.setTarget(player.getUUID());
			lies.setUnlimitedLifetime();
			lies.setGlowingTag(true);
			level.addFreshEntity(lies);
			player.sendOverlayMessage(Component.translatable("message.mcu.whiplash.torn", piece.getHoverName()));
			playSound(SoundEvents.SHIELD_BREAK.value(), 1f, 0.7f);
			return;
		}
	}
}
