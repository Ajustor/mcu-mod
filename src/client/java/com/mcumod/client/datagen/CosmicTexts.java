package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.advancement;
import static com.mcumod.client.datagen.McuTranslations.block;
import static com.mcumod.client.datagen.McuTranslations.item;
import static com.mcumod.client.datagen.McuTranslations.skill;

/** The path of the star. */
final class CosmicTexts {

	private CosmicTexts() {
	}

	static void write() {
		add("hero_path.mcu.cosmic", "Captain Marvel", "Captain Marvel");
		add("start.mcu.cosmic.desc", "A star in the body: fly anywhere, even through space, and turn the energy of others into your own.", "Une étoile dans le corps : voler partout, même dans l'espace, et faire vôtre l'énergie des autres.");
		add("start.mcu.cosmic.where", "Build a light-speed engine, start it by hand, and stay within 4 blocks until it bursts. Be in full health: it takes more than 7 hearts.",
				"Fabriquez un moteur à vitesse lumière, lancez-le à la main et restez à moins de 4 blocs jusqu'à ce qu'il éclate. Soyez en pleine forme : il prend plus de 7 cœurs.");
		block("light_engine", "Light-Speed Engine", "Moteur à vitesse lumière");
		add("tooltip.mcu.light_engine", "Right-click: bursts after 6 seconds. Whoever is within 4 blocks and survives keeps its light", "Clic droit : éclate après 6 secondes. Qui est à moins de 4 blocs et survit en garde la lumière");
		add("message.mcu.cosmic.started", "The engine is running with no ship around it: it will burst in 6 seconds!", "Le moteur tourne sans vaisseau autour : il éclatera dans 6 secondes !");
		add("message.mcu.cosmic.awake", "The light of the engine has stayed in you. Jump twice to fly.", "La lumière du moteur est restée en vous. Sautez deux fois pour voler.");
		add("message.mcu.cosmic.refused", "The gamma in your blood drives the light out. You cannot have both powers.", "Le gamma de votre sang chasse la lumière. Vous ne pouvez pas avoir les deux pouvoirs.");
		add("message.mcu.cosmic.given", "%s shares their light with you", "%s partage sa lumière avec vous");
		advancement("cosmic", "Higher, Further", "Plus haut, plus loin", "Survive the burst of a light-speed engine", "Survivez à l'explosion d'un moteur à vitesse lumière");

		item("cosmic_helmet", "Star Diadem", "Diadème d'astre");
		item("cosmic_chestplate", "Star Jacket", "Veste d'astre");
		item("cosmic_leggings", "Star Trousers", "Pantalon d'astre");
		item("cosmic_boots", "Star Boots", "Bottes d'astre");

		skill("photon_blast", "Photon Blast", "Rayon de photons", "A ray that strikes at once, up to 32 blocks away", "Un rayon qui touche à l'instant, jusqu'à 32 blocs");
		skill("cosmic_absorb", "Absorption", "Absorption", "Hold: shots, fire, blasts, lightning and magic fill your energy instead of hurting you, until it is full. Also draws energy from whoever you look at. Blows still hurt",
				"Maintenez : tirs, feu, explosions, foudre et magie remplissent votre énergie au lieu de vous blesser, tant qu'elle n'est pas pleine. Puise aussi dans ce que vous regardez. Les coups blessent toujours");
		skill("cosmic_flight", "Star Flight", "Vol d'astre", "Jump twice to fly, fast, and even through space without a ship or oxygen. In space, sprint towards a distant planet for a second and a half to jump to it at the speed of light",
				"Sautez deux fois pour voler, vite, et même dans l'espace sans vaisseau ni oxygène. Dans l'espace, courez une seconde et demie vers une planète lointaine pour l'atteindre à la vitesse de la lumière");
		skill("light_dash", "Dash of Light", "Élan de lumière", "You shoot forward where you look, and run through whoever is in the way", "Vous filez droit où vous regardez, et percutez ceux qui sont sur le passage");
		skill("starlight", "Starlight", "Lumière stellaire", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("deeper_well", "Deeper Well", "Puits profond", "Absorption gives more energy per rank: +25% from what strikes you, +33% from whoever you look at", "L'absorption donne plus d'énergie par rang : +25 % de ce qui vous frappe, +33 % de ce que vous regardez");
		skill("inner_star", "Inner Star", "Étoile intérieure", "For 15 seconds the star comes out: +40% damage, faster flight, neither fire nor frost hurts you", "Pendant 15 secondes l'étoile sort : +40 % de dégâts, vol plus rapide, ni le feu ni le gel ne vous blessent");
		skill("steady_light", "Steady Light", "Lumière égale", "-10% energy cost per rank", "-10 % de coût en énergie par rang");

		skill("burning_star", "The Burning Star", "L'étoile ardente", "You would rather burn: +10% damage", "Vous préférez brûler : +10 % de dégâts");
		skill("nova", "Nova", "Nova", "Your light bursts all around you and throws everyone back", "Votre lumière éclate autour de vous et repousse tout le monde");
		skill("white_heat", "White Heat", "Chaleur blanche", "Nova: +12% damage and 0.75 blocks of reach per rank", "Nova : +12 % de dégâts et 0,75 bloc de portée par rang");
		skill("long_burn", "Long Burn", "Longue combustion", "Inner Star lasts 10 seconds longer", "L'Étoile intérieure dure 10 secondes de plus");

		skill("star_of_dawn", "The Morning Star", "L'étoile du matin", "You would rather give your light: your powers deal 15% less damage", "Vous préférez donner votre lumière : vos pouvoirs font 15 % de dégâts en moins");
		skill("daybreak", "Daybreak", "Point du jour", "Heals you and your friends around, puts out their fire, and gives them 15% of their energy, mana and endurance", "Vous soigne, vous et vos amis alentour, éteint leur feu et leur rend 15 % d'énergie, de mana et d'endurance");
		skill("far_light", "Far Light", "Lumière lointaine", "Daybreak: 2 blocks of reach and 1.5 health more per rank", "Point du jour : 2 blocs de portée et 1,5 point de vie de plus par rang");
		skill("given_light", "Given Light", "Lumière donnée", "Daybreak gives back twice as much energy", "Point du jour rend deux fois plus d'énergie");
	}
}
