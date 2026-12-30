package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.block;

/** What one reads in the places of the first films: the meteorite, the monolith. */
final class PlaceTexts {

	private PlaceTexts() {
	}

	static void write() {
		block("violet_vein", "Violet Vein", "Veine violette");
		block("red_vein", "Red Vein", "Veine rouge");
		block("aether_light", "Light of the Aether", "Lueur de l'Éther");
		add("book.mcu.miner", "Miner's Notebook", "Carnet de mineur");
		add("book.mcu.miner.1", "Third week. Still no iron.\n\nThe wall hums when I try to sleep. I put my ear to it: like a bee in a jar, very far down.",
				"Troisième semaine. Toujours pas de fer.\n\nLa paroi bourdonne quand j'essaie de dormir. J'y ai collé l'oreille : on dirait une abeille dans un bocal, très loin en dessous.");
		add("book.mcu.miner.2", "I broke through into the big rock. There is a grey metal in there.\n\nMy pick does not bite. No spark, no noise. I hit it with all my strength and my arms felt nothing. Nothing at all.",
				"J'ai percé jusqu'au gros rocher. Il y a dedans un métal gris.\n\nMon pic n'y mord pas. Pas d'étincelle, pas de bruit. J'ai frappé de toutes mes forces et mes bras n'ont rien senti. Rien du tout.");
		add("book.mcu.miner.3", "Animals come at night and lie down by the light. They are not afraid of it.\n\nThe plants up there are not the ones I know. I picked nothing. I don't think I should.",
				"La nuit, des bêtes viennent se coucher près de la lumière. Elles n'en ont pas peur.\n\nLes plantes, là-haut, ne sont pas celles que je connais. Je n'ai rien cueilli. Je crois qu'il ne faut pas.");
		add("book.mcu.miner.4", "This morning there was a woman at the top of my stair. Shaved head, a spear, and not one sound.\n\nShe knew what the metal is called. She did not tell me. She said it was not lost, and that nobody had asked me to find it.",
				"Ce matin, une femme se tenait en haut de mon escalier. Le crâne rasé, une lance, et pas un bruit.\n\nElle savait comment s'appelle ce métal. Elle ne me l'a pas dit. Elle a dit qu'il n'était pas perdu, et que personne ne m'avait demandé de le trouver.");
		add("book.mcu.miner.5", "She gave me until tonight. I leave the bed, the cart and the chest.\n\nIf you read this: take what is useful to you, and do not try to see where they come from. I looked. There is nothing there but trees. Too many trees.",
				"Elle m'a laissé jusqu'à ce soir. Je laisse le lit, le wagonnet et le coffre.\n\nSi vous lisez ceci : prenez ce qui vous est utile, et n'essayez pas de voir d'où ils viennent. J'ai regardé. Il n'y a que des arbres. Beaucoup trop d'arbres.");
	}
}
