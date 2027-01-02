package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the Stark machines and the current they run on. */
final class StarkTexts {

	private StarkTexts() {
	}

	static void write() {
		McuTranslations.block("arc_generator", "Arc Generator", "Générateur Arc");
		McuTranslations.block("stark_cable", "Power Cable", "Câble électrique");
		add("message.mcu.arc_generator.output", "%s FE/t taken out of %s", "%s FE/tic utilisés sur %s");

		// What runs on it, and the new element.
		McuTranslations.block("particle_accelerator", "Particle Accelerator", "Accélérateur de particules");
		McuTranslations.item("new_element", "New Element", "Nouvel élément");
		McuTranslations.item("circuit", "Electronic Circuit", "Circuit électronique");
		McuTranslations.item("advanced_circuit", "Advanced Circuit", "Circuit avancé");
		McuTranslations.item("stark_circuit", "Stark Circuit", "Circuit Stark");
		McuTranslations.advancement("new_element", "Howard's Legacy", "L'héritage de Howard", "Make a new element in a particle accelerator", "Créez un nouvel élément dans un accélérateur de particules");
		add("tooltip.mcu.arc_reactor_mark2", "Next: the new element, made in a particle accelerator", "La suite : le nouvel élément, créé dans un accélérateur de particules");
		add("tooltip.mcu.particle_accelerator", "A vibranium ingot, four diamonds and current: the new element", "Un lingot de vibranium, quatre diamants et du courant : le nouvel élément");
		add("tooltip.mcu.new_element", "The heart of the New Element Arc Reactor", "Le cœur du réacteur Arc au nouvel élément");
		add("tooltip.mcu.armor_gantry", "Replaced by the suit-up platform: it only gives back the armour left in it", "Remplacée par la plateforme d'enfilage : elle ne fait plus que rendre l'armure laissée dedans");
		add("tooltip.mcu.oxygen_compressor", "Needs current to fill bottles", "Demande du courant pour remplir les bouteilles");
		add("message.mcu.no_current", "No current: plug in an Arc Generator", "Pas de courant : branchez un générateur Arc");
		add("message.mcu.gantry_replaced", "The suit-up platform has replaced it", "La plateforme d'enfilage l'a remplacée");
		platform("lacks", "Not enough current: %s FE missing, plug in an Arc Generator", "Courant insuffisant : il manque %s FE, branchez un générateur Arc");
		platform("undresses", "%s FE missing: the suit comes off", "Il manque %s FE : l'armure se retire");
		add("screen.mcu.crucible.missing", "Metal is missing", "Il manque du métal");
		add("screen.mcu.crucible.ready", "Ready: hold the handle of the iris", "Prêt : maintenez la commande de l'iris");
		add("screen.mcu.crucible.melts", "It melts: %s %%", "Le métal fond : %s %%");
		add("screen.mcu.bench.none", "A piece of the Black Panther suit, to weave vibranium into it, or an arc reactor, for a dome generator", "Une pièce de la Panthère noire, pour y tisser du vibranium, ou un réacteur arc, pour un générateur de dôme");
		add("screen.mcu.bench.weave", "Weave %s of %s: the suit keeps %s%% more of each blow", "Tissage %s sur %s : la combinaison garde %s %% de plus de chaque coup");
		add("screen.mcu.bench.dome", "The reactor stays in the generator: it takes another one to feed it", "Le réacteur reste dans le générateur : il en faut un autre pour l'alimenter");
		add("screen.mcu.reactor.empty", "Put an arc reactor in", "Placez-y un réacteur arc");
		add("screen.mcu.reactor.current", "%s / %s FE/t", "%s / %s FE/tic");
		add("screen.mcu.reactor.turns", "%s / %s RPM", "%s / %s tr/min");
		add("screen.mcu.reactor.hungry", "This reactor burns palladium: none left", "Ce réacteur brûle du palladium : il n'y en a plus");
		add("screen.mcu.reactor.minutes", "Palladium for %s min of work", "Du palladium pour %s min de travail");
		add("screen.mcu.reactor.clean", "This reactor burns nothing", "Ce réacteur ne brûle rien");
		add("screen.mcu.compressor.full", "Full", "C'est plein");
		add("screen.mcu.compressor.air", "It draws from the air", "Il prend l'air autour de lui");
		add("screen.mcu.compressor.ice", "No air here: it draws from the ice", "Pas d'air ici : il tire l'oxygène de la glace");
		add("screen.mcu.rate", "%s FE/t", "%s FE/tic");
		add("screen.mcu.accelerator.empty", "Needs what the shades show", "Il manque ce que montrent les ombres");
		add("screen.mcu.accelerator.no_current", "No current", "Pas de courant");
		add("screen.mcu.accelerator.held", "Held by a redstone signal", "Arrêté par un signal de redstone");
		add("screen.mcu.accelerator.works", "The beam is turning", "Le faisceau tourne");
		add("screen.mcu.accelerator.done", "The element is ready", "L'élément est prêt");
		add("message.mcu.accelerator.needs", "Vibranium: %s/1 · Diamonds: %s/4", "Vibranium : %s/1 · Diamants : %s/4");
		add("message.mcu.accelerator.progress", "New element: %s%%", "Nouvel élément : %s %%");
		add("message.mcu.accelerator.rate", "%s FE/t", "%s FE/tic");
		add("message.mcu.accelerator.held", "Held by a redstone signal", "Arrêté par un signal de redstone");
		add("message.mcu.accelerator.ready", "The new element is ready: take it with an empty hand", "Le nouvel élément est prêt : prenez-le à main vide");
		McuTranslations.block("suit_platform", "Suit-up Platform", "Plateforme d'enfilage");
		add("tooltip.mcu.suit_platform", "Set into a floor by its middle block: it takes the place of 5 by 5 of them and gives them back. Puts on the suits Mark I to VI, with current; takes them off without any",
				"Se pose sur le bloc du milieu d'un sol : elle prend la place de 5 blocs sur 5 et les rend. Enfile les armures Mark I à VI avec du courant, et les retire sans");
		McuTranslations.block("suit_ring", "Suit-up Ring", "Anneau d'enfilage");
		add("tooltip.mcu.suit_ring", "Set into a floor by its middle block: it takes the place of 3 by 9 of them and gives them back. Walk through: it takes your suit off, Mark I to VI, or puts on the one that waits there, with current. Crouch to pass",
				"Se pose sur le bloc du milieu d'un sol : il prend la place de 3 blocs sur 9 et les rend. Traversez-le : il retire votre armure, Mark I à VI, ou enfile celle qui y attend, avec du courant. Accroupi, on passe sans rien déclencher");
		platform("ring_missing", "It takes a flat floor of 3 by 9 blocks, along the way you look: there is a block missing at %s", "Il faut un sol plat de 3 blocs sur 9, dans le sens de votre regard : il manque un bloc en %s");
		platform("far", "The floor is not loaded that far", "Le sol n'est pas chargé jusque-là");
		platform("guarded", "You may not build here", "Vous ne pouvez pas construire ici");
		platform("taken", "Another platform or ring is in the way", "Une autre plateforme ou un autre anneau est déjà là");
		platform("missing", "It takes a flat floor of 5 by 5 blocks: there is a block missing at %s", "Il faut un sol plat de 5 blocs sur 5 : il manque un bloc en %s");
		platform("holds", "%s at %s cannot make room: it holds something", "%s en %s ne peut pas laisser sa place : ce bloc contient quelque chose");
		platform("unbreakable", "%s at %s cannot make room: nothing breaks it", "%s en %s ne peut pas laisser sa place : rien ne casse ce bloc");
		platform("away", "Stand in the middle, on the two soles", "Placez-vous au centre, sur les deux semelles");
		platform("empty", "There is no suit under the glass", "Il n'y a pas d'armure sous la vitre");
		platform("worn", "Take off the armour you are wearing first", "Retirez d'abord ce que vous portez");
		platform("reactor", "Neither you nor this suit has an arc reactor", "Il faut un réacteur Arc : ni vous ni cette armure n'en avez");
		platform("busy", "It is already at work", "Elle est déjà au travail");
		McuTranslations.block("pod_station", "Pod Station", "Station de pod");
		add("tooltip.mcu.pod_station", "2 by 2 blocks, 3 high. Holds the pod of the Mark VII with its suit, charges and repairs it: called, the pod flies to you, then comes back for the suit and sets down here",
				"2 blocs sur 2, 3 de haut. Porte le pod de la Mark VII et son armure, les charge et les répare : appelé, le pod vole jusqu'à vous, puis revient chercher l'armure et se repose ici");
		pod("high", "It is too high for it here", "C'est trop haut pour elle ici");
		pod("guarded", "You may not build here", "Vous ne pouvez pas construire ici");
		pod("room", "It takes 2 by 2 blocks, 3 high: %s is in the way at %s", "Il faut 2 blocs sur 2 et 3 de haut : %s gêne en %s");
		pod("somebody", "Somebody is standing there", "Quelqu'un se tient là");
		pod("only", "Only the Mark VII goes in this pod", "Seule la Mark VII entre dans ce pod");
		pod("reserved", "This place is kept for its own suit, which is out: break the station to free it", "Cette place est gardée pour son armure, qui est sortie : cassez la station pour la libérer");
		pod("out", "The pod is in the air", "Le pod est en vol");
		pod("waits", "The pod is empty: its suit is out", "Le pod est vide : son armure est sortie");
		pod("empty", "Put the pieces of a Mark VII in it. %s/%s FE", "Placez-y les pièces d'une Mark VII. %s/%s FE");
		pod("lacks", "The Mark VII is not whole: %s missing", "La Mark VII est incomplète : il manque %s");
		pod("ready", "Pod ready, suit charged to %s%%", "Pod prêt, armure chargée à %s %%");
		pod("fetches", "The pod is coming to take the suit back", "Le pod vient reprendre l'armure");
		pod("on_its_way", "The pod is already on its way", "Le pod est déjà en route");
		add("suit_missing.mcu.helmet", "the helmet", "le casque");
		add("suit_missing.mcu.chest", "the chestplate", "le plastron");
		add("suit_missing.mcu.legs", "the leggings", "les jambières");
		add("suit_missing.mcu.boots", "the boots", "les bottes");
		McuTranslations.block("production_line", "Suit Production Line", "Chaîne de production");
		add("tooltip.mcu.production_line", "5 blocks long, 2 deep, 3 high. Makes the suits Mark II to 47 whole, out of the chests that touch it, with current",
				"5 blocs de long, 2 de profondeur, 3 de haut. Fabrique les armures Mark II à 47 entières, avec ce que contiennent les coffres qui la touchent et du courant");
		line("height", "It would go out of the world", "Elle sortirait du monde");
		line("far", "The ground is not loaded that far", "Le terrain n'est pas chargé jusque-là");
		line("guarded", "You may not build here", "Vous ne pouvez pas construire ici");
		line("room", "It takes 5 blocks by 2, and 3 high: %s is in the way at %s", "Il faut 5 blocs sur 2, et 3 de haut : %s gêne en %s");
		line("somebody", "%s is in the way", "%s gêne");
		line("theirs", "This production line belongs to %s", "Cette chaîne de production est à %s");
		line("full", "Your inventory has no room: it takes %s free slots", "Votre inventaire est plein : il faut %s emplacements libres");
		line("full_one", "Your inventory is full", "Votre inventaire est plein");
		line("busy", "It is already making a suit", "Elle fabrique déjà une armure");
		line("taken", "Take what is on the stand first", "Prenez d'abord ce qui est sur le support");
		line("other", "It cannot make this one", "Elle ne sait pas fabriquer celle-là");
		line("unknown", "You do not know its recipes yet", "Vous ne connaissez pas encore ses recettes");
		line("idle", "It is not making anything", "Elle ne fabrique rien");
		line("lacks", "Missing: %s", "Il manque : %s");
		onLine("title", "PRODUCTION", "PRODUCTION");
		onLine("ready", "Ready", "Prête");
		onLine("running", "Running", "En marche");
		onLine("no_current", "No current", "Sans courant");
		onLine("stopped", "Stopped", "Arrêtée");
		onLine("needs", "It takes", "Il faut");
		onLine("left", "Still to take", "Reste à prendre");
		onLine("nothing_left", "Everything is taken", "Tout est pris");
		onLine("boots", "Boots", "Bottes");
		onLine("legs", "Legs", "Jambes");
		onLine("chest", "Torso", "Torse");
		onLine("helmet", "Helmet", "Casque");
		onLine("make", "Make", "Fabriquer");
		onLine("stop", "Stop", "Arrêter");
		onLine("time", "4 pieces, 1 min 20 s", "4 pièces, 1 min 20 s");
		onLine("seconds", "%s s to go", "Encore %s s");
		onLine("waits", "Ingredients are missing for the next piece", "Il manque des ingrédients pour la suite");
		onLine("take", "Take the suit from its stand", "Prenez l'armure sur son support");
		onLine("closed", "You do not know its recipes yet", "Vous ne connaissez pas encore ses recettes");
		onLine("no_chest", "Put a chest against the machine", "Posez un coffre contre la machine");
		onLine("lack", "%s ingredients missing", "Il manque %s ingrédients");
		onLine("lack_one", "1 ingredient missing", "Il manque 1 ingrédient");
		McuTranslations.block("suit_station", "Suit Charging Station", "Station de charge");
		add("tooltip.mcu.suit_station", "Holds a suit and charges it. One that goes on its own comes when called; a Mark I to VI waits there for JARVIS to prepare it. Hang the pieces, or step onto it wearing the suit. With a chest of ingots against it, it repairs the suit too",
				"Garde une armure et la recharge. Une armure autonome vient quand on l'appelle ; une Mark I à VI y attend que JARVIS la prépare. Accrochez-y les pièces, ou montez dessus avec l'armure. Avec un coffre de lingots contre elle, elle la répare aussi");
		add("tooltip.mcu.suit_charge", "Charge: %s %%", "Charge : %s %%");
		add("tooltip.mcu.suit_reactor", "Reactor: %s", "Réacteur : %s");
		add("tooltip.mcu.suit_reactor_regain", "Reactor: %s, +%s FE/t for its battery", "Réacteur : %s, +%s FE/tic pour sa batterie");
		reactor("lent", "This suit is only lent to you: its reactor stays in it", "Cette armure vous est seulement prêtée : son réacteur y reste");
		reactor("not_yours", "This suit is not yours: its reactor is its owner's business", "Cette armure n'est pas à vous : seul son propriétaire peut toucher à son réacteur");
		reactor("no_room", "This suit has no room for a reactor: it runs on the one in your chest", "Cette armure n'a pas de place pour un réacteur : elle fonctionne avec celui de votre poitrine");
		reactor("no_torso", "The reactor goes in the breastplate, and it is not here", "Le réacteur va dans le plastron, et il n'est pas là");
		reactor("remote", "Without a reactor in your chest, you could not steer it from outside", "Sans réacteur dans votre poitrine, vous ne pourriez pas la piloter de l'extérieur");
		station("theirs", "This station belongs to %s", "Cette station est à %s");
		station("not_that_one", "This suit has no place here", "Cette armure n'a pas sa place ici");
		station("by_machine", "Ask JARVIS to prepare this suit on a platform or in a ring, or crouch to take its pieces", "Demandez à JARVIS de préparer cette armure sur une plateforme ou dans un anneau, ou accroupissez-vous pour reprendre ses pièces");
		station("taken", "Another suit is already here", "Une autre armure est déjà ici");
		station("has_it", "This piece is already here", "Cette pièce y est déjà");
		station("incomplete", "A piece of the suit is missing", "Il manque une pièce de l'armure");
		station("no_room", "There is no room to stand there", "Il n'y a pas la place de s'y tenir debout");
		station("empty", "No suit here · %s of %s FE stored", "Aucune armure ici · %s FE sur %s en réserve");
		station("closer", "Come closer to leave the suit here", "Approchez-vous pour laisser l'armure ici");
		station("coming", "%s leaves its station", "%s quitte sa station");
		station("on_its_way", "%s is already on its way", "%s est déjà en route");
		station("no_charge", "%s has only %s %% of its charge left: coming from there takes %s %%", "%s n'a plus que %s %% de sa charge : venir de là en demande %s %%");
		station("not_whole", "%s cannot come: a piece of it is missing in its station", "%s ne peut pas venir : il lui manque une pièce dans sa station");
		station("partly", "Some parts of the %s stay behind: its torso has %s %% left and they would take %s %%", "Des morceaux de l'armure %s restent là-bas : son torse n'a plus que %s %% et il en faudrait %s %%");
		station("no_torso", "The parts of the %s do not answer: they need the charge of its torso, and it cannot be found", "Les morceaux de l'armure %s ne répondent pas : il leur faut la charge de son torse, qui est introuvable");
		station("goes_back", "%s found no room to land and goes back to its station", "%s n'a pas trouvé où se poser et rentre à sa station");
		station("waits", "%s has no free station to go to: it waits for one, or for your call", "%s n'a aucune station libre où aller : elle en attend une, ou votre appel");
		station("repair_metal", "%s waits to be repaired: its station needs this in a chest next to it, %s", "%s attend d'être réparée : il faut ceci dans un coffre contre sa station, %s");
		station("repair_current", "%s waits to be repaired: its station has no current", "%s attend d'être réparée : sa station n'a pas de courant");
		alone("low", "%s has only %s %% of its charge left", "%s n'a plus que %s %% de sa charge");
		alone("empty", "%s is out of power and waits for you at %s %s %s", "%s n'a plus de courant et vous attend en %s %s %s");
		alone("dark", "%s is out of power: step into it, or crouch with an empty hand to take it along", "%s n'a plus de courant : entrez dedans, ou accroupissez-vous main vide pour la ramasser");
		alone("no_way", "%s cannot get there: it stands guard as near as it could", "%s ne peut pas aller jusque-là : elle monte la garde au plus près");
		alone("no_station", "%s has no free station to go to: it stands guard where it is", "%s n'a aucune station libre où aller : elle monte la garde sur place");
		alone("as_drone", "%s cannot close on %s: it protects them from outside", "%s ne peut pas se refermer sur %s : elle le protège de l'extérieur");
		ward("closes", "%s protects you: %s to leave it", "%s vous protège : %s pour en sortir");
		ward("low", "%s has only %s %% of its charge left", "%s n'a plus que %s %% de sa charge");
		ward("empty", "%s is out of power and lets you down", "%s n'a plus de courant et vous dépose");
		ward("leaves", "%s leaves you", "%s vous quitte");
		ward("lent", "Not while you are in somebody else's suit", "Pas tant que vous êtes dans l'armure de quelqu'un d'autre");
		ward("comes_back", "%s has left %s and goes back to its station", "%s a quitté %s et rentre à sa station");
		ward("stays", "%s has left %s and has no free station: it stands guard at %s %s %s", "%s a quitté %s et n'a pas de station libre : elle monte la garde en %s %s %s");
		legion("none", "None of your suits is in a station in this world", "Aucune de vos armures n'est dans une station de ce monde");
		legion("incomplete", "The suits in your stations are not complete", "Les armures de vos stations ne sont pas complètes");
		legion("no_charge", "None of the suits in your stations has enough charge to come", "Aucune armure de vos stations n'a assez de charge pour venir");
		legion("all_out", "As many suits as you can call are with you already", "Vous avez déjà autant d'armures que vous pouvez en appeler");
		legion("coming", "Suits on their way: %s", "Armures en route : %s");
		doing("guard", "on guard", "en garde");
		doing("follow", "escorting", "escorte");
		doing("move", "on its way", "en route");
		doing("fight", "fights", "au combat");
		doing("empty", "no power", "à plat");
		station("on_stand", "An armour stand does not send the Mark 42: put it in a charging station", "Un porte-armure n'envoie pas la Mark 42 : mettez-la dans une station de charge");

		// JARVIS in the base.
		McuTranslations.block("jarvis_server", "JARVIS Server", "Serveur JARVIS");
		McuTranslations.block("jarvis_speaker", "Wall Speaker", "Enceinte murale");
		McuTranslations.block("jarvis_relay", "Relay", "Relais");
		McuTranslations.block("jarvis_sensor", "Sensor", "Capteur");
		McuTranslations.block("jarvis_workshop", "JARVIS Workshop", "Atelier JARVIS");
		add("tooltip.mcu.jarvis_workshop", "On the cables of a base, against chests or a storage network: ask its assistant to craft, or what is left. Furnaces that touch it cook for it", "Sur les câbles d'une base, contre des coffres ou un réseau de stockage : demandez à son assistant de fabriquer, ou ce qu'il reste. Les fours qui le touchent cuisent pour lui");
		add("message.mcu.workshop.making", "%s: %s of %s", "%s : %s sur %s");
		add("message.mcu.workshop.held_current", "It waits for current", "Il attend du courant");
		add("message.mcu.workshop.held_full", "No room left in the chests", "Plus de place dans les coffres");
		add("message.mcu.workshop.held_fuel", "A furnace has nothing to burn", "Un four n'a plus rien à brûler");
		add("message.mcu.workshop.no_chest", "Put it against a chest or a storage network", "Collez-le contre un coffre ou un réseau de stockage");
		add("message.mcu.workshop.busy", "It is still making something else", "Il fabrique encore autre chose");
		add("message.mcu.workshop.theirs", "This workshop obeys somebody else's base", "Cet atelier obéit à la base de quelqu'un d'autre");
		add("screen.mcu.workshop.seek", "Search...", "Chercher...");
		add("screen.mcu.workshop.nothing", "Nothing of that name can be made", "Rien de ce nom ne se fabrique");
		add("screen.mcu.workshop.choose", "Choose what to make. It takes what is needed out of the chests around it, and makes what goes into it too", "Choisissez quoi fabriquer. L'atelier prend ce qu'il faut dans les coffres autour, et fabrique aussi les pièces intermédiaires");
		add("screen.mcu.workshop.takes", "About %s s", "Environ %s s");
		add("screen.mcu.workshop.missing", "Something is missing", "Il manque quelque chose");
		add("screen.mcu.workshop.most", "%s at most", "%s au plus");
		add("tooltip.mcu.jarvis_server", "The assistant of a base: it knows whatever is on its Power Cables, and needs current itself", "L'assistant d'une base : il connaît tout ce qui est sur ses câbles électriques, et il lui faut du courant");
		add("tooltip.mcu.jarvis_speaker", "Hears and speaks for a JARVIS server, 12 blocks around. Joined by the block it is fixed to", "Écoute et parle pour un serveur JARVIS, 12 blocs autour. Branchée par le bloc sur lequel elle est fixée");
		add("tooltip.mcu.jarvis_relay", "Gives a redstone signal when a JARVIS server is told to. Joined by the block it is fixed to", "Émet un signal de redstone à la demande d'un serveur JARVIS. Branché par le bloc sur lequel il est fixé");
		add("tooltip.mcu.jarvis_sensor", "Tells a JARVIS server what the block it is fixed to is doing", "Dit à un serveur JARVIS ce que fait le bloc sur lequel il est fixé");
		add("jarvis.mcu.unnamed.server", "Server at %s %s %s", "Serveur en %s %s %s");
		add("jarvis.mcu.unnamed.speaker", "Speaker at %s %s %s", "Enceinte en %s %s %s");
		add("jarvis.mcu.unnamed.relay", "Relay at %s %s %s", "Relais en %s %s %s");
		add("jarvis.mcu.unnamed.sensor", "Sensor at %s %s %s", "Capteur en %s %s %s");
		add("jarvis.mcu.unnamed.workshop", "Workshop at %s %s %s", "Atelier en %s %s %s");
		add("jarvis.mcu.unnamed.station", "Suit station at %s %s %s", "Station de charge en %s %s %s");
		add("jarvis.mcu.unnamed.pod_station", "Pod station at %s %s %s", "Station de pod en %s %s %s");
		add("jarvis.mcu.unnamed.line", "Production line at %s %s %s", "Chaîne de production en %s %s %s");
		add("jarvis.mcu.unnamed.ring", "Suit-up ring at %s %s %s", "Anneau d'enfilage en %s %s %s");
		add("jarvis.mcu.unnamed.platform", "Suit-up platform at %s %s %s", "Plateforme d'enfilage en %s %s %s");
		server("theirs", "This server belongs to %s", "Ce serveur est à %s");
		server("second", "The server at %s %s %s has this network already", "Le serveur en %s %s %s a déjà ce réseau");
		server("left", "%s s left", "encore %s s");
		server("devices", "%s devices", "%s appareils");
		server("state.on", "Working", "En marche");
		server("state.reserve", "No current: on its reserve", "Pas de courant : sur sa réserve");
		server("state.off", "Off: plug in an Arc Generator", "Éteint : branchez un générateur Arc");
		server("state.second", "Another server has this network", "Un autre serveur a ce réseau");
		server("answer.done", "Done", "C'est fait");
		server("answer.already", "It is so already", "C'est déjà le cas");
		server("answer.not_allowed", "You may not do that here", "Vous n'avez pas le droit de faire cela ici");
		server("answer.too_far", "You are too far away", "Vous êtes trop loin");
		server("answer.no_current", "The server has no current", "Le serveur n'a pas de courant");
		server("answer.second", "Another server has this network", "Un autre serveur a ce réseau");
		server("answer.not_loaded", "It is too far away to answer", "Il est trop loin pour répondre");
		server("answer.gone", "It is not on the network any more", "Il n'est plus sur le réseau");
		server("answer.name_taken", "Another one has this name", "Un autre porte déjà ce nom");
		server("answer.name_bad", "This name cannot be said", "Ce nom ne peut pas se dire");
		server("answer.nobody", "There is no such player here", "Ce joueur n'est pas là");
		server("answer.known", "They are on the list already", "Ce joueur est déjà sur la liste");
		server("answer.full", "The list is full", "La liste est pleine");
		measure("reactor.on", "Arc reactor in place", "Réacteur Arc en place");
		measure("reactor.off", "No arc reactor", "Aucun réacteur Arc");
		measure("running.on", "Running", "En marche");
		measure("running.off", "Stopped", "À l'arrêt");
		measure("output", "%1$s FE/t taken out of %2$s", "%1$s FE/tic utilisés sur %2$s");
		measure("palladium", "Palladium for %1$s min", "Palladium pour %1$s min");
		measure("speed", "%1$s RPM out of %2$s", "%1$s tr/min sur %2$s");
		measure("suit", "%4$s", "%4$s");
		measure("suit.none", "No suit", "Aucune armure");
		measure("pod", "%4$s", "%4$s");
		measure("pod.ready", "Pod on its ramp", "Pod sur sa rampe");
		measure("pod.out", "Pod in the air", "Pod en vol");
		measure("pod.waits", "The ramp waits for its suit", "La rampe attend son armure");
		measure("pod.lacks", "Missing: %s", "Il manque %s");
		measure("work", "%4$s", "%4$s");
		measure("work.none", "Idle", "Au repos");
		measure("work.making", "%s: %s of %s", "%s : %s sur %s");
		measure("making", "Made: %3$s %%", "Fabriquée à %3$s %%");
		measure("charge", "Charge: %3$s %%", "Charge : %3$s %%");
		measure("condition", "State: %3$s %%", "État : %3$s %%");
		measure("energy", "%1$s FE out of %2$s (%3$s %%)", "%1$s FE sur %2$s (%3$s %%)");
		measure("items", "%1$s items, %3$s %% full", "%1$s objets, plein à %3$s %%");
		measure("signal", "Comparator: %1$s out of %2$s", "Comparateur : %1$s sur %2$s");
	}

