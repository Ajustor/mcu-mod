package com.mcumod.phases.hela;

import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.hela.entity.Hela;
import com.mcumod.phases.hela.entity.HelaRules;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import com.mcumod.phases.story.Stories;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;

/**
 * "Are you the god of hammers?" Beside Hela, whoever has the powers of Thor finds the lightning that was theirs all along: for a
 * while it goes with every blow, with a hammer or without, and they are never out of breath.
 */
public final class InnerStorm {

	private static final float BLOW = 7, ARC = 5;
	/** Until when it lasts; it may wake again {@link HelaRules#CALM} ticks after that. In ticks of the server. */
	private static final Map<UUID, Integer> AWAKE = new HashMap<>();
	private static boolean striking;

	private InnerStorm() {
	}

	static void register() {
		Renunciation.ends(ThorAbilities.PATH, player -> AWAKE.remove(player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> AWAKE.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(InnerStorm::tick));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (striking || taken <= 0 || !(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player || !isAwake(player)) return;
			strike(player, player.level(), victim);
		});
	}

	public static boolean isAwake(ServerPlayer player) {
		Integer until = AWAKE.get(player.getUUID());
		return until != null && player.level().getServer().getTickCount() < until;
	}

	/** Looked at now and then by Hela: whoever can, close to her, once she shows what she is or holds their weapon. */
	public static void near(Hela hela, ServerPlayer player) {
		if (!HeroPowers.has(player, ThorAbilities.PATH) || !Stories.takesPart(player) || !player.isAlive() || player.distanceTo(hela) > HelaRules.WAKES) return;
		int now = player.level().getServer().getTickCount();
		Integer until = AWAKE.get(player.getUUID());
		if (until != null && now < until + HelaRules.CALM) return;
		AWAKE.put(player.getUUID(), now + HelaRules.STORM);
		bolt(player.level(), player);
		player.playSound(SoundEvents.TRIDENT_THUNDER.value(), 2f, 0.9f);
		Alerts.send(player, new Alert(Component.translatable("alert.mcu.inner_storm"), Component.translatable("alert.mcu.inner_storm.text"), 0x8FD8FF, SoundEvents.LIGHTNING_BOLT_IMPACT, 90));
	}

	private static void tick(ServerPlayer player) {
		if (!isAwake(player) || !player.isAlive()) return;
		ServerLevel level = player.level();
		if (player.tickCount % 3 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.6), player.getZ(), 4, 0.35, 0.6, 0.35, 0.3);
		if (player.tickCount % 10 != 0) return;
		ServerPlayerCaster caster = new ServerPlayerCaster(player);
		caster.setResources(caster.resources().add(ResourceType.STAMINA, 12f));
	}

	private static void strike(ServerPlayer player, ServerLevel level, LivingEntity victim) {
		striking = true;
		try {
			ThorWeaponItem.Might might = ((ThorWeaponItem) Phase1Items.MJOLNIR).might();
			ThorAbilities.chain(player, level, might, victim, ARC, e -> false);
			if (victim.isAlive() && Combat.canHit(player, victim)) Combat.burn(victim, level, player.damageSources().playerAttack(player), HeroPowers.damage(player, ThorAbilities.PATH, BLOW));
			if (player.getRandom().nextInt(4) == 0) bolt(level, victim);
			else player.playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.6f);
		} finally {
			striking = false;
		}
	}

	private static void bolt(ServerLevel level, LivingEntity at) {
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt == null) return;
		bolt.snapTo(at.position());
		bolt.setVisualOnly(true);
		level.addFreshEntity(bolt);
	}
}
