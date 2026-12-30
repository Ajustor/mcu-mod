package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.skill;

/** Texts of the hero path of Loki. Those of Loki himself are in {@link LokiTexts}. */
final class LokiPathTexts {

	private LokiPathTexts() {
	}

	static void write() {
		add("hero_path.mcu.loki", "Loki", "Loki");
		add("start.mcu.loki.desc", "Green magic, daggers and lies: be where nobody looks. It obliges you to nothing.", "Magie verte, dagues et mensonges : soyez là où personne ne regarde. Cela ne vous engage à rien.");
		add("item.mcu.loki_grimoire", "Loki's Grimoire", "Grimoire de Loki");
		add("tooltip.mcu.loki_grimoire", "Read once, it opens the path of Loki. Then it burns", "Lu une fois, il ouvre la voie de Loki. Puis il se consume");
		add("message.mcu.loki_grimoire_owed", "Among what Loki left you, a grimoire you had not noticed.", "Parmi ce que Loki vous a laissé, un grimoire que vous n'aviez pas remarqué.");
		add("message.mcu.loki_face", "They take you for one of theirs: %s", "On vous prend pour l'un des leurs : %s");
		add("message.mcu.loki_no_double", "None of your doubles is there", "Aucun de vos doubles n'est là");
		add("message.mcu.loki_no_room", "Your double is too far, or there is no room for you there", "Votre double est trop loin, ou il n'y a pas la place pour vous");

		skill("green_bolt", "Green Bolt", "Trait vert", "Quick bolt of green magic. Hits 25% harder those who look at one of your doubles", "Trait rapide de magie verte. Fait 25 % de dégâts en plus à qui regarde l'un de vos doubles");
		skill("twin_daggers", "Twin Daggers", "Dagues jumelles", "Loki's daggers come back into your hand as light and no longer wear out when thrown. In the back: +50% damage", "Les dagues de Loki reviennent en lumière dans votre main et ne s'usent plus quand vous les lancez. Dans le dos : +50 % de dégâts");
		skill("emerald_power", "Emerald Power", "Puissance d'émeraude", "+15% magic damage per rank", "+15 % de dégâts de magie par rang");
		skill("walking_double", "Double", "Double", "Sends your double walking ahead. Enemies go for it. It fades at the first blow, or after ten seconds", "Envoie votre double marcher devant vous. Les ennemis s'en prennent à lui. Il se dissipe au premier coup, ou après dix secondes");
		skill("lasting_lies", "Lasting Lies", "Mensonges durables", "Doubles, disappearances and borrowed faces last 20% longer per rank", "Doubles, disparitions et visages d'emprunt durent 20 % de plus par rang");
		skill("second_self", "Second Self", "Autre moi", "You can have two doubles at once", "Vous pouvez avoir deux doubles à la fois");
		skill("vanish", "Vanish", "Disparition", "Nobody sees you for three seconds and your enemies lose you. Any attack ends it. From very close, a shimmer gives you away", "Personne ne vous voit pendant trois secondes et vos ennemis vous perdent. Toute attaque y met fin. De tout près, un scintillement vous trahit");
		skill("easy_tricks", "Easy Tricks", "Tours faciles", "-10% mana cost per rank", "-10 % de coût en mana par rang");

		skill("trickster", "Trickster", "Le Fourbe", "A double that is struck bursts into light: it blinds and slows those around. But your magic deals 15% less damage", "Un double frappé éclate en lumière : il aveugle et ralentit autour de lui. Mais votre magie fait 15 % de dégâts en moins");
		skill("trade_places", "Trade Places", "Échange", "Trade places with one of your doubles up to 32 blocks away, even out of sight. Your fall is broken", "Échangez votre place avec l'un de vos doubles jusqu'à 32 blocs, même hors de vue. Votre chute est amortie");
		skill("dazzling_doubles", "Dazzling Doubles", "Doubles éblouissants", "The light of a double reaches further and blinds for longer, per rank", "La lumière d'un double porte plus loin et aveugle plus longtemps, par rang");
		skill("borrowed_face", "Borrowed Face", "Visage d'emprunt", "Crouch and vanish while aiming at an enemy: you take its look. Its own kind leaves you alone until you strike. Not bosses", "Accroupi, disparaissez en visant un ennemi : vous prenez son apparence. Les siens vous laissent tranquille tant que vous ne frappez pas. Pas les boss");

		skill("conqueror", "Conqueror", "Le Conquérant", "Your bolts deal 25% more damage. But your doubles last half as long", "Vos traits font 25 % de dégâts en plus. Mais vos doubles durent deux fois moins longtemps");
		skill("throne_blades", "Blades of the Throne", "Lames du trône", "A sign on the ground ahead, then one second later a rain of green blades", "Un signe au sol devant vous puis, une seconde après, une pluie de lames vertes");
		skill("sharpened_blades", "Sharpened Blades", "Lames affûtées", "Blades of the Throne: +12% damage per rank", "Lames du trône : +12 % de dégâts par rang");
		skill("bent_will", "Bent Will", "Volonté brisée", "An enemy struck three times by your magic fights for you for six seconds. One at a time, never a boss", "Un ennemi touché trois fois par votre magie se bat pour vous pendant six secondes. Un seul à la fois, jamais un boss");
	}
}
