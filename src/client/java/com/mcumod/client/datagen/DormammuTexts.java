package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the fourth act: the breaches, Kaecilius, the Dark Dimension, Dormammu; and all the missions of the act, those of Asgard too. */
final class DormammuTexts {

	private DormammuTexts() {
	}

	static void write() {
		things();
		breach();
		kaecilius();
		loop();
		book();
		act4();
	}

	private static void things() {
		add("entity.mcu.zealot", "Zealot", "Zélote");
		add("entity.mcu.zealot_adept", "Zealot Adept", "Zélote adepte");
		add("entity.mcu.kaecilius", "Kaecilius", "Kaecilius");
		add("entity.mcu.dark_anchor", "Dark Anchor", "Ancre noire");
		add("entity.mcu.dark_rift", "Rift", "Faille");
		add("entity.mcu.space_shard", "Splinter of Space", "Éclat d'espace");
		add("entity.mcu.space_blades", "Blades of Space", "Lames d'espace");
		add("entity.mcu.ground_fold", "Folding Ground", "Sol qui se replie");
		add("block.mcu.dark_stone", "Dark Stone", "Pierre noire");
		add("block.mcu.dark_crust", "Veined Dark Stone", "Pierre noire veinée");
		add("block.mcu.dark_filament", "Dark Filament", "Filament noir");
		add("block.mcu.dark_orb", "Pale Sphere", "Sphère pâle");
		add("block.mcu.dark_ember", "Burning Sphere", "Sphère ardente");
		add("item.mcu.sanctum_seal", "Sanctum Seal", "Sceau du Sanctum");
		add("tooltip.mcu.sanctum_seal", "Sneak and use to break it: a dark breach opens right here", "Accroupi, clic droit pour le briser : une brèche noire s'ouvre ici même");
		add("item.mcu.stolen_pages", "Stolen Pages", "Pages volées");
		add("tooltip.mcu.stolen_pages", "Use to open a rift to the Dark Dimension", "Clic droit : ouvre une faille vers la Dimension Noire");
		add("item.mcu.cagliostro_book", "Book of Cagliostro", "Livre de Cagliostro");
		add("tooltip.mcu.cagliostro_book", "Hold right click to learn it for good. Mystic level 10: step back in time. Level 12: short loop", "Clic droit maintenu pour l'apprendre définitivement. Niveau mystique 10 : retour en arrière. Niveau 12 : boucle brève");
		add("biome.mcu.dark_dimension", "Dark Dimension", "Dimension Noire");
		add("dimension.mcu.mcu.dark_dimension", "Dark Dimension", "Dimension Noire");
		add("death.attack.mcu.dark_power", "%s was swallowed by the dark", "%s a été englouti par les ténèbres");
		add("death.attack.mcu.dark_power.player", "%s was swallowed by the dark", "%s a été englouti par les ténèbres");
		McuTranslations.advancement("dark_breach", "Uninvited", "Sans invitation", "Defeat a zealot of Kaecilius", "Battez un zélote de Kaecilius");
		McuTranslations.advancement("stolen_pages", "Torn Out", "Pages arrachées", "Take the stolen pages back from Kaecilius", "Reprenez à Kaecilius les pages volées");
		McuTranslations.advancement("dormammu", "Same Minute Again", "Encore la même minute", "Obtain the Book of Cagliostro", "Obtenez le Livre de Cagliostro");
	}

