package com.mcumod.phases.combo;

import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.ward.Lent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Thor's lightning next to an Iron Man feeds his suit instead of hurting him, and his next repulsor or unibeam lets it all out. */
public final class Overcharge implements ComboEffect {

	/** Blocks from where the lightning comes down. */
	static final double REACH = 3;
	/** Ticks he has to let it out. */
	private static final int KEEPS = 160;
	/** Share of all his reactor holds that he gets back, once in a while: see {@link TeamCombos#once}. */
	private static final float GIVES = 0.3f;
	private static final String FED = "overcharge_energy";

	private static final double SHOT_WIDTH = 1.2, BEAM_WIDTH = 1.5;
	private static final float SHOT = 10, BEAM = 3;
	/** The unibeam is wider for that long, and burns that often. */
	public static final int BEAM_TICKS = 40;
	private static final int BEAM_EVERY = 4;

	private record Charge(UUID thor, long until) {
	}

	private record Wide(UUID friend, long since) {
	}

	/** By who is charged. */
	private static final Map<UUID, Charge> CHARGED = new HashMap<>();
	private static final Map<UUID, Wide> WIDE = new HashMap<>();
	private static final String REPULSOR = IronManAbilities.REPULSOR.toString(), UNIBEAM = IronManAbilities.UNIBEAM.toString();

	private final TeamCombo combo = new Relay("overcharge", Step.of(Way.LANDS, TeamCombos.LIGHTNING), Step.of(Way.CAST, REPULSOR, UNIBEAM), Link.TO_SECOND, 0, KEEPS);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	/** The suit has something to let it out with. The Mark 85 has lightning rods of its own, and bolts instead of repulsors. */
	static boolean canTake(Player player) {
		return IronManAbilities.suitOffers(player, IronManAbilities.REPULSOR) || IronManAbilities.suitOffers(player, IronManAbilities.UNIBEAM);
	}

	/** By that Thor: the lightning of another one, who may be no friend, hurts as ever. */
	static boolean isCharged(LivingEntity target, ServerPlayer thor) {
		Charge charge = CHARGED.get(target.getUUID());
		return charge != null && charge.thor.equals(thor.getUUID()) && charge.until >= TeamCombos.time(thor);
	}

	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return canTake(ally);
	}

	@Override
	public void prepared(ServerPlayer thor, ServerPlayer iron) {
		CHARGED.put(iron.getUUID(), new Charge(thor.getUUID(), TeamCombos.time(iron) + KEEPS));
		if (!TeamCombos.once(FED, thor, iron)) return;
		if (Lent.wears(iron)) {
			if (!Lent.battery(iron).isEmpty()) SuitCharge.add(Lent.battery(iron), (long) (GIVES * StarkPower.SUIT_CAPACITY));
		} else {
			ServerPlayerCaster caster = new ServerPlayerCaster(iron);
			caster.setResources(caster.resources().add(ResourceType.ARC_ENERGY, GIVES * ResourceType.ARC_ENERGY.max()));
		}
		iron.level().playSound(null, iron.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, 1.5f);
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		ServerPlayer iron = moment.second();
		CHARGED.remove(iron.getUUID());
		if (moment.done().what().equals(UNIBEAM)) {
			WIDE.put(iron.getUUID(), new Wide(moment.first().getUUID(), TeamCombos.time(iron)));
			return List.of();
		}
		return burn(moment.first(), iron, Combat.lookEnd(iron, IronManAbilities.REPULSOR_RANGE), SHOT_WIDTH, SHOT, 0.9);
	}

	private static List<LivingEntity> burn(ServerPlayer thor, ServerPlayer iron, Vec3 end, double width, float damage, double push) {
		List<LivingEntity> hit = Combat.alongBeam(iron, end, width).stream().filter(e -> Blows.isFoe(iron, thor, e)).toList();
		for (LivingEntity e : hit) {
			Blows.strike(iron, e, HeroPowers.damage(iron, IronManAbilities.PATH, damage));
			Blows.push(e, iron.getLookAngle(), push, 0.1 * push);
		}
		return hit;
	}

	@Override
	public void tick(MinecraftServer server) {
		WIDE.entrySet().removeIf(entry -> {
			ServerPlayer iron = server.getPlayerList().getPlayer(entry.getKey()), thor = server.getPlayerList().getPlayer(entry.getValue().friend);
			if (iron == null || thor == null || !isFiring(iron)) return true;
			long age = TeamCombos.time(iron) - entry.getValue().since;
			if (age >= BEAM_TICKS) return true;
			if (age % BEAM_EVERY == 0) burn(thor, iron, Artillery.beamEnd(iron), BEAM_WIDTH, BEAM, 0.1);
			return false;
		});
	}

	/** The unibeam, which others see too. */
	static boolean isFiring(Player player) {
		return player.isAlive() && player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(UNIBEAM);
	}

	@Override
	public void clear() {
		CHARGED.clear();
		WIDE.clear();
	}
}
