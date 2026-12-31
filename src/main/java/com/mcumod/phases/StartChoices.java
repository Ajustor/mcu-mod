package com.mcumod.phases;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Which powers one may begin with. The others are won or made in the world; an ordinary human can always be chosen. */
public final class StartChoices {

	private static final Set<String> OPEN = Set.of(HeroProfile.IRON_MAN, SoldierAbilities.PATH, MysticAbilities.PATH, HulkAbilities.PATH, PantherAbilities.PATH);

	private StartChoices() {
	}

	/** Those of {@code paths} that are open, in the same order. @param every whether all of them are */
	public static List<String> open(Collection<String> paths, boolean every) {
		return paths.stream().filter(path -> every || OPEN.contains(path)).toList();
	}

	/** Whether that answer may be given: empty to stay human. */
	public static boolean allows(Collection<String> open, String path) {
		return path.isEmpty() || open.contains(path);
	}

	/** Whether the Mark I comes with the reactor: once, and only for whoever begins the game with it. */
	public static boolean withSuit(boolean begins, boolean hadReactor) {
		return begins && !hadReactor;
	}
}
