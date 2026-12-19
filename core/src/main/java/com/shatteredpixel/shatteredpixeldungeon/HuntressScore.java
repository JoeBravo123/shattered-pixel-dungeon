package com.shatteredpixel.shatteredpixeldungeon;

/** Pure scoring of E3 report entries. Never instantiate items or touch the game's RNG. */
final class HuntressScore {
	static final int LAST = 19;
	static final int EARLY_MIN = 20, TOTAL_MIN = 45;
	private static final int ARMOR=0, MELEE=1, RING=2, WAND=3, TOOL=4;
	private final int[] early = new int[5], prison = new int[5];
	private final String[] earlyWhy = new String[5], prisonWhy = new String[5];
	private final int mask;
	private int aid, target;
	private int bowBonus, bowFloor;
	private String targetWhy;
	private HuntressScore(int mask) { this.mask = mask; }
	private boolean on(int flag) { return (mask & flag) != 0; }

	int early() { return sum(early) + aid + bowBonus; }
	int total() { return early() + Math.min(22, sum(prison)) + target; }
	boolean pass() { return early() >= EARLY_MIN && total() >= TOTAL_MIN; }
	private static int sum(int[] scores) {
		int s=0;
		for (int n : scores) s+=n;
		return s;
	}

	String explain(boolean zh) {
		StringBuilder s = new StringBuilder();
		s.append(zh ? "前四层 " : "F1–4 ").append(early()).append(" / ≥").append(EARLY_MIN)
				.append(zh ? "　总分 " : "  Total ").append(total()).append(" / ≥").append(TOTAL_MIN);
		for (String line : earlyWhy) if (line!=null) s.append("\n").append(line);
		if (aid>0) s.append(zh ? "\n早期补给 +" : "\nSupplies +").append(aid);
		if (bowBonus>0) s.append(zh ? "\n灵能弓附魔条件 F" : "\nBow resources F")
				.append(bowFloor).append(" +").append(bowBonus);
		if (sum(prison)>0) {
			s.append(zh ? "\n监狱 +" : "\nPrison +").append(Math.min(22,sum(prison)));
			for (String line : prisonWhy) if (line!=null) s.append("\n").append(line);
		}
		if (targetWhy!=null) s.append(zh ? "\n留卷 " : "\nInvest ").append(targetWhy);
		return s.toString();
	}

	static HuntressScore evaluate(String[][] floors, int mask, boolean zh) {
		// Ghost rewards are mutually exclusive. Compare both builds, never add them.
		HuntressScore weapon = new HuntressScore(mask), armor = new HuntressScore(mask);
		int[] str = new int[10];
		for (int f=1; f<=LAST; f++) {
			if (floors[f]==null) throw new IllegalArgumentException("Missing floor");
			if (f<=9) str[f]=f==1 ? 10 : str[f-1];
			for (String line : floors[f]) {
				if (line.startsWith("R|")) continue;
				String[] t = fields(line);
				if (f<=9 && t[1].endsWith(".PotionOfStrength") && accessible(t[3]))
					str[f]+=Integer.parseInt(t[4]);
			}
		}
		for (int f=1; f<=LAST; f++) for (String line : floors[f]) {
			if (line.startsWith("R|")) {
				if (f<=4 && line.endsWith(".WaterOfHealth")) {
					weapon.supply(5);
					armor.supply(5);
				}
				continue;
			}
			String[] t = fields(line);
			if (!accessible(t[3]) || t[6].equals("true") || t[7].contains(".curses.")) continue;
			boolean ghost=t[3].equals("GHOST"), protective=t[1].contains(".armor.");
			if (!ghost || !protective) weapon.item(f,t,str,zh);
			if (!ghost || protective) armor.item(f,t,str,zh);
		}
		weapon.bowResources(floors);
		armor.bowResources(floors);
		if (armor.pass()!=weapon.pass()) return armor.pass() ? armor : weapon;
		return armor.total()>weapon.total() ? armor : weapon;
	}

	// Score access to a roll, never predict or perform one. Only count loose
	// resources in the sewers, with no assumed conversion of other equipment.
	private void bowResources(String[][] floors) {
		int scrolls=0, crystals=0, stones=0;
		boolean lab=false;
		for (int f=1; f<=4; f++) {
			for (String line : floors[f]) {
				if (line.startsWith("R|")) {
					if (line.contains(".LaboratoryRoom|") || line.contains(".SecretLaboratoryRoom|")) lab=true;
					continue;
				}
				String[] t=fields(line);
				if (!accessible(t[3]) || t[6].equals("true")) continue;
				int n=Integer.parseInt(t[4]);
				if (t[1].endsWith(".ScrollOfUpgrade")) scrolls+=n;
				if (t[1].endsWith(".EnergyCrystal")) crystals+=n;
				if (t[1].endsWith(".StoneOfEnchantment")) stones+=n;
			}
			int rolls=lab ? Math.min(2,Math.min(scrolls,crystals/6)) : 0;
			int bonus=stones>0 ? 3 : 0;
			if (rolls>0) bonus+= (f<=3 ? 4 : 3) + (rolls==2 ? 2 : 0);
			else if (lab && scrolls>0 && crystals>=5 && f<=3) bonus++;
			bonus=Math.min(6,bonus);
			if (bonus>bowBonus) { bowBonus=bonus; bowFloor=f; }
		}
	}