	private static void server(String key, String en, String fr) {
		add("message.mcu.jarvis_server." + key, en, fr);
	}

	/** In order: the value, the most it can be, how much that is out of a hundred, the text. */
	private static void measure(String key, String en, String fr) {
		add("measure.mcu." + key, en, fr);
	}

	private static void alone(String key, String en, String fr) {
		add("message.mcu.suit_alone." + key, en, fr);
	}

	private static void ward(String key, String en, String fr) {
		add("message.mcu.suit_ward." + key, en, fr);
	}

	private static void legion(String key, String en, String fr) {
		add("message.mcu.legion." + key, en, fr);
	}

	private static void doing(String key, String en, String fr) {
		add("hud.mcu.suit_doing." + key, en, fr);
	}

	private static void reactor(String key, String en, String fr) {
		add("message.mcu.suit_reactor." + key, en, fr);
	}

	private static void pod(String key, String en, String fr) {
		add("message.mcu.pod_station." + key, en, fr);
	}

	private static void platform(String key, String en, String fr) {
		add("message.mcu.platform." + key, en, fr);
	}

	private static void line(String key, String en, String fr) {
		add("message.mcu.line." + key, en, fr);
	}

	/** On its screen. */
	private static void onLine(String key, String en, String fr) {
		add("screen.mcu.line." + key, en, fr);
	}

	private static void station(String key, String en, String fr) {
		add("message.mcu.suit_station." + key, en, fr);
	}
}
