package com.shatteredpixel.shatteredpixeldungeon;

/** Fraction of a drop's score retained without a cleanse, not a proc probability. */
final class CurseRating {
	private CurseRating() {}

	static boolean cursed(String[] t) {
		return "true".equals(t[6]) || t[7].contains(".curses.");
	}
	static boolean supported(String[] t) {
		return t[1].contains(".armor.") || t[1].contains(".weapon.melee.")
				|| t[1].contains(".wands.") || t[1].contains(".rings.");
	}
	private static String type(String[] t) {
		if (t[1].contains(".rings.")) return "Ring";
		if (t[1].contains(".wands.")) return "Wand";
		if (!t[7].contains(".curses.")) return "Bound";
		return t[7].substring(t[7].lastIndexOf('.')+1);
	}

	static int raw(String[] t, int mask, EliteProfile profile) {
		boolean swarm=(mask & Challenges.SWARM_INTELLIGENCE)!=0;
		switch(type(t)) {
			case "Annoying": return swarm ? 30 : 50;
			case "Dazzling": return profile==EliteProfile.HUNTRESS || profile==EliteProfile.MAGE ? 40 : 55;
			case "Displacing": return 72;
			case "Explosive": return 40;
			case "Friendly": return 42;
			case "Polarized": return 65;
			case "Pressurized": return 70;
			case "Sacrificial": return 38;
			case "Wayward": return profile==EliteProfile.ROGUE ? 70 : 45;
			case "Wondrous": return 40;
			case "AntiEntropy": return 45;
			case "Bulk": return 78;
			case "Corrosion": return 45;
			case "Displacement": return swarm ? 43 : 55;
			case "Metabolism": return (mask & Challenges.NO_FOOD)!=0 ? 40 : 70;
			case "Multiplicity": return swarm ? 35 : 50;
			case "Overgrowth": return 68;
			case "Stench": return 48;
			// Stored for later. Only the immediate contribution is discounted.
			case "Ring": case "Wand": return 90;
			case "Bound": return 75;
			default: return 45;
		}
	}

	static int percent(int raw,int found,int scroll,int deadline) {
		if (raw==100 || scroll<=0 || scroll>deadline) return raw;
		int wait=Math.max(0,scroll-found);
		return Math.max(raw,wait==0 ? 100 : wait<=2 ? 95 : 85);
	}
	static int scale(int points,int percent) {
		return (points*percent+50)/100;
	}

	static String label(String[] t,boolean zh) {
		String key=type(t);
		if (key.equals("Ring")) return zh ? "咒戒" : "cursed ring";
		if (key.equals("Wand")) return zh ? "失控" : "uncontrolled";
		if (key.equals("Bound")) return zh ? "绑定" : "bound";
		if (!zh) return key;
		switch (key) {
			case "Annoying": return "喧闹";
			case "Dazzling": return "炫目";
			case "Displacing": return "转移";
			case "Explosive": return "易爆";
			case "Friendly": return "友善";
			case "Polarized": return "极化";
			case "Pressurized": return "激流";
			case "Sacrificial": return "血祭";
			case "Wayward": return "妄为";
			case "Wondrous": return "奇迹";
			case "AntiEntropy": return "反熵";
			case "Bulk": return "臃肿";
			case "Corrosion": return "腐蚀";
			case "Displacement": return "定相";
			case "Metabolism": return "代谢";
			case "Multiplicity": return "分身";
			case "Overgrowth": return "丛生";
			case "Stench": return "恶臭";
			default: return "诅咒";
		}
	}
}