	private static String[] fields(String line) {
		String[] t=line.split("\\|",-1);
		if (t.length!=8 || !t[0].equals("I") || t[1].isEmpty() ||
				!(t[6].equals("true") || t[6].equals("false")))
			throw new IllegalArgumentException("Invalid item report");
		return t;
	}

	private static boolean accessible(String source) {
		// Exclude shops, combat drops, sacrifices, crystal choices and remains.
		return source.equals("HEAP") || source.equals("CHEST") || source.equals("LOCKED_CHEST")
				|| source.equals("SKELETON") || source.equals("GHOST") || source.equals("WANDMAKER");
	}

	private void supply(int n) { aid=Math.min(8,aid+n); }

	private void item(int f, String[] t, int[] str, boolean zh) {
		String name=t[1].substring(t[1].lastIndexOf('.')+1);
		int plus=Integer.parseInt(t[5]);
		if (plus<0) return;
		if (f<=4 && name.equals("PotionOfHealing") && !on(Challenges.NO_HEALING))
			supply(4*Math.min(2,Integer.parseInt(t[4])));
		if (f<=4 && (name.equals("Pasty") || name.equals("MysteryMeat") || name.equals("MeatPie")))
			supply(on(Challenges.NO_FOOD) ? 3 : 1);

		int group, points, investment=0, tier=0;
		String label;
		switch(name) {
			case "LeatherArmor": tier=2; label="皮甲"; break;
			case "MailArmor": tier=3; label="链甲"; break;
			case "ScaleArmor": tier=4; label="鳞甲"; break;
			case "PlateArmor": tier=5; label="板甲"; break;
			case "HandAxe": case "Shortsword": case "Spear": case "Quarterstaff":
			case "Dirk": case "Sickle": tier=2; label="二阶武器"; break;
			case "Sword": case "Mace": case "Scimitar": case "RoundShield":
			case "Sai": case "Whip": tier=3; label="三阶武器"; break;
			case "Longsword": case "BattleAxe": case "Flail": case "RunicBlade":
			case "AssassinsBlade": case "Crossbow": case "Katana": tier=4; label="四阶武器"; break;
			case "Greatsword": case "WarHammer": case "Glaive": case "Greataxe":
			case "Greatshield": case "Gauntlet": case "WarScythe": tier=5; label="五阶武器"; break;
			default: label=null;
		}
		if (tier>0) {
			boolean armor=t[1].contains(".armor.");
			if (armor && on(Challenges.NO_ARMOR)) return;
			group=armor ? ARMOR : MELEE;
			if (tier==5) investment=6+Math.min(6,plus*3);
			points=(armor ? 8 : 5)+Math.min(3,plus)*(armor ? 5 : 4);
		} else {
			switch(name) {
				case "RingOfSharpshooting": label="神射"; points=22; investment=13; group=RING; break;
				case "RingOfHaste": label="极速"; points=20; investment=12; group=RING; break;
				case "RingOfFuror": label="狂怒"; points=14; investment=9; group=RING; break;
				case "RingOfWealth": label="财富"; points=9; investment=8; group=RING; break;
				case "RingOfMight": label="力量"; points=13; group=RING; break;
				case "WandOfBlastWave": label="冲击波"; points=20; group=WAND; break;
				case "WandOfCorrosion": label="酸蚀"; points=20; group=WAND; break;
				case "WandOfRegrowth": label="再生"; points=20; group=WAND; break;
				case "WandOfPrismaticLight": label="棱光"; points=on(Challenges.DARKNESS)?16:11; group=WAND; break;
				case "WandOfFrost": label="冰霜"; points=15; group=WAND; break;
				case "WandOfFireblast": label="焰浪"; points=14; group=WAND; break;
				case "WandOfLivingEarth": label="灵壤"; points=13; group=WAND; break;
				case "WandOfDisintegration": label="解离"; points=13; group=WAND; break;
				case "WandOfLightning": label="雷霆"; points=13; group=WAND; break;
				case "EtherealChains": label="锁链"; points=17; group=TOOL; break;
				case "TimekeepersHourglass": label="沙漏"; points=16; group=TOOL; break;
				case "HornOfPlenty": label="号角"; points=on(Challenges.NO_FOOD)?17:10; group=TOOL; break;
				default: return;
			}
			if (group!=TOOL) points+=Math.min(3,plus)*3;
		}
		String why="F"+f+" "+(zh ? label : name)+(plus>0 ? " +"+plus : "");
		if (t[3].equals("GHOST")) why+=zh ? " (幽灵)" : " (Ghost)";
		if (t[3].equals("WANDMAKER")) why+=zh ? " (杖匠)" : " (Wandmaker)";
		if (investment>0 && f>14) investment-=3;
		if (investment>target) { target=investment; targetWhy=why+"  +"+investment; }
		int usable=f;
		if (tier>0) {
			int req=8+2*tier-(int)(Math.sqrt(8*plus+1)-1)/2;
			if (name.equals("Greataxe")) req+=2;
			while (usable<=9 && str[usable]<req) usable++;
		}
		if (usable>9) return;
		if (usable>f) why+=zh ? " (F"+usable+"可用)" : " (use F"+usable+")";
		if (usable<=4) {
			points-=Math.max(0,usable-2)*2;
			if (points>early[group]) { early[group]=points; earlyWhy[group]=why; }
		} else {
			points=(points+1)/2;
			if (points>prison[group]) { prison[group]=points; prisonWhy[group]=why; }
		}
	}
}
