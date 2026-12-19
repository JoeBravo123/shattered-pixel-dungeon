package com.shatteredpixel.shatteredpixeldungeon;

import java.util.ArrayList;

/** Pure scoring of E3 report entries. Never instantiate items or touch the game's RNG. */
final class HuntressScore {
	static final int SEWERS=3, PRISON=8, LAST=13;
	static final int TOTAL_MIN = 80;
	private static final int ARMOR=0, MELEE=1, RING=2, WAND=3, TOOL=4;
	private final int[] early = new int[5], prison = new int[5];
	private final String[] earlyWhy = new String[5], prisonWhy = new String[5];
	private final int mask;
	private int aid, target, caveBonus;
	// Indices in equipment are one-based; zero means the slot is empty.
	private final ArrayList<String> equipment = new ArrayList<>();
	private final int[] worn = new int[4], wornPoints = new int[4];
	private int cavePick, targetPick, reforge, surplus;
	private final String[] gear = new String[4];
	private final int[] late = new int[5];
	private final String[] lateWhy = new String[5];
	private boolean ring, wand, ringBy8, wandBy8, complete;
	private boolean sharp, haste, arcana, furor, acid, blast, regrowth;
	private final ArrayList<Integer> enchanted = new ArrayList<>();
	private int depthPenalty, diversity;
	private String combo;
	private String wandChoice;
	private final int[] quality = new int[4];
	private String caveWhy;
	private int[] upgrades;
	private int bowBonus, bowFloor;
	private String targetWhy;
	private HuntressScore(int mask) { this.mask = mask; }
	private boolean on(int flag) { return (mask & flag) != 0; }

	int early() { return sum(early) + aid + bowBonus; }
	// One independently usable armor and melee weapon by each deadline.
	int gates() {
		if (gear[0]==null || gear[1]==null) return 0;
		if (gear[2]==null || gear[3]==null) return 1;
		return 2;
	}
	int total() {
		return Math.max(0,early() + Math.min(22,sum(prison)) + sum(late)
				+ target + caveBonus + 8*gates() + diversity + reforge
				+ (combo==null ? 0 : 5) - depthPenalty - surplus);
	}
	boolean hasSupport() { return ring || wand; }
	boolean pass() { return complete && gates()==2 && hasSupport() && total()>=TOTAL_MIN; }
	private static int sum(int[] scores) {
		int s=0;
		for (int n : scores) s+=n;
		return s;
	}

	String explain(boolean zh) {
		StringBuilder s = new StringBuilder();
		s.append(zh ? "总分 " : "Score ").append(total()).append(" / ≥").append(TOTAL_MIN);
		for (int i=0; i<4; i++) {
			if (i==0) s.append(zh ? "\n下水道 ≤3层" : "\nSewers ≤F3");
			if (i==2) s.append(zh ? "\n监狱 ≤8层" : "\nPrison ≤F8");
			s.append("\n").append(gear[i]==null ? "–" : gear[i]);
		}
		s.append(zh ? "\n矿洞 ≤13层 " : "\nCaves ≤F13 ").append(caveWhy==null ?
				(zh ? "未见优选甲" : "no preferred armor") : caveWhy);
		for (int i=RING; i<=TOOL; i++) {
			String pick=early[i]>=prison[i] ? earlyWhy[i] : prisonWhy[i];
			if (late[i]>0) pick=lateWhy[i];
			if (pick!=null) s.append("\n").append(pick);
		}
		if (wandChoice!=null && s.indexOf(wandChoice)<0) s.append("\n").append(wandChoice);
		if (diversity>0) s.append(zh ? "\n戒指＋法杖 +8" : "\nRing & wand +8");
		if (depthPenalty>0) s.append(zh ? "\n8层缺" : "\nF8 missing ")
				.append(!ringBy8 ? (zh ? "戒指" : "ring ") : "")
				.append(!wandBy8 ? (zh ? "法杖" : "wand") : "").append(" -").append(depthPenalty);
		if (combo!=null) s.append("\n").append(combo).append(" +5");
		if (reforge>0) s.append(zh ? "\n重铸潜力 +2" : "\nReforge potential +2");
		if (surplus>0) s.append(zh ? "\n冗余装备 -" : "\nSurplus -").append(surplus);
		if (targetWhy!=null) s.append(zh ? "\n留卷 " : "\nInvest ").append(targetWhy);
		if (bowBonus>0) s.append(zh ? "\n附魔条件 F" : "\nBow resources F").append(bowFloor);
		return s.toString();
	}