	private static void breach() {
		add("event.mcu.breach", "Dark breach", "Brèche noire");
		add("event.mcu.breach_anchors", "Dark breach - anchors closed: %s of %s", "Brèche noire - ancres fermées : %s sur %s");
		add("alert.mcu.breach", "The sky is staining", "Le ciel se tache");
		add("alert.mcu.breach.text", "Zealots are coming through. Three anchors will hold the breach open", "Des zélotes arrivent. Trois ancres vont tenir la brèche ouverte");
		add("alert.mcu.breach.far", "A dark breach %s blocks away, to the %s. Close its three anchors", "Une brèche noire à %s blocs, vers %s. Fermez ses trois ancres");
		add("alert.mcu.breach_open", "The breach is open", "La brèche est ouverte");
		add("alert.mcu.breach_open.text", "Beat the guards of an anchor, then break it. Bare hands will do", "Battez les gardiens d'une ancre, puis brisez-la. Les mains nues suffisent");
		add("alert.mcu.breach_over", "The breach is closed", "La brèche est refermée");
		add("alert.mcu.breach_over.text", "They left something behind", "Ils ont laissé quelque chose");
		add("alert.mcu.breach_flees", "Kaecilius is running", "Kaecilius s'enfuit");
		add("alert.mcu.breach_flees.text", "He left a rift behind him. Walk through it: it leads into the mirror", "Il a laissé une faille derrière lui. Traversez-la : elle mène dans le miroir");
		add("message.mcu.breach_already", "A breach is already open", "Une brèche est déjà ouverte");
		add("message.mcu.breach_elsewhere", "The seals only hold in the Overworld", "Les sceaux ne tiennent que dans le monde normal");
		add("message.mcu.breach_peaceful", "Nothing comes through in a peaceful world", "Rien ne vient dans un monde paisible");
		add("message.mcu.breach_other", "Not now: the world already has enough on its hands", "Pas maintenant : le monde a déjà fort à faire");
		add("message.mcu.seal_sure", "Breaking it opens a dark breach right here. Sneak to do it", "Le briser ouvre une brèche noire ici même. Accroupissez-vous pour le faire");
		add("message.mcu.anchor_guarded", "Its guards protect it: beat them first", "Ses gardiens la protègent : battez-les d'abord");
		add("message.mcu.anchor_bare", "Nobody guards this anchor any more: break it", "Plus personne ne garde cette ancre : brisez-la");
		add("message.mcu.anchor_closed", "Anchor closed (%s of %s)", "Ancre fermée (%s sur %s)");
		add("message.mcu.rift_peaceful", "The rift does not let anybody through in a peaceful world", "La faille ne laisse passer personne dans un monde paisible");
	}

	private static void kaecilius() {
		add("alert.mcu.kaecilius", "Kaecilius", "Kaecilius");
		add("alert.mcu.kaecilius.text", "Stay between the cracks he draws, and jump when the ground folds", "Restez entre les fissures qu'il trace, et sautez quand le sol se replie");
		add("alert.mcu.kaecilius_2", "He calls the dark", "Il appelle les ténèbres");
		add("alert.mcu.kaecilius_2.text", "More blades, and the ground folds twice", "Plus de lames, et le sol se replie deux fois");
		add("alert.mcu.kaecilius_3", "Kaecilius is beaten", "Kaecilius est vaincu");
		add("alert.mcu.kaecilius_3.text", "You have the pages. The rift he opened leads to his master", "Vous avez les pages. La faille qu'il a ouverte mène à son maître");
		add("message.mcu.pages_there", "You are already there", "Vous y êtes déjà");
		add("message.mcu.pages_room", "Not enough room here for a rift", "Pas assez de place ici pour une faille");
	}

