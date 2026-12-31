package com.mcumod.phases.combo;

import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.PymSize;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ant-Man jumps off the shoulder of Iron Man in full flight ({@link ShoulderRide}), grows on his way down, and the ground feels it. */
public final class Passenger implements ComboEffect {

	/** Ticks he has to come down. */
	private static final int FALLS = 200;
	/** Blocks below which it is only a jump, and from which it is worth no more. */
	private static final double LOWEST = 2.5, HIGHEST = 18;
	public static final double RADIUS = 7;
	private static final float DAMAGE = 9, HARDER = 9;
	private static final String LETS_GO = IronManAbilities.HOVER.toString(), LANDS = "landing";

	/** Since when each one falls. */
	private static final Map<ServerPlayer, Long> FALLING = new HashMap<>();

	private final TeamCombo combo = new Relay("passenger", Step.of(Way.CARRIES, LETS_GO), Step.of(Way.LANDS, LANDS), Link.TO_SECOND, 0, FALLS);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return true;
	}

	static void dropped(ServerPlayer carrier, ServerPlayer rider) {
		FALLING.put(rider, TeamCombos.time(rider));
		TeamCombos.tell(carrier, Way.CARRIES, LETS_GO, rider, rider.position(), null);
	}

	static void forget(ServerPlayer rider) {
		FALLING.remove(rider);
	}

	/** Every tick. As small as he was, he comes down like a feather. */
	static void fall(MinecraftServer server) {
		for (ServerPlayer rider : List.copyOf(FALLING.keySet())) {
			long age = TeamCombos.time(rider) - FALLING.get(rider);
			if (age < 3) continue; // his own game may still believe he stands
			boolean down = rider.onGround(), over = !rider.isAlive() || rider.isRemoved() || rider.isPassenger() || rider.isInWater() || rider.onClimbable() || rider.getAbilities().flying || age > FALLS;
			if (!down && !over) continue;
			FALLING.remove(rider);
			if (down && !over && !PymSize.isSmall(rider)) TeamCombos.tell(rider, Way.LANDS, LANDS, null, rider.position(), null);
		}
	}

	private static double height(Moment moment) {
		return moment.prepared().y() - moment.done().y();
	}

	@Override
	public boolean fits(Moment moment) {
		return height(moment) >= LOWEST;
	}

	/** 0 for the lowest fall that counts, 1 from as high as it matters. */
	static double force(double height) {
		return Math.clamp((height - LOWEST) / (HIGHEST - LOWEST), 0, 1);
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		ServerPlayer iron = moment.first(), ant = moment.second();
		Vec3 at = ant.position();
		double force = force(height(moment));
		List<LivingEntity> foes = Blows.foes(ant, iron, at, RADIUS);
		for (LivingEntity e : foes) {
			double near = 1 - 0.6 * Math.min(1, Blows.distance(e, at) / RADIUS);
			Blows.strike(ant, iron, e, (float) (HeroPowers.damage(ant, AntAbilities.PATH, (float) (DAMAGE + HARDER * force)) * near));
			Blows.push(e, e.position().subtract(at), 1.3 * near, 0.2 + 0.35 * near);
		}
		return foes;
	}

	@Override
	public void clear() {
		FALLING.clear();
	}
}
