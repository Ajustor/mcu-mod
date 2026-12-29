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
		line(Line.SUIT_STATION, "%s needs the armour gantry, sir.", "%s : il faut la station d'enfilage, monsieur.", "%s only goes through the gantry, boss.", "%s : à la station d'enfilage, patron.", "%s: armour gantry required.", "%s : station d'enfilage requise.", "%s has to go through the gantry.", "%s : il faut passer par la station d'enfilage.");
		line(Line.SUIT_UNKNOWN, "%s does not exist, sir. Yet.", "%s n'existe pas, monsieur. Pas encore.", "Never heard of %s, boss.", "%s ? Inconnue au bataillon, patron.", "%s: no such suit.", "%s : armure inconnue.", "I do not know %s. A new project?", "Je ne connais pas : %s. Un nouveau projet ?");
		line(Line.SUIT_FIRST, "You would have to leave %s first, sir.", "Il faudrait d'abord quitter ceci, monsieur : %s.", "Get out of %s first, boss.", "Quittez d'abord ceci, patron : %s.", "Remove %s first.", "À retirer d'abord : %s.", "You are still wearing %s!", "Vous portez encore ceci : %s !");
		line(Line.SUIT_CHARGE, "%s has only %s of its charge left, sir. It would not make it this far.", "%s n'a plus que %s de sa charge, monsieur. Elle n'arriverait pas jusqu'ici.", "%s won't make it, boss: %s of charge left.", "%s n'y arrivera pas, patron : %s de charge.", "%s: charge too low, %s.", "%s : charge insuffisante, %s.", "%s is too tired to come: only %s of charge!", "%s est trop faible pour venir : %s de charge seulement !");
		line(Line.SUIT_PARTIAL, "%s is missing a piece in its station, sir.", "Il manque une pièce à ceci dans sa station, monsieur : %s.", "%s isn't whole, boss. Check its station.", "%s n'est pas entière, patron. Regardez sa station.", "%s: incomplete in its station.", "%s : incomplète dans sa station.", "%s cannot come, a piece of it is missing in its station!", "%s ne peut pas venir, il lui manque une pièce dans sa station !");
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

		McuTranslations.add("assistant.mcu.the_suit", "Your suit", "Votre armure");
		McuTranslations.add("assistant.mcu.piece.helmet", "helmet", "casque");
		McuTranslations.add("assistant.mcu.piece.chest", "chestplate", "plastron");
		McuTranslations.add("assistant.mcu.piece.legs", "leggings", "jambières");
		McuTranslations.add("assistant.mcu.piece.boots", "boots", "bottes");
		McuTranslations.add("dimension.mcu.mcu.space", "Space", "Espace");
		McuTranslations.add("dimension.mcu.mcu.mirror_world", "Mirror Dimension", "Dimension Miroir");

		McuTranslations.add("message.mcu.assistant_away", "Nobody to talk to: wear a closed suit helmet, or smart glasses", "Personne à qui parler : il faut un casque d'armure fermé, ou des lunettes connectées");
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
		McuTranslations.add("settings.mcu.listening_get", "Get the model (%s MB)", "Télécharger le modèle (%s Mo)");
		McuTranslations.add("settings.mcu.listening_getting", "Downloading: %s%%", "Téléchargement : %s %%");
		McuTranslations.add("settings.mcu.listening_loading", "Loading the model...", "Chargement du modèle...");
		McuTranslations.add("settings.mcu.listening_failed", "Download failed. Try again", "Échec. Réessayer");
		McuTranslations.add("settings.mcu.listening_impossible", "Not available on this computer", "Indisponible sur cet ordinateur");
		McuTranslations.add("settings.mcu.microphone", "Microphone", "Micro");
		McuTranslations.add("settings.mcu.microphone_default", "System default", "Celui du système");
		McuTranslations.add("settings.mcu.microphone_none", "No microphone", "Aucun micro");
		McuTranslations.add("settings.mcu.microphone_try", "Test", "Tester");
		McuTranslations.add("settings.mcu.microphone_stop", "Stop", "Arrêter");
		McuTranslations.add("settings.mcu.microphone_error", "This microphone does not open", "Ce micro ne s'ouvre pas");
		McuTranslations.add("settings.mcu.heard", "Heard: %s", "Entendu : %s");
		McuTranslations.add("settings.mcu.privacy", "The microphone is only open with a closed suit helmet or smart glasses on, or during the test here. What you say stays on this computer.",
				"Le micro n'est ouvert que casque d'armure fermé ou lunettes connectées sur le nez, ou pendant le test ici. Ce que vous dites reste sur cet ordinateur.");
	}
}
