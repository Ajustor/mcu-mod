package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.block;
import static com.mcumod.client.datagen.McuTranslations.item;

/** What one reads and hears at Knowhere. */
final class KnowhereTexts {

	private KnowhereTexts() {
	}

	static void write() {
		add("planet.mcu.knowhere", "Knowhere", "Knowhere");
		add("dimension.mcu.mcu.knowhere", "Knowhere", "Knowhere");
		add("biome.mcu.knowhere", "Knowhere", "Knowhere");
		block("celestial_bone", "Celestial Bone", "Os céleste");
		block("worn_celestial_bone", "Worn Celestial Bone", "Os céleste usé");
		block("celestial_marrow", "Celestial Marrow", "Moelle céleste");
		block("dock_plate", "Dock Plate", "Plaque de quai");
		block("salvaged_plate", "Salvaged Hull Plate", "Tôle de récupération");
		block("rusty_salvaged_plate", "Rusty Salvaged Hull Plate", "Tôle de récupération rouillée");
		block("dancing_sapling", "Little Dancing Shoot", "Petite pousse qui danse");
		add("message.mcu.dancing_sapling", "“I am called Cutting.”", "« Je s'appelle Bouture. »");
		add("message.mcu.knowhere_caught", "A tug hooked you before the void did, and set you down on the square", "Un remorqueur vous a attrapé avant le vide, et reposé sur la place");
		goods();
		folk();
		bounties();
		block("bounty_board", "Bounty Board", "Tableau des primes");
	}

	private static void goods() {
		item("units", "Units", "Unités");
		add("tooltip.mcu.units", "What everything is paid with at Knowhere", "Tout se paie avec ça à Knowhere");
		item("ship_plating", "Ship Plating", "Blindage de vaisseau");
		add("tooltip.mcu.ship_plating", "Use it on a Benatar: a hull of 500 points instead of 300, for good", "À utiliser sur un Benatar : une coque de 500 points au lieu de 300, pour de bon");
		item("ship_engine", "Racing Engine", "Moteur de course");
		add("tooltip.mcu.ship_engine", "Use it on a Benatar: a third faster, for good", "À utiliser sur un Benatar : un tiers plus rapide, pour de bon");
		item("ship_hold", "Ship's Hold", "Soute de vaisseau");
		add("tooltip.mcu.ship_hold", "Use it on a Benatar: 27 slots, opened by a crouched right click on the ship", "À utiliser sur un Benatar : 27 emplacements, ouverts par un clic droit accroupi sur le vaisseau");
		add("container.mcu.ship_hold", "Ship's Hold", "Soute du vaisseau");
		add("message.mcu.ship_has_it", "This ship already has one", "Ce vaisseau en a déjà un");
		add("message.mcu.ship_fitted", "Fitted: %s", "Installé : %s");
		item("quad_blaster", "Quad Blaster", "Quadri-blaster");
		item("orloni_skewer", "Orloni Skewer", "Brochette d'orloni");
		add("tooltip.mcu.orloni_skewer", "Better not to ask", "Mieux vaut ne pas demander");
		item("nebula_brew", "Nebula Brew", "Bière de nébuleuse");
		add("tooltip.mcu.nebula_brew", "Strength for a minute, and a head that spins", "De la force pendant une minute, et la tête qui tourne");
		item("cassette_player", "Cassette Player", "Baladeur à cassettes");
		add("tooltip.mcu.cassette_player", "Right click: starts or stops the tape. Plays on in a pocket", "Clic droit : lance ou arrête la cassette. Continue de jouer dans la poche");
		add("message.mcu.cassette_on", "♪ Songs for the Road, vol. 1", "♪ Chansons pour la route, vol. 1");
		add("message.mcu.cassette_off", "The tape stops", "La cassette s'arrête");
		add("subtitles.mcu.mixtape", "An old tape plays", "Une vieille cassette joue");
	}