	static HuntressScore evaluate(String[][] floors, int mask, boolean zh) {
		return through(floors,mask,zh,LAST);
	}

	static HuntressScore through(String[][] floors, int mask, boolean zh, int last) {
		if (last!=SEWERS && last!=PRISON && last!=LAST) throw new IllegalArgumentException("Invalid checkpoint");
		// Collect once, then compare the feasible Ghost x Wandmaker choices.
		ArrayList<String[]> entries = new ArrayList<>();
		ArrayList<Integer> depths = new ArrayList<>();
		int makerCount=0;
		boolean ghost=false, well=false;
		int[] str = new int[LAST+1];
		int[] scrolls = new int[LAST+1];
		for (int f=1; f<=last; f++) {
			if (floors[f]==null) throw new IllegalArgumentException("Missing floor");
			str[f]=f==1 ? 10 : str[f-1];
			scrolls[f]=scrolls[f-1];
			for (String line : floors[f]) {
				if (line.startsWith("R|")) {
					if (f<=SEWERS && line.endsWith(".WaterOfHealth")) well=true;
					continue;
				}
				String[] t=fields(line);
				if (!accessible(t[3]) || t[6].equals("true") || t[7].contains(".curses.")) continue;
				if (t[1].endsWith(".ScrollOfUpgrade")) scrolls[f]+=Integer.parseInt(t[4]);
				if (t[1].endsWith(".PotionOfStrength")) str[f]+=Integer.parseInt(t[4]);
				if (t[3].equals("GHOST")) ghost=true;
				if (t[3].equals("WANDMAKER")) makerCount++;
				entries.add(t);
				depths.add(f);
			}
		}
		HuntressScore best=null;
		for (int g=0; g<(ghost?2:1); g++) {
			for (int w=0; w<Math.max(1,makerCount); w++) {
				HuntressScore candidate=new HuntressScore(mask);
				candidate.upgrades=scrolls;
				if (well) candidate.supply(5);
				int option=0;
				for (int i=0;i<entries.size();i++) {
					String[] t=entries.get(i);
					if (t[3].equals("GHOST") && t[1].contains(".armor.")!=(g==1)) continue;
					if (t[3].equals("WANDMAKER") && option++!=w) continue;
					candidate.item(depths.get(i),t,str,zh);
				}
				candidate.bowResources(floors);
				candidate.finish(last,zh);
				if (best==null || candidate.betterThan(best)) best=candidate;
			}
		}
		return best;
	}

	private boolean betterThan(HuntressScore other) {
		if (gates()!=other.gates()) return gates()>other.gates();
		if (pass()!=other.pass()) return pass();
		if (hasSupport()!=other.hasSupport()) return hasSupport();
		return total()>other.total();
	}

