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
		hydra();
		morag();
		moragWorld();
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

	/** The bunker where HYDRA keeps the scepter. */
	private static void hydra() {
		block("alarm_lamp", "Alarm Lamp", "Gyrophare d'alarme");
		block("siren", "Siren", "Sirène");
		block("alarm_switch", "Alarm Switch", "Coupe-alarme");
		block("searchlight", "Searchlight", "Projecteur");
		block("unstable_charge", "Unstable Charge", "Charge instable");
		for (net.minecraft.world.item.DyeColor colour : net.minecraft.world.item.DyeColor.values()) add("block.mcu.banner.hydra." + colour.getName(), "Many Heads", "Têtes multiples");
		add("subtitles.mcu.siren", "Siren wails", "Sirène qui hurle");
		add("entity.mcu.hydra_prisoner", "Prisoner", "Prisonnier");
		add("message.mcu.alarm", "You have been seen. Pull a red box, or stay hidden for thirty seconds.", "Vous avez été vu. Abaissez un boîtier rouge, ou restez caché trente secondes.");
		add("message.mcu.alarm_home", "Somebody has been seen here: the alarm is ringing.", "Quelqu'un a été vu ici : l'alarme sonne.");
		add("message.mcu.alarm_off", "The siren stops.", "La sirène se tait.");
		add("message.mcu.alarm_quiet", "The alarm is not ringing.", "L'alarme ne sonne pas.");
		add("message.mcu.prisoner.thanks", "Thank you, %s. Take this, they never found it. I know the way out.", "Merci, %s. Prenez ceci, ils ne l'ont jamais trouvé. Je connais la sortie.");
		add("message.mcu.prisoner.distrusts", "He says nothing. He does not trust you.", "Il se tait. Il ne vous fait pas confiance.");
		add("message.mcu.prisoner.leaving", "Do not wait for me. Go.", "Ne m'attendez pas. Partez.");
		add("book.mcu.hydra_orders", "Standing Orders", "Consignes de garde");
		add("book.mcu.hydra_orders.0", "To all posts.\n\nWhoever sees somebody raises the alarm before he shoots. It takes two seconds. The man of last Tuesday shot first, and nobody heard him.",
				"À tous les postes.\n\nQui voit quelqu'un donne l'alarme avant de tirer. Cela prend deux secondes. L'homme de mardi dernier a tiré d'abord, et personne ne l'a entendu.");
		add("book.mcu.hydra_orders.1", "The searchlight takes thirty-two seconds to come back to the same spot. I counted. Others can count.\n\nThe alarm is stopped at the red boxes: one here, one in the laboratory. Not by you.",
				"Le projecteur met trente-deux secondes à revenir au même endroit. Je l'ai compté. D'autres savent compter.\n\nL'alarme se coupe aux boîtiers rouges : un ici, un au laboratoire. Pas par vous.");
		add("book.mcu.hydra_orders.2", "The grating of the air shaft, behind the bushes on the mound, has still not been put back. A man goes through it. I have asked three times.",
				"La grille du puits d'aération, derrière les buissons de la butte, n'a toujours pas été remise. Un homme y passe. Je l'ai demandé trois fois.");
		add("book.mcu.hydra_orders.3", "Nobody touches the jar in the laboratory. Nobody speaks to the one in the cell: he only wants to know what time the guard changes.\n\nHail HYDRA.",
				"Personne ne touche au bocal du laboratoire. Personne ne parle à celui de la cellule : il veut seulement savoir à quelle heure change la garde.\n\nHail HYDRA.");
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

	private static void moragWorld() {
		add("block.mcu.orb_stand", "Stand of the Orb", "Socle de l'Orbe");
		add("message.mcu.morag_high", "The sea covers the way to the temple. It draws back in about %s min", "La mer recouvre le chemin du temple. Elle se retire dans environ %s min");
		add("message.mcu.morag_low", "The way to the temple is open. The sea comes back in about %s min", "Le chemin du temple est ouvert. La mer revient dans environ %s min");
		add("message.mcu.morag_ebb", "The sea is drawing back: the way to the temple opens", "La mer se retire : le chemin du temple se découvre");
		add("message.mcu.morag_flood_soon", "The ground trembles: the sea is about to come back", "Le sol tremble : la mer va revenir");
		add("message.mcu.morag_flood", "The sea is coming back! Climb to the upper rooms, they stay dry", "La mer remonte ! Gagnez les salles du haut, elles restent au sec");
		add("book.mcu.morag_tide", "Notes on the Tide", "Notes sur la marée");
		add("book.mcu.morag_tide.0", "The books say three hundred years. The books were written before the moon came so near.\n\nTen minutes under water, five in the open air. One hears it leave, and one hears it come back.",
				"Les livres disent trois cents ans. Les livres ont été écrits avant que la lune ne s'approche autant.\n\nDix minutes sous l'eau, cinq à l'air libre. On l'entend partir, et on l'entend revenir.");
		add("book.mcu.morag_tide.1", "It rises slower than a man walks. Those who drowned had stopped to fill their pockets.\n\nThe great stair, or the one of the cistern, to the west: from the top step on, the walls are dry.",
				"Elle monte moins vite qu'un homme ne marche. Ceux qui se sont noyés s'étaient arrêtés pour remplir leurs poches.\n\nLe grand escalier, ou celui de la citerne, à l'ouest : à partir de la dernière marche, les murs sont secs.");
		add("book.mcu.morag_tide.2", "Nobody has to wait for it to leave again. East of the hall, a tunnel goes to the shore.\n\nIts light only opens from this side. We tried the other one for a whole tide.",
				"Inutile d'attendre qu'elle reparte. À l'est de la grande salle, un tunnel mène au rivage.\n\nSa lumière ne s'ouvre que de ce côté-ci. Nous avons essayé l'autre pendant toute une marée.");
		add("book.mcu.morag_tide.3", "There is still the big light, at the end of the hall. The signs on the floor lead somewhere, and Kraglin counted eight seconds.\n\nI will run tomorrow.",
				"Reste la grande lumière, au fond de la salle. Les signes au sol mènent quelque part, et Kraglin a compté huit secondes.\n\nJe courrai demain.");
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
