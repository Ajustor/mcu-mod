package com.mcumod.client.datagen;

import java.util.LinkedHashMap;
import java.util.Map;

/** Every translation of the mod, English and French side by side so that neither can be forgotten. */
final class McuTranslations {

	record Text(String en, String fr) {
	}

	static final Map<String, Text> ALL = new LinkedHashMap<>();

	private McuTranslations() {
	}

	static void add(String key, String en, String fr) {
		if (ALL.put(key, new Text(en, fr)) != null) throw new IllegalStateException("Duplicate translation " + key);
	}

	static void item(String id, String en, String fr) {
		add("item.mcu." + id, en, fr);
	}

	static void block(String id, String en, String fr) {
		add("block.mcu." + id, en, fr);
	}

	private static void suit(String id, String en, String fr) {
		item(id + "_helmet", en + " Helmet", "Casque " + fr);
		item(id + "_chestplate", en + " Chestplate", "Plastron " + fr);
		item(id + "_leggings", en + " Leggings", "Jambières " + fr);
		item(id + "_boots", en + " Boots", "Bottes " + fr);
	}

	static void skill(String id, String en, String fr, String enDescription, String frDescription) {
		add("skill.mcu." + id, en, fr);
		add("skill.mcu." + id + ".desc", enDescription, frDescription);
	}

	private static void path(String id, String en, String fr) {
		add("hero_path.mcu." + id, en, fr);
	}

	static void advancement(String id, String en, String fr, String enDescription, String frDescription) {
		add("advancements.mcu." + id + ".title", en, fr);
		add("advancements.mcu." + id + ".description", enDescription, frDescription);
	}

	static {
		interfaceTexts();
		phase1Content();
		phase1Skills();
		phase1Advancements();
		phase2Content();
		phase2Skills();
		phase2Advancements();
		panther();
		spider();
		ant();
		closerToTheFilms();
		villagers();
		AssistantTexts.add();
		StoryTexts.write();
		InvasionTexts.write();
		LokiTexts.write();
		UltronTexts.write();
		WakandaTexts.write();
		DormammuTexts.write();
		HelaTexts.write();
		OutriderTexts.write();
		ThanosTexts.write();
	}

	/** The Mark 45, the gadgets of Spider-Man, the Iron Spider and the Wasp. */
	private static void closerToTheFilms() {
		suit("mark45", "Mark XLV", "Mark XLV");
		add("suit.mcu.mark45", "Mark 45", "Mark 45");
		skill("swarm_darts", "Homing Darts", "Fléchettes guidées", "Eight darts at once, shared between the enemies all around, even behind you. Three at most for each", "Huit fléchettes d'un coup, partagées entre les ennemis tout autour, même dans votre dos. Trois au plus pour chacun");
		skill("converging_beam", "Converging Beam", "Rayon convergent", "Hold: both palms on the same enemy. The longer it stays on them, the deeper it burns", "Maintenir : les deux paumes sur le même ennemi. Plus le rayon reste sur lui, plus il brûle");
		advancement("mark45", "Not a Straight Line on It", "Tout en rondeurs", "Build the Mark XLV chestplate", "Fabriquez le plastron de la Mark XLV");
		add("entity.mcu.swarm_dart", "Homing Dart", "Fléchette guidée");

		suit("mark85", "Mark LXXXV", "Mark LXXXV");
		item("mark85_torso", "Mark LXXXV Torso", "Torse Mark LXXXV");
		item("mark85_right_arm", "Mark LXXXV Right arm", "Bras droit Mark LXXXV");
		item("mark85_left_arm", "Mark LXXXV Left arm", "Bras gauche Mark LXXXV");
		item("mark85_right_glove", "Mark LXXXV Right gauntlet", "Gant droit Mark LXXXV");
		item("mark85_left_glove", "Mark LXXXV Left gauntlet", "Gant gauche Mark LXXXV");
		item("mark85_shares", "Mark LXXXV Chestplate Parts", "Parties du plastron Mark LXXXV");
		add("suit.mcu.mark85", "Mark 85", "Mark 85");
		add("screen.mcu.nano_parts.mark85", "Mark LXXXV", "Mark LXXXV");
		item("mark85_housing", "Mark LXXXV Housing", "Boîtier de la Mark LXXXV");
		item("energy_condenser", "Energy Condenser", "Condensateur d'énergie");
		add("tooltip.mcu.energy_condenser", "On a smithing table, with vibranium: turns a piece of the Mark L into one of the Mark LXXXV", "Sur une table de forgeron, avec du vibranium : change une pièce de la Mark L en pièce de la Mark LXXXV");
		skill("energy_bolts", "Energy Bolts", "Tirs d'énergie", "A bolt from each gauntlet. Hold, then release: a far stronger one that bursts", "Un tir de chaque gant. Maintenez, puis relâchez : un seul, bien plus puissant, qui éclate");
		skill("energy_blade", "Energy Blade", "Lame d'énergie", "A blade of light on the right forearm. It cuts everything in front of you, and armour stops half as much of it", "Une lame de lumière sur l'avant-bras droit. Elle tranche tout devant vous, et les armures l'arrêtent deux fois moins");
		skill("forearm_shield", "Energy Shield", "Bouclier d'énergie", "Hold: a wide pane of light in front of your left forearm stops shots and blows. Lowered, it recharges by itself", "Maintenir : un large pan de lumière devant votre avant-bras gauche arrête les tirs et les coups. Baissé, il se recharge seul");
		skill("lightning_collector", "Lightning Collector", "Collecteur de foudre", "Hold: four segments open on your back, gather energy, then one broad beam leaves your palms and chest. Struck by lightning first, that of Thor included, it is far stronger", "Maintenir : quatre segments s'ouvrent dans votre dos, captent l'énergie, puis un large rayon part de vos paumes et de votre torse. Si la foudre vous a frappé avant, celle de Thor comprise, il est bien plus puissant");
		add("message.mcu.overcharged", "The suit is full of lightning: the next collector beam will use it", "L'armure est chargée de foudre : le prochain rayon du collecteur s'en servira");
		advancement("mark85", "Maximum Power", "Puissance maximale", "Turn the chestplate of the Mark L into that of the Mark LXXXV", "Changez le plastron de la Mark L en celui de la Mark LXXXV");

		skill("gadget_switch", "Change Gadget", "Changer de gadget", "Electric web, web grenade, scout drone. Crouch for the one before", "Toile électrique, grenade à toile, drone éclaireur. S'accroupir pour revenir au précédent");
		skill("electric_web", "Electric Web", "Toile électrique", "A web with a current in it: hurts, holds, and jumps to three more enemies close by", "Une toile parcourue de courant : elle blesse, immobilise, et saute sur trois autres ennemis proches");
		skill("web_grenade", "Web Grenade", "Grenade à toile", "Opens where it lands and wraps everyone around", "S'ouvre là où elle tombe et emballe tout le monde autour");
		skill("scout_drone", "Scout Drone", "Drone éclaireur", "Hovers where you look for thirty-five seconds: you see whoever is around it through walls. The same key calls it back", "Se poste là où vous regardez pendant trente-cinq secondes : vous voyez à travers les murs qui se trouve autour. La même touche le rappelle");
		add("entity.mcu.web_grenade", "Web Grenade", "Grenade à toile");
		add("entity.mcu.scout_drone", "Scout Drone", "Drone éclaireur");

		item("iron_spider_helmet", "Iron Spider Mask", "Masque d'Iron Spider");
		item("iron_spider_chestplate", "Iron Spider Suit", "Armure d'Iron Spider");
		item("iron_spider_leggings", "Iron Spider Leggings", "Jambières d'Iron Spider");
		item("iron_spider_boots", "Iron Spider Boots", "Bottes d'Iron Spider");
		skill("spider_legs", "Mechanical Legs", "Pattes mécaniques", "Four legs strike what is in front of you. Hold: they cross and stop blows from the front, for stamina. On a wall, nothing shakes you off", "Quatre pattes frappent devant vous. Maintenir : elles se croisent et arrêtent les coups de face, au prix d'endurance. Sur un mur, rien ne vous fait lâcher");
		advancement("iron_spider", "Eight Limbs, Counting Yours", "Huit membres, les vôtres compris", "Build the Iron Spider suit", "Fabriquez l'armure d'Iron Spider");

		item("wasp_helmet", "Wasp Helmet", "Casque de la Guêpe");
		item("wasp_chestplate", "Wasp Suit", "Combinaison de la Guêpe");
		item("wasp_leggings", "Wasp Leggings", "Jambières de la Guêpe");
		item("wasp_boots", "Wasp Boots", "Bottes de la Guêpe");
		skill("wasp_sting", "Stingers", "Dards", "Two bolts from the wrists, as strong when small", "Deux décharges tirées des poignets, aussi fortes une fois petite taille prise");
		skill("wasp_dive", "Diving Charge", "Piqué", "Shrinks and darts straight ahead, through every enemy on the way", "Rétrécit et fonce droit devant, à travers tous les ennemis sur le passage");
		advancement("wasp", "About Time", "Il était temps", "Make the suit of the Wasp", "Fabriquez la combinaison de la Guêpe");
	}

	private static void villagers() {
		item("mystic_tome", "Book of the Mystic Arts", "Livre des arts mystiques");
		block("mystic_lectern", "Lectern of Kamar-Taj", "Pupitre de Kamar-Taj");
		block("stark_workbench", "Stark Workbench", "Établi Stark");
		block("wakandan_stall", "Wakandan Stall", "Étal wakandais");
		add("entity.mcu.villager.mystic_master", "Master of the Mystic Arts", "Maître des arts mystiques");
		add("entity.mcu.villager.stark_engineer", "Stark Engineer", "Ingénieur Stark");
		add("entity.mcu.villager.wakandan_trader", "Wakandan Trader", "Marchand du Wakanda");
	}

