package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.skill;

/** Texts of a life in a synthetic body: its two trees, and what keeps it going. */
final class SynthTexts {

	private SynthTexts() {
	}

	static void write() {
		add("hero_path.mcu.vision", "Vision", "Vision");
		add("hero_path.mcu.ultron", "Ultron", "Ultron");
		add("message.mcu.synth_lightning", "Overloaded: full of energy, and stunned", "Surcharge : plein d'énergie, et sonné");
		add("message.mcu.synth_sleepless", "A synthetic body never sleeps, and the night does not wait for you. You will come back to life here if need be", "Un corps synthétique ne dort pas, et la nuit se passe de vous. Vous réapparaîtrez ici au besoin");
		add("message.mcu.synth_nobody", "Nobody to soothe around here", "Personne à apaiser par ici");
		add("message.mcu.synth_no_drone", "No drone of yours around: call the Legion first", "Aucun de vos drones alentour : appelez d'abord la Légion");
		add("message.mcu.ultron_leaps", "Your body is destroyed: you go on in a drone", "Votre corps est détruit : vous continuez dans un drone");

		add("message.mcu.infinite_within", "You are in the body of Vision, with his powers. Ultron is still in you: hold V to become the Hexarch, infinite Ultron, when you want to",
				"Vous êtes dans le corps de Vision, avec ses pouvoirs. Ultron est toujours en vous : V tenu pour devenir l'Hexarque, Ultron Infini, quand vous le voudrez");
		add("message.mcu.infinite_born", "The Hexarch: Ultron, in the body made for Vision. Hold V: set the Infinity Stones you carry, and choose the one in use. Crouch: your own powers, and V takes a stone out. U: your mask. On the wheel too: Vision again",
				"L'Hexarque : Ultron, dans le corps fait pour Vision. V tenu : sertissez les Pierres d'Infinité que vous portez, et choisissez l'active. Accroupi : vos propres pouvoirs, et V retire une Pierre. U : votre masque. Sur la roue aussi : redevenir Vision");
		add("message.mcu.infinite_out", "%s is out of you", "%s n'est plus en vous");
		add("message.mcu.infinite_empty", "No Infinity Stone on you", "Aucune Pierre d'Infinité sur vous");
		add("message.mcu.infinite_cut", "Something else is in your head: your stones no longer hear you for a minute", "Quelqu'un d'autre est dans votre tête : vos Pierres ne vous entendent plus pendant une minute");
		add("alert.mcu.infinite", "THE HEXARCH", "L'HEXARQUE");
		add("alert.mcu.infinite.text", "%s holds the six stones. A parasite arrow in the eye would silence them", "%s porte les six Pierres. Une flèche parasite dans l'œil les ferait taire");
		add("message.mcu.spare_stands", "A spare body stands there, empty. Crouch and press H from another body of yours to go into it", "Un corps de rechange se tient là, vide. Accroupi et H depuis un autre de vos corps pour y passer");
		add("message.mcu.synth_body_gone", "That body is no longer there", "Ce corps n'est plus là");
		add("screen.mcu.bodies", "My bodies", "Mes corps");
		add("screen.mcu.bodies_go", "Go in", "Y aller");
		add("screen.mcu.bodies_bare", "Spare body", "Corps de rechange");
		add("screen.mcu.bodies_near", "%s blocks away (%s)", "À %s blocs (%s)");
		add("screen.mcu.bodies_far", "In another world: %s (%s)", "Dans un autre monde : %s (%s)");
		add("screen.mcu.bodies_none", "No other body. Make one in a regeneration cradle: a vibranium body, then an arc reactor", "Aucun autre corps. Fabriquez-en un au berceau de régénération : un corps de vibranium, puis un réacteur ARK");
		add("screen.mcu.looks", "Outfit", "Tenue");
		add("screen.mcu.look.0", "Classic", "Classique");
		add("screen.mcu.look.1", "Ivory", "Ivoire");
		add("screen.mcu.look.2", "Dusk", "Crépuscule");

		skill("vision_focus", "Focus", "Concentration", "+12% damage per rank", "+12 % de dégâts par rang");
		skill("vision_soothe", "Soothe", "Apaiser", "Crouch: monsters within 14 blocks forget whom they were after for 8 seconds. Needs the Mind Stone. Not bosses", "Accroupi : les monstres à moins de 14 blocs oublient leur cible pendant 8 secondes. Demande la Pierre de l'Esprit. Pas les boss");
		skill("vision_reach", "Thin as Air", "Fin comme l'air", "Go through walls 8 blocks thicker per rank", "Traversez des murs plus épais de 8 blocs par rang");
		skill("vision_hand", "Ghost Hand", "Main fantôme", "Crouch: your hand goes through an enemy within 4 blocks, whatever their armour", "Accroupi : votre main traverse un ennemi à moins de 4 blocs, quelle que soit son armure");
		skill("vision_fall", "Dead Weight", "De tout son poids", "Crouch: as heavy as can be, you crash down and throw back those around. The higher, the harder. Breaks no block", "Accroupi : aussi lourd que possible, vous vous écrasez au sol et repoussez ceux qui s'y trouvent. Plus c'est haut, plus c'est fort. Ne casse aucun bloc");
		skill("vision_glide", "Weightless Flight", "Vol sans poids", "Fly 20% faster per rank", "Volez 20 % plus vite par rang");
		skill("vision_light", "Child of Light", "Nourri de lumière", "The sun and the Mind Stone give you 25% more energy per rank", "Le soleil et la Pierre de l'Esprit vous donnent 25 % d'énergie de plus par rang");
		skill("vision_mends", "Self-Repair", "Autoréparation", "Your body mends by itself: one health every 4 seconds per rank", "Votre corps se répare seul : un point de vie toutes les 4 secondes par rang");

		skill("ultron_power", "More Power", "Plus de puissance", "+12% damage per rank", "+12 % de dégâts par rang");
		skill("ultron_piercing", "Piercing Beam", "Rayon perçant", "Your beam goes through the first enemy and strikes a second one", "Votre rayon traverse le premier ennemi et en touche un deuxième");
		skill("ultron_fists", "Steel Fists", "Poings d'acier", "+2 melee damage per rank", "+2 de dégâts au corps à corps par rang");
		skill("ultron_swarm", "Swarm", "Essaim", "Legion: one more drone per rank", "Légion : un drone de plus par rang");
		skill("ultron_detonate", "Detonate", "Détonation", "All your drones within 48 blocks explode. Breaks no block", "Tous vos drones à moins de 48 blocs explosent. Ne casse aucun bloc");
		skill("ultron_leap", "I Am in All of Them", "Je suis en chacun d'eux", "Destroyed, you go on in your nearest drone: 16 blocks further and with more health per rank", "Détruit, vous continuez dans votre drone le plus proche : 16 blocs plus loin et avec plus de vie par rang");
		skill("ultron_grip", "Iron Grip", "Poigne de fer", "Magnetism reaches 4 blocks further per rank", "Le magnétisme porte 4 blocs plus loin par rang");
		skill("ultron_debris_shield", "Debris Shield", "Bouclier de débris", "Scrap turns about you: 40% less damage for 8 seconds", "De la ferraille tourne autour de vous : 40 % de dégâts en moins pendant 8 secondes");
		skill("ultron_mends", "Self-Forging", "Autoforge", "Metal mends you 50% more per rank", "Le métal vous répare 50 % mieux par rang");
	}
}
