package com.mcumod.phases.phase1;

import com.mcumod.core.phase.ModPhase;
import com.mcumod.core.phase.PhaseModule;
import com.mcumod.phases.phase1.ability.HammerCall;
import com.mcumod.phases.phase1.ability.HammerSpin;
import com.mcumod.phases.phase1.ability.ThunderDive;
import com.mcumod.phases.phase1.ability.Phase1Abilities;
import com.mcumod.phases.phase1.ability.Worthiness;
import com.mcumod.phases.phase1.world.Phase1Features;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.item.Phase1Items;

/** Phase 1 — Foundations & original heroes (mod v1.x). */
public final class Phase1Module implements PhaseModule {

	@Override
	public ModPhase phase() {
		return ModPhase.PHASE_1;
	}

	@Override
	public void register() {
		Phase1Items.bootstrap();
		Phase1Blocks.bootstrap();
		Phase1Entities.bootstrap();
		Phase1Abilities.register();
		Phase1SuitRules.register();
		Worthiness.register();
		HammerCall.register();
		HammerSpin.register();
		ThunderDive.register();
		Phase1Features.register();
	}
}