	private static void ant() {
		path("ant_man", "Ant-Man & the Wasp", "Ant-Man et la Guêpe");
		item("pym_particles", "Pym Particles", "Particules Pym");
		item("pym_disc_blue", "Shrinking Disc", "Disque réducteur");
		item("pym_disc_red", "Growing Disc", "Disque agrandisseur");
		item("ant_man_helmet", "Ant-Man Helmet", "Casque d'Ant-Man");
		item("ant_man_chestplate", "Ant-Man Suit", "Combinaison d'Ant-Man");
		item("ant_man_leggings", "Ant-Man Leggings", "Jambières d'Ant-Man");
		item("ant_man_boots", "Ant-Man Boots", "Bottes d'Ant-Man");
		add("entity.mcu.pym_ant", "Ant", "Fourmi");
		add("entity.mcu.pym_disc", "Pym Disc", "Disque Pym");
		add("message.mcu.no_room", "Not enough room to grow here", "Pas assez de place pour grandir ici");
		skill("shrink", "Shrink", "Rétrécir", "The size of an ant: goes anywhere, falls without harm, unseen from afar, and still hits like a man. Again to grow back", "La taille d'une fourmi : passe partout, tombe sans mal, invisible de loin, et frappe toujours comme un homme. Réappuyez pour regrandir");
		skill("pym_disc", "Pym Disc", "Disque Pym", "Blue: shrinks and weakens an enemy for ten seconds. Crouching, red: makes an ally, a beast or an ant grow, and bursts on anything else", "Bleu : rétrécit et affaiblit un ennemi dix secondes. Accroupi, rouge : agrandit un allié, une bête ou une fourmi, et éclate sur tout le reste");
		skill("giant", "Giant-Man", "Giant-Man", "Nine blocks tall for twenty-five seconds: sweeping blows, long strides, and the ground shakes where you land. Staying too long wears you out", "Neuf blocs de haut pendant vingt-cinq secondes : coups larges, grandes enjambées, et le sol tremble où vous retombez. Rester trop longtemps épuise");
		skill("ant_swarm", "Ant Swarm", "Colonie", "Calls ants that fight with you for forty-five seconds. Crouching, sends them home", "Appelle des fourmis qui se battent avec vous quarante-cinq secondes. Accroupi, les renvoie");
		skill("giant_endurance", "Giant Endurance", "Endurance de géant", "Five more seconds as a giant per rank", "Cinq secondes de plus en géant par rang");
		skill("ant_colony", "Larger Colony", "Colonie nombreuse", "Two more ants per rank", "Deux fourmis de plus par rang");
		skill("ant_strength", "Focused Strength", "Force concentrée", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("pym_regulator", "Tuned Regulator", "Régulateur affiné", "-12% stamina cost per rank", "-12 % de coût en endurance par rang");
		advancement("pym_particles", "Hank's Secret", "Le secret de Hank", "Make Pym particles", "Fabriquez des particules Pym");
		advancement("ant_man", "Tic Tac", "Tic Tac", "Mend the suit of Ant-Man", "Remettez en état la combinaison d'Ant-Man");
	}

	private static void spider() {
		path("spider", "Spider-Man", "Spider-Man");
		item("spider_jar", "Genetically Altered Spider", "Araignée génétiquement modifiée");
		item("web_shooters", "Web-Shooters", "Lance-toiles");
		item("spider_man_helmet", "Spider-Man Mask", "Masque de Spider-Man");
		item("spider_man_chestplate", "Spider-Man Suit", "Combinaison de Spider-Man");
		item("spider_man_leggings", "Spider-Man Leggings", "Jambières de Spider-Man");
		item("spider_man_boots", "Spider-Man Boots", "Bottes de Spider-Man");
		add("message.mcu.no_anchor", "Nothing up there to hold on to", "Rien là-haut où accrocher la toile");
		skill("web_shot", "Web Shot", "Tir de toile", "Wraps an enemy in webs: they can neither move nor strike. Needs the web-shooters or the suit", "Emballe un ennemi : il ne peut ni bouger ni frapper. Demande les lance-toiles ou la combinaison");
		skill("web_swing", "Web Swing", "Balancement", "Hold to swing from a web, let go to be thrown ahead. Jump climbs the line, sneak goes down it head first. From a ceiling, lets you down on a line", "Maintenez pour vous balancer, relâchez pour être projeté. Saut pour monter le long du fil, accroupi pour descendre la tête en bas. Depuis un plafond, vous descend au bout d'un fil");
		skill("web_pull", "Web Pull", "Traction", "Yanks an enemy towards you, or you towards a wall", "Tire un ennemi vers vous, ou vous vers un mur");
		skill("spider_sense", "Spider Sense", "Sens d'araignée", "For eight seconds blows miss you, at the cost of stamina, and you see the living through walls", "Pendant huit secondes les coups vous manquent, au prix d'endurance, et vous voyez les êtres vivants à travers les murs");
		skill("web_fluid", "Web Fluid", "Fluide renforcé", "Webs hold one more second per rank", "Les toiles tiennent une seconde de plus par rang");
		skill("spider_strength", "Spider Strength", "Force d'araignée", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("spider_agility", "Spider Agility", "Agilité d'araignée", "-12% stamina cost per rank", "-12 % de coût en endurance par rang");
		advancement("spider_jar", "Does Whatever a Spider Can", "Tout ce que peut une araignée", "Get a genetically altered spider", "Procurez-vous une araignée génétiquement modifiée");
		advancement("web_shooters", "Homework Can Wait", "Les devoirs attendront", "Build the web-shooters", "Fabriquez les lance-toiles");
		advancement("spider_man", "Friendly Neighborhood", "L'araignée sympa du quartier", "Sew the suit of Spider-Man", "Cousez la combinaison de Spider-Man");
	}

	private static void panther() {
		path("panther", "Black Panther", "Black Panther");
		block("heart_shaped_herb", "Heart-Shaped Herb", "Herbe-cœur");
		item("heart_shaped_elixir", "Heart-Shaped Herb Elixir", "Élixir d'herbe-cœur");
		item("black_panther_helmet", "Black Panther Mask", "Masque de Black Panther");
		item("black_panther_chestplate", "Black Panther Vibranium Suit", "Combinaison en vibranium de Black Panther");
		item("black_panther_leggings", "Black Panther Leggings", "Jambières de Black Panther");
		item("black_panther_boots", "Black Panther Boots", "Bottes de Black Panther");
		add("message.mcu.kinetic_full", "The suit is fully charged", "La combinaison est chargée à bloc");
		skill("panther_claws", "Vibranium Claws", "Griffes en vibranium", "Slashes up to three enemies in front. Needs the suit", "Lacère jusqu'à trois ennemis devant vous. Demande la combinaison");
		skill("kinetic_burst", "Kinetic Burst", "Onde cinétique", "Lets out the energy of every blow and fall the suit took", "Libère l'énergie de tous les coups et des chutes encaissés par la combinaison");
		skill("panther_pounce", "Pounce", "Bond de panthère", "Leaps where you look, off the ground or a wall, and strikes on landing", "Bondit où vous regardez, depuis le sol ou un mur, et frappe à l'arrivée");
		skill("panther_sight", "Night Hunt", "Chasse nocturne", "See in the dark for thirty seconds, and prey through walls for ten", "Voir dans le noir trente secondes, et les proies à travers les murs dix secondes");
		skill("vibranium_weave", "Vibranium Weave", "Tissage de vibranium", "+20% energy kept per rank", "+20 % d'énergie retenue par rang");
		skill("panther_strength", "Strength of the Panther", "Force de la panthère", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("panther_grace", "Grace of the Panther", "Grâce de la panthère", "-12% stamina cost per rank", "-12 % de coût en endurance par rang");
		advancement("heart_shaped_herb", "Gift of Bast", "Le don de Bast", "Pick a heart-shaped herb beside a vibranium meteorite", "Cueillez une herbe-cœur près d'une météorite de vibranium");
		advancement("heart_shaped_elixir", "The Ancestral Plane", "Le plan ancestral", "Drink the elixir of the Black Panther", "Buvez l'élixir de la Panthère noire");
		advancement("black_panther", "Wakanda Forever", "Wakanda pour toujours", "Weave the vibranium suit", "Tissez la combinaison en vibranium");
	}

	private static void interfaceTexts() {
		add("key.category.mcu.abilities", "MCU Abilities", "Capacités MCU");
		add("key.mcu.primary", "Ability slot 1", "Emplacement de capacité 1");
		add("key.mcu.secondary", "Ability slot 2", "Emplacement de capacité 2");
		add("key.mcu.utility", "Ability slot 3", "Emplacement de capacité 3");
		add("key.mcu.ultimate", "Ability slot 4", "Emplacement de capacité 4");
		for (int i = 5; i <= 8; i++) add("key.mcu.slot_" + i, "Ability slot " + i, "Emplacement de capacité " + i);
		add("key.mcu.skills", "Skills screen", "Écran des compétences");

		add("key.mcu.helmet", "Open or close the helmet", "Ouvrir ou fermer le casque");
		add("message.mcu.no_helmet", "No helmet to open", "Aucun casque à ouvrir");
		add("key.mcu.gear", "Hero equipment", "Équipement de héros");
		add("screen.mcu.gear", "Equipment", "Équipement");
		add("screen.mcu.gear_button", "Hero equipment", "Équipement de héros");
		add("gear.mcu.neck", "Neck", "Cou");
		add("gear.mcu.reactor", "Chest", "Poitrine");
		add("gear.mcu.wrists", "Wrists", "Poignets");
		add("gear.mcu.finger", "Finger", "Doigt");
		add("gear.mcu.badge", "Badge", "Insigne");
		add("gear.mcu.hands", "Hands", "Mains");
		add("gear.mcu.belt_1", "Belt", "Ceinture");
		add("gear.mcu.back", "Back", "Dos");
		add("gear.mcu.face", "Face", "Visage");
		add("screen.mcu.skills", "Skills", "Compétences");
		add("screen.mcu.human", "You are an ordinary human", "Vous êtes un simple humain");
		add("screen.mcu.human_hint", "Find what will make you a hero", "Trouvez ce qui fera de vous un héros");
		add("screen.mcu.level", "Level %s", "Niveau %s");
		add("screen.mcu.point", "%s point to spend", "%s point à dépenser");
		add("screen.mcu.points", "%s points to spend", "%s points à dépenser");
		add("screen.mcu.rank", "Rank %s of %s", "Rang %s sur %s");
		add("screen.mcu.learn", "Learn (%s pt)", "Apprendre (%s pt)");
		add("screen.mcu.improve", "Improve (%s pt)", "Améliorer (%s pt)");
		add("screen.mcu.respec", "Reset", "Réinitialiser");
		add("screen.mcu.respec_fight", "Not while fighting: wait ten seconds after the last blow", "Pas en plein combat : attendez dix secondes après le dernier coup");
		add("screen.mcu.respec_tip", "Gives every point back, for free", "Rend tous les points, gratuitement");
		add("screen.mcu.branch_closed", "You chose the other way: %s. Reset to change", "Vous avez choisi l'autre voie : %s. Réinitialisez pour changer");
		add("screen.mcu.branch_choice", "Only one of the two ways: learning this closes %s", "Une seule des deux voies : l'apprendre ferme %s");
		add("screen.mcu.cost", "Cost: %s point(s) — level %s", "Coût : %s point(s) — niveau %s");
		add("screen.mcu.comes_at", "Comes by itself at level %s", "Vient d'elle-même au niveau %s");
		add("screen.mcu.requires", "Requires: %s", "Nécessite : %s");
		add("screen.mcu.assign_tip", "Drag it onto a key, or press the key", "Glissez-la sur une touche, ou appuyez sur la touche");
		add("screen.mcu.no_key", "On no key: drag it onto one", "Sur aucune touche : glissez-la sur l'une d'elles");
		add("screen.mcu.slot_sleeps", "Needs other gear than what you have on", "Demande un autre équipement que le vôtre");
		add("screen.mcu.slot_meanwhile", "Meanwhile: %s", "En attendant : %s");
		add("screen.mcu.slot_auto", "Automatic: follows your equipment", "Automatique : suit votre équipement");

		add("message.mcu.path_unlocked", "New path: %s", "Nouvelle voie : %s");
		add("message.mcu.level_up", "%s — level %s! One skill point gained", "%s — niveau %s ! Un point de compétence gagné");
		add("message.mcu.unknown_path", "Unknown path: %s", "Voie inconnue : %s");
		add("message.mcu.worthy", "You are worthy.", "Vous en êtes digne.");
		add("message.mcu.unworthy", "You are no longer worthy.", "Vous n'êtes plus digne.");
		add("message.mcu.not_worthy", "It will not move. Prove your worth by fighting monsters", "Il ne bouge pas. Prouvez votre valeur en combattant des monstres");
		add("message.mcu.hammer_silent", "Your weapon does not answer", "Votre arme ne répond pas");
		add("message.mcu.not_thor", "Only the God of Thunder can lift it", "Seul le dieu du tonnerre peut la soulever");
		add("message.mcu.conflict", "%s and %s cannot share the same body", "%s et %s ne peuvent pas partager le même corps");
		add("message.mcu.path_lost", "Power left behind: %s", "Pouvoir abandonné : %s");
		add("message.mcu.hulk_armor", "No armour can hold this", "Aucune armure ne résisterait");
		add("message.mcu.hulk_calm", "Not angry enough", "Pas assez en colère");
		add("message.mcu.cast.no_gear", "%s: needs other gear", "%s : il faut un autre équipement");
		add("message.mcu.cast.locked", "Skill not learned yet", "Compétence pas encore apprise");
		add("message.mcu.cast.not_enough_resource", "Not enough energy", "Énergie insuffisante");
		add("message.mcu.cast.overheated", "Overheating!", "Surchauffe !");
		add("message.mcu.cast.resource_disabled", "No power source", "Aucune source d'énergie");
	}

	private static void phase1Content() {
		item("arc_reactor", "Palladium Arc Reactor", "Réacteur Arc au palladium");
		item("arc_reactor_mark2", "Refined Arc Reactor", "Réacteur Arc perfectionné");
		item("arc_reactor_new_element", "New Element Arc Reactor", "Réacteur Arc au nouvel élément");
		item("arc_reactor_nanotech", "Nanotech Arc Reactor", "Réacteur Arc nanotechnologique");
		add("tooltip.mcu.reactor_energy", "+%s%% energy", "+%s %% d'énergie");
		add("tooltip.mcu.reactor_power", "+%s%% suit damage", "+%s %% de dégâts des armures");
		add("tooltip.mcu.reactor_cooling", "-%s%% heat", "-%s %% de chaleur");
		item("vibranium_shield", "Vibranium Shield", "Bouclier en vibranium");
		item("prototype_rig_chestplate", "Prototype Repulsor Harness", "Harnais répulseur prototype");
		item("prototype_rig_boots", "Prototype Flight Boots", "Bottes de vol prototypes");
		suit("mark1", "Mark I", "Mark I");
		suit("mark2", "Mark II", "Mark II");
		suit("mark3", "Mark III", "Mark III");
		suit("mark4", "Mark IV", "Mark IV");
		suit("mark5", "Mark V", "Mark V");
		suit("mark6", "Mark VI", "Mark VI");
		suit("mark7", "Mark VII", "Mark VII");
		suit("mark8", "Mark VIII", "Mark VIII");
		suit("mark9", "Mark IX", "Mark IX");
		suit("mark10", "Mark X", "Mark X");
		item("mark5_case", "Mark V Suitcase", "Valise Mark V");
		item("mark7_bracelets", "Mark VII Bracelets", "Bracelets Mark VII");
		item("raw_palladium", "Raw Palladium", "Palladium brut");
		item("palladium_ingot", "Palladium Ingot", "Lingot de palladium");
		item("raw_titanium", "Raw Titanium", "Titane brut");
		item("titanium_ingot", "Titanium Ingot", "Lingot de titane");
		item("gold_titanium_ingot", "Gold-Titanium Alloy Ingot", "Lingot d'alliage or-titane");
		item("raw_vibranium", "Raw Vibranium", "Vibranium brut");
		item("vibranium_ingot", "Vibranium Ingot", "Lingot de vibranium");
		item("repulsor_emitter", "Repulsor Emitter", "Émetteur répulseur");
		item("super_soldier_serum", "Super Soldier Serum", "Sérum du super-soldat");
		item("gamma_serum", "Gamma Serum", "Sérum gamma");
		item("mjolnir", "Mjolnir", "Mjolnir");
		item("stormbreaker", "Stormbreaker", "Stormbreaker");
		item("raw_uru", "Raw Uru", "Uru brut");
		item("uru_ingot", "Uru Ingot", "Lingot d'Uru");
		item("groot_branch", "Groot's Branch", "Rameau de Groot");
		block("uru_ore", "Uru Ore", "Minerai d'Uru");

		block("armor_gantry", "Armor Gantry", "Station d'enfilage");
		block("palladium_ore", "Palladium Ore", "Minerai de palladium");
		block("deepslate_palladium_ore", "Deepslate Palladium Ore", "Minerai de palladium des abîmes");
		block("titanium_ore", "Titanium Ore", "Minerai de titane");
		block("deepslate_titanium_ore", "Deepslate Titanium Ore", "Minerai de titane des abîmes");
		block("vibranium_ore", "Vibranium Ore", "Minerai de vibranium");
		block("mjolnir_rock", "Mjolnir in the Rock", "Mjolnir dans la roche");
		block("tesseract", "Tesseract", "Tesseract");

		add("entity.mcu.thrown_vibranium_shield", "Vibranium Shield", "Bouclier en vibranium");
		add("entity.mcu.thrown_mjolnir", "Mjolnir", "Mjolnir");
		add("entity.mcu.resting_mjolnir", "Mjolnir", "Mjolnir");
		add("entity.mcu.micro_missile", "Micro-missile", "Micro-missile");
		add("entity.mcu.hulk_rock", "Rock", "Rocher");
		add("entity.mcu.heavy_missile", "Missile", "Missile");
		add("message.mcu.iced", "Ice! The thrusters cut out", "Du givre ! Les propulseurs lâchent");
		add("message.mcu.lasers_spent", "Cartridges spent: go back to the gantry", "Cartouches vides : repassez au portique");
		skill("scrap_rocket", "Rocket", "Roquette", "One rocket built from scrap: slow, but it hits hard", "Une roquette faite de ferraille : lente, mais elle frappe fort");
		skill("shoulder_guns", "Shoulder Guns", "Canons d'épaule", "Hold: fires on up to three targets at once", "Maintenir : tire sur trois cibles à la fois");
		skill("wrist_missile", "Wrist Missile", "Missile de poignet", "A single missile strong enough for a tank", "Un seul missile, assez puissant pour un char");
		skill("flares", "Flares", "Leurres", "Homing missiles and monsters lose you for a few seconds", "Les missiles et les monstres vous perdent quelques secondes");
		skill("open_helmet", "Helmet", "Casque", "Opens or closes the helmet. Less armour while open", "Ouvre ou ferme le casque. Moins d'armure quand il est ouvert");
		skill("wrist_lasers", "Wrist Lasers", "Lasers de poignet", "Cut everything in front, once: the gantry fits new cartridges", "Coupent tout devant vous, une fois : le portique remet des cartouches");
		skill("hand_lasers", "Hand Lasers", "Lasers de main", "Cut everything in front, then recharge", "Coupent tout devant vous, puis se rechargent");
		skill("grenades", "Grenades", "Grenades", "Lobs three grenades in a fan", "Lance trois grenades en éventail");
		skill("side_thrusters", "Side Thrusters", "Propulseurs latéraux", "A burst the way you are moving, or back", "Une poussée dans le sens de votre déplacement, ou en arrière");
		skill("flank_repulsors", "Flank Repulsors", "Répulseurs de flanc", "Pushes back everything around you", "Repousse tout ce qui vous entoure");
	}

	private static void phase1Skills() {
		path("iron_man", "Iron Man", "Iron Man");
		path("soldier", "Super Soldier", "Super-soldat");
		path("thor", "Thor", "Thor");
		path("hulk", "Hulk", "Hulk");

		skill("repulsor_shot", "Repulsor", "Répulseur", "Instant beam from the palm", "Rayon instantané tiré de la paume");
		skill("hover_assist", "Hover", "Vol stationnaire", "Boots hold you in the air", "Les bottes vous maintiennent en l'air");
		skill("flamethrower", "Flamethrower", "Lance-flammes", "Hold: burns everything in front of you", "Maintenir : brûle tout devant vous");
		skill("repulsor_power", "Repulsor Power", "Puissance des répulseurs", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("suit_cooling", "Suit Cooling", "Refroidissement", "-15% heat per rank", "-15 % de chaleur par rang");
		skill("rocket_jump", "Rocket Jump", "Saut-fusée", "Boot rockets throw you skywards", "Les fusées des bottes vous propulsent vers le ciel");
		skill("micro_missiles", "Micro-missiles", "Micro-missiles", "Homing salvo", "Salve à tête chercheuse");
		skill("arc_efficiency", "Arc Efficiency", "Rendement du réacteur", "-10% energy cost per rank", "-10 % de coût en énergie par rang");
		skill("unibeam", "Unibeam", "Unibeam", "Hold: charges, then fires the chest reactor", "Maintenir : charge puis tire avec le réacteur du torse");
		skill("combat_systems", "Combat Systems", "Systèmes de combat", "-10% cooldowns per rank", "-10 % de temps de recharge par rang");

		skill("shield_throw_basic", "Shield Throw", "Lancer de bouclier", "Throws the shield; it comes back", "Lance le bouclier, qui revient");
		skill("soldier_charge", "Charge", "Charge", "Hold: rush forward and knock enemies aside", "Maintenir : foncez et renversez les ennemis");
		skill("shield_ricochet", "Ricochet", "Ricochet", "+1 bounce per rank", "+1 rebond par rang");
		skill("soldier_endurance", "Endurance", "Endurance", "-10% stamina cost per rank", "-10 % de coût en endurance par rang");
		skill("shield_slam", "Shield Slam", "Frappe au sol", "Shockwave around you", "Onde de choc autour de vous");
		skill("soldier_strength", "Strength", "Force", "+15% damage per rank", "+15 % de dégâts par rang");

		skill("mjolnir_throw", "Hammer Throw", "Lancer du marteau", "Throws Mjolnir or Stormbreaker. With empty hands, calls it from wherever it is", "Lance Mjolnir ou Stormbreaker. Les mains vides, les appelle d'où qu'ils soient");
		skill("lightning_strike", "Lightning", "Foudre", "Calls lightning where you look", "Abat la foudre où vous regardez");
		skill("hammer_flight", "Hammer Flight", "Vol au marteau", "The weapon pulls you along. With Stormbreaker, look down from the sky: it strikes the ground, harder from higher", "L'arme vous entraîne. Avec Stormbreaker, regardez le sol depuis le ciel : elle le frappe, plus fort de plus haut");
		skill("chain_lightning", "Chain Lightning", "Éclair en chaîne", "+1 extra target per rank", "+1 cible supplémentaire par rang");
		skill("asgardian_might", "Asgardian Might", "Puissance asgardienne", "More health and strength", "Plus de vie et de force");
		skill("thunderstorm", "Thunderstorm", "Orage", "Hold: lightning rains around you", "Maintenir : la foudre pleut autour de vous");
		skill("storm_lord", "Storm Lord", "Seigneur de l'orage", "+15% damage per rank", "+15 % de dégâts par rang");

		skill("hulk_transform", "Transform", "Transformation", "Needs rage: fight to build it", "Demande de la rage : battez-vous pour en gagner");
		skill("thunderclap", "Thunderclap", "Claquement de mains", "Blast that throws everything back", "Onde qui repousse tout devant vous");
		skill("hulk_leap", "Leap", "Bond", "Giant leap, crushing landing", "Bond géant, atterrissage dévastateur");
		skill("ground_smash", "Smash", "Écrasement", "Smashes the ground around you", "Fracasse le sol autour de vous");
		skill("rage_control", "Rage Control", "Maîtrise de la rage", "-12% rage cost per rank", "-12 % de coût en rage par rang");
		skill("hulk_might", "Hulk Might", "Puissance de Hulk", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("hulk_roar", "Roar", "Rugissement", "Throws enemies back; they strike less hard for five seconds", "Repousse les ennemis, qui frappent moins fort pendant cinq secondes");
		skill("rock_throw", "Rock", "Rocher", "Tears a rock out of the ground and throws it. The ground is left as it was", "Arrache un rocher et le lance. Le sol reste intact");
		skill("ravager", "Ravager", "Ravageur", "The higher the rage, the harder the blows: up to +30% damage. But away from a fight, rage falls twice as fast", "Plus la rage est haute, plus les coups portent : jusqu'à +30 % de dégâts. Mais hors combat, elle baisse deux fois plus vite");
		skill("rampage", "Rampage", "Déchaînement", "Hold: five blows in a row, walking forward", "Maintenir : cinq coups d'affilée en avançant");
		skill("endless_fury", "Endless Fury", "Fureur sans fin", "Each enemy beaten gives 5 rage per rank", "Chaque ennemi vaincu rend 5 de rage par rang");
		skill("aftershock", "Aftershock", "Réplique", "Smash is followed by a second, wider wave", "Écrasement est suivi d'une seconde onde, plus large");
		skill("professor", "Professor Hulk", "Professeur Hulk", "Rage no longer falls away from a fight: remain the Hulk as long as you like. But -20% damage", "La rage ne baisse plus hors combat : restez Hulk tant que vous voulez. Mais -20 % de dégâts");
		skill("gamma_wave", "Gamma Wave", "Onde gamma", "Heals you, other players and your pets nearby, and burns enemies", "Vous soigne, ainsi que les joueurs et vos animaux proches, et brûle les ennemis");
		skill("clear_mind", "Clear Mind", "Esprit clair", "Cooldowns 8% shorter per rank", "Recharges 8 % plus courtes par rang");
		skill("self_control", "Self-Control", "Sang-froid", "Transform from 20 rage instead of 50", "Transformez-vous dès 20 de rage, au lieu de 50");

		skill("tesseract_blink", "Tesseract Blink", "Saut du Tesseract", "Teleports you where you look", "Vous téléporte où vous regardez");
	}

	private static void phase1Advancements() {
		advancement("root", "MCU Chronicles", "Chroniques du MCU", "Dig up palladium or titanium", "Déterrez du palladium ou du titane");
		advancement("arc_reactor_mark2", "Not a Box of Scraps", "Plus de la ferraille", "Refine your arc reactor", "Perfectionnez votre réacteur Arc");
		advancement("arc_reactor_new_element", "A New Element", "Un nouvel élément", "Power your reactor with the element Howard Stark left behind", "Alimentez votre réacteur avec l'élément laissé par Howard Stark");
		advancement("arc_reactor_nanotech", "Fifty Suits Later", "Cinquante armures plus tard", "Build the nanotech arc reactor", "Fabriquez le réacteur Arc nanotechnologique");
		advancement("arc_reactor", "Proof of a Heart", "La preuve d'un cœur", "Build an arc reactor", "Fabriquez un réacteur Arc");
		advancement("prototype_rig", "Test Flight", "Vol d'essai", "Build the prototype repulsor harness", "Fabriquez le harnais répulseur prototype");
		advancement("mark1", "In a Cave, With Scraps", "Dans une grotte, avec des débris", "Build the Mark I chestplate", "Fabriquez le plastron Mark I");
		advancement("mark2", "Icing Problem", "Un problème de givre", "Build the Mark II chestplate", "Fabriquez le plastron Mark II");
		advancement("mark3", "I Am Iron Man", "Je suis Iron Man", "Build the Mark III chestplate", "Fabriquez le plastron Mark III");
		advancement("mark4", "Better Every Time", "Toujours mieux", "Build the Mark IV chestplate", "Fabriquez le plastron Mark IV");
		advancement("mark5", "Carry-On Luggage", "Bagage à main", "Build the Mark V suitcase", "Fabriquez la valise Mark V");
		advancement("mark6", "A New Element", "Un nouvel élément", "Build the Mark VI chestplate", "Fabriquez le plastron Mark VI");
		advancement("mark8", "Iron Legion", "Légion de fer", "Build the Mark VIII chestplate", "Fabriquez le plastron Mark VIII");
		advancement("mark9", "Can't Sleep", "Insomnie", "Build the Mark IX chestplate", "Fabriquez le plastron Mark IX");
		advancement("mark10", "Double Digits", "Deux chiffres", "Build the Mark X chestplate", "Fabriquez le plastron Mark X");
		advancement("hulkbuster", "Veronica", "Veronica", "Build the beacon that calls the Hulkbuster", "Fabriquez la balise qui appelle la Hulkbuster");
		advancement("mark7", "Special Delivery", "Livraison spéciale", "Build the Mark VII bracelets", "Fabriquez les bracelets Mark VII");
		advancement("vibranium", "Strongest Metal on Earth", "Le métal le plus solide sur Terre", "Find raw vibranium", "Trouvez du vibranium brut");
		advancement("shield", "The First Avenger", "Le premier Avenger", "Forge the vibranium shield", "Forgez le bouclier en vibranium");
		advancement("serum", "Project Rebirth", "Projet Renaissance", "Drink the Super Soldier Serum", "Buvez le sérum du super-soldat");
		advancement("gamma", "Always Angry", "Toujours en colère", "Drink the Gamma Serum", "Buvez le sérum gamma");
		advancement("uru", "Heart of a Star", "Le cœur d'une étoile", "Find raw Uru at the very bottom of the world", "Trouvez de l'Uru brut tout au fond du monde");
		advancement("stormbreaker", "Bring Me Thanos!", "Amenez-moi Thanos !", "Forge Stormbreaker in Nidavellir, in the light of the star", "Forgez Stormbreaker à Nidavellir, à la lumière de l'étoile");
		advancement("mjolnir", "Whosoever Holds This Hammer", "Quiconque tient ce marteau", "Lift Mjolnir", "Soulevez Mjolnir");
		advancement("tesseract", "A Door to the Other End of Space", "Une porte vers l'autre bout de l'espace", "Find the Tesseract", "Trouvez le Tesseract");
	}

	private static void phase2Content() {
		suit("mark42", "Mark XLII", "Mark XLII");
		add("suit_part.mcu.boots", "Boots", "Bottes");
		add("suit_part.mcu.legs", "Legs", "Jambes");
		add("suit_part.mcu.torso", "Torso", "Torse");
		add("suit_part.mcu.right_arm", "Right arm", "Bras droit");
		add("suit_part.mcu.left_arm", "Left arm", "Bras gauche");
		add("suit_part.mcu.right_glove", "Right gauntlet", "Gant droit");
		add("suit_part.mcu.left_glove", "Left gauntlet", "Gant gauche");
		add("suit_part.mcu.helmet", "Helmet", "Casque");
		item("mark42_torso", "Mark XLII Torso", "Torse Mark XLII");
		item("mark42_right_arm", "Mark XLII Right arm", "Bras droit Mark XLII");
		item("mark42_left_arm", "Mark XLII Left arm", "Bras gauche Mark XLII");
		item("mark42_right_glove", "Mark XLII Right gauntlet", "Gant droit Mark XLII");
		item("mark42_left_glove", "Mark XLII Left gauntlet", "Gant gauche Mark XLII");
		item("mark42_shares", "Mark XLII Chestplate Parts", "Parties du plastron Mark XLII");
		item("mark50_torso", "Mark L Torso", "Torse Mark L");
		item("mark50_right_arm", "Mark L Right arm", "Bras droit Mark L");
		item("mark50_left_arm", "Mark L Left arm", "Bras gauche Mark L");
		item("mark50_right_glove", "Mark L Right gauntlet", "Gant droit Mark L");
		item("mark50_left_glove", "Mark L Left gauntlet", "Gant gauche Mark L");
		item("mark50_shares", "Mark L Chestplate Parts", "Parties du plastron Mark L");
		add("screen.mcu.suit_parts", "Mark XLII", "Mark XLII");
		add("screen.mcu.nano_parts.mark50", "Mark L", "Mark L");
		add("screen.mcu.suit_parts_other", "Click or 1-8: a part. Tab: the other suit", "Clic ou 1 à 8 : une partie. Tab : l'autre armure");
		add("screen.mcu.part_leaving", "leaving", "se retire");
		add("screen.mcu.suit_parts_hint", "Click or 1-8: call a part, or send it off", "Clic ou 1 à 8 : appeler ou renvoyer une partie");
		add("screen.mcu.part_on", "worn", "portée");
		add("screen.mcu.part_coming", "coming", "en vol");
		add("screen.mcu.part_ready", "ready", "prête");
		add("screen.mcu.part_away", "absent", "absente");
		add("message.mcu.no_part", "%s: no answer", "%s : aucune réponse");
		suit("mark39", "Mark XXXIX", "Mark XXXIX");
		suit("mark43", "Mark XLIII", "Mark XLIII");
		suit("mark44", "Hulkbuster", "Hulkbuster");
		suit("mark46", "Mark XLVI", "Mark XLVI");
		suit("mark47", "Mark XLVII", "Mark XLVII");
		suit("mark50", "Mark L", "Mark L");
		item("nano_housing", "Nanite Housing", "Boîtier de nanites");
		skill("nano_blade", "Nanite Blade", "Lame de nanites", "The arm becomes a blade that cuts everything in front", "Le bras devient une lame qui tranche tout devant vous");
		skill("nano_shield", "Nanite Shield", "Bouclier de nanites", "Hold: stops every blow from the front, each costs nanites", "Maintenir : arrête tous les coups de face, chacun coûte des nanites");
		skill("nano_cannon", "Nanite Cannon", "Canon de nanites", "One heavy shot that goes through a whole line", "Un tir puissant qui traverse toute une ligne");
		skill("nano_hammer", "Nanite Hammer", "Marteau de nanites", "Hits the ground and sends everything around flying", "Frappe le sol et projette tout autour");
		skill("nano_switch", "Change Weapon", "Changer d'arme", "Blade, shield, cannon, hammer, clamps, sentries. Crouch for the one before", "Lame, bouclier, canon, marteau, pinces, canons flottants. S'accroupir pour revenir à la précédente");
		skill("nano_clamps", "Nanite Clamps", "Pinces de nanites", "Pin whoever is in front to the ground by the feet", "Clouent au sol, par les pieds, celui qui est devant vous");
		skill("nano_sentries", "Floating Cannons", "Canons flottants", "Four cannons leave the shoulders and fire on up to four enemies", "Quatre canons quittent les épaules et tirent sur quatre ennemis au plus");
		skill("nano_boost", "Back Thrusters", "Propulseurs dorsaux", "A burst straight ahead that throws aside whoever is in the way", "Une poussée droit devant qui renverse tout sur son passage");
		skill("nano_repair", "Nanite Repair", "Réparation", "Mends the whole suit and heals you", "Répare toute l'armure et vous soigne");
		add("message.mcu.nano_reactor", "This suit needs the nanotech arc reactor", "Cette armure a besoin du réacteur Arc nanotechnologique");
		add("message.mcu.nothing_to_repair", "Nothing to repair", "Rien à réparer");
		skill("combat_analysis", "Combat Analysis", "Analyse de combat", "For ten seconds you hit the one you look at harder, and they hurt you less", "Pendant dix secondes, vous frappez plus fort celui que vous regardez et il vous blesse moins");
		skill("rescue_thrusters", "Rescue Thrusters", "Propulseurs de sauvetage", "Hold: carry whoever you look at, release to throw them. A falling friend lands softly", "Maintenir : porte celui que vous regardez, relâcher pour le lancer. Un allié qui tombe atterrit en douceur");
		add("message.mcu.studied", "F.R.I.D.A.Y. is studying %s", "F.R.I.D.A.Y. étudie : %s");
		add("message.mcu.no_target", "Nobody in sight", "Personne en vue");
		item("veronica_beacon", "Veronica Beacon", "Balise Veronica");
		skill("jackhammer", "Jackhammer", "Marteau-piqueur", "Hold: the Hulkbuster pounds whatever is in front of it", "Maintenir : la Hulkbuster martèle tout ce qui est devant elle");
		skill("iron_grip", "Iron Grip", "Poigne de fer", "Hold: grabs an enemy and crushes them, release to throw them", "Maintenir : attrape un ennemi et le broie, relâcher pour le lancer");
		skill("veronica_cage", "Veronica's Cage", "Cage de Veronica", "Crouching: a cage falls from the sky around whoever you look at", "Accroupi : une cage tombe du ciel autour de celui que vous regardez");
		add("entity.mcu.restraint", "Cage", "Cage");
		skill("shoulder_munitions", "Shoulder Munitions", "Munitions d'épaule", "Hits up to twelve targets at once", "Touche jusqu'à douze cibles à la fois");
		skill("bunker_buster", "Bunker Buster", "Missile antibunker", "Goes through walls before it explodes", "Traverse les murs avant d'exploser");
		skill("infrared_scan", "Infrared Scanner", "Scanner infrarouge", "Shows living things through walls for ten seconds", "Montre les êtres vivants à travers les murs pendant dix secondes");
		skill("remote_suit", "Remote Control", "Pilotage à distance", "The suit walks off alone, then goes or shoots where you look. Call it to bring it back", "L'armure part seule, puis va ou tire là où vous regardez. Appelez-la pour la récupérer");
		skill("spare_module", "Spare Module", "Module de rechange", "Veronica replaces the most damaged part", "Veronica remplace la partie la plus abîmée");
		skill("sleeping_gas", "Sleeping Gas", "Gaz soporifique", "Monsters in front drop asleep; players are slowed", "Les monstres devant vous s'endorment, les joueurs sont ralentis");
		add("message.mcu.carrier_coming", "The suit is still on its way", "L'armure est encore en train d'arriver");
		add("message.mcu.land_first", "Land first: the suit opens on its feet", "Posez-vous d'abord : l'armure s'ouvre debout");
		add("message.mcu.hulkbuster_waits", "It waits for you: right-click to climb back in", "Elle vous attend : clic droit pour remonter");
		add("message.mcu.carrier_mark43", "The Hulkbuster goes over a complete Mark XLIII", "La Hulkbuster s'enfile par-dessus une Mark XLIII complète");
		item("captain_america_helmet", "Captain America's Cowl", "Casque de Captain America");
		item("captain_america_chestplate", "Captain America's Uniform", "Uniforme de Captain America");
		item("captain_america_leggings", "Captain America's Trousers", "Pantalon de Captain America");
		item("captain_america_boots", "Captain America's Boots", "Bottes de Captain America");
		item("asgardian_helmet", "Asgardian Winged Helmet", "Casque ailé asgardien");
		item("asgardian_chestplate", "Asgardian Armour and Cape", "Armure asgardienne et sa cape");
		item("asgardian_leggings", "Asgardian Leggings", "Jambières asgardiennes");
		item("asgardian_boots", "Asgardian Boots", "Bottes asgardiennes");
		item("mystic_robes_chestplate", "Master of the Mystic Arts' Tunic", "Tunique de maître des arts mystiques");
		item("mystic_robes_leggings", "Master of the Mystic Arts' Robes", "Robe de maître des arts mystiques");
		item("mystic_robes_boots", "Master of the Mystic Arts' Boots", "Bottes de maître des arts mystiques");
		item("shield_suit_chestplate", "S.H.I.E.L.D. Tactical Suit", "Combinaison tactique du S.H.I.E.L.D.");
		item("shield_suit_leggings", "S.H.I.E.L.D. Tactical Trousers", "Pantalon tactique du S.H.I.E.L.D.");
		item("shield_suit_boots", "S.H.I.E.L.D. Tactical Boots", "Bottes tactiques du S.H.I.E.L.D.");
		advancement("captain_america", "Star-Spangled Man", "L'homme à la bannière étoilée", "Make Captain America's uniform", "Fabriquez l'uniforme de Captain America");
		advancement("asgardian", "Son of Odin", "Fils d'Odin", "Forge the armour of Asgard", "Forgez l'armure d'Asgard");
		advancement("mystic_robes", "Kamar-Taj", "Kamar-Taj", "Make the tunic of a Master of the Mystic Arts", "Fabriquez la tunique d'un maître des arts mystiques");
		advancement("shield_suit", "Dressed for the Field", "En tenue de terrain", "Make a S.H.I.E.L.D. tactical suit", "Fabriquez une combinaison tactique du S.H.I.E.L.D.");
		item("cloak_of_levitation_chestplate", "Cloak of Levitation", "Cape de lévitation");
		item("sling_ring", "Sling Ring", "Anneau de lancement");
		item("eye_of_agamotto", "Eye of Agamotto", "Œil d'Agamotto");
		item("shield_badge", "S.H.I.E.L.D. Badge", "Insigne du S.H.I.E.L.D.");
		item("widow_bite", "Widow's Bite", "Morsure de la Veuve");
		item("grapple_gun", "Grapple Gun", "Pistolet-grappin");
		item("containment_orb", "Containment Orb", "Orbe de confinement");
		item("power_stone", "Power Stone", "Pierre du Pouvoir");
		item("power_orb", "The Orb", "L'Orbe");
		item("space_stone", "Space Stone", "Pierre de l'Espace");
		item("infinity_gauntlet", "Infinity Gauntlet", "Gant de l'Infini");
		add("tooltip.mcu.gauntlet", "Crouch and use: set a stone you carry. In the inventory, right click: take out the one in use", "Accroupi, clic droit : y sertir une pierre portée. Dans l'inventaire, clic droit : retirer celle en service");
		add("message.mcu.gauntlet_set", "%s set (%s/6)", "%s sertie (%s/6)");
		add("message.mcu.gauntlet_none", "You carry no stone it lacks", "Vous ne portez aucune pierre qui lui manque");
		add("message.mcu.mind_storm", "%s monsters obey you", "%s monstres vous obéissent");
		add("message.mcu.no_past", "Too early: no past to go back to yet", "Trop tôt : pas encore de passé où revenir");
		add("message.mcu.snapped", "%s snapped their fingers. %s living beings turn to dust", "%s a claqué des doigts. %s êtres vivants tombent en poussière");
		add("death.attack.mcu.vacuum", "%s ran out of air in space", "%s a manqué d'air dans l'espace");
		add("death.attack.mcu.vacuum.player", "%s ran out of air in space", "%s a manqué d'air dans l'espace");
		add("death.attack.mcu.snap", "%s turned to dust", "%s est tombé en poussière");
		add("death.attack.mcu.snap.player", "%s turned to dust", "%s est tombé en poussière");
		add("message.mcu.forge_done.infinity_gauntlet", "\"Six stones it can hold. May you never find them all.\"", "« Il peut porter six pierres. Puissiez-vous ne jamais toutes les trouver. »");
		item("soul_stone", "Soul Stone", "Pierre de l'Âme");
		item("soul_vessel", "Orb of the Soul", "Orbe de l'Âme");
		block("vormir_rock", "Vormir Rock", "Roche de Vormir");
		block("vormir_sand", "Vormir Sand", "Sable de Vormir");
		block("vormir_carved", "Carved Vormir Stone", "Pierre taillée de Vormir");
		block("soul_altar", "Altar of the Soul", "Autel de l'Âme");
		add("realm.mcu.vormir", "Vormir", "Vormir");
		add("biome.mcu.space", "Space", "Espace");
		add("biome.mcu.vormir", "Vormir", "Vormir");
		add("dimension.mcu.mcu.vormir", "Vormir", "Vormir");
		add("entity.mcu.asgardian.keeper", "Keeper of the Stone", "Gardien de la pierre");
		add("message.mcu.keeper_where", "\"I guide others to what I cannot have. Or shall I send you away?\"", "« Je guide les autres vers ce que je ne peux avoir. Ou dois-je vous renvoyer ? »");
		add("message.mcu.keeper_price", "Keeper: \"The stone asks for a soul. Climb the path with an animal that trusts you, up to the altar... and bring an orb to hold what you will get.\"", "Le gardien : « La pierre exige une âme. Montez le sentier avec un animal qui vous fait confiance, jusqu'à l'autel... et prenez une orbe pour contenir ce que vous recevrez. »");
		add("message.mcu.vormir_caught", "You wake up in the shallow water of Vormir", "Vous vous réveillez dans l'eau peu profonde de Vormir");
		add("message.mcu.altar_nobody", "A soul for a soul. No tamed animal of yours is near", "Une âme pour une âme. Aucun animal apprivoisé par vous n'est près d'ici");
		add("message.mcu.altar_price", "%s would die for good. Crouch and use the altar, empty-handed, to accept", "%s mourrait pour de bon. Accroupissez-vous et utilisez l'autel, mains vides, pour accepter");
		add("message.mcu.altar_taken", "A soul for a soul", "Une âme pour une âme");
		item("space_vessel", "Orb of Space", "Orbe de l'Espace");
		item("mind_stone", "Mind Stone", "Pierre de l'Esprit");
		item("time_stone", "Time Stone", "Pierre du Temps");
		item("eye_of_agamotto_empty", "Eye of Agamotto (empty)", "Œil d'Agamotto (vide)");
		item("loki_scepter", "Loki's Scepter", "Sceptre de Loki");
		item("loki_scepter_empty", "Loki's Scepter (empty)", "Sceptre de Loki (vide)");
		add("tooltip.mcu.vessel_full", "Crouch and use: take the stone out", "Accroupi, clic droit : en retirer la pierre");
		add("tooltip.mcu.vessel_empty", "Crouch and use: put the stone back", "Accroupi, clic droit : y remettre la pierre");
		add("tooltip.mcu.tesseract", "Once placed, break it crouching: it shatters for good and leaves its stone", "Posé, cassez-le accroupi : il se brise pour de bon et laisse sa pierre");
		add("message.mcu.stone_elsewhere", "%s was already found: only what held it was left here", "%s a déjà été trouvée : il ne restait ici que ce qui la contenait");
		add("message.mcu.altar_empty", "The altar is silent: the Soul Stone has already been given", "L'autel se tait : la Pierre de l'Âme a déjà été donnée");
		add("alert.mcu.stone_lost", "%s is lost", "%s est perdue");
		add("alert.mcu.stone_lost.text", "It waits somewhere in this world for whoever looks", "Elle attend quelque part dans ce monde qui la cherchera");
		add("message.mcu.stones_free", "%s: to be found", "%s : à trouver");
		add("message.mcu.stones_seen", "%s: last seen with %s at %s %s %s (%s)", "%s : vue pour la dernière fois avec %s en %s %s %s (%s)");
		add("message.mcu.stones_unknown", "Unknown stone: %s", "Pierre inconnue : %s");
		add("message.mcu.no_stone", "You need this: %s", "Il vous faut : %s");
		add("message.mcu.strong_mind", "%s cannot be controlled", "Impossible de contrôler : %s");
		add("message.mcu.swayed", "%s fights for you for a minute", "%s combat pour vous pendant une minute");
		add("entity.mcu.hydra_soldier", "HYDRA Soldier", "Soldat d'HYDRA"); // guards of bases from before the story
		item("vibranium_body", "Vibranium Body", "Corps de vibranium");
		item("ultron_body", "Ultron Body", "Corps d'Ultron");
		item("neural_link", "Neural Link", "Lien neuronal");
		block("regeneration_cradle", "Regeneration Cradle", "Berceau de régénération");
		add("tooltip.mcu.vibranium_body", "Lay it in a regeneration cradle, with the Mind Stone", "À coucher dans un berceau de régénération, avec la pierre de l'Esprit");
		add("tooltip.mcu.ultron_body", "Lay it in a regeneration cradle, with an arc reactor", "À coucher dans un berceau de régénération, avec un réacteur ARK");
		add("tooltip.mcu.neural_link", "Use on Vision or on Ultron's body: your mind goes into it", "Clic droit sur Vision ou sur le corps d'Ultron : votre esprit y entre");
		add("entity.mcu.synthezoid", "Synthezoid", "Synthézoïde");
		add("entity.mcu.synthezoid.1", "Vision", "Vision");
		add("entity.mcu.synthezoid.2", "Ultron Body", "Corps d'Ultron");
		add("entity.mcu.synthezoid.3", "Ultron Drone", "Drone d'Ultron");
		add("message.mcu.cradle_0", "Empty: lay a vibranium body or an Ultron body in it", "Vide : couchez-y un corps de vibranium ou un corps d'Ultron");
		add("message.mcu.cradle_1", "The body needs the Mind Stone", "Il manque à ce corps la pierre de l'Esprit");
		add("message.mcu.cradle_2", "Now lightning must strike nearby: Thor's, or a storm's", "Il faut maintenant la foudre, tout près : celle de Thor ou d'un orage");
		add("message.mcu.cradle_3", "This body needs an arc reactor", "Il manque à ce corps un réacteur ARK");
		add("message.mcu.vision_wakes", "Vision wakes up. Empty hand: follow or stay. Crouching: take his stone back", "Vision s'éveille. Main vide : suivre ou rester. Accroupi : lui reprendre la pierre");
		add("message.mcu.ultron_stands", "Ultron's body stands, empty: a neural link lets you in", "Le corps d'Ultron est debout, vide : un lien neuronal vous y fait entrer");
		add("message.mcu.synth_guards", "%s guards this place", "%s garde cet endroit");
		add("message.mcu.synth_follows", "%s follows you", "%s vous suit");
		add("message.mcu.synth_empty", "Nobody inside. A neural link lets you in; crouch to fold it up", "Personne à l'intérieur. Un lien neuronal vous y fait entrer ; accroupi : le replier");
		add("message.mcu.vision_lifts", "He lifts it as if it weighed nothing. Empty hand: take it back", "Il le soulève comme si de rien n'était. Main vide : le reprendre");
		add("message.mcu.synth_already", "Your mind is already elsewhere", "Votre esprit est déjà ailleurs");
		add("message.mcu.synth_hulk", "The Hulk will not listen: calm down first", "Hulk n'écoute pas : calmez-vous d'abord");
		add("message.mcu.synth_stand", "Stand on the ground first", "Tenez-vous d'abord debout au sol");
		add("message.mcu.synth_suit", "Get out of your armour first", "Sortez d'abord de votre armure");
		add("message.mcu.synth_entered", "Your body sleeps where you left it: watch over it. Hold Z to go back", "Votre corps dort là où vous l'avez laissé : veillez sur lui. Maintenez Z pour y revenir");
		add("message.mcu.synth_moved", "You changed machines. Your own body still sleeps: hold Z to go back", "Vous avez changé de machine. Votre vrai corps dort toujours : maintenez Z pour y revenir");
		add("message.mcu.synth_moved_lost", "You changed machines: this is your body now", "Vous avez changé de machine : voici désormais votre corps");
		add("message.mcu.synth_back", "You are yourself again", "Vous voilà de nouveau vous-même");
		add("message.mcu.synth_fled", "The machine is destroyed; your mind came home", "La machine est détruite ; votre esprit est rentré");
		add("message.mcu.synth_reaching", "Your body is far away...", "Votre corps est loin...");
		add("message.mcu.synth_refuses", "A body of metal takes no such power", "Un corps de métal ne peut pas recevoir ce pouvoir");
		add("message.mcu.astral_synth", "This mind is already out of its body", "Votre esprit est déjà hors de son corps");
		add("message.mcu.astral_hands", "A spirit cannot do that: go back to your body first", "Un esprit ne peut pas faire cela : regagnez d'abord votre corps");
		add("message.mcu.astral_hurt", "Your body is being attacked!", "On attaque votre corps !");
		add("message.mcu.astral_spent", "Out of mystic energy: you are back in your body", "Plus d'énergie mystique : vous voilà revenu dans votre corps");
		add("message.mcu.astral_far", "You cannot go further from your body", "Vous ne pouvez pas vous éloigner davantage de votre corps");
		add("hud.mcu.astral_energy", "Mystic energy", "Énergie mystique");
		add("hud.mcu.astral_body", "Your body", "Votre corps");
		add("hud.mcu.astral_away", "%s / %s m", "%s / %s m");
		add("hud.mcu.astral_back", "%s: go back", "%s : y revenir");
		add("screen.mcu.mastery", "Mastery: cooldown -%s%%", "Maîtrise : recharge −%s %%");
		add("message.mcu.body_dead", "Your own body is dead: you live on in this one. A neural link can still take you into another synthetic body", "Votre vrai corps est mort : vous continuez dans celui-ci. Un lien neuronal peut encore vous mener dans un autre corps synthétique");
		add("message.mcu.body_lost", "Your own body is no more", "Votre vrai corps n'existe plus");
		add("message.mcu.no_wall", "No wall to go through there", "Pas de mur à traverser par là");
		item("reality_stone", "Reality Stone", "Pierre de Réalité");
		item("aether_vessel", "Contained Aether", "Éther confiné");
		add("entity.mcu.sling_portal", "Sling Ring Portal", "Portail");
		add("entity.mcu.flying_suit_piece", "Flying Armour Piece", "Pièce d'armure volante");
		add("entity.mcu.suit_sentry", "Mark XLIII (sentry)", "Mark XLIII (sentinelle)");
		add("entity.mcu.suit_carrier", "Suit Carrier", "Transport d'armure");

		add("message.mcu.portal_reaching", "Reaching that far place... keep holding", "Le lieu est lointain... maintenez la touche");
		add("message.mcu.portal_unreachable", "That place is out of reach for now", "Ce lieu reste hors de portée pour l'instant");
		add("message.mcu.portal_next", "Your next portal leads there", "Votre prochain portail y mène");
		add("message.mcu.portal_view_failed", "Another mod prevents portals from showing the other side; they still work. See the game log.", "Un autre mod empêche les portails de montrer l'autre côté ; ils fonctionnent quand même. Voir le journal du jeu.");
		add("message.mcu.portal_hold", "Hold the key until the circle is whole", "Maintenez la touche jusqu'à ce que le cercle soit complet");
		add("message.mcu.portal_no_room", "No room for a portal there", "Pas de place pour un portail là-bas");
		add("message.mcu.not_here", "Not from here", "Impossible d'ici");
		add("message.mcu.too_many_places", "Too many places: forget one first", "Trop de lieux : oubliez-en un d'abord");
		add("message.mcu.out_of_world", "There is nothing there", "Il n'y a rien là-bas");
		add("screen.mcu.last_portal", "Last portal", "Dernier portail");
		add("screen.mcu.destinations", "Destinations", "Destinations");
		add("screen.mcu.place_name", "Name of this place", "Nom de ce lieu");
		add("screen.mcu.save_place", "Remember here", "Mémoriser ici");
		add("screen.mcu.no_place", "No remembered place yet", "Aucun lieu mémorisé");
		add("screen.mcu.coordinates", "Coordinates (X, Y, Z)", "Coordonnées (X, Y, Z)");
		add("screen.mcu.coordinates_locked", "Learn Cosmic Coordinates to open portals anywhere", "Apprenez Coordonnées cosmiques pour ouvrir un portail n'importe où");
		add("screen.mcu.aimed_at", "Next portal: %s", "Prochain portail : %s");
		add("screen.mcu.aim", "Aim", "Viser");
		add("realm.mcu.midgard", "Midgard (Earth)", "Midgard (la Terre)");
		add("realm.mcu.asgard", "Asgard", "Asgard");
		add("biome.mcu.asgard", "Asgard", "Asgard");
		add("dimension.mcu.mcu.asgard", "Asgard", "Asgard");
		add("realm.mcu.nidavellir", "Nidavellir", "Nidavellir");
		add("biome.mcu.nidavellir", "Nidavellir", "Nidavellir");
		add("dimension.mcu.mcu.nidavellir", "Nidavellir", "Nidavellir");
		add("block.mcu.dwarven_steel", "Dwarven Steel", "Acier nain");
		add("block.mcu.dwarven_plate", "Dwarven Hull Plate", "Plaque de coque naine");
		add("block.mcu.dwarven_rib", "Dwarven Bronze", "Bronze nain");
		add("block.mcu.dwarven_brick", "Dwarven Bricks", "Briques naines");
		add("block.mcu.star_heart", "Heart of a Dying Star", "Cœur d'étoile mourante");
		add("block.mcu.star_crust", "Star Crust", "Croûte d'étoile");
		add("block.mcu.forge_iris", "Iris of the Forge", "Iris de la forge");
		add("block.mcu.iris_handle", "Iris Handle", "Commande de l'iris");
		add("block.mcu.star_crucible", "Star Crucible", "Creuset stellaire");
		add("entity.mcu.asgardian.eitri", "Eitri", "Eitri");
		add("message.mcu.eitri_where", "\"Heimdall hears me. Where to?\"", "« Heimdall m'entend. Où allez-vous ? »");
		add("message.mcu.nidavellir_caught", "Heimdall saw you fall: the Bifrost brought you back to the forge", "Heimdall vous a vu tomber : le Bifrost vous a ramené à la forge");
		add("message.mcu.forge_missing", "%s: still needs %s", "%s : il manque %s");
		add("message.mcu.forge_ready", "%s is ready to be forged: hold the handle of the iris. The star burns", "%s est prêt à être forgé : maintenez la commande de l'iris. L'étoile brûle");
		add("message.mcu.forge_melting", "Hold on! The metal is melting: %s %%", "Tenez bon ! Le métal fond : %s %%");
		add("message.mcu.forge_done.mjolnir", "\"Whosoever holds this hammer, if they be worthy...\"", "« Quiconque tient ce marteau, s'il en est digne... »");
		add("message.mcu.forge_done.stormbreaker", "\"Stormbreaker. A weapon worthy of a king.\"", "« Stormbreaker. L'arme d'un roi. »");
		skill("heimdall_call", "Call Heimdall", "Appel à Heimdall", "Hold: Heimdall hears you and brings you to Asgard, from where he sends you wherever you ask", "Maintenir : Heimdall vous entend et vous amène à Asgard, d'où il vous envoie où vous voulez");
		add("block.mcu.asgard_gold", "Asgardian Gold", "Or d'Asgard");
		add("block.mcu.asgard_trim", "Chiselled Asgardian Gold", "Or d'Asgard ciselé");
		add("block.mcu.asgard_pillar", "Asgardian Pillar", "Pilier d'Asgard");
		add("block.mcu.rainbow_bridge", "Rainbow Bridge", "Pont arc-en-ciel");
		add("block.mcu.golden_leaves", "Golden Leaves", "Feuilles d'or");
		add("block.mcu.sea_fall", "Falling Sea", "Mer qui tombe");
		add("entity.mcu.asgardian", "Asgardian", "Asgardien");
		add("entity.mcu.asgardian.citizen", "Asgardian", "Asgardien");
		add("entity.mcu.asgardian.guard", "Einherjar", "Einherjar");
		add("entity.mcu.asgardian.heimdall", "Heimdall", "Heimdall");
		add("entity.mcu.asgardian.smith", "Uru Smith", "Forgeron d'Uru");
		add("message.mcu.heimdall_where", "Heimdall: \"Where do you wish to go?\"", "Heimdall : « Où voulez-vous aller ? »");
		add("message.mcu.heimdall_opens", "Heimdall opens the Bifrost", "Heimdall ouvre le Bifrost");
		add("message.mcu.asgard_caught", "Heimdall saw you fall, and the Bifrost caught you", "Heimdall vous a vu tomber : le Bifrost vous a rattrapé");
		add("message.mcu.asgardian.citizen.0", "\"Welcome to Asgard, traveller.\"", "« Bienvenue à Asgard, voyageur. »");
		add("message.mcu.asgardian.citizen.1", "\"Never lean over the edge of the sea.\"", "« Ne vous penchez jamais au bord de la mer. »");
		add("message.mcu.asgardian.citizen.2", "\"The smith near the gate works Uru like no one else.\"", "« Le forgeron près de la porte travaille l'Uru comme personne. »");
		add("message.mcu.asgardian.citizen.3", "\"Old temples sleep on the islands, beyond the sea.\"", "« De vieux temples dorment sur les îles, au-delà de la mer. »");
		add("message.mcu.asgardian.guard.0", "\"The bridge is open to friends of Asgard.\"", "« Le pont est ouvert aux amis d'Asgard. »");
		add("message.mcu.asgardian.guard.1", "\"Mind your weapons within these walls.\"", "« Rangez vos armes entre ces murs. »");
		add("message.mcu.asgardian.guard.2", "\"Heimdall sees everything. So do we.\"", "« Heimdall voit tout. Nous aussi. »");
		add("message.mcu.asgardian.guard.3", "\"To go home, speak to Heimdall in the observatory.\"", "« Pour rentrer, parlez à Heimdall, à l'observatoire. »");
		add("screen.mcu.realm", "realm", "royaume");
		add("screen.mcu.bifrost_hint", "Click a place or a realm: the Bifrost will lead there", "Cliquez un lieu ou un royaume : le Bifrost y mènera");
		add("message.mcu.bifrost_next", "The Bifrost will lead there: hold the key", "Le Bifrost y mènera : maintenez la touche");
		add("message.mcu.bifrost_hold", "Hold until the sky opens", "Maintenez jusqu'à ce que le ciel s'ouvre");
		add("message.mcu.bifrost_nowhere", "Choose a destination first: crouch and press the same key", "Choisissez d'abord une destination : accroupissez-vous et appuyez sur la même touche");
		add("message.mcu.bifrost_mirror", "The Bifrost does not reach the Mirror Dimension", "Le Bifrost n'atteint pas la dimension miroir");
		add("message.mcu.bifrost_crouch", "The Bifrost is opening: crouch to go along", "Le Bifrost s'ouvre : accroupissez-vous pour partir aussi");
		skill("bifrost", "Bifrost", "Bifrost", "Hold with Stormbreaker: the rainbow bridge carries you, your pets and the players crouching beside you. Crouch to choose where", "Maintenir avec Stormbreaker : le pont arc-en-ciel vous emporte avec vos animaux et les joueurs accroupis près de vous. S'accroupir pour choisir où");
		add("screen.mcu.destination_hint", "Click a place: your next portal leads there", "Cliquez un lieu : votre prochain portail y mènera");
		add("dimension.mcu.minecraft.overworld", "Overworld", "Surface");
		add("dimension.mcu.minecraft.the_nether", "Nether", "Nether");
		add("dimension.mcu.minecraft.the_end", "The End", "End");
		add("message.mcu.no_mark", "Choose a destination first", "Choisissez d'abord une destination");
		add("screen.mcu.start", "Who are you?", "Qui êtes-vous ?");
		add("screen.mcu.start_go", "Begin", "Commencer");
		add("screen.mcu.start_powers", "First powers", "Premiers pouvoirs");
		add("screen.mcu.start_kit", "Comes with", "Fourni avec");
		add("screen.mcu.start_hint", "Later: close this and type /mcu choose", "Plus tard : fermez, puis tapez /mcu choose");
		add("start.mcu.human", "Ordinary human", "Simple humain");
		add("message.mcu.already_chosen", "You have already chosen what you begin as", "Vous avez déjà choisi votre départ");
		add("message.mcu.starting_power", "Starting power: %s", "Pouvoir de départ : %s");
		add("gamerule.mcu.starting_power", "Starting power", "Pouvoir de départ");
		add("gamerule.mcu.starting_power.description", "Newcomers may begin with a power and its equipment, as set in config/mcu.json", "Les nouveaux joueurs peuvent commencer avec un pouvoir et son équipement, selon config/mcu.json");
		add("start.mcu.human.desc", "No power: find yours in the world. Every path stays open to you.", "Aucun pouvoir : trouvez le vôtre dans le monde. Toutes les voies vous restent ouvertes.");
		add("start.mcu.iron_man.desc", "An arc reactor in the chest, and nothing else: the suits are yours to build.", "Un réacteur Arc dans la poitrine, et rien d'autre : les armures, c'est à vous de les construire.");
		add("start.mcu.soldier.desc", "The super soldier serum: faster, stronger, with a shield that always comes back.", "Le sérum du super-soldat : plus rapide, plus fort, et un bouclier qui revient toujours.");
		add("start.mcu.thor.desc", "Worthy of Mjolnir from the first day. Stay so: it leaves whoever harms the innocent.", "Digne de Mjolnir dès le premier jour. Restez-le : il quitte qui s'en prend aux innocents.");
		add("start.mcu.hulk.desc", "Gamma rays in the blood. Anger does the rest, no equipment needed.", "Des rayons gamma dans le sang. La colère fait le reste, sans aucun équipement.");
		add("start.mcu.mystic.desc", "A pupil of Kamar-Taj: shields of light, and portals drawn with the sling ring.", "Élève de Kamar-Taj : boucliers de lumière, et portails tracés avec l'anneau de fronde.");
		add("start.mcu.agent.desc", "No power, but the means of an agency: badge, electric gauntlets and grapple.", "Pas de pouvoir, mais les moyens d'une agence : insigne, gants électriques et grappin.");
		add("start.mcu.panther.desc", "The heart-shaped herb in the blood: faster, stronger, higher jumps. And a vibranium suit.", "L'herbe-cœur dans le sang : plus rapide, plus fort, des sauts plus hauts. Et une combinaison de vibranium.");
		add("start.mcu.spider.desc", "Bitten: swing from your webs, climb walls, sense danger coming.", "Une morsure : balancez-vous à vos toiles, grimpez aux murs, sentez venir le danger.");
		add("start.mcu.ant_man.desc", "The suit that shrinks you to the size of an insect, or makes a giant of you.", "La combinaison qui vous réduit à la taille d'un insecte, ou fait de vous un géant.");
		add("message.mcu.portal_blocked", "The other side is walled up", "L'autre côté est entièrement muré");
		add("message.mcu.only_a_reflection", "It is only a reflection", "Ce n'est qu'un reflet");
		add("message.mcu.mirror_guest", "The Mirror Dimension: /mcu return to go back", "Dimension Miroir : /mcu return pour rentrer");
		add("message.mcu.mirror_shattered", "The Mirror Dimension throws you out", "La Dimension Miroir vous rejette");
		add("message.mcu.stone_burns", "The stone is tearing you apart! Seal it away", "La pierre vous consume ! Enfermez-la");
		add("message.mcu.no_suit", "No suit answers", "Aucune armure ne répond");
		add("entity.mcu.benatar", "The Benatar", "Le Benatar");
		add("message.mcu.ship_pilot", "Forward: fly where you look. Jump: climb. Sneak: get out", "Avancer : voler vers le regard. Saut : monter. Accroupi : sortir");
		add("message.mcu.ship_passenger", "Welcome aboard. Sneak: get out", "Bienvenue à bord. Accroupi : sortir");
		item("oxygen_tank", "Oxygen Bottle", "Bouteille d'oxygène");
		item("space_suit_helmet", "Space Suit Helmet", "Casque spatial");
		item("space_suit_chestplate", "Space Suit Top", "Haut de combinaison spatiale");
		item("space_suit_leggings", "Space Suit Trousers", "Bas de combinaison spatiale");
		item("space_suit_boots", "Space Suit Boots", "Bottes spatiales");
		item("space_mask_helmet", "Guardians' Mask", "Masque des Gardiens");
		add("suit.mcu.prototype_rig", "Prototype", "Prototype");
		add("suit.mcu.mark1", "Mark I", "Mark I");
		add("suit.mcu.mark2", "Mark II", "Mark II");
		add("suit.mcu.mark3", "Mark III", "Mark III");
		add("suit.mcu.mark4", "Mark IV", "Mark IV");
		add("suit.mcu.mark5", "Mark V", "Mark V");
		add("suit.mcu.mark6", "Mark VI", "Mark VI");
		add("suit.mcu.mark7", "Mark VII", "Mark VII");
		add("suit.mcu.mark8", "Mark VIII", "Mark VIII");
		add("suit.mcu.mark9", "Mark IX", "Mark IX");
		add("suit.mcu.mark10", "Mark X", "Mark X");
		add("suit.mcu.mark39", "Mark 39", "Mark 39");
		add("suit.mcu.mark42", "Mark 42", "Mark 42");
		add("suit.mcu.mark43", "Mark 43", "Mark 43");
		add("suit.mcu.mark46", "Mark 46", "Mark 46");
		add("suit.mcu.mark47", "Mark 47", "Mark 47");
		add("suit.mcu.mark50", "Mark 50", "Mark 50");
		add("suit.mcu.mark44", "Hulkbuster", "Hulkbuster");
		add("hud.mcu.heading.s", "S %s°", "S %s°");
		add("hud.mcu.heading.sw", "SW %s°", "SO %s°");
		add("hud.mcu.heading.w", "W %s°", "O %s°");
		add("hud.mcu.heading.nw", "NW %s°", "NO %s°");
		add("hud.mcu.heading.n", "N %s°", "N %s°");
		add("hud.mcu.heading.ne", "NE %s°", "NE %s°");
		add("hud.mcu.heading.e", "E %s°", "E %s°");
		add("hud.mcu.heading.se", "SE %s°", "SE %s°");
		add("hud.mcu.altitude", "Alt. %s", "Alt. %s");
		add("hud.mcu.speed", "%s m/s", "%s m/s");
		add("hud.mcu.weather.clear", "Clear", "Dégagé");
		add("hud.mcu.weather.rain", "Rain", "Pluie");
		add("hud.mcu.weather.storm", "Storm", "Orage");
		add("hud.mcu.reactor", "Reactor", "Réacteur");
		add("hud.mcu.threats", "Threats: %s", "Menaces : %s");
		add("hud.mcu.nearest", "%s m away", "à %s m");
		add("hud.mcu.armour", "Armour %s%%", "Armure %s %%");
		add("hud.mcu.suit_away", "%s m", "%s m");
		item("smart_glasses_helmet", "Connected Glasses", "Lunettes connectées");
		item("reactor_store", "Reactor Storage Cell", "Cellule de réserve");
		item("reactor_coil", "Reactor Charging Coil", "Bobine de recharge");
		item("reactor_trickle", "Reactor Micro-generator", "Micro-générateur");
		add("tooltip.mcu.cell_store", "+25%% reactor capacity", "+25 %% de réserve");
		add("tooltip.mcu.cell_coil", "+50%% recharge speed without a suit", "Recharge 50 %% plus rapide sans armure");
		add("tooltip.mcu.cell_trickle", "Faster recharge while wearing a suit", "Recharge plus rapide en armure");
		add("tooltip.mcu.cell_use", "Use it to add it to your reactor (max. %s)", "Utilisez-la pour l'ajouter à votre réacteur (max. %s)");
		add("message.mcu.no_reactor", "There is no arc reactor in your chest", "Vous n'avez pas de réacteur Arc dans la poitrine");
		add("message.mcu.reactor_full", "Your reactor cannot take more of these", "Votre réacteur ne peut pas en recevoir plus");
		add("message.mcu.reactor_cell", "%s added to your reactor (%s/%s)", "Réacteur amélioré : %s (%s/%s)");
		block("oxygen_compressor", "Oxygen Compressor", "Compresseur d'oxygène");
		block("arc_motor", "Arc Motor", "Moteur Arc");
		add("screen.mcu.arc_motor.speed", "Rotation Speed", "Vitesse de rotation");
		add("message.mcu.arc_motor.empty", "No arc reactor: right click with one to put it in", "Aucun réacteur Arc : clic droit avec un réacteur pour l'installer");
		add("message.mcu.arc_motor.speed", "%s RPM (max. %s)", "%s tr/min (max. %s)");
		add("message.mcu.arc_motor.fuel", "palladium %s min (%s)", "palladium %s min (%s)");
		add("message.mcu.arc_motor.hungry", "no palladium", "plus de palladium");
		add("message.mcu.arc_motor.held", "stopped by redstone", "arrêté par la redstone");
		block("asteroid_rock", "Asteroid Rock", "Roche d'astéroïde");
		block("asteroid_crust", "Asteroid Dust", "Poussière d'astéroïde");
		block("asteroid_palladium_ore", "Asteroid Palladium Ore", "Minerai de palladium d'astéroïde");
		block("asteroid_vibranium_ore", "Asteroid Vibranium Ore", "Minerai de vibranium d'astéroïde");
		add("tooltip.mcu.oxygen", "Oxygen: %s%%", "Oxygène : %s %%");
		add("tooltip.mcu.oxygen_tank", "Fill it in an oxygen compressor, use it to plug it into your space suit or mask", "À remplir au compresseur d'oxygène ; utilisez-la pour l'équiper dans votre combinaison ou votre masque");
		add("tooltip.mcu.oxygen_tanks", "Bottles: %s/%s, oxygen: %s%%", "Bouteilles : %s/%s, oxygène : %s %%");
		add("tooltip.mcu.oxygen_suit", "Right click with a bottle to plug it in, with nothing to take one out", "Clic droit avec une bouteille pour l'équiper, à vide pour en retirer une");
		add("message.mcu.oxygen_no_suit", "Put on a space suit or a mask first", "Mettez d'abord une combinaison spatiale ou un masque");
		add("message.mcu.oxygen_better", "The bottles you wear are at least as full", "Les bouteilles déjà équipées sont au moins aussi pleines");
		add("message.mcu.oxygen_plugged", "Oxygen: %s%%", "Oxygène : %s %%");
		add("message.mcu.oxygen_out", "No oxygen left!", "Plus d'oxygène !");
		add("message.mcu.oxygen_low", "Oxygen: %s seconds left", "Oxygène : encore %s secondes");
		add("message.mcu.oxygen_full", "Two bottles are being filled already", "Deux bouteilles sont déjà en place");
		add("message.mcu.oxygen_empty", "Put empty bottles in", "Placez-y des bouteilles vides");
		add("message.mcu.oxygen_taken", "Bottle filled to %s%%", "Bouteille remplie à %s %%");
		add("message.mcu.oxygen_needs_ice", "No air here: it needs ice", "Pas d'air ici : il faut de la glace");
		add("message.mcu.oxygen_ice", "Ice for %s%% of a bottle", "Glace pour %s %% d'une bouteille");
		add("message.mcu.ship_no_air", "No air out there: you need a space suit or a mask with oxygen, or a sealed armour", "Pas d'air dehors : il vous faut une combinaison ou un masque avec de l'oxygène, ou une armure étanche");
		add("planet.mcu.earth", "Earth", "Terre");
		add("planet.mcu.vormir", "Vormir", "Vormir");
		add("planet.mcu.titan", "Titan", "Titan");
		add("biome.mcu.titan", "Titan", "Titan");
		add("dimension.mcu.mcu.titan", "Titan", "Titan");
		add("planet.mcu.nidavellir", "Nidavellir", "Nidavellir");
		add("hud.mcu.planet", "%s, %s blocks", "%s, %s blocs");
		add("hud.mcu.jump", "Hold %s: jump", "Maintenir %s : saut");
		add("hud.mcu.oxygen", "O₂ %s", "O₂ %s");
		add("message.mcu.ship_full", "No seat left", "Il n'y a plus de place");
		add("message.mcu.ship_too_big", "You are too big for the cabin", "Vous êtes trop grand pour la cabine");
		add("message.mcu.ship_powers", "Get out of the ship first", "Sortez d'abord du vaisseau");
		add("message.mcu.ship_repair", "To repair it: %s", "Pour le réparer : %s");
		add("message.mcu.ship_repaired", "The Benatar will fly again", "Le Benatar peut repartir");
		add("message.mcu.ship_hull", "Hull: %s%%", "Coque : %s %%");
		add("message.mcu.no_carrier", "You no longer have what this suit is stored in", "Vous n'avez plus de quoi ranger cette armure");
		add("message.mcu.carrier_reactor", "It takes an arc reactor to power this suit", "Il faut un réacteur Arc pour alimenter cette armure");
		add("message.mcu.carrier_layers", "Take off the suit you are wearing first", "Retirez d'abord l'armure que vous portez");
		add("message.mcu.carrier_busy", "Take off your suit at the gantry first", "Retirez d'abord votre armure au portique");
		add("message.mcu.carrier_empty", "Empty: put its pieces in your inventory, then use it", "Vide : mettez ses pièces dans votre inventaire, puis utilisez-le");
	}

	private static void phase2Skills() {
		path("mystic", "Mystic Arts", "Arts mystiques");
		path("agent", "S.H.I.E.L.D. Agent", "Agent du S.H.I.E.L.D.");

		skill("suit_call", "Suit Call", "Appel d'armure", "Calls the Mark V, VII, XLII or XLIII, or takes it off; opens the Hulkbuster. Crouch: pick the parts of the Mark XLII, call the Hulkbuster or send it back", "Appelle la Mark V, VII, XLII ou XLIII, ou la retire ; ouvre la Hulkbuster. Accroupi : choisir les parties de la Mark XLII, appeler ou renvoyer la Hulkbuster");
		skill("eldritch_bolt", "Eldritch Bolt", "Trait mystique", "Bolt of light from the hand", "Trait de lumière lancé de la main");
		skill("eldritch_whip", "Eldritch Whip", "Fouet mystique", "Strikes and pulls enemies in", "Frappe et attire les ennemis");
		skill("mandala_shield", "Mandala Shield", "Bouclier mandala", "Hold: blocks from the front, each hit costs mana", "Maintenir : bloque de face, chaque coup coûte du mana");
		skill("sling_portal", "Portal", "Portail", "Hold: portal to where you look; to a destination you just picked, or crouching to the last one. Looking at your feet or straight up, it lies flat and leads to the last destination. Press next to it to close it", "Maintenir : portail vers le point visé ; vers la destination que vous venez de choisir, ou accroupi vers la dernière. En regardant vos pieds ou tout en haut, il s'ouvre à plat et mène à la dernière destination. Appuyer à côté pour le fermer");
		skill("sling_mark", "Destinations", "Destinations", "Your remembered places: save, name and choose where your next portal leads", "Vos lieux mémorisés : enregistrer, nommer et choisir où mène votre prochain portail");
		skill("portal_coordinates", "Cosmic Coordinates", "Coordonnées cosmiques", "Portals to any coordinates, in any dimension. The further, the more mana", "Des portails vers n'importe quelles coordonnées, dans toute dimension. Plus c'est loin, plus cela coûte de mana");
		skill("mirror_dimension", "Mirror Dimension", "Dimension Miroir", "Hold: enter a lasting parallel world, unseen from the real one. Press again to leave where you stand", "Maintenir : entrer dans un monde parallèle durable, invisible depuis le vrai. Appuyer de nouveau pour en sortir là où vous êtes");
		skill("spell_weaving", "Spell Weaving", "Tissage de sorts", "1: shield then bolt = nova. 2: whip, whip, bolt = Crimson Bands", "1 : bouclier puis trait = nova. 2 : fouet, fouet, trait = Bandes cramoisies");
		skill("rune_nova", "Rune Nova", "Nova runique", "The shield bursts outwards", "Le bouclier éclate vers l'extérieur");
		skill("crimson_bands", "Crimson Bands of Cyttorak", "Bandes cramoisies de Cyttorak", "Binds everyone in front of you", "Entrave tout le monde devant vous");
		skill("inner_focus", "Inner Focus", "Concentration", "-10% mana cost per rank", "-10 % de coût en mana par rang");
		skill("quick_gestures", "Quick Gestures", "Gestes rapides", "-10% cooldowns per rank", "-10 % de temps de recharge par rang");
		skill("eldritch_mastery", "Eldritch Mastery", "Maîtrise mystique", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("astral_form", "Astral Form", "Forme astrale", "Leave your body asleep and fly through walls, unseen. It can be hurt meanwhile; same key to go back", "Laissez votre corps endormi et volez à travers les murs, invisible. Il peut être blessé ; même touche pour y revenir");
		skill("time_stop", "Stop Time", "Arrêt du temps", "Freezes everything around you but players", "Fige tout autour de vous, sauf les joueurs");

		skill("widow_bite", "Widow's Bite", "Morsure de la Veuve", "Electric shock that stuns", "Décharge électrique qui étourdit");
		skill("grapple", "Grapple", "Grappin", "Pulls you to where you aim", "Vous tire vers le point visé");
		skill("stealth", "Stealth", "Furtivité", "Invisible to all until you strike or are hit", "Invisible pour tous jusqu'à ce que vous frappiez ou soyez touché");
		skill("ambush", "Ambush", "Embuscade", "+4 damage per rank when striking from stealth", "+4 dégâts par rang en frappant depuis la furtivité");
		skill("field_training", "Field Training", "Entraînement de terrain", "-12% stamina cost per rank", "-12 % de coût en endurance par rang");
		skill("combat_training", "Combat Training", "Entraînement au combat", "+15% damage per rank", "+15 % de dégâts par rang");

		skill("power_blast", "Power Blast", "Onde de pouvoir", "Devastating wave, overloads your body", "Onde dévastatrice, surcharge votre corps");
		skill("mind_storm", "Mind Storm", "Tempête mentale", "Every monster around obeys you for 30 s", "Tous les monstres alentour vous obéissent 30 s");
		skill("reality_shift", "Rewrite Reality", "Réécrire la réalité", "Monsters become harmless animals, arrows bubbles", "Les monstres deviennent des animaux, les flèches des bulles");
		skill("power_beam", "Power Beam", "Rayon du Pouvoir", "Hold: a beam that destroys blocks too", "Maintenir : un rayon qui détruit aussi les blocs");
		skill("time_rewind", "Rewind", "Remonter le temps", "Ten seconds back: you and the creatures around", "Dix secondes en arrière : vous et les créatures alentour");
		skill("soul_tear", "Tear a Soul Out", "Arracher l'âme", "Heals you; the soul fights for you for 30 s", "Vous soigne ; l'âme combat pour vous 30 s");
		skill("next_stone", "Next Stone", "Pierre suivante", "The two powers of another stone of the gauntlet", "Les deux pouvoirs d'une autre pierre du gant");
		skill("infinity_snap", "Snap", "Claquement de doigts", "Hold 3 s: half of all living beings vanish, everywhere", "Maintenir 3 s : la moitié des êtres vivants disparaît, partout");
		skill("soul_sight", "Soul Sight", "Vue des âmes", "Living beings show through walls for 10 s", "Les êtres vivants se voient à travers les murs, 10 s");
		skill("mind_sway", "Mind Control", "Contrôle de l'esprit", "The monster you look at fights for you for a minute", "Le monstre visé combat pour vous pendant une minute");
		skill("scepter_bolt", "Scepter Bolt", "Tir du sceptre", "A bolt of blue energy", "Un trait d'énergie bleue");
		skill("mind_beam", "Mind Beam", "Rayon de l'Esprit", "Vision's beam, from his forehead", "Le rayon que Vision tire de son front");
		skill("density", "Density", "Densité", "Hold: light as air, nothing touches you (8 s)", "Maintenir : léger comme l'air, plus rien ne vous touche (8 s)");
		skill("phase_walk", "Through the Wall", "Passe-muraille", "Go through the wall you look at", "Traverse le mur visé");
		skill("mind_return", "Back to My Body", "Retour au corps", "Hold: your mind goes home, the synthetic body stays here", "Maintenir : votre esprit rentre, le corps synthétique reste ici");
		skill("ultron_beam", "Ultron's Beam", "Rayon d'Ultron", "A red beam from the palm", "Un rayon rouge tiré de la paume");
		skill("magnetism", "Magnetism", "Magnétisme", "Pulls enemies and items to you; armour crushes its wearer", "Attire ennemis et objets ; l'armure écrase celui qui la porte");
		skill("ultron_legion", "Legion", "Légion", "Three drones fight for you for a minute", "Trois drones combattent pour vous pendant une minute");
		skill("time_freeze", "Frozen Time", "Temps figé", "Stops time around you, overloads your body", "Arrête le temps autour de vous, surcharge votre corps");
		skill("space_portal", "Space Portal", "Portail de l'Espace", "Hold: portal to where you look, to the destination you just picked, or crouching to the last one", "Maintenir : portail vers le point visé, vers la destination choisie, ou accroupi vers la dernière");
		skill("space_places", "Destinations", "Destinations", "Choose where your next portal leads, even by coordinates", "Choisir où mène votre prochain portail, même par coordonnées");
		skill("reality_warp", "Reality Warp", "Distorsion de la réalité", "Lifts and weakens enemies, overloads your body", "Soulève et affaiblit les ennemis, surcharge votre corps");
	}

	private static void phase2Advancements() {
		advancement("mark42", "The Prodigal Son", "Le fils prodigue", "Build the Mark XLII chestplate", "Fabriquez le plastron Mark XLII");
		advancement("mark39", "Ceiling: None", "Aucun plafond", "Build the Mark XXXIX chestplate, sealed for space", "Fabriquez le plastron de la Mark XXXIX, étanche dans l'espace");
		advancement("oxygen_tank", "Take a Deep Breath", "Respirez un grand coup", "Make an oxygen bottle", "Fabriquez une bouteille d'oxygène");
		advancement("space_suit", "One Colour for the Whole Team", "Tous assortis", "Make the top of a space suit", "Fabriquez le haut d'une combinaison spatiale");
		advancement("titan", "Light on Your Feet", "Le pied léger", "Set foot on Titan, where everything weighs less", "Posez le pied sur Titan, où tout pèse moins lourd");
		advancement("space", "Guardians, Now and Then", "Gardiens à mi-temps", "Leave the Earth aboard a ship", "Quittez la Terre à bord d'un vaisseau");
		advancement("mark46", "Team Iron Man", "Team Iron Man", "Build the Mark XLVI chestplate", "Fabriquez le plastron de la Mark XLVI");
		advancement("mark50", "Bleeding Edge", "À la pointe", "Build the housing of the Mark L", "Fabriquez le boîtier de la Mark L");
		advancement("mark47", "Friendly Neighbourhood Rescue", "À la rescousse", "Build the Mark XLVII chestplate", "Fabriquez le plastron de la Mark XLVII");
		advancement("mark43", "Peace in Our Time", "La paix à notre époque", "Build the Mark XLIII chestplate", "Fabriquez le plastron Mark XLIII");
		advancement("shield_badge", "Trust the System", "Faites confiance au système", "Get a S.H.I.E.L.D. badge", "Obtenez un insigne du S.H.I.E.L.D.");
		advancement("sling_ring", "Forget Everything You Know", "Oubliez tout ce que vous savez", "Get a sling ring", "Obtenez un anneau de lancement");
		advancement("eye_of_agamotto", "Dormammu, I've Come to Bargain", "Dormammu, je suis venu négocier", "Find the Eye of Agamotto", "Trouvez l'Œil d'Agamotto");
		advancement("cloak_of_levitation", "It's a Fickle Thing", "Un caractère bien à elle", "Be chosen by the Cloak of Levitation", "Soyez choisi par la cape de lévitation");
		advancement("mirror_dimension", "Ever Present, Undetected", "Omniprésente, indétectable", "Enter the Mirror Dimension", "Entrez dans la Dimension Miroir");
		advancement("power_orb", "Twelve Percent of a Plan", "Douze pour cent d'un plan", "Get hold of the Orb", "Mettez la main sur l'Orbe");
		advancement("space_stone", "It Is Lost to Us Now", "À jamais perdu", "Break the Tesseract to free the Space Stone", "Brisez le Tesseract pour libérer la pierre de l'Espace");
		advancement("loki_scepter", "Glorious Purpose", "Un glorieux destin", "Take Loki's scepter back from HYDRA", "Reprenez le sceptre de Loki à HYDRA");
		advancement("mind_stone", "What Is It Thinking?", "À quoi pense-t-elle ?", "Take the Mind Stone out of the scepter", "Retirez la pierre de l'Esprit du sceptre");
		advancement("regeneration_cradle", "Tissue Regeneration", "Régénération des tissus", "Build a regeneration cradle", "Construisez un berceau de régénération");
		advancement("vibranium_body", "On the Side of Life", "Du côté de la vie", "Make a body of vibranium", "Fabriquez un corps de vibranium");
		advancement("ultron_body", "No Strings on Me", "Sans fil ni attache", "Make a body of Ultron", "Fabriquez un corps d'Ultron");
		advancement("neural_link", "White Vision Quest", "Une autre vision", "Make a neural link to send your mind elsewhere", "Fabriquez un lien neuronal pour envoyer votre esprit ailleurs");
		advancement("infinity_gauntlet", "Perfectly Balanced", "Parfaitement équilibré", "Forge the Infinity Gauntlet in Nidavellir", "Forgez le gant de l'Infini à Nidavellir");
		advancement("soul_stone", "A Soul for a Soul", "Une âme pour une âme", "Pay the price of the Soul Stone on Vormir", "Payez le prix de la pierre de l'Âme sur Vormir");
		advancement("aether", "Older Than the Universe", "Plus ancien que l'univers", "Seal the Aether", "Confinez l'Éther");
	}
}
