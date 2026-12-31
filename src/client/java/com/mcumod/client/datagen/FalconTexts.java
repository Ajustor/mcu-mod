package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.skill;

/** Texts of the wings of the Falcon, of their drone, and of what one does with them. */
final class FalconTexts {

	private FalconTexts() {
	}

	static void write() {
		add("item.mcu.falcon_wings", "EXO-7 Wings", "Ailes EXO-7");
		add("item.mcu.falcon_plans", "EXO-7 Plans", "Plans de l'EXO-7");
		add("tooltip.mcu.falcon_wings", "Worn on the back in the hero equipment. Jump twice to fly, hold sprint for the engines", "À porter dans le dos dans l'équipement de héros. Sautez deux fois pour voler, maintenez le sprint pour les réacteurs");
		add("tooltip.mcu.falcon_plans", "Right-click to learn how to make the wings. Reading does not use them up", "Clic droit pour apprendre à fabriquer les ailes. Les lire ne les use pas");
		add("entity.mcu.redwing", "Redwing", "Redwing");
		add("message.mcu.falcon.learnt", "You can now make the EXO-7 wings at a crafting table", "Vous savez maintenant fabriquer les ailes EXO-7 à l'établi");
		add("message.mcu.falcon.known", "You know these plans already", "Vous connaissez déjà ces plans");
		add("message.mcu.falcon.plans", "Nobody makes these without plans. HYDRA keeps them in a base", "Impossible sans les plans. HYDRA les garde dans une base");
		add("message.mcu.falcon.off", "Without the wings on your back, nothing answers", "Sans les ailes dans le dos, rien ne répond");
		add("message.mcu.falcon.empty", "The engines are empty: they fill up on the ground", "Les réacteurs sont à sec : ils se remplissent au sol");
		add("message.mcu.falcon.spread", "The wings are carrying you: land first", "Les ailes vous portent : posez-vous d'abord");
		add("message.mcu.falcon.ground", "Only in flight", "Seulement en vol");
		add("message.mcu.falcon.no_drone", "Send Redwing first", "Envoyez d'abord Redwing");
		add("message.mcu.falcon.caught", "Caught!", "Rattrapé !");

		add("hero_path.mcu.falcon", "Falcon", "Faucon");
		add("start.mcu.falcon.desc", "Wings and engines on the back, two machine pistols, and a drone: fast, agile, never still.", "Des ailes et des réacteurs dans le dos, deux pistolets-mitrailleurs et un drone : rapide, agile, jamais immobile.");
		add("start.mcu.falcon.where", "Find the plans in the chest of a HYDRA base, read them, make the wings, then wear them on your back with the hero equipment.",
				"Trouvez les plans dans le coffre d'une base d'HYDRA, lisez-les, fabriquez les ailes, puis portez-les dans le dos avec l'équipement de héros.");
		skill("falcon_guns", "Machine pistols", "Pistolets-mitrailleurs", "Hold: two pistols fire in turn, on foot as well as in flight", "Maintenir : deux pistolets tirent tour à tour, à pied comme en vol");
		skill("falcon_might", "Steady hands", "Mains sûres", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("falcon_flight", "EXO-7 wings", "Ailes EXO-7", "Jump twice: they open. Hold sprint: the engines push, up to 40 seconds. Crouch to brake, jump to fold them. The engines fill up on the ground",
				"Sautez deux fois : elles s'ouvrent. Maintenez le sprint : les réacteurs poussent, jusqu'à 40 secondes. Accroupi, vous freinez ; sautez pour les replier. Les réacteurs se remplissent au sol");
		skill("falcon_engines", "Tuned engines", "Réacteurs réglés", "The engines burn 15% less per rank", "Les réacteurs consomment 15 % de moins par rang");
		skill("redwing", "Redwing", "Redwing", "The drone circles where you look, shows enemies to everybody and shoots at them. Again: it comes back", "Le drone tourne là où vous regardez, montre les ennemis à tous et leur tire dessus. Encore : il revient");
		skill("redwing_eyes", "Sharp eyes", "Bons yeux", "Redwing sees 3 blocks further and stays 4 seconds longer per rank", "Redwing voit 3 blocs plus loin et reste 4 secondes de plus par rang");
		skill("wing_shield", "Wing shield", "Ailes en bouclier", "Hold, on the ground: the wings close in front of you and stop shots and blasts from ahead. Blows get through", "Maintenir, au sol : les ailes se ferment devant vous et arrêtent les tirs et les souffles de face. Les coups passent");
		skill("falcon_winger", "Winger", "Ailier", "Crouch in flight turns you round on a wing tip, without slowing down", "S'accroupir en vol fait demi-tour sur l'aile, sans ralentir");
		skill("wing_ram", "Ramming dive", "Piqué percutant", "In flight: straight ahead at full speed, through everybody on the way", "En vol : droit devant à pleine vitesse, à travers tous ceux qui sont sur le passage");
		skill("hard_wings", "Hard edges", "Ailes tranchantes", "The dive hurts 15% more per rank", "Le piqué fait 15 % de dégâts de plus par rang");
		skill("wing_catch", "Good catch", "Belle prise", "Fly by a falling friend: you catch them, and carry them until you land", "Passez près d'un ami qui tombe : vous le rattrapez et le portez jusqu'au sol");
		skill("drone_pilot", "Drone pilot", "Pilote de drone", "Redwing heals you and your friends within 10 blocks. But damage -10%", "Redwing vous soigne, ainsi que vos amis à moins de 10 blocs. Mais dégâts -10 %");
		skill("redwing_jam", "Jamming", "Brouillage", "Redwing silences energy weapons within 10 blocks for 6 seconds, and slows machines down", "Redwing fait taire les armes à énergie à moins de 10 blocs pendant 6 secondes, et ralentit les machines");
		skill("wide_jam", "Wide band", "Large bande", "Jamming reaches 2 blocks further per rank", "Le brouillage porte 2 blocs plus loin par rang");
		skill("second_redwing", "Second drone", "Deuxième drone", "Redwing goes out with a twin", "Redwing part avec un jumeau");
	}
}