	private static void loop() {
		add("event.mcu.dormammu", "Dormammu", "Dormammu");
		add("event.mcu.dormammu_loop", "Dormammu - loop %s", "Dormammu - boucle %s");
		add("event.mcu.dormammu_you", "You", "Vous");
		add("alert.mcu.dormammu", "Dormammu", "Dormammu");
		add("alert.mcu.dormammu.text", "No weapon reaches him. Tire him out", "Aucune arme ne l'atteint. Fatiguez-le");
		add("alert.mcu.eye_opens", "The Eye of Agamotto opens", "L'Œil d'Agamotto s'ouvre");
		add("alert.mcu.eye_opens.text", "Time is a loop here. Die, and it starts again: you lose nothing", "Le temps est une boucle, ici. Mourez, et elle recommence : vous ne perdez rien");
		add("alert.mcu.eye_shard", "A shard of the Eye follows you", "Un éclat de l'Œil vous suit");
		add("alert.mcu.eye_shard.text", "Time is a loop here. Die, and it starts again: you lose nothing", "Le temps est une boucle, ici. Mourez, et elle recommence : vous ne perdez rien");
		add("alert.mcu.loop_first", "The loop starts again", "La boucle recommence");
		add("alert.mcu.loop_first.text", "He will do the same thing again. Walk through the green knots: they wear him out", "Il va refaire la même chose. Passez dans les nœuds verts : ils l'épuisent");
		add("alert.mcu.loop_held", "The loop starts again", "La boucle recommence");
		add("alert.mcu.loop_held.text", "Nobody holds longer than that. Walk through the green knots: they wear him out", "Personne ne tient plus longtemps. Passez dans les nœuds verts : ils l'épuisent");
		add("message.mcu.loop_again", "Loop %s: the same blows, in the same order", "Boucle %s : les mêmes coups, dans le même ordre");
		add("message.mcu.node_cut", "A knot gives way (%s of %s)", "Un nœud cède (%s sur %s)");
		add("alert.mcu.dormammu_yields", "Dormammu lets go", "Dormammu lâche prise");
		add("alert.mcu.dormammu_yields.text", "Stand in the green circle, in the middle of the islet, to settle it", "Placez-vous dans le cercle vert, au milieu de l'îlot, pour conclure");
		add("message.mcu.dormammu_circle", "Stand in the green circle, in the middle of the islet", "Placez-vous dans le cercle vert, au milieu de l'îlot");
		add("alert.mcu.dormammu_leaves", "The matter is settled", "L'affaire est conclue");
		add("alert.mcu.dormammu_leaves.text", "The rift at the south end of the islet takes you home", "La faille, au bout sud de l'îlot, vous ramène chez vous");
		add("alert.mcu.dormammu_peace", "He looks away", "Il détourne le regard");
		add("alert.mcu.dormammu_peace.text", "In a peaceful world he has no use for you", "Dans un monde paisible, vous ne l'intéressez pas");
		add("message.mcu.dormammu_gone", "He is gone. The rift to the south takes you home", "Il est parti. La faille au sud vous ramène chez vous");
		add("message.mcu.dark_exit", "Rift: walk in and stay to leave the Dark Dimension", "Faille : entrez-y et restez-y pour quitter la Dimension Noire");
		add("message.mcu.dark_still", "You are still in the Dark Dimension. The rift to the south, or /mcu return, takes you home", "Vous êtes toujours dans la Dimension Noire. La faille au sud, ou /mcu return, vous ramène chez vous");
		add("story.mcu.dormammu.loop_1", "I have tasted this minute before.", "J'ai déjà goûté cette minute.");
		add("story.mcu.dormammu.loop_2", "Small lamp, why are you still lit?", "Petite lampe, pourquoi brûlez-vous encore ?");
		add("story.mcu.dormammu.loop_3", "The same tide, the same shore. I am hungry.", "La même marée, le même rivage. J'ai faim.");
		add("story.mcu.dormammu.loop_4", "There is nothing left to eat in this hour.", "Il ne reste rien à manger dans cette heure.");
		add("story.mcu.dormammu.loop_5", "Open it. Let the next one in.", "Ouvrez-la. Laissez entrer la suivante.");
		add("story.mcu.dormammu.terms", "One door, shut from both sides. You keep to yours, we keep to ours.", "Une porte, fermée des deux côtés. Vous gardez le vôtre, nous gardons le nôtre.");
		add("story.mcu.dormammu.word", "Shut it, then. I shall sleep.", "Fermez-la, alors. Je dormirai.");
	}

	private static void book() {
		McuTranslations.skill("book_rewind", "Step Back in Time", "Retour en arrière", "Back to where you were five seconds ago, with the health you had", "Vous revenez où vous étiez cinq secondes plus tôt, avec la santé que vous aviez");
		McuTranslations.skill("book_loop", "Short Loop", "Boucle brève", "Three times, every five seconds, you are back where it starts. A deadly blow takes you back there too, and ends it",
				"Trois fois, toutes les cinq secondes, vous revenez à son point de départ. Un coup mortel vous y ramène aussi, et y met fin");
		add("knowledge.mcu.cagliostro", "Read the Book of Cagliostro: Dormammu leaves it to whoever makes him yield, in the Dark Dimension", "Lisez le Livre de Cagliostro : Dormammu le laisse à qui le fait céder, dans la Dimension Noire");
		add("message.mcu.book_learnt", "You have learnt the Book of Cagliostro. You no longer need it on you", "Vous avez appris le Livre de Cagliostro. Vous n'avez plus besoin de l'avoir sur vous");
		add("message.mcu.book_known", "You already know this book. You can lend it", "Vous connaissez déjà ce livre. Vous pouvez le prêter");
		add("message.mcu.book_path", "Its powers belong to the mystic arts: learn those first", "Ses pouvoirs relèvent des arts mystiques : apprenez-les d'abord");
		add("message.mcu.book_level", "%s: waiting for level %s of the mystic arts", "%s : attend le niveau %s des arts mystiques");
		add("message.mcu.book_ready", "%s: ready", "%s : disponible");
		add("message.mcu.book_keys", "Choose their key in the skills screen", "Choisissez leur touche dans l'écran des compétences");
		add("message.mcu.book_nothing", "Nothing to go back to yet", "Rien où revenir pour l'instant");
		add("message.mcu.book_in_loop", "You are already in a loop", "Vous êtes déjà dans une boucle");
		add("message.mcu.book_loop", "The loop is closed: %s turns of %s seconds", "La boucle est fermée : %s tours de %s secondes");
		add("message.mcu.book_loop_over", "The loop is over", "La boucle est finie");
	}

