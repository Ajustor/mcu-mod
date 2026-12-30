package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.block;

/** What people say and what one reads in the places of the first two phases. */
final class PlaceTexts {

	private PlaceTexts() {
	}

	static void write() {
		kamarTaj();
		rocks();
	}

	/** The meteorite and the monolith. */
	private static void rocks() {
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

	private static void kamarTaj() {
		add("entity.mcu.apprentice", "Apprentice of Kamar-Taj", "Apprenti de Kamar-Taj");
		add("message.mcu.apprentice.0", "It has to turn as one single circle. Mine always goes out at the end.", "Il faut qu'il tourne en un seul cercle. Le mien s'éteint toujours à la fin.");
		add("message.mcu.apprentice.1", "The master is in the library. He sells books, not patience.", "Le maître est dans la bibliothèque. Il vend des livres, pas de la patience.");
		add("message.mcu.apprentice.2", "The dummy does not hit back. That is why we begin with it.", "Le mannequin ne rend pas les coups. C'est pour cela qu'on commence par lui.");
		add("message.mcu.apprentice.3", "The relics are on the last floor. They choose their owner, it is said.", "Les reliques sont au dernier étage. On dit qu'elles choisissent leur maître.");
		add("sign.mcu.kamar_taj.0", "Forget", "Oubliez");
		add("sign.mcu.kamar_taj.1", "everything", "tout ce que");
		add("sign.mcu.kamar_taj.2", "you think", "vous croyez");
		add("sign.mcu.kamar_taj.3", "you know", "savoir");
		add("book.mcu.kamar_taj", "Rules of the House", "Règles de la maison");
		add("book.mcu.kamar_taj.0", "RULES OF THE HOUSE\n\nWhoever comes up the stair may stay for a night. Whoever wants to learn may stay for a life.",
				"RÈGLES DE LA MAISON\n\nQui monte l'escalier peut rester une nuit. Qui veut apprendre peut rester une vie.");
		add("book.mcu.kamar_taj.1", "The court is for the body, the library for the mind.\n\nThe circles are drawn outside. The last one who tried in here owes us forty-one books.",
				"La cour est pour le corps, la bibliothèque pour l'esprit.\n\nLes cercles se tracent dehors. Le dernier qui a essayé ici nous doit quarante et un livres.");
		add("book.mcu.kamar_taj.2", "The window on the last floor is the seal of the Sanctum. As long as it holds, what is behind the dark stays there.\n\nPlease do not lean on it.",
				"La fenêtre du dernier étage est le sceau du Sanctum. Tant qu'il tient, ce qui se trouve derrière l'obscurité y reste.\n\nMerci de ne pas s'y appuyer.");
		add("book.mcu.kamar_taj.3", "No knowledge is forbidden here. Only certain practices.\n\nIf you miss a book, look behind the last shelf, where the floor sounds hollow. Then ask yourself why it was put there.",
				"Ici, aucun savoir n'est interdit. Seules certaines pratiques le sont.\n\nS'il vous manque un livre, cherchez derrière la dernière étagère, là où le plancher sonne creux. Puis demandez-vous pourquoi on l'y a mis.");
		add("book.mcu.kamar_taj.4", "Books come back in the state they left in. Late readers train with the stone post, not with the straw one.",
				"Les livres reviennent dans l'état où ils sont partis. Les retardataires s'entraînent sur le poteau de pierre, pas sur celui de paille.");
		add("book.mcu.cagliostro", "Book of Cagliostro", "Livre de Cagliostro");
		add("book.mcu.cagliostro.0", "THE BOOK OF CAGLIOSTRO\n\nTime is a door that nobody has shut. He who waits behind it does not grow old.",
				"LE LIVRE DE CAGLIOSTRO\n\nLe temps est une porte que personne n'a fermée. Celui qui attend derrière ne vieillit pas.");
		add("book.mcu.cagliostro.1", "To call him, one needs three anchors, and a night without a dawn.\n\nThe price is written on the next page.",
				"Pour l'appeler, il faut trois ancres, et une nuit sans aube.\n\nLe prix est écrit à la page suivante.");
		add("book.mcu.cagliostro.2", "\n\n\n\n(The next page has been torn out.)", "\n\n\n\n(La page suivante a été arrachée.)");
	}
}
