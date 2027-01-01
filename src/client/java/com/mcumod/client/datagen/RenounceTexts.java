package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** What is said to whoever is about to give a power up. */
final class RenounceTexts {

	private RenounceTexts() {
	}

	static void write() {
		add("screen.mcu.renounce", "Give up", "Renoncer");
		add("screen.mcu.renounce_tip", "Give this power up. You will be asked first", "Renoncer à ce pouvoir. Vous devrez confirmer");
		add("screen.mcu.renounce_ask", "Give this power up?", "Renoncer à ce pouvoir ?");
		add("screen.mcu.renounce_goes", "It leaves you, and all it was doing stops.", "Il vous quitte, et tout ce qu'il faisait s'arrête.");
		add("screen.mcu.renounce_kept", "Level, points and skills learned are kept: they come back with it.", "Niveau, points et compétences apprises sont gardés : ils reviennent avec lui.");
		add("screen.mcu.renounce_items", "Your items stay yours.", "Vos objets restent à vous.");
		add("screen.mcu.renounce_again", "To have it again: %s", "Pour le retrouver : %s");

		power("iron_man", "put an arc reactor back in your chest.", "remettez un réacteur Arc dans votre poitrine.",
				"Your items stay yours: the reactor leaves your chest for your inventory.", "Vos objets restent à vous : le réacteur quitte votre poitrine pour votre inventaire.");
		power("soldier", "drink another Super Soldier Serum.", "buvez un autre sérum du super-soldat.");
		power("red_skull", "drink another Flawed Serum. Beat Red Skull again, or go and see him once HYDRA trusts you with everything.",
				"buvez un autre sérum imparfait. Battez de nouveau Crâne Rouge, ou allez le voir quand HYDRA vous fait toute confiance.");
		power("winter_soldier", "drink another Winter Serum. Ask Bucky Barnes at a S.H.I.E.L.D. outpost, or Zemo if you serve HYDRA.",
				"buvez un autre sérum de l'hiver. Demandez à Bucky Barnes dans un avant-poste du S.H.I.E.L.D., ou à Zemo si vous servez HYDRA.");
		power("thor", "right-click with one of his weapons in hand, or lift it off the ground.", "faites un clic droit avec une de ses armes en main, ou soulevez-la du sol.",
				"Your items stay yours: his weapons are only weapons until you take them up again.", "Vos objets restent à vous : ses armes ne sont que des armes tant que vous ne les reprenez pas.");
		power("hulk", "drink another Gamma Serum.", "buvez un autre sérum gamma.");
		power("mystic", "use a Sling Ring, or put it on again.", "utilisez un anneau de lancement, ou portez-le de nouveau.",
				"Your items stay yours: the ring you wear goes to your inventory.", "Vos objets restent à vous : l'anneau que vous portez va dans votre inventaire.");
		power("agent", "use a S.H.I.E.L.D. Badge, or put it on again.", "utilisez un insigne du S.H.I.E.L.D., ou portez-le de nouveau.",
				"Your items stay yours: the badge you wear goes to your inventory.", "Vos objets restent à vous : l'insigne que vous portez va dans votre inventaire.");
		power("panther", "drink another Heart-Shaped Herb Elixir.", "buvez un autre élixir d'herbe-cœur.");
		power("spider", "open another jar and be bitten again.", "ouvrez un autre bocal et laissez-vous mordre.");
		power("ant_man", "put the chestplate of Ant-Man or the Wasp on again.", "remettez le plastron d'Ant-Man ou de la Guêpe.",
				"Your items stay yours: the chestplate goes to your inventory.", "Vos objets restent à vous : le plastron va dans votre inventaire.");
		power("octopus", "wear the arms on your back again.", "portez de nouveau les bras dans le dos.",
				"Your items stay yours: the arms go to your inventory.", "Vos objets restent à vous : les bras vont dans votre inventaire.");
		power("falcon", "wear the wings on your back again.", "portez de nouveau les ailes dans le dos.",
				"Your items stay yours: the wings go to your inventory.", "Vos objets restent à vous : les ailes vont dans votre inventaire.");
		power("chaos", "hold on to Loki's scepter again in a HYDRA laboratory, its stone in it.", "tenez de nouveau le sceptre de Loki, sa pierre dedans, dans un laboratoire d'HYDRA.");
		power("cosmic", "build another light-speed engine, and live through its burst.", "fabriquez un autre moteur à vitesse lumière, et survivez à son explosion.");
		power("loki", "beat Loki again at the top of a glass tower, and read what he leaves.", "battez de nouveau Loki en haut d'une tour de verre, et lisez ce qu'il laisse.");

		not("fighting", "Not while fighting: wait ten seconds after the last blow", "Pas en plein combat : attendez dix secondes après le dernier coup");
		not("astral", "Not out of your body: go back to it first", "Pas hors de votre corps : regagnez-le d'abord");
		not("synthetic", "Not in this body: go back to your own first", "Pas dans ce corps : retrouvez d'abord le vôtre");
		not("mirror", "Not here: only this power opens the way out of the Mirror Dimension", "Pas ici : seul ce pouvoir ouvre la sortie de la dimension miroir");
		not("held", "Not while something holds you", "Pas tant que quelque chose vous tient");
		not("riding", "Get off what carries you first", "Descendez d'abord de ce qui vous porte");
		not("carrying", "Put down whoever you carry first", "Déposez d'abord qui vous portez");
		not("arriving", "A suit is closing on you: wait until it is done", "Une armure se referme sur vous : attendez la fin");
		not("suit", "Take your suit off first: it runs on that reactor", "Retirez d'abord votre armure : elle marche avec ce réacteur");
		not("air", "Not in the air: land first", "Pas en l'air : posez-vous d'abord");
		add("message.mcu.renounce_none", "%s does not have this power: %s", "%s n'a pas ce pouvoir : %s");
	}

	private static void power(String id, String en, String fr) {
		add("renounce.mcu." + id, en, fr);
	}

	private static void power(String id, String en, String fr, String enItems, String frItems) {
		power(id, en, fr);
		add("renounce.mcu." + id + ".items", enItems, frItems);
	}

	private static void not(String why, String en, String fr) {
		add("screen.mcu.renounce_not." + why, en, fr);
	}
}
