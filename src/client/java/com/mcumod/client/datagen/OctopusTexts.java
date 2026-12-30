package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the mechanical arms. */
final class OctopusTexts {

	private OctopusTexts() {
	}

	static void write() {
		add("item.mcu.octopus_arms", "Octopus Harness", "Harnais Octopus");
		add("item.mcu.mechanical_arm", "Mechanical Arm", "Bras mécanique");
		add("item.mcu.arm_harness", "Titanium Harness", "Harnais de titane");
		add("tooltip.mcu.octopus_arms", "Four arms, worn on the back in the hero equipment. Stand on your charging station to fill them", "Quatre bras, à porter dans le dos dans l'équipement de héros. Tenez-vous sur votre station de charge pour les recharger");
		add("message.mcu.octopus_arms.no_room", "What you wear leaves no room on your back for the arms", "Ce que vous portez ne laisse pas de place aux bras dans votre dos");
	}
}
