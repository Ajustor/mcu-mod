package com.mcumod.phases.octopus;

/** The four mechanical arms one wears on the back, see {@link OctopusArms}, and the path of whoever has them, see {@link Octopus}. */
public final class OctopusModule {

	private OctopusModule() {
	}

	public static void register() {
		OctopusCharge.register();
		OctopusItems.bootstrap();
		Octopus.register();
		OctopusPowers.register();
		OctopusArms.register();
	}
}
