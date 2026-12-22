package com.mcumod.core.abilities;

/** Outcome of {@link CastPipeline#cast}. Failures carry a reason the HUD can show. */
public enum CastResult {
	SUCCESS,
	UNKNOWN_ABILITY,
	/** The skill has not been learned yet. */
	LOCKED,
	PREREQUISITE_FAILED,
	RESOURCE_DISABLED,
	NOT_ENOUGH_RESOURCE,
	OVERHEATED,
	ON_COOLDOWN,
	EXECUTION_FAILED;

	public boolean succeeded() {
		return this == SUCCESS;
	}
}