	private static void folk() {
		add("entity.mcu.knowhere_folk", "Inhabitant of Knowhere", "Habitant de Knowhere");
		add("entity.mcu.knowhere_folk.mechanic", "Ship Mechanic", "Mécano de vaisseaux");
		add("entity.mcu.knowhere_folk.gunsmith", "Arms Dealer", "Armurier");
		add("entity.mcu.knowhere_folk.victualler", "Victualler", "Ravitailleur");
		add("entity.mcu.knowhere_folk.antiquary", "Antiquary", "Antiquaire");
		add("entity.mcu.knowhere_folk.barkeep", "Barkeep", "Tavernier");
		add("entity.mcu.knowhere_folk.drifter", "Drifter", "Passager");
		String[][] lines = {
				{"Five of them went through here, and the tree was the quietest. The tree!", "Ils sont passés à cinq, et c'est l'arbre qui faisait le moins de bruit. L'arbre !"},
				{"Whatever you do, do not call the small furry one a raccoon.", "Quoi que tu fasses, n'appelle pas le petit poilu un raton laveur."},
				{"A man from Earth danced in the middle of the street. We let him. He was crying a little.", "Un homme de la Terre a dansé au milieu de la rue. On l'a laissé faire. Il pleurait un peu."},
				{"I told the big one with the tattoos that prices went through the roof. He looked up.", "J'ai dit au grand tatoué que les prix crevaient le plafond. Il a levé la tête."},
				{"This head had a body once. Nobody wants to know who did that.", "Cette tête avait un corps, autrefois. Personne ne veut savoir qui a fait ça."},
				{"Careful where you dig. The marrow pays well, but the bone remembers.", "Attention où tu creuses. La moelle se vend bien, mais l'os se souvient."},
				{"You came in by the left eye? Lucky. The right one weeps.", "Tu es entré par l'œil gauche ? Tant mieux. Le droit pleure."},
				{"The antiquary never has the same things two days in a row. I do not ask where they go.", "L'antiquaire n'a jamais les mêmes choses deux jours de suite. Je ne demande pas où elles vont."},
				{"Somebody paid twelve thousand units for a tape. Twelve thousand. For a tape.", "Quelqu'un a payé douze mille unités pour une cassette. Douze mille. Pour une cassette."},
				{"No stones here, friend. The last one who sold one took half the block with him.", "Pas de Pierre ici, l'ami. Le dernier qui en a vendu une a emporté la moitié du quartier avec lui."}};
		for (int i = 0; i < lines.length; i++) add("message.mcu.knowhere.drifter." + i, lines[i][0], lines[i][1]);
	}

	private static void bounties() {
		add("entity.mcu.outlaw", "Outlaw", "Hors-la-loi");
		add("screen.mcu.bounties", "Wanted", "Avis de recherche");
		add("screen.mcu.bounty_danger", "Danger", "Danger");
		add("screen.mcu.bounty_reward", "%s units", "%s unités");
		add("screen.mcu.bounty_take", "Take it on", "Accepter");
		add("screen.mcu.bounty_taken", "Yours", "En cours");
		add("screen.mcu.bounty_done", "Settled", "Réglé");
		add("screen.mcu.bounty_abandon", "Give up", "Abandonner");
		add("screen.mcu.bounty_claim", "Collect", "Encaisser");
		add("screen.mcu.bounty_none", "One bounty at a time. New faces every day.", "Une prime à la fois. De nouvelles têtes chaque jour.");
		add("screen.mcu.bounty_hunt", "%s hides on %s. Get there: they will not be far.", "%s se cache sur %s. Allez-y : vous ne serez pas loin.");
		add("screen.mcu.bounty_slain", "%s will not bother anyone on %s any more. Your pay is waiting.", "%s n'ennuiera plus personne sur %s. Votre prime vous attend.");
		add("message.mcu.bounty_near", "%s is around here", "%s est dans les parages");
		add("message.mcu.bounty_way", "%s: %s blocks, %s", "%s : %s blocs, %s");
		add("message.mcu.bounty_fell", "%s is down: collect the bounty at the board of Knowhere", "%s est hors d'état de nuire : encaissez la prime au tableau de Knowhere");
		add("direction.mcu.north", "north", "nord");
		add("direction.mcu.south", "south", "sud");
		add("direction.mcu.east", "east", "est");
		add("direction.mcu.west", "west", "ouest");
		String[] names = {"Vark the Crooked", "Vark le Tordu", "Sister Ossel", "Sœur Ossel", "Drumm Two-Teeth", "Drumm Deux-Dents", "The Quiet Ilbi", "Ilbi la Discrète", "Karsh Nine-Fingers", "Karsh Neuf-Doigts",
				"Old Mother Tesk", "La vieille Tesk", "Pol the Borrower", "Pol l'Emprunteur", "Captain Rhuun", "Capitaine Rhuun", "Zeb of the Wells", "Zeb des Puits", "The Tailor of Xan", "Le Tailleur de Xan",
				"Yorra Half-Moon", "Yorra Demi-Lune", "Brother Ninth", "Frère Neuvième"};
		for (int i = 0; i < names.length; i += 2) add("bounty.mcu.name." + i / 2, names[i], names[i + 1]);
		String[] crimes = {"Sold the same ship eleven times.", "A vendu onze fois le même vaisseau.", "Robbed a convoy of medicine.", "A pillé un convoi de remèdes.",
				"Left a crew behind on a moon.", "A abandonné un équipage sur une lune.", "Stole batteries worth a fortune. Denies it, laughing.", "A volé des batteries hors de prix. Nie, en riant.",
				"Burnt down a tavern over a song.", "A brûlé une taverne pour une chanson.", "Deals in people.", "Fait commerce de gens.", "Forged the seal of an empire.", "A contrefait le sceau d'un empire.",
				"Owes everyone here money.", "Doit de l'argent à tout le monde ici."};
		for (int i = 0; i < crimes.length; i += 2) add("bounty.mcu.crime." + i / 2, crimes[i], crimes[i + 1]);
	}
}