	// Score access to a roll, never predict or perform one. Only count loose
	// resources in the sewers, with no assumed conversion of other equipment.
	private void bowResources(String[][] floors) {
		int scrolls=0, crystals=0, stones=0;
		boolean lab=false;
		for (int f=1; f<=SEWERS; f++) {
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
			if (rolls>0) bonus+= 4 + (rolls==2 ? 2 : 0);
			else if (lab && scrolls>0 && crystals>=5) bonus++;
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

	private void supply(int n) { aid=Math.min(5,aid+n); }

	private void record(int slot,int value,int points,String why) {
		if (value>quality[slot] || (value==quality[slot] && points>wornPoints[slot])) {
			quality[slot]=value;
			wornPoints[slot]=points;
			worn[slot]=equipment.size();
			gear[slot]=why;
		}
	}

	private boolean kept(int id) {
		return id==cavePick || id==targetPick || id==worn[0] || id==worn[1] || id==worn[2] || id==worn[3];
	}

	private void finish(int last,boolean zh) {
		complete=last==LAST;
		// Value the best early loadout, then only the increase over that loadout.
		// Armor uses min+max base DR; melee uses two grade steps per tier.
		for (int group=ARMOR; group<=MELEE; group++) {
			early[group]=wornPoints[group];
			int gain=quality[group+2]-quality[group];
			if (gain>0) prison[group]=Math.min((wornPoints[group+2]+1)/2,gain*(group==ARMOR?2:3));
		}
		// Do not pay for another copy of the same support role every region.
		for (int group=RING; group<=WAND; group++) {
			if (early[group]>=prison[group]) prison[group]=0;
			else early[group]=0;
			if (late[group]<=Math.max(early[group],prison[group])) late[group]=0;
			else early[group]=prison[group]=0;
		}
		if (last>=PRISON) depthPenalty=(ringBy8?0:5)+(wandBy8?0:5);
		if (!complete) return;
		diversity=ring && wand ? 8 : 0;
		// Count real extras once, excluding the loadout and a possible donor
		// of exactly the same class as a retained late-game item.
		int extras=0;
		for (int i=1;i<=equipment.size();i++) {
			if (kept(i)) continue;
			String cls=equipment.get(i-1);
			if (reforge==0 && ((cavePick>0 && cls.equals(equipment.get(cavePick-1)))
					|| (targetPick>0 && cls.equals(equipment.get(targetPick-1))))) {
				reforge=2;
			} else extras++;
		}
		surplus=Math.min(3,Math.max(0,extras-2));
		// At most one pair bonus. A single wand cannot be both quest options.
		if (acid && blast) combo=zh ? "酸蚀＋冲击波" : "Corrosion + Blast Wave";
		else if (acid && regrowth) combo=zh ? "酸蚀＋再生" : "Corrosion + Regrowth";
		else if (sharp && haste) combo=zh ? "神射＋极速" : "Sharpshooting + Haste";
		else if (sharp && furor) combo=zh ? "神射＋狂怒" : "Sharpshooting + Furor";
		else if (blast && haste) combo=zh ? "冲击波＋极速" : "Blast Wave + Haste";
		else if (arcana) for (int id : enchanted) {
			if (kept(id) && id!=targetPick) {
				combo=zh ? "奥术＋附魔装备" : "Arcana + enchantment";
				break;
			}
		}
	}

	private static boolean strongEffect(String effect) {
		switch (effect.substring(effect.lastIndexOf('.')+1)) {
			case "Blazing": case "Elastic": case "Eldritch": case "Grim": case "Projecting":
			case "AntiMagic": case "Thorns": case "Swiftness": case "Repulsion": return true;
			default: return false;
		}
	}

	private void item(int f, String[] t, int[] str, boolean zh) {
		String name=t[1].substring(t[1].lastIndexOf('.')+1);
		int plus=Integer.parseInt(t[5]);
		if (plus<0) return;
		if (f<=SEWERS && name.equals("PotionOfHealing") && !on(Challenges.NO_HEALING))
			supply(4*Math.min(2,Integer.parseInt(t[4])));
		if (f<=SEWERS && (name.equals("Pasty") || name.equals("MysteryMeat") || name.equals("MeatPie")))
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
			equipment.add(t[1]);
			if (strongEffect(t[7])) enchanted.add(equipment.size());
			if (tier==5 && !armor) investment=6+Math.min(6,plus*3);
			points=(armor ? 8 : 5)+Math.min(3,plus)*(armor ? 5 : 4);
		} else {
			switch(name) {
				case "RingOfSharpshooting": label="神射"; points=22; investment=13; group=RING; break;
				case "RingOfHaste": label="极速"; points=20; investment=12; group=RING; break;
				case "RingOfArcana": label="奥术"; points=17; investment=10; group=RING; break;
				case "RingOfAccuracy": label="精准"; points=14; investment=8; group=RING; break;
				case "RingOfFuror": label="狂怒"; points=14; investment=8; group=RING; break;
				case "RingOfWealth": label="财富"; points=7; investment=4; group=RING; break;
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
		if (investment>target) {
			target=investment;
			targetWhy=why+"  +"+investment;
			targetPick=group==MELEE ? equipment.size() : 0;
		}
		if (group==RING || group==WAND) {
			if (group==RING && (name.equals("RingOfSharpshooting") || name.equals("RingOfHaste")
					|| name.equals("RingOfArcana") || name.equals("RingOfAccuracy") || name.equals("RingOfFuror"))) {
				ring=true;
				if (f<=PRISON) ringBy8=true;
				sharp |= name.equals("RingOfSharpshooting");
				haste |= name.equals("RingOfHaste");
				arcana |= name.equals("RingOfArcana");
				furor |= name.equals("RingOfFuror");
			} else if (group==WAND) {
				wand=true;
				if (f<=PRISON) wandBy8=true;
				acid |= name.equals("WandOfCorrosion");
				blast |= name.equals("WandOfBlastWave");
				regrowth |= name.equals("WandOfRegrowth");
				if (t[3].equals("WANDMAKER")) wandChoice=why;
			}
			if (f>PRISON && (points+2)/3>late[group]) {
				late[group]=(points+2)/3;
				lateWhy[group]=why;
			}
		}
		int usable=f;
		if (tier>0) {
			int req=8+2*tier-(int)(Math.sqrt(8*plus+1)-1)/2;
			if (name.equals("Greataxe")) req+=2;
			while (usable<=LAST && str[usable]<req) usable++;
		}
		if (tier>0 && f<=LAST && group==ARMOR) {
			int bonus=0;
			String plan=why;
			if (tier==5) {
				// Spend leftover scrolls only on plate. Reserve two rolls for the bow.
				// At 15 strength plate needs +6. Don't borrow F14 resources.
				int gap=Math.max(0,18-str[LAST]);
				int goal=gap*(gap+1)/2;
				int need=Math.max(0,goal-plus);
				if (need==0 || upgrades[LAST]>=need+2) {
					bonus=plus>=1 ? 18+Math.min(4,2*(plus-1)) : 11;
					if (need>0) plan+=" → +"+goal+(zh ? " 需"+need+"卷" : " ("+need+" scrolls)");
				}
			} else if (usable<=LAST && plus>=1 && tier>=3) {
				int maxDR=tier*(2+plus);
				if (maxDR>=15) bonus=13;
				else if (tier==4) bonus=6;
			}
			if (bonus>caveBonus) { caveBonus=bonus; caveWhy=plan; cavePick=equipment.size(); }
		}
		if (usable>PRISON) return;
		if (usable>f) why+=zh ? " (F"+usable+"可用)" : " (use F"+usable+")";
		if (tier>0) {
			if (plus<1) return;
			// +3 leather has 3–10 DR, +1 mail 1–9. A +3 T2 weapon
			// is our conservative carry-over proxy for a +1 T3.
			int value=group==ARMOR ? tier*(2+plus)+plus : 2*tier+plus;
			if (usable<=SEWERS) record(group,value,points-2*Math.max(0,usable-2),why);
			if (tier>=3 || plus>=3) record(group+2,value,points,why);
			return;
		}
		if (usable<=SEWERS) {
			points-=Math.max(0,usable-2)*2;
			if (points>early[group]) { early[group]=points; earlyWhy[group]=why; }
		} else {
			points=(points+1)/2;
			if (points>prison[group]) { prison[group]=points; prisonWhy[group]=why; }
		}
	}
}
