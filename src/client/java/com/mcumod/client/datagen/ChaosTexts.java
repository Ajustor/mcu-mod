package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.advancement;
import static com.mcumod.client.datagen.McuTranslations.item;
import static com.mcumod.client.datagen.McuTranslations.skill;

/** Texts of the path of Wanda Maximoff. */
final class ChaosTexts {

	private ChaosTexts() {
	}

	static void write() {
		add("hero_path.mcu.chaos", "Wanda", "Wanda");
		add("start.mcu.chaos.desc", "Chaos magic at your fingertips: lift, throw, shield, frighten. And glide on it.", "La magie du chaos au bout des doigts : soulever, lancer, protéger, effrayer. Et planer dessus.");
		add("start.mcu.chaos.where", "Carry Loki's scepter, its stone still in it, into a HYDRA laboratory. Hold right click until the end: it hurts. Be in full health.",
				"Portez le sceptre de Loki, sa pierre dedans, dans un laboratoire d'HYDRA. Maintenez le clic droit jusqu'au bout : cela fait mal. Soyez en pleine forme.");
		add("message.mcu.chaos.called", "The scepter answers the machines. Hold right click to let it in. It will hurt: be in full health.",
				"Le sceptre répond aux machines. Maintenez le clic droit pour le laisser entrer. Cela fera mal : soyez en pleine forme.");
		add("message.mcu.chaos.awake", "Chaos magic has woken up in you. Your hands glow red.", "La magie du chaos s'est éveillée en vous. Vos mains rougeoient.");
		add("message.mcu.chaos.escapes", "Chaos gets away from you!", "Le chaos vous échappe !");
		advancement("scarlet_witch", "No Strings on Me", "Sans attaches", "Survive Loki's scepter in a HYDRA laboratory", "Survivez au sceptre de Loki dans un laboratoire d'HYDRA");

		item("scarlet_witch_helmet", "Scarlet Witch's Tiara", "Tiare de la Sorcière rouge");
		item("scarlet_witch_chestplate", "Scarlet Witch's Coat", "Manteau de la Sorcière rouge");
		item("scarlet_witch_leggings", "Scarlet Witch's Trousers", "Pantalon de la Sorcière rouge");
		item("scarlet_witch_boots", "Scarlet Witch's Boots", "Bottes de la Sorcière rouge");

		skill("chaos_bolt", "Chaos Bolt", "Trait de chaos", "A ball of chaos magic that bursts: full damage where it strikes, half around", "Une boule de magie du chaos qui éclate : pleins dégâts où elle touche, la moitié autour");
		skill("chaos_grasp", "Telekinesis", "Télékinésie", "Hold: lift the creature, object or lit TNT you look at. Release: throw it. Whoever it hits is hurt too. Players are held for a second and a half only. Not bosses",
				"Maintenez : soulevez la créature, l'objet ou la TNT allumée que vous regardez. Relâchez : lancez-la. Qui la reçoit est blessé aussi. Un joueur n'est tenu qu'une seconde et demie. Pas les boss");
		skill("scarlet_glide", "Gliding", "Vol plané", "Jump twice to glide on chaos magic: slow fall, no fall damage, go where you like. Crouch to go down faster, jump twice again to stop. Uses mana",
				"Sautez deux fois pour planer sur la magie du chaos : chute lente, sans dégâts, allez où vous voulez. Accroupissez-vous pour descendre plus vite, sautez deux fois pour arrêter. Consomme du mana");
		skill("chaos_shield", "Scarlet Shield", "Bouclier écarlate", "Hold: a shield on all sides stops blows, shots and blasts. Each one costs mana, more when it is strong",
				"Maintenez : un bouclier de tous côtés arrête coups, tirs et explosions. Chacun coûte du mana, davantage s'il est fort");
		skill("scarlet_power", "Scarlet Power", "Puissance écarlate", "+15% chaos magic damage per rank", "+15 % de dégâts de magie du chaos par rang");
		skill("heavy_mind", "Strong Mind", "Esprit fort", "Telekinesis reaches 2 blocks further and holds 1 second longer, per rank", "La télékinésie porte 2 blocs plus loin et tient 1 seconde de plus, par rang");
		skill("chaos_dread", "Dread", "Effroi", "Those ahead see what they fear most: monsters run away or turn on each other for 7 seconds. Players see badly for 5 seconds, and stay in control. Not bosses",
				"Ceux devant vous voient leur pire peur : les monstres fuient ou se retournent les uns contre les autres pendant 7 secondes. Les joueurs voient trouble 5 secondes et restent maîtres d'eux. Pas les boss");
		skill("quiet_mind", "Quiet Mind", "Esprit calme", "-10% mana cost per rank", "-10 % de coût en mana par rang");

		skill("scarlet_witch", "The Scarlet Witch", "La Sorcière rouge", "+10% damage, and up to +50% more as chaos rises with each power. When it is full it gets away from you: a blast that hurts everyone, you too",
				"+10 % de dégâts, et jusqu'à +50 % de plus à mesure que le chaos monte à chaque pouvoir. Plein, il vous échappe : une déflagration qui blesse tout le monde, vous compris");
		skill("hex_storm", "Hex", "Maléfice", "Chaos tears everyone around you off the ground. Raises your chaos a lot", "Le chaos arrache du sol tous ceux qui vous entourent. Fait beaucoup monter votre chaos");
		skill("deeper_chaos", "Deeper Chaos", "Chaos profond", "Hex: +12% damage and 0.75 blocks of reach per rank", "Maléfice : +12 % de dégâts et 0,75 bloc de portée par rang");
		skill("unbound_chaos", "Unbound Chaos", "Chaos libéré", "The chaos that gets away from you no longer hurts you", "Le chaos qui vous échappe ne vous blesse plus");

		skill("scarlet_guardian", "The Guardian", "La Protectrice", "You would rather protect: your chaos magic deals 15% less damage", "Vous préférez protéger : votre magie du chaos fait 15 % de dégâts en moins");
		skill("scarlet_aegis", "Aegis", "Égide", "Heals you and your friends around, and gives absorption and resistance", "Vous soigne, vous et vos amis alentour, et donne absorption et résistance");
		skill("wide_aegis", "Wide Aegis", "Grande égide", "Aegis: 2 blocks of reach and 1.5 health more per rank", "Égide : 2 blocs de portée et 1,5 point de vie de plus par rang");
		skill("shared_shield", "Shared Shield", "Bouclier partagé", "Your shield also covers friends within 4.5 blocks. Their blows cost your mana", "Votre bouclier couvre aussi vos amis à moins de 4,5 blocs. Leurs coups coûtent votre mana");
	}
}
