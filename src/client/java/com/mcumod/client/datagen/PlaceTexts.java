package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** What people say and what one reads in the places of the first two phases. */
final class PlaceTexts {

	private PlaceTexts() {
	}

	static void write() {
		kamarTaj();
		morag();
	}

	private static void morag() {
		add("block.mcu.morag_field", "Field of Light", "Champ de lumière");
		add("block.mcu.morag_rune", "Rune of Morag", "Rune de Morag");
		add("entity.mcu.orloni", "Orloni", "Orloni");
		add("sign.mcu.morag.0", "The light", "La lumière");
		add("sign.mcu.morag.1", "comes from", "vient de");
		add("sign.mcu.morag.2", "the stone", "la pierre");
		add("sign.mcu.morag.3", "one follows", "que l'on suit");
		add("book.mcu.morag_log", "Ship's Log", "Journal de bord");
		add("book.mcu.morag_log.0", "DAY 1\n\nMorag. The sea goes down once in three hundred years, and for a few days there is a temple.\n\nThe others look for gold. I look where I put my feet.",
				"JOUR 1\n\nMorag. La mer se retire une fois tous les trois cents ans, et pendant quelques jours, il y a un temple.\n\nLes autres cherchent de l'or. Moi, je regarde où je mets les pieds.");
		add("book.mcu.morag_log.1", "DAY 2\n\nThe vermin here are called orloni. They run off if one comes close, and come back for the boots.\n\nOne of them makes a decent microphone.",
				"JOUR 2\n\nLa vermine d'ici s'appelle orloni. Elle s'enfuit quand on approche, et revient pour les bottes.\n\nÇa fait un micro très correct.");
		add("book.mcu.morag_log.2", "DAY 3\n\nA wall of light at the end of the hall. Two of us ran at it. They lie by the stair, if anybody asks.\n\nIt hums. The signs on the floor hum with it.",
				"JOUR 3\n\nUn mur de lumière au bout du couloir. Deux des nôtres ont foncé dedans. Ils sont près de l'escalier, si on les demande.\n\nIl bourdonne. Les signes au sol bourdonnent avec lui.");
		add("book.mcu.morag_log.3", "DAY 4\n\nThe signs make a line, and the line goes to a stone in the room to the east. It sinks a little under the foot.\n\nEight seconds. I counted.",
				"JOUR 4\n\nLes signes forment une ligne, et la ligne mène à une pierre dans la salle à l'est. Elle s'enfonce un peu sous le pied.\n\nHuit secondes. J'ai compté.");
		add("book.mcu.morag_log.4", "DAY 5\n\nThe water is back up to the third step. What we could not carry stays in our hole, behind the waterfall, to the left of the gate.\n\nWhoever took the Orb: we know your ship.",
				"JOUR 5\n\nL'eau est remontée jusqu'à la troisième marche. Ce que nous n'avons pas pu porter reste dans notre trou, derrière la cascade, à gauche de la porte.\n\nÀ qui a pris l'Orbe : nous connaissons votre vaisseau.");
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
