package com.mcumod.compat.create;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import com.zurrtum.create.content.kinetics.base.IRotate;
import com.zurrtum.create.content.kinetics.base.KineticBlockEntity;
import com.zurrtum.create.infrastructure.config.AllConfigs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

/** What a sensor says of anything Create turns: what its two gauges would show there. */
final class ShaftProbe {

	/** Any machine that turns, and the stress of its network out of the capacity of it. */
	static final Identifier SHAFT = McuMod.id("shaft"), STRESS = McuMod.id("stress");

	private ShaftProbe() {
	}

	/** After the Arc Motor, which has more to say. */
	static void register() {
		Probes.register((level, pos, state, entity, side) -> entity instanceof KineticBlockEntity machine ? read(machine) : null);
	}

	/** An overstressed network does not turn, as for Create. The sign of the speed is the way it turns. */
	private static Reading read(KineticBlockEntity machine) {
		float speed = machine.getSpeed();
		List<Measure> measures = new ArrayList<>(List.of(Measure.flag(Probes.RUNNING, speed != 0),
				Measure.amount(ArcMotor.SPEED, Math.round(speed), AllConfigs.server().kinetics.maxRotationSpeed.get())));
		List<Identifier> troubles = new ArrayList<>();
		stress(machine, measures, troubles);
		return Reading.of(SHAFT, measures, troubles);
	}

	/**
	 * Nothing if it is on no network, or if this world knows no stress. What its network last told it, as a stressometer shows it, is only found in
	 * what it saves: having the network add it up again would load whatever land it goes through.
	 */
	static void stress(KineticBlockEntity machine, List<Measure> measures, List<Identifier> troubles) {
		if (machine.isOverStressed()) troubles.add(JarvisAlert.OVERSTRESSED);
		if (!machine.hasNetwork() || !IRotate.StressImpact.isEnabled()) return;
		CompoundTag network = machine.saveCustomOnly(machine.getLevel().registryAccess()).getCompoundOrEmpty("Network");
		measures.add(Measure.amount(STRESS, Math.round(network.getFloatOr("Stress", 0)), Math.round(network.getFloatOr("Capacity", 0))));
	}
}
