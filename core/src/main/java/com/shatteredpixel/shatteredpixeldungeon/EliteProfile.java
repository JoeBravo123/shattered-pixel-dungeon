package com.shatteredpixel.shatteredpixeldungeon;


/** Preferences only. No change to challenge flags, base weapon scores or actual drops. */
enum EliteProfile {
	// Rings (best first), then wands with a class bonus. Common control wands retain their base scores.
	WARRIOR("Furor Accuracy Might Haste Tenacity", "BlastWave LivingEarth Corrosion"),
	MAGE("Energy Haste Arcana Accuracy Furor", "Corrosion Disintegration Lightning Fireblast Frost"),
	ROGUE("Haste Energy Furor Accuracy Arcana", "BlastWave Regrowth Corrosion"),
	HUNTRESS("Sharpshooting Haste Arcana Accuracy Furor", ""),
	DUELIST("Accuracy Furor Haste Might Arcana", "BlastWave Frost Corrosion"),
	CLERIC("Energy Furor Accuracy Haste Might", "PrismaticLight LivingEarth BlastWave");

	private final String[] rings, wands;
	EliteProfile(String rings, String wands) {
		this.rings=rings.split(" ");
		this.wands=wands.split(" ");
	}
	static EliteProfile selected() { return valueOf(GamesInProgress.selectedClass.name()); }
	int ringPoints(String name) {
		for (int i=0;i<rings.length;i++) if (name.equals("RingOf"+rings[i])) {
			return i==0 ? 22 : i==1 ? 20 : i==2 ? 17 : 14;
		}
		return 0;
	}
	int wandBonus(String name) {
		for (String kind:wands) if (name.equals("WandOf"+kind)) return 4;
		return 0;
	}
}
