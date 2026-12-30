package com.mcumod.phases.octopus;

/** The four mechanical arms one wears on the back. For now they are only there: see {@link OctopusArms} for what is to drive them. */
public final class OctopusModule {

	private OctopusModule() {
	}

	public static void register() {
		OctopusCharge.register();
		OctopusItems.bootstrap();
		OctopusArms.register();
	}
}
