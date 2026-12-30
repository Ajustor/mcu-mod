package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.skill;

/** Texts of the super-soldiers of the flawed serum. Those of the Red Skull himself are in {@link StoryTexts}. */
final class SkullPathTexts {

	private SkullPathTexts() {
	}

	static void write() {
		add("hero_path.mcu.red_skull", "Red Skull", "Crâne Rouge");
		add("item.mcu.flawed_serum", "Flawed Serum", "Sérum imparfait");
		add("tooltip.mcu.flawed_serum", "Makes you a Red Skull. If you are a Super Soldier: level kept, skill points given back", "Fait de vous un Crâne Rouge. Si vous êtes Super-soldat : niveau gardé, points de compétence rendus");
		add("tooltip.mcu.super_soldier_serum", "Makes you a Super Soldier. If you are a Red Skull: level kept, skill points given back", "Fait de vous un Super-soldat. Si vous êtes Crâne Rouge : niveau gardé, points de compétence rendus");
		add("message.mcu.serum.flawed", "You are a Red Skull now. Your level is kept, your skill points are given back.", "Vous voilà Crâne Rouge. Votre niveau est gardé, vos points de compétence vous sont rendus.");
		add("message.mcu.serum.erskine", "You are a Super Soldier now. Your level is kept, your skill points are given back.", "Vous voilà Super-soldat. Votre niveau est gardé, vos points de compétence vous sont rendus.");
		add("message.mcu.flawed_serum_owed", "Among what the Red Skull left you, a vial you had not noticed.", "Parmi ce que Crâne Rouge vous a laissé, une fiole que vous n'aviez pas remarquée.");
		add("message.mcu.red_face.masked", "Your mask is on", "Vous mettez votre masque");
		add("message.mcu.red_face.bare", "Your mask is off", "Vous ôtez votre masque");

		add("skill.mcu.soldier_charge.red_skull", "Hold: rush forward in a trail of blue light. Whoever you knock aside takes a blow of energy, which armor does not stop",
				"Maintenir : foncez dans une traînée de lumière bleue. Ceux que vous renversez prennent un coup d'énergie, que l'armure n'arrête pas");
		skill("skull_volley", "Tesseract Volley", "Salve du Tesseract", "With the Red Skull's pistol in hand: three quick bolts of energy", "Le pistolet de Crâne Rouge en main : trois traits d'énergie rapides");
		skill("skull_steady_hand", "Steady Hand", "Main sûre", "Tighter volleys per rank. At rank 3, one more bolt", "Salves plus serrées par rang. Au rang 3, un trait de plus");
		skill("skull_marks", "Marks", "Marques", "Circles of light on the ground where you look. They burst a moment later", "Des cercles de lumière au sol, là où vous regardez. Ils éclatent un instant après");
		skill("skull_burnt", "Already Burnt", "Déjà brûlé", "Fire, lightning, explosions and energy shots deal 30% less damage to you", "Feu, foudre, explosions et tirs d'énergie vous font 30 % de dégâts en moins");
		skill("skull_beam", "Tesseract Ray", "Rayon du Tesseract", "Hold, three seconds at most: a ray that follows your eyes slowly. Walls stop it", "Maintenir, trois secondes au plus : un rayon qui suit lentement votre regard. Les murs l'arrêtent");

		skill("skull_commander", "Commander", "Commandant", "Your allies within 12 blocks deal 10% more damage", "Vos alliés à moins de 12 blocs font 10 % de dégâts en plus");
		skill("skull_order", "Order", "Ordre", "For six seconds, your allies deal 20% more damage, and those who obey you attack the enemy you aim at", "Pendant six secondes, vos alliés font 20 % de dégâts en plus, et ceux qui vous obéissent attaquent l'ennemi que vous visez");
		skill("skull_voice", "Commanding Voice", "Voix qui porte", "You are heard 2 blocks further and the Order lasts one second longer, per rank", "Votre voix porte 2 blocs plus loin et l'Ordre dure une seconde de plus, par rang");
		skill("skull_spoils", "Taste of Victory", "Goût de la victoire", "Each enemy who falls during your Order gives the whole group 15 stamina", "Chaque ennemi qui tombe pendant votre Ordre rend 15 d'endurance à tout le groupe");

		skill("skull_living_weapon", "Living Weapon", "Arme vivante", "Each blow you deal charges you, up to five: +4% damage each. Out of combat, it is lost", "Chaque coup que vous portez vous charge, jusqu'à cinq : +4 % de dégâts chacun. Hors combat, tout se perd");
		skill("skull_overflow", "Overflow", "Débordement", "Lets out all you hold: the more charges, the further and the harder it strikes", "Libère tout ce que vous retenez : plus vous avez de charges, plus cela frappe loin et fort");
		skill("skull_reserve", "Deep Reserves", "Réserve profonde", "One charge per rank stays in you after an Overflow", "Une charge par rang reste en vous après un Débordement");
		skill("skull_conduit", "Conduit", "Conducteur", "With five charges, your ray goes through enemies and costs half as much", "Avec cinq charges, votre rayon traverse les ennemis et coûte deux fois moins");
	}
}