	private static void mission(String id, String en, String fr, String enDescription, String frDescription, String... goals) {
		String key = "story.mcu.darkness." + id;
		add(key, en, fr);
		add(key + ".desc", enDescription, frDescription);
		for (int i = 0; i < goals.length; i += 2) add(key + ".goal." + (i / 2 + 1), goals[i], goals[i + 1]);
	}

	/** What Fury says: when he asks for it, when it is under way, when it is done. */
	private static void fury(String id, String enBrief, String frBrief, String enHint, String frHint, String enDone, String frDone) {
		String key = "story.mcu.darkness." + id;
		add(key + ".brief", enBrief, frBrief);
		add(key + ".hint", enHint, frHint);
		add(key + ".done", enDone, frDone);
	}

	private static void act4() {
		add("story.mcu.darkness", "Act 4: The Dark", "Acte 4 : Les ténèbres");

		mission("heimdall", "Heimdall's Call", "L'appel de Heimdall",
				"Asgard is asking for help, and Asgard never asks. To answer, stand under the open sky, crouch and look up: the Bifrost comes for you. Heimdall waits at the observatory, at the end of the rainbow bridge.",
				"Asgard demande de l'aide, et Asgard ne demande jamais. Pour répondre, placez-vous à ciel ouvert, accroupissez-vous et regardez vers le haut : le Bifrost vient vous chercher. Heimdall attend à l'observatoire, au bout du pont arc-en-ciel.",
				"Crouch and look up under the open sky, then speak to Heimdall", "S'accroupir et regarder le ciel à découvert, puis parler à Heimdall");
		fury("heimdall", "I got a call from a man who sees everything. He said one word: help. Take the Bifrost to Asgard and find out what frightens a god.",
				"J'ai reçu un appel d'un homme qui voit tout. Il a dit un mot : à l'aide. Prenez le Bifrost jusqu'en Asgard, et voyez ce qui effraie un dieu.",
				"Go outside, crouch, look straight up. He is watching, he will bring you there.", "Sortez, accroupissez-vous et regardez droit vers le ciel. Il vous observe, il vous fera venir.",
				"Her name is Hela, then. I will add her to the list.", "Elle s'appelle donc Hela. Je l'ajoute à la liste.");

		mission("bridge", "The Rainbow Bridge", "Le pont arc-en-ciel",
				"The dead of Asgard are getting up, and they walk to the observatory. Hold the bridge, and bring down the wolf that leads them.",
				"Les morts d'Asgard se relèvent et marchent sur l'observatoire. Tenez le pont, et abattez le loup qui les mène.",
				"Defeat Fenris", "Vaincre Fenris", "Hold the bridge until the end", "Tenir le pont jusqu'au bout");
		fury("bridge", "If the dead take the observatory, they can go anywhere. Here, for instance. Hold that bridge.",
				"Si les morts prennent l'observatoire, ils peuvent aller partout. Ici, par exemple. Tenez ce pont.",
				"The wolf comes with the last of them. Do not stay in front of its jaws.", "Le loup vient avec les derniers. Ne restez pas devant sa gueule.",
				"The bridge holds. Now go and tell her the visit is over.", "Le pont tient. Allez maintenant lui dire que la visite est terminée.");

		mission("hela", "The Goddess of Death", "La déesse de la mort",
				"Hela has taken the throne. She will not leave it because she is asked to.",
				"Hela a pris le trône. Elle ne le quittera pas parce qu'on le lui demande.",
				"Defeat Hela in the palace", "Vaincre Hela au palais");
		fury("hela", "She is in the palace, on a chair that is not hers. Watch the ground: her blades come out of it.",
				"Elle est au palais, sur un siège qui n'est pas le sien. Regardez le sol : ses lames en sortent.",
				"What you throw at her she catches. It comes back. Walk between her walls.", "Ce que vous lui lancez, elle l'attrape. Cela revient. Passez entre ses murs.",
				"Asgard thanks you. I only have more work.", "Asgard vous remercie. Moi, je n'ai que du travail en plus.");

		mission("sanctum", "The Sanctum", "Le Sanctum",
				"Kaecilius wants the Sanctums to fall: they are all that keeps the Dark Dimension out. He is coming for this one. Three anchors will hold his breach open: beat their guards, then break them.",
				"Kaecilius veut la chute des Sanctums : eux seuls tiennent la Dimension Noire à distance. Il vient pour celui-ci. Trois ancres tiendront sa brèche ouverte : battez leurs gardiens, puis brisez-les.",
				"Find the Sanctum", "Trouver le Sanctum", "Defeat zealots", "Vaincre des zélotes", "Break the three anchors of the breach", "Briser les trois ancres de la brèche");
		fury("sanctum", "People in robes keep something out of this world, and somebody in robes wants it in. Go to their Sanctum. They will attack when you get there. They always do.",
				"Des gens en robe tiennent quelque chose hors de ce monde, et quelqu'un en robe veut l'y faire entrer. Allez à leur Sanctum. On l'attaquera à votre arrivée. C'est toujours comme ça.",
				"If you left before the end, go back to the Sanctum: they will too.", "Si vous êtes parti avant la fin, retournez au Sanctum : eux aussi y retourneront.",
				"The walls had veins, you say. I will have somebody else look at that report.", "Les murs avaient des veines, dites-vous. Je ferai lire ce rapport par quelqu'un d'autre.");

		mission("kaecilius", "Through the Mirror", "De l'autre côté du miroir",
				"Kaecilius fled into the Mirror Dimension with the pages he stole. His rift is still open, beside the Sanctum: no magic is needed to walk through it.",
				"Kaecilius s'est enfui dans la Dimension Miroir avec les pages qu'il a volées. Sa faille est encore ouverte, près du Sanctum : nul besoin de magie pour la traverser.",
				"Walk through the rift by the Sanctum and defeat Kaecilius", "Traverser la faille près du Sanctum et vaincre Kaecilius");
		fury("kaecilius", "He went through a crack in the air. My people drew a circle around it and are pretending it is not there. Go after him.",
				"Il est passé par une fissure dans l'air. Mes gens ont tracé un cercle autour et font semblant de ne pas la voir. Suivez-le.",
				"The rift waits by the Sanctum. The other one, on the far side, brings you back.", "La faille attend près du Sanctum. L'autre, là-bas, vous ramène.",
				"So the pages speak of somebody bigger. They always do.", "Les pages parlent donc de quelqu'un de plus grand. C'est toujours pareil.");

		mission("dormammu", "Same Minute Again", "Encore la même minute",
				"Dormammu lives where no clock has ever run, and swallows whatever time leaks in. No weapon reaches him. Shut him in a single minute instead, and let him choke on it. Dying there costs nothing: the minute simply starts again.",
				"Dormammu vit là où aucune horloge n'a jamais tourné, et avale le temps qui s'y perd. Aucune arme ne l'atteint. Enfermez-le plutôt dans une seule minute, jusqu'à l'indigestion. Mourir n'y coûte rien : la minute recommence.",
				"Enter the Dark Dimension and wear Dormammu out", "Entrer dans la Dimension Noire et épuiser Dormammu", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("dormammu", "So he eats time. Serve him the same minute until he is sick of it. Take a watch with you, and do not trust it.",
				"Il mange donc du temps. Servez-lui la même minute jusqu'à l'écœurement. Emportez une montre, et ne vous y fiez pas.",
				"The pages open the way, and so does the rift by the Sanctum. Learn his blows, and walk through the green knots.", "Les pages ouvrent le chemin, la faille près du Sanctum aussi. Apprenez ses coups, et passez dans les nœuds verts.",
				"You were gone eleven minutes. You look like it was longer. Read the book.", "Vous êtes parti onze minutes. À vous voir, c'était plus long. Lisez le livre.");
	}
}
