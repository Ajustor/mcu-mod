package com.mcumod.client.datagen;

import com.mcumod.assistant.Line;

/** The words of the assistants: each has its own for every {@link Line}. JARVIS is a dry butler, FRIDAY a brisk colleague, EDITH a machine of few words, KAREN a friend. */
final class AssistantTexts {

	private AssistantTexts() {
	}

	private static void line(Line line, String... words) {
		String[] who = {"jarvis", "friday", "edith", "karen"};
		if (words.length != 8) throw new IllegalStateException("Four assistants, two languages: " + line);
		for (int i = 0; i < 4; i++) McuTranslations.add("assistant.mcu." + who[i] + "." + line.id(), words[2 * i], words[2 * i + 1]);
	}

	static void add() {
		line(Line.HELLO, "Yes, sir?", "Oui, monsieur ?", "Right here, boss.", "Je suis là, patron.", "EDITH online.", "EDITH, en ligne.", "Hello! What can I do for you?", "Bonjour ! Que puis-je faire pour vous ?");
		line(Line.UNKNOWN, "I am afraid that one escapes me, sir.", "Je crains de ne pas saisir, monsieur.", "Didn't catch that, boss.", "Pas compris, patron.", "Order not recognised.", "Ordre non reconnu.", "Sorry, I did not get that. Could you say it another way?", "Pardon, je n'ai pas compris. Pouvez-vous le dire autrement ?");
		line(Line.WHO, "I do not know who that is, sir.", "Je ne sais pas de qui il s'agit, monsieur.", "No idea who that is, boss.", "Aucune idée de qui c'est, patron.", "Person not identified.", "Personne non identifiée.", "I do not know who that is. A nickname might help!", "Je ne sais pas qui c'est. Un surnom m'aiderait peut-être !");
		line(Line.WHO_WHICH, "Whom do you mean, sir: %s?", "De qui parlez-vous, monsieur : %s ?", "Which one, boss: %s?", "Lequel, patron : %s ?", "Specify who: %s.", "Précisez qui : %s.", "Which of them do you mean: %s?", "Vous parlez de qui : %s ?");
		line(Line.HELP, "At your service, sir. For instance: %s", "À votre service, monsieur. Par exemple : %s", "Try one of these, boss: %s", "Essayez l'un de ceux-ci, patron : %s", "Available orders: %s", "Ordres disponibles : %s", "I can do lots of things! Try: %s", "Je sais faire plein de choses ! Essayez : %s");
		line(Line.SILENT, "I shall stop listening, sir. The settings will bring me back.", "Je cesse d'écouter, monsieur. Les réglages me rappelleront.", "Going quiet, boss. Turn me back on in the settings.", "Je me tais, patron. Réactivez-moi dans les réglages.", "Microphone closed. Reopen it in the settings.", "Micro coupé. À rouvrir dans les réglages.", "All right, I stop listening. I will be in the settings if you miss me!", "D'accord, je n'écoute plus. Je serai dans les réglages si je vous manque !");
		line(Line.LOW_ENERGY, "Power is down to %s%%, sir. May I suggest moderation?", "L'énergie est tombée à %s %%, monsieur. Puis-je suggérer un peu de retenue ?", "Boss, we're at %s%% power.", "Patron, plus que %s %% d'énergie.", "Warning. Power at %s%%.", "Alerte. Énergie à %s %%.", "Careful, only %s%% power left!", "Attention, il ne reste que %s %% d'énergie !");
		line(Line.LOW_ARMOR, "Sir, the %s will not take much more: %s%%.", "Monsieur, une pièce ne tiendra plus longtemps : %s, à %s %%.", "Your %s is about to give, boss: %s%%.", "Ça va lâcher, patron : %s, à %s %%.", "Warning. Critical damage: %s, %s%%.", "Alerte. Dégâts critiques : %s, %s %%.", "Your %s is badly damaged, %s%%. Please be careful!", "Votre armure souffre : %s, à %s %%. Prudence !");
		line(Line.LOW_OXYGEN, "I would not linger, sir: %s%% of oxygen.", "Je ne m'attarderais pas, monsieur : %s %% d'oxygène.", "Air's running out, boss: %s%%.", "L'air va manquer, patron : %s %%.", "Warning. Oxygen at %s%%.", "Alerte. Oxygène à %s %%.", "You need air soon, only %s%% left!", "Il vous faut de l'air, plus que %s %% !");

		line(Line.ALREADY, "That is already the case, sir.", "C'est déjà le cas, monsieur.", "Already done, boss.", "C'est déjà fait, patron.", "No change required.", "Aucun changement nécessaire.", "It already is!", "C'est déjà fait !");
		line(Line.CANNOT, "Your present equipment does not allow it, sir.", "Votre équipement actuel ne le permet pas, monsieur.", "Can't, boss. Wrong gear.", "Impossible, patron. Pas avec cet équipement.", "Required equipment missing.", "Équipement requis absent.", "You do not have what it takes on you.", "Vous n'avez pas ce qu'il faut sur vous.");
		line(Line.REFUSED, "Not at this moment, sir.", "Pas en ce moment, monsieur.", "No can do right now, boss.", "Pas maintenant, patron.", "Unable to comply.", "Exécution impossible.", "Not just now, sorry.", "Pas tout de suite, désolée.");
		line(Line.LOCKED, "You have yet to learn that, sir.", "Il vous reste à l'apprendre, monsieur.", "You haven't unlocked that yet, boss.", "Pas encore appris, patron.", "Skill not acquired.", "Compétence non acquise.", "You still have to learn this one!", "Il faut d'abord apprendre cette compétence !");
		line(Line.NO_ENERGY, "The reactor cannot spare the energy, sir.", "Le réacteur n'en a plus la force, monsieur.", "Not enough juice, boss.", "Pas assez de jus, patron.", "Insufficient power.", "Énergie insuffisante.", "There is not enough power for that.", "Il n'y a pas assez d'énergie pour cela.");
		line(Line.OVERHEATED, "The suit must cool down first, sir.", "L'armure doit d'abord refroidir, monsieur.", "We're running too hot, boss.", "On chauffe trop, patron.", "Overheating. Order refused.", "Surchauffe. Ordre refusé.", "It is much too hot, let it cool down.", "C'est bien trop chaud, laissez-la refroidir.");
		line(Line.COOLING, "A moment longer, sir.", "Encore un instant, monsieur.", "Give it a second, boss.", "Une seconde, patron.", "System recharging.", "Système en recharge.", "Almost ready, just a moment.", "Presque prêt, un petit instant.");

		line(Line.SUIT_COMING, "%s is on its way, sir.", "%s arrive, monsieur.", "%s inbound, boss.", "%s en approche, patron.", "%s deployed.", "%s : déploiement.", "Here comes %s!", "Et voici : %s !");
		line(Line.SUIT_LEAVING, "%s will see itself out, sir.", "%s prend congé, monsieur.", "%s off, boss.", "%s : c'est retiré, patron.", "%s released.", "%s : retrait.", "Taking %s off. You did well!", "%s : je vous l'enlève. Beau travail !");
		line(Line.SUIT_NONE, "%s does not answer from here, sir.", "%s ne répond pas d'ici, monsieur.", "No sign of %s around, boss.", "%s ne répond pas, patron.", "%s out of reach.", "%s hors de portée.", "I cannot find %s around here.", "Je ne trouve rien par ici : %s ne répond pas.");
		line(Line.SUIT_STATION, "%s needs the suit-up platform, sir.", "%s : il faut la plateforme d'enfilage, monsieur.", "%s only goes through the platform, boss.", "%s : à la plateforme d'enfilage, patron.", "%s: suit-up platform required.", "%s : plateforme d'enfilage requise.", "%s has to go through the suit-up platform.", "%s : il faut passer par la plateforme d'enfilage.");
		line(Line.SUIT_BY_HAND, "%s will not move by itself, sir: one plate after another by hand, or the suit-up platform.", "%s ne bouge pas toute seule, monsieur : plaque après plaque, à la main, ou sur la plateforme d'enfilage.", "%s is old school, boss: by hand, or on the platform.", "%s, c'est à l'ancienne, patron : à la main, ou sur la plateforme d'enfilage.", "%s: manual only, or suit-up platform.", "%s : à la main, ou plateforme d'enfilage.", "%s cannot do it alone! By hand, piece by piece, or on the suit-up platform.", "%s ne peut pas le faire seule ! À la main, pièce par pièce, ou sur la plateforme d'enfilage.");
		line(Line.SUIT_READY, "%s is ready, sir. Kindly step onto the platform.", "%s : tout est prêt, monsieur. Veuillez prendre place sur la plateforme.", "%s is all set, boss. Hop on the platform.", "%s : c'est prêt, patron. Montez sur la plateforme.", "%s: ready. Step onto the platform.", "%s : prête. Prenez place sur la plateforme.", "%s is ready! Step onto the platform.", "%s : tout est prêt ! Montez sur la plateforme.");
		line(Line.SUIT_CLOSES, "%s, sir. Do hold still.", "%s, monsieur. Ne bougez plus, je vous prie.", "%s, coming up, boss. Don't move.", "%s, tout de suite, patron. On ne bouge plus.", "%s: assembly started. Hold still.", "%s : assemblage lancé. Ne bougez plus.", "Here goes %s! Please stay still.", "C'est parti : %s ! Ne bougez surtout pas.");
		line(Line.SUIT_UNKNOWN, "%s does not exist, sir. Yet.", "%s n'existe pas, monsieur. Pas encore.", "Never heard of %s, boss.", "%s ? Inconnue au bataillon, patron.", "%s: no such suit.", "%s : armure inconnue.", "I do not know %s. A new project?", "Je ne connais pas : %s. Un nouveau projet ?");
		line(Line.SUIT_FIRST, "You would have to leave %s first, sir.", "Il faudrait d'abord quitter ceci, monsieur : %s.", "Get out of %s first, boss.", "Quittez d'abord ceci, patron : %s.", "Remove %s first.", "À retirer d'abord : %s.", "You are still wearing %s!", "Vous portez encore ceci : %s !");
		line(Line.SUIT_CHARGE, "%s has only %s of its charge left, sir. It would not make it this far.", "%s n'a plus que %s de sa charge, monsieur. Elle n'arriverait pas jusqu'ici.", "%s won't make it, boss: %s of charge left.", "%s n'y arrivera pas, patron : %s de charge.", "%s: charge too low, %s.", "%s : charge insuffisante, %s.", "%s is too tired to come: only %s of charge!", "%s est trop faible pour venir : %s de charge seulement !");
		line(Line.SUIT_PARTIAL, "%s is missing a piece in its station, sir.", "Il manque une pièce à ceci dans sa station, monsieur : %s.", "%s isn't whole, boss. Check its station.", "%s n'est pas entière, patron. Regardez sa station.", "%s: incomplete in its station.", "%s : incomplète dans sa station.", "%s cannot come, a piece of it is missing in its station!", "%s ne peut pas venir, il lui manque une pièce dans sa station !");
		line(Line.SUIT_LACKS, "%s cannot leave its ramp, sir: %s missing.", "%s ne peut pas quitter sa rampe, monsieur : il manque %s.", "%s isn't going anywhere, boss: %s missing.", "%s ne bougera pas de là, patron : il manque %s.", "%s: launch impossible. Missing: %s.", "%s : départ impossible. Il manque %s.", "%s cannot leave yet, look: %s missing!", "%s ne peut pas encore partir, il manque %s !");
		line(Line.SUIT_STAND, "%s is on a mere armour stand, sir. It takes a charging station.", "%s est sur un simple porte-armure, monsieur. Il lui faut une station de charge.", "%s is stuck on an armour stand, boss. Get it a charging station.", "%s est coincée sur un porte-armure, patron. Mettez-la dans une station de charge.", "%s: no charging station. Transfer required.", "%s : pas de station de charge. Transfert requis.", "%s cannot fly off an armour stand. Try a charging station!", "%s ne peut pas partir d'un porte-armure. Essayez une station de charge !");

		line(Line.FLYING, "Thrusters engaged, sir.", "Propulseurs enclenchés, monsieur.", "Up we go, boss.", "On monte, patron.", "Flight engaged.", "Vol engagé.", "Off we go!", "C'est parti !");
		line(Line.LANDING, "Thrusters off, sir. Mind the ground.", "Propulseurs coupés, monsieur. Attention au sol.", "Thrusters off, boss.", "Propulseurs coupés, patron.", "Flight disengaged.", "Vol désengagé.", "Back to the ground we go.", "On redescend.");
		line(Line.ENERGY, "Energy at %s%%, sir.", "Énergie à %s %%, monsieur.", "Power's at %s%%, boss.", "Énergie à %s %%, patron.", "Power: %s%%.", "Énergie : %s %%.", "You have %s%% power.", "Vous avez %s %% d'énergie.");
		line(Line.ARMOR, "The armour holds at %s%%.", "L'armure tient à %s %%.", "Armour's at %s%%.", "Armure à %s %%.", "Integrity: %s%%.", "Intégrité : %s %%.", "Your suit is at %s%%.", "Votre armure est à %s %%.");
		line(Line.ARMOR_NONE, "You are not wearing one, sir.", "Vous n'en portez pas, monsieur.", "No suit on, boss.", "Pas d'armure, patron.", "No suit detected.", "Aucune armure détectée.", "You have no suit on.", "Vous ne portez pas d'armure.");
		line(Line.OXYGEN, "Oxygen at %s%%.", "Oxygène à %s %%.", "Air's at %s%%.", "Oxygène à %s %%.", "Oxygen: %s%%.", "Oxygène : %s %%.", "You have %s%% oxygen.", "Vous avez %s %% d'oxygène.");
		line(Line.OXYGEN_NONE, "No bottle connected, sir; the air here will do.", "Aucune bouteille branchée, monsieur ; l'air d'ici suffira.", "No tank on, boss, but the air's fine.", "Pas de bouteille, patron, mais l'air est bon.", "No tank. Atmosphere breathable.", "Aucune bouteille. Air respirable.", "No bottle, but you can breathe here.", "Pas de bouteille, mais on respire bien ici.");
		line(Line.HEALTH, "As for yourself, %s%%.", "Quant à vous, %s %%.", "And you're at %s%%.", "Et vous, %s %%.", "Vital signs: %s%%.", "Signes vitaux : %s %%.", "And you are at %s%%.", "Et vous, vous êtes à %s %%.");
		line(Line.POSITION, "We are at %s, %s, %s, sir. %s.", "Nous sommes en %s, %s, %s, monsieur. %s.", "%s, %s, %s, boss. %s.", "%s, %s, %s, patron. %s.", "Position: %s, %s, %s. %s.", "Position : %s, %s, %s. %s.", "You are at %s, %s, %s. %s.", "Vous êtes en %s, %s, %s. %s.");
		line(Line.TARGET, "%s, sir. Health %s out of %s, armour %s, at %s metres.", "%s, monsieur. Vie : %s sur %s, armure %s, à %s mètres.", "%s, boss: %s out of %s, armour %s, %s metres out.", "%s, patron : %s sur %s, armure %s, à %s mètres.", "Target: %s. Health %s/%s. Armour %s. Range %s m.", "Cible : %s. Vie %s/%s. Armure %s. Distance %s m.", "That is %s: health %s out of %s, armour %s, %s metres away.", "Voici : %s. Vie %s sur %s, armure %s, à %s mètres.");
		line(Line.DANGER, "It does not seem well disposed.", "Ses intentions me paraissent douteuses.", "And it's trouble.", "Et ça cherche les ennuis.", "Threat confirmed.", "Menace confirmée.", "Watch out, it is dangerous!", "Attention, c'est dangereux !");
		line(Line.TARGET_BLOCK, "%s, sir, at %s metres.", "%s, monsieur, à %s mètres.", "Just %s, boss, %s metres out.", "Rien que ceci, patron : %s, à %s mètres.", "Material: %s. Range %s m.", "Matière : %s. Distance %s m.", "That is %s, %s metres away.", "C'est ceci : %s, à %s mètres.");
		line(Line.TARGET_NONE, "Nothing but thin air, sir.", "Rien que de l'air, monsieur.", "Nothing there, boss.", "Rien là-bas, patron.", "No target.", "Aucune cible.", "I do not see anything there.", "Je ne vois rien par là.");
		line(Line.REMOTE_OUT, "The suit is yours from afar, sir.", "L'armure est à vous, à distance, monsieur.", "Remote link's up, boss.", "Liaison établie, patron.", "Remote control engaged.", "Pilotage à distance engagé.", "It can walk on its own now!", "Elle marche toute seule, maintenant !");
		line(Line.REMOTE_ORDER, "The suit is seeing to it, sir.", "L'armure s'en charge, monsieur.", "It's on it, boss.", "Elle s'en occupe, patron.", "Order relayed.", "Ordre transmis.", "It is on its way!", "Elle y va !");
		line(Line.HELMET_OPEN, "Some fresh air, sir.", "Un peu d'air frais, monsieur.", "Helmet open, boss.", "Casque ouvert, patron.", "Helmet open.", "Casque ouvert.", "There you are!", "Vous revoilà !");
		line(Line.HELMET_CLOSED, "Helmet sealed, sir.", "Casque fermé, monsieur.", "Buttoned up, boss.", "Casque fermé, patron.", "Helmet closed.", "Casque fermé.", "All closed, you are safe.", "C'est fermé, vous voilà à l'abri.");

		line(Line.ORDER_ATTACK, "%s will deal with this, sir: %s.", "%s s'en charge, monsieur : %s.", "%s is on it, boss: %s.", "%s s'en occupe, patron : %s.", "%s engaging: %s.", "%s engage la cible : %s.", "%s goes after it: %s. Good luck to them!", "%s part à l'attaque : %s. Je les plains !");
		line(Line.ORDER_PROTECT, "%s will watch over them, sir: %s.", "%s veillera au grain, monsieur : %s.", "%s has their back, boss: %s.", "%s assure l'escorte, patron : %s.", "%s escorting: %s.", "%s en escorte : %s.", "%s will not let anything happen: %s is in good hands!", "%s ne laissera rien arriver : %s est entre de bonnes mains !");
		line(Line.ORDER_WEAR, "%s will close on them shortly, sir: %s.", "%s se refermera d'un instant à l'autre, monsieur : %s.", "%s is going to wrap them up, boss: %s.", "%s va l'envelopper, patron : %s.", "%s. Wearer: %s.", "%s. Porteur : %s.", "%s is on its way, %s will be safe in there!", "%s arrive, %s sera à l'abri dedans !");
		line(Line.ORDER_DRONE, "%s cannot close on them just now, sir. It will escort them instead: %s.", "%s ne peut pas se refermer pour l'instant, monsieur. Elle escortera plutôt : %s.", "%s can't fit them right now, boss. Escort it is: %s.", "%s ne peut pas l'habiller, patron. Va pour l'escorte : %s.", "%s: wearer incompatible. Escorting: %s.", "%s : porteur incompatible. Escorte : %s.", "%s cannot be worn right now, so it stays close: %s.", "%s ne peut pas l'habiller pour le moment, alors elle reste tout près : %s.");
		line(Line.ORDER_HOME, "%s is going home, sir.", "%s rentre à sa station, monsieur.", "%s is heading back, boss.", "%s rentre, patron.", "%s returning to station.", "%s : retour en station.", "%s goes back to its station!", "%s retourne à sa station !");
		line(Line.ORDER_BEFORE, "%s returns to its station meanwhile.", "%s regagne sa station entre-temps.", "%s stands down.", "%s se retire.", "%s relieved.", "%s relevée.", "%s can rest now.", "%s peut se reposer, maintenant.");
		line(Line.ORDER_NOBODY, "I see nobody there, sir. Look at them, or name them.", "Je ne vois personne, monsieur. Regardez la personne, ou nommez-la.", "Nobody there, boss. Look at them, or give me a name.", "Personne là-bas, patron. Regardez-le, ou donnez-moi un nom.", "No target. Look at one, or name one.", "Aucune cible. Regardez-la ou nommez-la.", "I do not see anyone. Look at them, or tell me who!", "Je ne vois personne. Regardez la personne, ou dites-moi qui !");
		line(Line.ORDER_ABSENT, "%s is nowhere to be found, sir.", "%s reste introuvable, monsieur.", "Can't find %s, boss.", "%s est introuvable, patron.", "%s: not located.", "%s : non localisé.", "I cannot find %s anywhere.", "Je ne trouve pas %s.");
		line(Line.ORDER_NOT_THEM, "I must decline, sir: %s is not to be touched that way.", "Je dois refuser, monsieur : pas avec %s.", "Not doing that to %s, boss.", "Pas avec %s, patron.", "Order refused for %s.", "Ordre refusé pour %s.", "I cannot do that with %s, sorry.", "Je ne peux pas faire cela avec %s, désolée.");
		line(Line.ORDER_NO_SUIT, "No suit is able to go, sir.", "Aucune armure n'est en état de partir, monsieur.", "No suit ready to go, boss.", "Aucune armure prête, patron.", "No autonomous suit available.", "Aucune armure autonome disponible.", "There is no suit around that could go.", "Il n'y a pas d'armure qui puisse y aller.");
		line(Line.ORDER_ALONE, "%s does not go anywhere on its own, sir.", "%s ne se déplace pas seule, monsieur.", "%s can't move on its own, boss.", "%s ne bouge pas toute seule, patron.", "%s: not autonomous.", "%s : non autonome.", "%s cannot walk by itself.", "%s ne sait pas marcher toute seule.");
		line(Line.ORDER_WORN, "%s is in use, sir, by %s. Call it back first.", "%s est occupée, monsieur, par %s. Rappelez-la d'abord.", "%s is on somebody, boss: %s. Call it back first.", "%s est déjà portée, patron : %s. Rappelez-la d'abord.", "%s in use by %s. Recall required.", "%s portée par %s. Rappel requis.", "%s is keeping %s safe. Call it back first!", "%s protège %s. Rappelez-la d'abord !");
		line(Line.ORDER_BUSY, "%s needs a moment, sir.", "%s a besoin d'un instant, monsieur.", "%s is in the middle of something, boss.", "%s est occupée, patron.", "%s busy.", "%s occupée.", "%s is busy, just a moment.", "%s est occupée, un petit instant.");
		line(Line.ORDER_NO_STATION, "%s has no free station to go to, sir. It stays where it is.", "%s n'a aucune station libre, monsieur. Elle reste où elle est.", "No free station for %s, boss. It stays put.", "%s n'a pas de station libre, patron. Elle ne bouge pas.", "%s: no free station.", "%s : aucune station libre.", "%s has no free station, so it stays there.", "%s n'a pas de station libre, elle reste là.");
		line(Line.ORDER_WEAK, "%s is not fit to go, sir: %s of charge.", "%s n'est pas en état de partir, monsieur : %s de charge.", "%s is too low, boss: %s.", "%s est trop à plat, patron : %s.", "%s: charge insufficient, %s.", "%s : charge insuffisante, %s.", "%s is too tired for that: only %s of charge!", "%s est trop fatiguée pour cela : %s de charge seulement !");
		line(Line.ORDER_PARTIAL, "%s is missing a piece, sir.", "%s est incomplète, monsieur.", "%s isn't whole, boss.", "%s n'est pas entière, patron.", "%s: incomplete.", "%s : incomplète.", "%s cannot go, a piece of it is missing!", "%s ne peut pas y aller, il lui manque une pièce !");
		line(Line.REPAIR_ON, "%s is being repaired, sir: %s%%.", "%s est en réparation, monsieur : %s %%.", "Working on %s, boss: %s%%.", "%s est en réparation, patron : %s %%.", "%s under repair: %s%%.", "%s en réparation : %s %%.", "%s is being patched up: %s%% already!", "%s se refait une beauté : déjà %s %% !");
		line(Line.REPAIR_HOME, "%s is going back to its station for repairs, sir.", "%s rentre se faire réparer, monsieur.", "%s is heading in for repairs, boss.", "%s rentre en réparation, patron.", "%s returning for repair.", "%s : retour pour réparation.", "%s is coming home to be looked after!", "%s rentre à la maison se faire soigner !");
		line(Line.REPAIR_WHOLE, "%s is as good as new, sir.", "%s est comme neuve, monsieur.", "Nothing wrong with %s, boss.", "%s n'a rien, patron.", "%s: no damage.", "%s : aucun dégât.", "%s is in perfect shape!", "%s est en parfait état !");
		line(Line.REPAIR_NOTHING, "There is nothing to repair in your stations, sir.", "Il n'y a rien à réparer dans vos stations, monsieur.", "Nothing to repair, boss.", "Rien à réparer, patron.", "No damaged suit in station.", "Aucune armure endommagée en station.", "Your suits are all fine, nothing to repair!", "Vos armures vont bien, rien à réparer !");
		line(Line.REPAIR_METAL, "%s must wait, sir. Its station is out of this: %s.", "%s devra attendre, monsieur. Il manque ceci à sa station : %s.", "Can't fix %s, boss. We need this in its chest: %s.", "Je ne peux pas réparer %s, patron. Il faut ceci dans son coffre : %s.", "%s: repair halted. Required: %s.", "%s : réparation arrêtée. Requis : %s.", "I cannot go on with %s, I need some of this: %s.", "Je ne peux pas continuer avec %s, il me faut ceci : %s.");
		line(Line.REPAIR_CURRENT, "There is no current in the station of %s, sir.", "La station n'a plus de courant, monsieur : %s devra attendre.", "No power for repairs on %s, boss.", "Pas de courant pour réparer %s, patron.", "%s: repair halted. No current.", "%s : réparation arrêtée. Pas de courant.", "The station of %s has no current!", "Plus de courant pour réparer %s !");
		line(Line.REPAIR_CHARGES, "%s is charging first, sir. The repair starts at %s%%.", "%s se recharge d'abord, monsieur. La réparation commencera à %s %%.", "%s needs juice first, boss. Repairs start at %s%%.", "%s se recharge d'abord, patron. Réparation à partir de %s %%.", "%s: charging. Repair from %s%%.", "%s : charge en cours. Réparation dès %s %%.", "%s is getting its strength back first, the repair starts at %s%%!", "%s reprend d'abord des forces, la réparation commence à %s %% !");
		line(Line.REPAIR_FAR, "%s is too far away for me to see to it, sir. Its station works while somebody is around.", "%s est trop loin pour que je m'en occupe, monsieur. Sa station travaille quand quelqu'un est à proximité.", "Station of %s is offline, boss. Somebody has to be near it.", "La station est en veille, patron : %s attendra que quelqu'un passe.", "%s: station inactive. Presence required.", "%s : station inactive. Présence requise.", "%s is too far away, somebody has to be near its station.", "%s est trop loin, il faut quelqu'un près de sa station.");

		// The base, by its speakers.
		line(Line.BASE_DONE, "Done, sir: %s.", "C'est fait, monsieur : %s.", "Done, boss: %s.", "C'est fait, patron : %s.", "%s: done.", "%s : exécuté.", "There you go: %s!", "Et voilà : %s !");
		line(Line.BASE_FAILED, "%s: I am afraid not, sir. %s.", "%s : je crains que non, monsieur. %s.", "%s: no go, boss. %s.", "%s : impossible, patron. %s.", "%s: failed. %s.", "%s : échec. %s.", "%s: that did not work, sorry. %s.", "%s : cela n'a pas marché, désolée. %s.");
		line(Line.BASE_WHICH, "Which of these, sir: %s?", "Lequel de ceux-ci, monsieur : %s ?", "Which one, boss: %s?", "Lequel, patron : %s ?", "Specify: %s.", "Précisez : %s.", "Which of them do you mean: %s?", "Duquel parlez-vous : %s ?");
		line(Line.BASE_HOW_MUCH, "%s: how far, sir? From 0 to 15, or a percentage.", "%s : à combien, monsieur ? De 0 à 15, ou en pour cent.", "%s: how much, boss? 0 to 15, or a percentage.", "%s : à combien, patron ? De 0 à 15, ou en pour cent.", "%s: level required, 0 to 15 or a percentage.", "%s : niveau requis, de 0 à 15 ou en pour cent.", "%s: how much would you like? 0 to 15, or a percentage.", "%s : combien voulez-vous ? De 0 à 15, ou en pour cent.");
		line(Line.BASE_NOWHERE, "Nothing here goes by that name, sir.", "Rien ne porte ce nom ici, monsieur.", "Nothing by that name here, boss.", "Rien de ce nom ici, patron.", "No such device.", "Appareil inconnu.", "I do not know anything by that name here.", "Je ne connais rien de ce nom ici.");
		line(Line.BASE_NOWHERE_NAMED, "I know of nothing called “%s” here, sir.", "Je ne connais rien ici qui s'appelle « %s », monsieur.", "No “%s” around here, boss.", "Pas de « %s » ici, patron.", "“%s”: unknown device.", "« %s » : appareil inconnu.", "I cannot find “%s” here. Has anything been given that name?", "Je ne trouve pas « %s » ici. Ce nom a-t-il été donné ?");
		line(Line.BASE_NOT_RELAY, "%s: I can read that, sir, not command it. It takes a relay.", "%s : je peux le lire, monsieur, pas le commander. Il faut un relais.", "%s: I can only read that, boss. It needs a relay.", "%s : je peux seulement le lire, patron. Il faut un relais.", "%s: sensor only. Relay required.", "%s : simple capteur. Relais requis.", "%s: I can look at it, but not move it. It needs a relay!", "%s : je peux le regarder, pas le faire bouger. Il lui faut un relais !");
		line(Line.BASE_TELLS, "%s: %s.", "%s : %s.", "%s: %s.", "%s : %s.", "%s: %s.", "%s : %s.", "%s: %s.", "%s : %s.");
		line(Line.BASE_MORE, "And %s more, sir.", "Et %s de plus, monsieur.", "Plus %s more, boss.", "Et encore %s, patron.", "%s more.", "%s de plus.", "And %s more!", "Et encore %s !");
		line(Line.BASE_UNSEEN, "Devices out of my sight: %s.", "Appareils hors de ma vue : %s.", "Devices out of sight: %s.", "Appareils hors de vue : %s.", "Devices out of range: %s.", "Appareils hors de portée : %s.", "Devices I cannot see from here: %s.", "Appareils que je ne vois pas d'ici : %s.");
		line(Line.BASE_FINE, "All is well at the base, sir.", "Tout va bien à la base, monsieur.", "Base is all good, boss.", "Tout roule à la base, patron.", "Base: no fault.", "Base : aucune anomalie.", "Everything is fine here!", "Tout va bien ici !");
		line(Line.BASE_RESERVE, "The base has no current, sir. I can last another %s seconds.", "La base n'a plus de courant, monsieur. Je tiens encore %s secondes.", "No power, boss. I'm good for %s seconds.", "Plus de courant, patron. Je tiens %s secondes.", "No current. Reserve: %s s.", "Pas de courant. Réserve : %s s.", "There is no current! I can hold on for %s seconds.", "Il n'y a plus de courant ! Je peux tenir %s secondes.");
		line(Line.BASE_COUNT, "Relays on: %s of %s. Sensors: %s. Suits: %s.", "Relais actifs : %s sur %s. Capteurs : %s. Armures : %s.", "Relays on: %s of %s. Sensors: %s. Suits: %s.", "Relais actifs : %s sur %s. Capteurs : %s. Armures : %s.", "Relays on: %s/%s. Sensors: %s. Suits: %s.", "Relais actifs : %s/%s. Capteurs : %s. Armures : %s.", "Relays on: %s of %s. Sensors: %s. Suits: %s.", "Relais actifs : %s sur %s. Capteurs : %s. Armures : %s.");
		line(Line.BASE_NO_SENSOR, "No sensor of mine looks at that, sir: %s.", "Aucun de mes capteurs ne regarde cela, monsieur : %s.", "No sensor on that, boss: %s.", "Aucun capteur là-dessus, patron : %s.", "%s: no sensor.", "%s : aucun capteur.", "There is no sensor on that yet: %s.", "Il n'y a pas encore de capteur pour cela : %s.");
		line(Line.BASE_NO_SUIT, "No suit is at home, sir.", "Aucune armure n'est ici, monsieur.", "No suits here, boss.", "Aucune armure ici, patron.", "Suits present: none.", "Armures présentes : aucune.", "There is no suit here.", "Il n'y a aucune armure ici.");
		line(Line.BASE_SUITS_AWAY, "Out at the moment: %s.", "En déplacement : %s.", "Out and about: %s.", "De sortie : %s.", "Deployed: %s.", "En mission : %s.", "Out right now: %s.", "En balade : %s.");
		line(Line.BASE_GUEST, "The suits answer to %s alone. My apologies.", "Les armures n'obéissent qu'à %s. Veuillez m'en excuser.", "Sorry, the suits only take orders from %s.", "Désolée, les armures n'écoutent que %s.", "Suits: reserved for %s.", "Armures : réservées à %s.", "I would love to, but the suits only listen to %s.", "J'aimerais bien, mais les armures n'écoutent que %s.");
		line(Line.ROUTINE_DONE, "%s: all is done, sir.", "%s : tout est fait, monsieur.", "%s: all set, boss.", "%s : tout est en place, patron.", "%s: complete.", "%s : terminé.", "%s: all done!", "%s : tout est fait !");
		line(Line.ROUTINE_PARTLY, "%s: done in part only, sir, %s of %s.", "%s : fait en partie seulement, monsieur, %s sur %s.", "%s: only %s out of %s, boss.", "%s : seulement %s sur %s, patron.", "%s: partial, %s/%s.", "%s : partiel, %s/%s.", "%s: I could only do %s of %s.", "%s : je n'ai pu faire que %s sur %s.");
		line(Line.ROUTINE_EMPTY, "%s: there is nothing in it yet, sir.", "%s : il n'y a encore rien dedans, monsieur.", "%s: nothing in it, boss.", "%s : rien dedans, patron.", "%s: empty.", "%s : vide.", "%s: there is nothing to do in it yet.", "%s : il n'y a encore rien à faire.");

		line(Line.LINE_NONE, "This base has no production line, sir.", "Cette base n'a pas de chaîne de production, monsieur.", "No production line plugged in, boss.", "Pas de chaîne de production branchée, patron.", "Production line not found.", "Chaîne de production introuvable.", "There is no production line here yet.", "Il n'y a pas encore de chaîne de production ici.");
		line(Line.LINE_WHICH, "Which suit shall I make, sir? Its number will do.", "Quelle armure dois-je fabriquer, monsieur ? Son numéro suffira.", "Which mark, boss?", "Quelle Mark, patron ?", "Specify the suit.", "Précisez l'armure.", "Which suit would you like? Tell me its number!", "Quelle armure voulez-vous ? Dites-moi son numéro !");
		line(Line.LINE_STARTS, "%s: production begins, sir. %s seconds, if I may be precise.", "%s : la fabrication commence, monsieur. %s secondes, pour être précis.", "%s, coming up, boss. %s seconds.", "%s : c'est parti, patron. %s secondes.", "%s: production started. %s s.", "%s : fabrication lancée. %s s.", "I am making %s! It takes %s seconds.", "Je lance la fabrication : %s ! Il faut %s secondes.");
		line(Line.LINE_GOES, "%s is %s%% complete, sir. %s seconds remain.", "%s : fabrication à %s %%, monsieur. Encore %s secondes.", "%s is at %s%%, boss. %s seconds to go.", "%s : on en est à %s %%, patron. Encore %s secondes.", "%s: %s%%. %s s left.", "%s : %s %%. Reste %s s.", "%s is %s%% done! Only %s seconds left.", "%s : déjà %s %% ! Plus que %s secondes.");
		line(Line.LINE_HELD, "%s will have to wait, sir: the production line has no current.", "%s devra attendre, monsieur : la chaîne de production n'a pas de courant.", "%s is on hold, boss: no power on the line.", "%s est en attente, patron : pas de courant sur la chaîne.", "%s: on hold. No current.", "%s : en attente. Pas de courant.", "%s has to wait, there is no current!", "%s doit attendre, il n'y a pas de courant !");
		line(Line.LINE_LACKS, "%s cannot be made as things stand, sir. We lack: %s.", "%s : je ne peux pas la fabriquer en l'état, monsieur. Il manque : %s.", "We're short for %s, boss: %s.", "%s : il en manque, patron : %s.", "%s: missing %s.", "%s : manquant : %s.", "I need a few more things for %s: %s.", "%s : il me faut encore quelques petites choses : %s.");
		line(Line.LINE_DONE, "%s is finished, sir. It awaits you on its stand.", "%s est terminée, monsieur. Elle vous attend sur son socle.", "%s is done, boss. She's on the stand.", "%s est finie, patron. Elle est sur son socle.", "%s: production complete.", "%s : fabrication terminée.", "%s is ready! It looks great on its stand.", "%s est prête ! Elle est superbe sur son socle.");
		line(Line.LINE_IDLE, "The production line is idle, sir.", "La chaîne de production est au repos, monsieur.", "Nothing on the line, boss.", "Rien sur la chaîne, patron.", "Production line idle.", "Chaîne de production inactive.", "The production line has nothing to do.", "La chaîne de production n'a rien à faire.");
		line(Line.LINE_STOPPED, "%s: production has stopped, sir. What is made is on the stand.", "%s : fabrication arrêtée, monsieur. Ce qui est fait est sur le socle.", "%s: stopped, boss. Finished parts are on the stand.", "%s : c'est arrêté, patron. Ce qui est fini est sur le socle.", "%s: production stopped.", "%s : fabrication arrêtée.", "%s: I stopped. The finished pieces are on the stand.", "%s : j'ai arrêté. Les pièces finies sont sur le socle.");

		line(Line.ALERT_PALLADIUM, "Sir, a reactor is running dry: %s, palladium for %s min.", "Monsieur, un réacteur va s'éteindre : %s, du palladium pour %s min.", "Boss, palladium's low: %s, %s min left.", "Patron, le palladium s'épuise : %s, encore %s min.", "Warning. Palladium low: %s, %s min.", "Alerte. Palladium bas : %s, %s min.", "Careful, the palladium is nearly gone: %s, %s min left!", "Attention, bientôt plus de palladium : %s, encore %s min !");
		line(Line.ALERT_OVERSTRESSED, "Sir, a shaft was asked for too much and has stopped: %s.", "Monsieur, un arbre est en surcharge et s'est arrêté : %s.", "Boss, too much load, it all stopped: %s.", "Patron, trop de charge, tout s'est arrêté : %s.", "Warning. Overstressed: %s.", "Alerte. Surcharge mécanique : %s.", "Oh no, too much stress, it all stopped: %s!", "Oh non, trop de charge, tout s'est arrêté : %s !");
		line(Line.ALERT_SUIT, "%s has come home rather battered, sir: %s%%.", "%s est rentrée bien abîmée, monsieur : %s %%.", "%s is back, boss, and it took a beating: %s%%.", "%s est de retour, patron, et elle a pris cher : %s %%.", "%s: returned damaged, %s%%.", "%s : rentrée endommagée, %s %%.", "%s is home, but badly hurt: %s%%!", "%s est rentrée, mais bien mal en point : %s %% !");
		line(Line.ALERT_RESERVE, "The current has gone, sir. I can last %s seconds on my own.", "Le courant est coupé, monsieur. Je tiens encore %s secondes.", "We lost power, boss. I've got %s seconds.", "Plus de courant, patron. Il me reste %s secondes.", "Power lost. Shutdown in %s s.", "Courant perdu. Arrêt dans %s s.", "The power is out! I will go to sleep in %s seconds.", "Le courant est coupé ! Je m'endors dans %s secondes.");

		McuTranslations.add("assistant.mcu.base.several", "%s and %s more", "%s et %s de plus");
		McuTranslations.add("assistant.mcu.base.relay.on", "on", "actif");
		McuTranslations.add("assistant.mcu.base.relay.off", "off", "inactif");
		McuTranslations.add("assistant.mcu.base.relay.level", "level %s out of 15", "niveau %s sur 15");
		McuTranslations.add("assistant.mcu.base.unseen", "out of my sight", "hors de ma vue");
		McuTranslations.add("assistant.mcu.base.nothing", "nothing there to read", "rien à lire");
		McuTranslations.add("assistant.mcu.base.off", "off", "éteint");
		McuTranslations.add("assistant.mcu.base.worn", "on you", "sur vous");
		McuTranslations.add("assistant.mcu.base.trouble.palladium_low", "palladium running low", "bientôt à court de palladium");
		McuTranslations.add("assistant.mcu.base.trouble.storage_empty", "empty", "vide");
		McuTranslations.add("assistant.mcu.base.trouble.suit_damaged", "damaged", "endommagée");
		McuTranslations.add("assistant.mcu.base.trouble.line_lacks", "ingredients missing", "il manque des ingrédients");
		McuTranslations.add("assistant.mcu.base.trouble.overstressed", "overstressed", "en surcharge");
		McuTranslations.add("assistant.mcu.base.machine.generator", "Arc Generator", "générateur Arc");
		McuTranslations.add("assistant.mcu.base.machine.motor", "Arc Motor", "moteur Arc");
		McuTranslations.add("assistant.mcu.base.machine.container", "container", "coffre");
		McuTranslations.add("assistant.mcu.base.machine.energy_storage", "energy storage", "réserve de courant");

		McuTranslations.add("assistant.mcu.the_suit", "Your suit", "Votre armure");
		McuTranslations.add("assistant.mcu.piece.helmet", "helmet", "casque");
		McuTranslations.add("assistant.mcu.piece.chest", "chestplate", "plastron");
		McuTranslations.add("assistant.mcu.piece.legs", "leggings", "jambières");
		McuTranslations.add("assistant.mcu.piece.boots", "boots", "bottes");
		McuTranslations.add("dimension.mcu.mcu.space", "Space", "Espace");
		McuTranslations.add("dimension.mcu.mcu.mirror_world", "Mirror Dimension", "Dimension Miroir");

		McuTranslations.add("message.mcu.assistant_away", "Nobody hears you: it takes a closed suit helmet (not that of the Mark I), smart glasses, or a JARVIS speaker", "Personne ne vous entend : il faut un casque fermé (pas celui de la Mark I), des lunettes ou une enceinte JARVIS");
		McuTranslations.add("message.mcu.assistant_no_answer", "This server has no assistant", "Ce serveur n'a pas d'assistant");

		McuTranslations.add("screen.mcu.settings", "Settings", "Réglages");
		McuTranslations.add("screen.mcu.settings_button", "Assistant and settings", "Assistant et réglages");
		McuTranslations.add("settings.mcu.assistant", "Assistant", "Assistant");
		McuTranslations.add("settings.mcu.name", "Name", "Nom");
		McuTranslations.add("settings.mcu.name_try", "Test", "Tester");
		McuTranslations.add("settings.mcu.name_use", "Use “%s”", "Prendre « %s »");
		McuTranslations.add("settings.mcu.name_known", "“%s” can be recognised", "« %s » peut être reconnu");
		McuTranslations.add("settings.mcu.name_unknown", "“%s” is not in the dictionary. Close to it: %s", "« %s » n'est pas dans le dictionnaire. Le plus proche : %s");
		McuTranslations.add("settings.mcu.name_hopeless", "“%s” is not in the dictionary, nor anything close", "« %s » n'est pas dans le dictionnaire, ni rien de proche");
		McuTranslations.add("settings.mcu.name_no_model", "Get the listening model first to test a name", "Pour tester un nom, téléchargez d'abord le modèle d'écoute");
		McuTranslations.add("settings.mcu.name_heard_as", "Answers to “%s”, listened for as “%s”", "Répond à « %s », écouté comme « %s »");
		McuTranslations.add("settings.mcu.voice", "Voice", "Voix");
		McuTranslations.add("settings.mcu.voice_auto", "Automatic", "Automatique");
		McuTranslations.add("settings.mcu.voice_off", "None, written only", "Aucune, à l'écrit");
		McuTranslations.add("settings.mcu.voice_none", "None installed", "Aucune installée");
		McuTranslations.add("settings.mcu.voice_try", "Try", "Essayer");
		McuTranslations.add("settings.mcu.volume", "Volume", "Volume");
		McuTranslations.add("settings.mcu.suit_voices", "Voices in suits", "Voix en armure");
		McuTranslations.add("settings.mcu.suit_voices_off", "Off", "Sans");
		McuTranslations.add("settings.mcu.suit_voices_hint", "How much a closed helmet changes the voice of its wearer, for you alone", "À quel point un casque fermé change la voix de qui le porte, pour vous seul");
		McuTranslations.add("settings.mcu.language", "Mod language", "Langue du mod");
		McuTranslations.add("settings.mcu.language_game", "Same as the game", "Celle du jeu");
		McuTranslations.add("settings.mcu.listening", "Listening", "Écoute");
		McuTranslations.add("settings.mcu.listening_on", "On", "Activée");
		McuTranslations.add("settings.mcu.listening_off", "Off", "Coupée");
		McuTranslations.add("settings.mcu.listening_get", "Get the model (%s MB)", "Télécharger (%s Mo)");
		McuTranslations.add("settings.mcu.listening_getting", "Downloading: %s%%", "Téléchargement : %s %%");
		McuTranslations.add("settings.mcu.listening_loading", "Loading the model...", "Chargement du modèle...");
		McuTranslations.add("settings.mcu.listening_failed", "Failed. Try again", "Échec. Réessayer");
		McuTranslations.add("settings.mcu.listening_impossible", "Not available here", "Indisponible ici");
		McuTranslations.add("settings.mcu.microphone", "Microphone", "Micro");
		McuTranslations.add("settings.mcu.microphone_default", "System default", "Celui du système");
		McuTranslations.add("settings.mcu.microphone_none", "No microphone", "Aucun micro");
		McuTranslations.add("settings.mcu.microphone_try", "Test", "Tester");
		McuTranslations.add("settings.mcu.microphone_stop", "Stop", "Arrêter");
		McuTranslations.add("settings.mcu.microphone_error", "This microphone does not open", "Ce micro ne s'ouvre pas");
		McuTranslations.add("settings.mcu.heard", "Heard: %s", "Entendu : %s");
		McuTranslations.add("settings.mcu.privacy", "The microphone opens only with a helmet or glasses, near a base that hears you, or for this test. What you say stays on this computer.",
				"Le micro n'est ouvert qu'avec casque ou lunettes, près d'une base qui vous entend, ou pour ce test. Ce que vous dites reste sur cet ordinateur.");
		McuTranslations.add("settings.mcu.players", "Players…", "Joueurs…");

		McuTranslations.add("screen.mcu.player_names", "Names of the players", "Noms des joueurs");
		McuTranslations.add("screen.mcu.player_names_say", "Say this name to %s to talk about somebody.", "Dites ce nom à %s pour parler de quelqu'un.");
		McuTranslations.add("screen.mcu.player_names_known", "recognised", "reconnu");
		McuTranslations.add("screen.mcu.player_names_unknown", "needs a nickname", "à surnommer");
		McuTranslations.add("screen.mcu.player_names_away", "away", "absent");
		McuTranslations.add("screen.mcu.player_names_nickname", "Nickname", "Surnom");
		McuTranslations.add("screen.mcu.player_names_clear", "Clear", "Effacer");
		McuTranslations.add("screen.mcu.player_names_used", "“%s” already means %s", "« %s » désigne déjà %s");
		McuTranslations.add("screen.mcu.player_names_alone", "You are alone here.", "Vous êtes seul ici.");
	}
}
