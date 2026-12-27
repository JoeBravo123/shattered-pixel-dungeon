package com.shatteredpixel.shatteredpixeldungeon;

import java.util.ArrayList;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon.Enchantment;

/** Score a single feasible reward path. Bow forecasts use an isolated RNG scope. */
final class HuntressScore {
	static final int SEWERS=3, PRISON=8, CAVES=13, LAST=16;
	final int minimum;
	private static final int ARMOR=0, MELEE=1, RING=2, WAND=3, TOOL=4;
	private final int[] early = new int[5], prison = new int[5];
	private final String[] earlyWhy = new String[5], prisonWhy = new String[5];
	private final int mask;
	private final EliteProfile profile;
	private boolean detailed;
	private String ghostHint="", ghostKey="", ghostReason="";
	private int ghostId, ghostTier;
	private final int[] substituteFloor={99,99};
	private final String[] substitute=new String[2];
	private int[] rewardQuality;
	private String ghostLabel;
	String ghostHint() { return ghostHint; }
	String ghostKey() { return ghostKey; }
	private final int[] ready={99,99,99,99};
	private int timing, comboPoints, bowPoints, reserve, spare, plateNeed, plateLevel, plateId;
	private String plateWhy, bowWhy;
	private boolean energy, accuracy, might, boostedWand, classWand;
	private String boostedType, favoredType;
	private int aid, target, caveBonus, platePercent=100;
	private final ArrayList<String> stashed=new ArrayList<>();
	private final ArrayList<Integer> scrollFloors=new ArrayList<>();
	private final ArrayList<Integer> bound=new ArrayList<>();
	private final ArrayList<String> cleanses=new ArrayList<>();
	private ArrayList<Integer> wells;
	private String[] wornAtWell;
	private int drinkTargets;
	private boolean[] ringAtWell;
	private boolean needsMisc;

	boolean hasHealthWell() { return !wells.isEmpty(); }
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
	private final ArrayList<String> conditionalPicks=new ArrayList<>();
	private String chestAdvice="";
	private int[] purifyStock;
	private String combo;
	private String wandChoice;
	private final int[] quality = new int[4];
	private String caveWhy;
	private int[] upgrades;
	private int bowBonus, bowFloor;
	private String targetWhy;
	private HuntressScore(int mask,EliteProfile profile,int minimum) { this.minimum=minimum; this.mask=mask; this.profile=profile; }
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
				+ timing + comboPoints + bowPoints + spare - depthPenalty - surplus);
	}
	private String artifact;
	boolean caveReady() { return hasSupport() && artifact!=null; }

	private static String artifactName(String type,boolean zh) {
		if (type.endsWith(".artifacts.EtherealChains")) return zh ? "锁链" : "Chains";
		if (type.endsWith(".artifacts.TimekeepersHourglass")) return zh ? "沙漏" : "Hourglass";
		if (type.endsWith(".artifacts.SandalsOfNature")) return zh ? "自然之履" : "Sandals of Nature";
		return null;
	}

	boolean hasSupport() { return ring || wand; }
	boolean hasPlate() { return plateId!=0; }
	boolean strongPair() { return (ring && wand) || combo!=null || (bowPoints>=10 && hasSupport()); }
	boolean pass() { return complete && gates()==2 && caveReady() && hasPlate()
			&& strongPair() && total()>=minimum; }
	private static int sum(int[] scores) {
		int s=0;
		for (int n : scores) s+=n;
		return s;
	}

	String explain(boolean zh) {
		StringBuilder s = new StringBuilder();
		s.append(zh ? "总分 " : "Score ").append(total()).append(zh ? "  ·  门槛 " : "  ·  Min ").append(minimum);
		if (artifact!=null) s.append(zh ? "\n_13层内神器_ " : "\n_Artifact by F13_ ").append(artifact);
		if (!ghostHint.isEmpty()) s.append("\n\n_").append(ghostHint).append("_\n").append(ghostReason).append("\n");
		if (!chestAdvice.isEmpty()) s.append(chestAdvice);
		if (hasHealthWell()) {
			s.append(zh ? "\n_饮泉回血，恢复饱食度_" : "\n_Health wells · drink for health and satiety_");
			for (int i=0;i<wells.size();i++) {
				s.append("\nF").append(wells.get(i)).append(zh ? " 生命之泉" : " health well");
				if (wornAtWell[i]!=null) s.append(zh ? " · 先穿戴再饮用解咒\n" : " · Equip before drinking to cleanse\n").append(wornAtWell[i]);
				else s.append(zh ? " · 受伤或饥饿时饮用" : " · Drink when hurt or hungry");
			}
			if (needsMisc) s.append(zh ? "\n双戒需空出杂物栏。" : "\nTwo rings require the misc slot.");
		}
		if (purifyStock!=null) {
			String shops="";
			for (int f=1;f<=LAST;f++) if (purifyStock[LAST+f]>0)
				shops+=" F"+f+"×"+purifyStock[LAST+f];
			if (!shops.isEmpty()) s.append(zh ? "\n商店祛邪卷（需金币）" : "\nShop cleanse scrolls (need gold)").append(shops);
		}
		if (!cleanses.isEmpty()) {
			s.append(zh ? "\n_祛邪卷分配_" : "\n_Cleanse plan_");
			for (String choice:cleanses) s.append("\n").append(choice);
		}
		for (int i=0; i<4; i++) {
			if (i==0) s.append(zh ? "\n_下水道 ≤3层_" : "\n_Sewers ≤F3_");
			if (i==2) s.append(zh ? "\n_监狱 ≤8层_" : "\n_Prison ≤F8_");
			s.append("\n").append(gear[i]==null ? "–" : gear[i]);
		}
		s.append(zh ? "\n_矿洞 ≤13层_ " : "\n_Caves ≤F13_ ").append(caveWhy==null ?
				(zh ? "未见优选甲" : "no preferred armor") : caveWhy);
		if (plateWhy!=null) {
			if (caveWhy==null || !caveWhy.startsWith(plateWhy))
				s.append(zh ? "\n天然板甲 " : "\nNatural plate ").append(plateWhy);
			s.append(zh ? "\nF16 升级卷 " : "\nF16 upgrades ").append(upgrades[LAST])
				.append(zh ? " · 弓留" : " · bow ").append(reserve)
				.append(zh ? " · 穿甲需" : " · plate ").append(plateNeed);
			int balance=upgrades[LAST]-reserve-plateNeed;
			s.append(balance>=0 ? (zh ? " · 余" : " · left ") : (zh ? " · 缺" : " · short ")).append(Math.abs(balance));
		}
		if (timing>0) s.append(zh ? "\n提前成型 +" : "\nEarly gear +").append(timing);
		for (int i=RING; i<=TOOL; i++) {
			String pick=early[i]>=prison[i] ? earlyWhy[i] : prisonWhy[i];
			if (late[i]>0) pick=lateWhy[i];
			if (pick!=null && !pick.equals(artifact)) s.append("\n").append(pick);
		}
		if (wandChoice!=null && s.indexOf(wandChoice)<0) s.append("\n").append(wandChoice);
		for (String held:stashed) if (s.indexOf(held)<0) s.append("\n").append(held);
		for (String pick:conditionalPicks) if (s.indexOf(pick)<0) s.append("\n").append(pick);
		if (diversity>0) s.append(zh ? "\n13层内优选戒指＋法杖 +" : "\nPreferred ring & wand by F13 +").append(diversity);

		if (depthPenalty>0) s.append(zh ? "\n8层内缺优选" : "\nBy F8 missing preferred ")
				.append(!ringBy8 ? (zh ? "戒指" : "ring ") : "")
				.append(!wandBy8 ? (zh ? (ringBy8 ? "法杖" : "、法杖") : "wand") : "").append(" -").append(depthPenalty);
		if (combo!=null) s.append("\n").append(combo).append(" +").append(comboPoints);
		if (reforge>0) s.append(zh ? "\n重铸潜力 +2" : "\nReforge potential +2");
		if (surplus>0) s.append(zh ? "\n冗余装备 -" : "\nSurplus -").append(surplus);
		if (targetWhy!=null) s.append(zh ? "\n留卷 " : "\nInvest ").append(targetWhy);
		if (bowWhy!=null) s.append("\n").append(bowWhy);
		if (!stashed.isEmpty()) s.append(zh ? "\n待祛邪的戒指、法杖先留包。" : "\nKeep pending rings and wands in the bag.");
		if (!bound.isEmpty()) for (int id:bound) if (kept(id)) {
			s.append(zh ? "\n穿戴诅咒装备后可能无法换装。" : "\nCursed gear can prevent swaps.");
			break;
		}
		if (bowBonus>0) s.append(zh ? "\n附魔条件 F" : "\nBow resources F").append(bowFloor);
		return s.toString();
	}

	static HuntressScore evaluate(String[][] floors, int mask, boolean zh) {
		return through(floors,mask,zh,LAST);
	}

	static HuntressScore through(String[][] floors, int mask, boolean zh, int last) {
		return through(floors,mask,zh,last,EliteProfile.selected(),HuntressSearch.minimumScore());
	}

	static HuntressScore through(String[][] floors,int mask,boolean zh,int last,EliteProfile profile,int minimum) {
		if (last!=SEWERS && last!=PRISON && last!=CAVES && last!=LAST) throw new IllegalArgumentException("Invalid checkpoint");
		return chooseChests(floors,mask,zh,last,profile,minimum,1);
	}

	// CrystalVaultRoom puts one prize in each chest and supplies one key.
	// A CrystalMimic is a separate combat reward. Branch before all scoring,
	// including synergies, scroll assignments and quest recommendations.
	private static HuntressScore chooseChests(String[][] floors,int mask,boolean zh,int last,EliteProfile profile,int minimum,int start) {
		for (int f=start;f<=last;f++) {
			if (floors[f]==null) throw new IllegalArgumentException("Missing floor");
			int count=0;
			for (String row:floors[f]) if (row.contains("|CRYSTAL_CHEST|")) count++;
			if (count<2) continue;
			String[][] branch=floors.clone();
			HuntressScore best=null;
			for (int k=0;k<floors[f].length;k++) {
				String choice=floors[f][k];
				if (!choice.contains("|CRYSTAL_CHEST|")) continue;
				String[] selected=new String[floors[f].length-count+1];
				int index=0;
				for (int j=0;j<floors[f].length;j++) {
					if (j==k || !floors[f][j].contains("|CRYSTAL_CHEST|")) selected[index++]=floors[f][j];
				}
				branch[f]=selected;
				HuntressScore trial=chooseChests(branch,mask,zh,last,profile,minimum,f+1);
				if (best==null || trial.betterThan(best)) {
					best=trial;
					if (last==LAST) {
						String[] item=fields(choice);
						best.chestAdvice="\nF"+f+(zh ? " 水晶箱二选一 · 计入" : " Crystal choice · counted ")
								+RunSeedReport.label(item[1])+(Integer.parseInt(item[5])>0 ? " +"+item[5] : "")+best.chestAdvice;
					}
				}
			}
			return best;
		}
		// Collect once, then compare the feasible Ghost x Wandmaker choices.
		ArrayList<String[]> entries = new ArrayList<>();
		ArrayList<Integer> depths = new ArrayList<>();
		int makerCount=0;
		boolean ghost=false;
		ArrayList<Integer> wells=new ArrayList<>();
		String[] ghostItems=new String[2];
		int[] rewardQuality=new int[2];
		int[] str = new int[LAST+1];
		int[] scrolls = new int[LAST+1];
		// 1..LAST are drops, LAST+1..2*LAST are actual shop stock.
		int[] purify=new int[2*LAST+1];
		for (int f=1; f<=last; f++) {
			if (floors[f]==null) throw new IllegalArgumentException("Missing floor");
			str[f]=f==1 ? 10 : str[f-1];
			scrolls[f]=scrolls[f-1];
			for (int row=0;row<floors[f].length;row++) {
				String line=floors[f][row];
				if (line.startsWith("R|")) {
					if (line.endsWith(".WaterOfHealth") && (line.contains(".MagicWellRoom|") || line.contains(".SecretWellRoom|"))) {
						// A room can only be drunk once, even if a snapshot repeats its entry.
						boolean duplicate=false;
						for (int j=0;j<row;j++) if (line.equals(floors[f][j])) { duplicate=true; break; }
						if (!duplicate) wells.add(f);
					}
					continue;
				}
				String[] t=fields(line);
				if (!accessible(t[3])) continue;
				boolean cursed=CurseRating.cursed(t);
				if (cursed && !CurseRating.supported(t) && artifactName(t[1],zh)==null) continue;
				if (t[1].endsWith(".ScrollOfRemoveCurse")) {
					purify[t[3].equals("FOR_SALE") ? LAST+f : f]+=Integer.parseInt(t[4]);
					continue;
				}
				if (t[1].endsWith(".ScrollOfUpgrade")) scrolls[f]+=Integer.parseInt(t[4]);
				if (t[1].endsWith(".PotionOfStrength")) str[f]+=Integer.parseInt(t[4]);
				// Late floors can supply plate and its budget, never satisfy an earlier gate.
				if (f>CAVES && !t[1].endsWith(".armor.PlateArmor")) continue;
				if (t[3].equals("GHOST")) {
					ghost=true;
					int index=t[1].contains(".armor.") ? 1 : 0;
					ghostItems[index]=t[1]+"|"+t[5]+"|"+t[7];
				}
				if (t[3].equals("WANDMAKER")) makerCount++;
				entries.add(t);
				depths.add(f);
			}
		}
		HuntressScore best=null;
		HuntressScore[] paths=new HuntressScore[2];
		if (ghost && last==LAST) {
			for (String[] t:entries) if (t[3].equals("GHOST")) {
				int group=t[1].contains(".armor.") ? ARMOR : MELEE;
				int tier=equipmentTier(t[1].substring(t[1].lastIndexOf('.')+1));
				rewardQuality[group]=grade(group,tier,Integer.parseInt(t[5]));
			}
		}
		for (int g=0; g<(ghost?2:1); g++) {
			for (int w=0; w<Math.max(1,makerCount); w++) {
				Route route=new Route(mask,profile,zh,last,minimum,wells,rewardQuality,scrolls,str);
				int option=0;
				for (int i=0;i<entries.size();i++) {
					String[] t=entries.get(i);
					if (t[3].equals("GHOST") && t[1].contains(".armor.")!=(g==1)) continue;
					if (t[3].equals("WANDMAKER") && option++!=w) continue;
					route.add(depths.get(i),t);
				}
				HuntressScore candidate=route.rate(floors,purify);
				candidate.purifyStock=purify;
				if (paths[g]==null || candidate.betterThan(paths[g])) paths[g]=candidate;
				if (best==null || candidate.betterThan(best)) best=candidate;
			}
		}
		if (last==LAST && ghostItems[0]!=null && ghostItems[1]!=null && best.pass()) {
			HuntressScore weapon=paths[0], armor=paths[1];
			boolean tie=weapon.pass() && armor.pass() && weapon.total()==armor.total();
			// Equal scores: prefer the piece without an accessible replacement, then the one used by the plan.
			if (tie) {
				if ((armor.substitute[ARMOR]==null)!=(weapon.substitute[MELEE]==null))
					best=armor.substitute[ARMOR]==null ? armor : weapon;
				else if (armor.usesGhost()!=weapon.usesGhost()) best=armor.usesGhost() ? armor : weapon;
				else if (armor.ghostTier>weapon.ghostTier) best=armor;
			}
			best.describeGhost(best==armor, best==armor ? weapon : armor, ghostItems, tie, zh);
		}
		return best;
	}

	// Allocate actual scrolls in floor order within one legal pair of quest choices.
	// At each step take the largest improvement to the whole build. A scroll may
	// be saved for a later drop, but it cannot be spent twice or borrowed early.
	private static final class Route {
		final int mask,last,minimum;
		final EliteProfile profile;
		final boolean zh;
		final ArrayList<Integer> wells;
		final int[] rewardQuality,upgrades,str;
		final ArrayList<String[]> items=new ArrayList<>();
		final ArrayList<Integer> depths=new ArrayList<>(), cursed=new ArrayList<>();
		int[] plan;
		String artifact;
		boolean artifactCursed;
		Route(int mask,EliteProfile profile,boolean zh,int last,int minimum,ArrayList<Integer> wells,int[] rewards,int[] upgrades,int[] str) {
			this.mask=mask; this.profile=profile; this.zh=zh; this.last=last; this.minimum=minimum; this.wells=wells;
			this.rewardQuality=rewards; this.upgrades=upgrades; this.str=str;
		}
		void add(int depth,String[] t) {
			// Only consider the inventory of this particular vault and quest route.
			String name=depth<=CAVES ? artifactName(t[1],zh) : null;
			if (name!=null) {
				boolean locked=CurseRating.cursed(t);
				if (artifact==null || (artifactCursed && !locked)) {
					String origin=LootSource.label(t[3],zh);
					artifact="F"+depth+" "+name+(origin.isEmpty() ? "" : " ["+origin+"]")
							+(locked ? (zh ? " [需祛邪]" : " [needs cleansing]") : "");
					artifactCursed=locked;
				}
				// Ownership satisfies the gate. Keep the existing utility weights.
				if (locked || t[1].endsWith(".SandalsOfNature")) return;
			}
			if (CurseRating.cursed(t)) cursed.add(items.size());
			items.add(t);
			depths.add(depth);
		}
		HuntressScore evaluate(String[][] floors) {
			HuntressScore candidate=new HuntressScore(mask,profile,minimum);
			candidate.detailed=last==LAST;
			candidate.artifact=artifact;
			candidate.rewardQuality=rewardQuality;
			candidate.upgrades=upgrades;
			candidate.wells=wells;
			candidate.wornAtWell=new String[wells.size()];
			if (!wells.isEmpty() && wells.get(0)<=SEWERS) candidate.supply(5);
			for (int i=0;i<items.size();i++) candidate.item(depths.get(i),items.get(i),str,zh,plan[i]);
			if (profile==EliteProfile.HUNTRESS && last==LAST) candidate.bowResources(floors,last,zh);
			candidate.finish(last,zh,str);
			return candidate;
		}
		HuntressScore rate(String[][] floors,int[] purify) {
			plan=new int[items.size()];
			// Earlier cutoffs only check the presence of gear, not score.
			if (last!=LAST || cursed.isEmpty()) return evaluate(floors);
			HuntressScore best=withScrolls(floors,purify);
			// Negative entries reserve a particular drink, positive ones a scroll floor.
			// Reassign scrolls after each trial so a drink can free one for a wand.
			for (int w=0;w<wells.size();w++) {
				for (int slot=0;slot<4;slot++) {
					int chosen=-1;
					for (int i:cursed) {
						if (plan[i]!=0 || depths.get(i)>wells.get(w)) continue;
						String type=items.get(i)[1];
						if (!type.contains(slot==0 ? ".armor." : slot==1 ? ".weapon.melee." : ".rings.")) continue;
						plan[i]=-1-w;
						HuntressScore trial=withScrolls(floors,purify);
						plan[i]=0;
						if (trial.betterThan(best) || (!best.betterThan(trial) && trial.drinkTargets>best.drinkTargets)) {
							chosen=i; best=trial;
						}
					}
					if (chosen>=0) plan[chosen]=-1-w;
					else if (slot==2) break;
				}
			}
			return best;
		}

		private HuntressScore withScrolls(String[][] floors,int[] purify) {
			HuntressScore best=evaluate(floors);
			for (int f=1;f<=LAST;f++) {
				for (int n=0;n<purify[f]+purify[LAST+f];n++) {
					int source=n<purify[f] ? f : LAST+f;
					int chosen=-1;
					for (int i:cursed) {
						if (plan[i]!=0) continue;
						plan[i]=source;
						HuntressScore trial=evaluate(floors);
						plan[i]=0;
						// A useful wand may round to the same late score after cleansing.
						if (trial.betterThan(best) || (!best.betterThan(trial) && (trial.early()>best.early()
								|| (trial.early()==best.early() && trial.stashed.size()<best.stashed.size())))) {
							chosen=i; best=trial;
						}
					}
					if (chosen<0) break;
					plan[chosen]=source;
				}
			}
			for (int i:cursed) if (plan[i]>0) plan[i]=0;
			return best;
		}
	}

	private boolean usesGhost() { return ghostId>0 && kept(ghostId); }

	private void describeGhost(boolean armor,HuntressScore other,String[] items,boolean tie,boolean zh) {
		if (ghostLabel==null || other.ghostLabel==null) return;
		ghostKey=items[0]+"|"+items[1];
		ghostHint=(zh ? "幽灵推荐" : "Ghost · ")+(armor ? (zh ? "护甲" : "armor") : (zh ? "武器" : "weapon"))
				+" · "+ghostLabel;
		String reason;
		if (tie) reason=zh ? "两项同分，均可过线。" : "Both choices tie and qualify.";
		else if (other.gates()<2) reason=other.gates()==0 ? (zh ? "换选会缺第3层过渡装。" : "Other choice misses F3 gear.")
				: (zh ? "换选会缺第8层过渡装。" : "Other choice misses F8 gear.");
		else if (!other.hasPlate()) reason=zh ? "换选会缺天然强化板甲。" : "Other choice misses natural plate.";
		else if (!other.strongPair()) reason=zh ? "换选会失去关键搭配。" : "Other choice loses the synergy.";
		else reason=(zh ? "换选总分 " : "Alternative score ")+other.total()+(zh ? "。" : ".");
		int otherSlot=armor ? MELEE : ARMOR;
		boolean equivalent=substitute[otherSlot]!=null;
		String alternative=equivalent ? substitute[otherSlot] : gear[otherSlot+2];
		ghostReason=reason+"\n"+(armor ? (zh ? "武器" : "Weapon") : (zh ? "护甲" : "Armor"))
				+(equivalent ? (zh ? "可替代 · " : " alternative · ") : (zh ? "过渡用 · " : " bridge · "))+alternative;
	}

	private boolean betterThan(HuntressScore other) {
		if (gates()!=other.gates()) return gates()>other.gates();
		if (pass()!=other.pass()) return pass();
		if (caveReady()!=other.caveReady()) return caveReady();
		if (hasSupport()!=other.hasSupport()) return hasSupport();
		if (hasPlate()!=other.hasPlate()) return hasPlate();
		if (strongPair()!=other.strongPair()) return strongPair();
		return total()>other.total();
	}

	private void bowResources(String[][] floors,int last,boolean zh) {
		int scrolls=0, crystals=0, stones=0, rolls=0;
		boolean lab=false;
		for (int f=1; f<=Math.min(last,PRISON); f++) {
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
			rolls=lab ? Math.min(2,Math.min(scrolls,crystals/6)) : 0;
			if (f>SEWERS) continue;
			int bonus=stones>0 ? 3 : 0;
			if (rolls>0) bonus+=4+(rolls==2 ? 2 : 0);
			else if (lab && scrolls>0 && crystals>=5) bonus++;
			bonus=Math.min(6,bonus);
			if (bonus>bowBonus) { bowBonus=bonus; bowFloor=f; }
		}
		reserve=2;
		if (!BowRolls.enabled()) return;
		Enchantment[] first=BowRolls.predict(Dungeon.seed,0,null);
		bowWhy=(zh ? "首张 " : "First ")+BowRolls.names(first);
		if (rolls==0) {
			bowWhy+=(zh ? "（8层内资源未确认，不计分）" : " (resources unconfirmed by F8, no points)");
			return;
		}
		// A second roll excludes the first choice. Only pursue it if the first set is weak.
		Enchantment pick=best(first), result=pick;
		bowPoints=value(pick);
		reserve=1;
		if (rolls==2 && bowPoints<14) {
			Enchantment[] second=BowRolls.predict(Dungeon.seed,1,pick.getClass());
			Enchantment upgrade=best(second);
			int discounted=value(upgrade)*3/4;
			if (discounted>bowPoints) {
				reserve=2;
				result=upgrade;
				bowPoints=discounted;
				bowWhy+=(zh ? "\n先选" : "\nTake ")+pick.name()+(zh ? "，次张 " : ", second ")+BowRolls.names(second);
			}
		}
		bowWhy+=(zh ? "\n推荐 " : "\nPick ")+result.name()+" +"+bowPoints;
		String effect=result.getClass().getSimpleName();
		if (haste && effect.equals("Elastic")) pair(10,zh ? "弹性＋极速" : "Elastic + Haste");
		if (sharp && effect.equals("Projecting")) pair(10,zh ? "索敌＋神射" : "Projecting + Sharpshooting");
		if (arcana && (effect.equals("Grim") || effect.equals("Elastic"))) pair(10,zh ? "灵能弓＋奥术" : "Bow + Arcana");
		if (regrowth && effect.equals("Projecting")) pair(8,zh ? "索敌＋再生" : "Projecting + Regrowth");
	}

	private Enchantment best(Enchantment[] choices) {
		Enchantment pick=choices[0];
		for (Enchantment e:choices) if (value(e)>value(pick)) pick=e;
		return pick;
	}

	private int value(Enchantment e) {
		switch (e.getClass().getSimpleName()) {
			case "Elastic": case "Grim": return 18;
			case "Projecting": return 16;
			case "Blazing": return 15;
			case "Eldritch": return on(Challenges.SWARM_INTELLIGENCE) ? 14 : 9;
			case "Chilling": case "Shocking": case "Vampiric": return 9;
			default: return 5;
		}
	}

	private void pair(int points,String name) {
		if (points>comboPoints) { comboPoints=points; combo=name; }
	}

	private static String[] fields(String line) {
		String[] t=line.split("\\|",-1);
		if (t.length!=8 || !t[0].equals("I") || t[1].isEmpty() ||
				!(t[6].equals("true") || t[6].equals("false")))
			throw new IllegalArgumentException("Invalid item report");
		return t;
	}

	private static boolean accessible(String source) {
		// Include captured stock and mimic loot, never assume a missing reward.
		return !LootSource.label(source,false).isEmpty() || source.equals("HEAP") || source.equals("CHEST") || source.equals("LOCKED_CHEST")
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
		return id==plateId || id==cavePick || id==targetPick || id==worn[0] || id==worn[1] || id==worn[2] || id==worn[3];
	}

	private void finish(int last,boolean zh,int[] str) {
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
		int sewer=Math.max(ready[0],ready[1]), prisonFloor=Math.max(ready[2],ready[3]);
		timing=(sewer==1 ? 6 : sewer==2 ? 3 : 0)+(prisonFloor<=6 ? 5 : prisonFloor==7 ? 3 : 0);
		if (hasPlate()) {
			int gap=Math.max(0,18-str[LAST]);
			plateNeed=Math.max(0,gap*(gap+1)/2-plateLevel);
			int balance=upgrades[LAST]-reserve-plateNeed;
			spare=balance<0 ? -4 : Math.min(5,balance);
			// No double award for the same F13 plate. Later natural plate is still useful.
			if (balance>=0) caveBonus=Math.max(caveBonus,CurseRating.scale(11+Math.min(4,plateLevel-1),platePercent));
		}
		diversity=ring && wand ? 8 : 0;
		// Count real extras once, excluding the loadout and a possible donor
		// of exactly the same class as a retained late-game item.
		int extras=0;
		for (int i=1;i<=equipment.size();i++) {
			if (kept(i) || bound.contains(i)) continue;
			String cls=equipment.get(i-1);
			if (reforge==0 && ((plateId>0 && cls.equals(equipment.get(plateId-1)))
					|| (cavePick>0 && cls.equals(equipment.get(cavePick-1)))
					|| (targetPick>0 && cls.equals(equipment.get(targetPick-1))))) {
				reforge=2;
			} else extras++;
		}
		surplus=Math.min(3,Math.max(0,extras-2));
		// At most one pair bonus. A single wand cannot be both quest options.
		if (acid && blast) pair(8,zh ? "酸蚀＋冲击波" : "Corrosion + Blast Wave");
		if (acid && regrowth) pair(5,zh ? "酸蚀＋再生" : "Corrosion + Regrowth");
		if (sharp && haste) pair(5,zh ? "神射＋极速" : "Sharpshooting + Haste");
		if (sharp && furor) pair(5,zh ? "神射＋狂怒" : "Sharpshooting + Furor");
		if (blast && haste) pair(5,zh ? "冲击波＋极速" : "Blast Wave + Haste");
		if (arcana) for (int id : enchanted) {
			if (kept(id) && id!=targetPick) {
				pair(5,zh ? "奥术＋附魔装备" : "Arcana + enchantment");
				break;
			}
		}
		switch(profile) {
			case WARRIOR:
				if (furor && (might || accuracy)) pair(9,zh ? "狂怒＋力量或精准" : "Furor + Might/Accuracy");
				break;
			case MAGE:
				if (energy && boostedWand) pair(10,zh ? "能量＋强化法杖" : "Energy + upgraded wand");
				else if (boostedType!=null && favoredType!=null && !boostedType.equals(favoredType))
					pair(7,zh ? "强化杖＋另一支主力杖" : "Upgraded + complementary wand");
				break;
			case ROGUE:
				if ((haste || energy) && (blast || regrowth)) pair(9,zh ? "机动＋控场" : "Mobility + control");
				break;
			case DUELIST:
				if (accuracy && (furor || haste)) pair(10,zh ? "精准＋狂怒或极速" : "Accuracy + Furor/Haste");
				break;
			case CLERIC:
				if (energy && (classWand || furor)) pair(9,zh ? "能量＋持续作战" : "Energy + sustain");
				break;
			default: break;
		}
	}

	private static boolean strongEffect(String effect) {
		switch (effect.substring(effect.lastIndexOf('.')+1)) {
			case "Blazing": case "Elastic": case "Eldritch": case "Grim": case "Projecting":
			case "AntiMagic": case "Thorns": case "Swiftness": case "Repulsion": return true;
			default: return false;
		}
	}

	private static int equipmentTier(String name) {
		switch(name) {
			case "LeatherArmor": return 2;
			case "MailArmor": return 3;
			case "ScaleArmor": return 4;
			case "PlateArmor": return 5;
			case "HandAxe": case "Shortsword": case "Spear": case "Quarterstaff":
			case "Dirk": case "Sickle": return 2;
			case "Sword": case "Mace": case "Scimitar": case "RoundShield":
			case "Sai": case "Whip": return 3;
			case "Longsword": case "BattleAxe": case "Flail": case "RunicBlade":
			case "AssassinsBlade": case "Crossbow": case "Katana": return 4;
			case "Greatsword": case "WarHammer": case "Glaive": case "Greataxe":
			case "Greatshield": case "Gauntlet": case "WarScythe": return 5;
			default: return 0;
		}
	}

	private static int grade(int group,int tier,int plus) {
		return group==ARMOR ? tier*(2+plus)+plus : 2*tier+plus;
	}

	private void item(int f, String[] t, int[] str, boolean zh,int source) {
		int cleanse=source<0 ? wells.get(-1-source) : source>LAST ? source-LAST : source;
		String name=t[1].substring(t[1].lastIndexOf('.')+1);
		int plus=Integer.parseInt(t[5]);
		if (plus<0) return;
		if (f<=SEWERS && name.equals("PotionOfHealing") && !on(Challenges.NO_HEALING))
			supply(4*Math.min(2,Integer.parseInt(t[4])));
		if (f<=SEWERS && (name.equals("Pasty") || name.equals("MysteryMeat") || name.equals("MeatPie")))
			supply(on(Challenges.NO_FOOD) ? 3 : 1);

		int group, points, investment=0, tier=equipmentTier(name);
		boolean cursed=CurseRating.cursed(t);
		int raw=cursed ? CurseRating.raw(t,mask,profile) : 100;
		int supportPct=CurseRating.percent(raw,f,cleanse,CAVES);

		String label=name;
		if (tier>0) {
			boolean armor=t[1].contains(".armor.");
			if (armor) label=tier==2 ? "皮甲" : tier==3 ? "链甲" : tier==4 ? "鳞甲" : "板甲";
			if (armor && on(Challenges.NO_ARMOR)) return;
			group=armor ? ARMOR : MELEE;
			if (cursed && plus==0 && !(tier==5 && !armor)) return;
			equipment.add(t[1]);
			if (cursed && cleanse==0) bound.add(equipment.size());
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
				case "RingOfEnergy": label="能量"; points=0; group=RING; break;
				case "RingOfTenacity": label="韧性"; points=0; group=RING; break;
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
			if (group==RING) {
				int weight=profile.ringPoints(name);
				if (weight>0) {
					points=weight;
					investment=weight==22 ? 13 : weight==20 ? 12 : weight==17 ? 10 : 8;
				} else if (!name.equals("RingOfWealth") && !name.equals("RingOfMight")) return;
			}
			if (group==WAND) {
				int bonus=profile.wandBonus(name);
				points+=bonus;
				classWand |= bonus>0;
				boostedWand |= plus>0;
				if (bonus>0 && (favoredType==null || !name.equals(boostedType))) favoredType=name;
				if (plus>0 && (boostedType==null || !name.equals(favoredType))) boostedType=name;
				if (profile==EliteProfile.MAGE && plus>0) investment=7+Math.min(3,plus)*2;
			}
			if (group!=TOOL) points+=Math.min(3,plus)*3;
		}
		String display=tier>0 && group==MELEE && detailed ? RunSeedReport.label(t[1]) : (zh ? label : name);
		String why="F"+f+" "+display+(plus>0 ? " +"+plus : "");
		String origin=LootSource.label(t[3],zh);
		if (!origin.isEmpty()) why+=" ["+origin+"]";
		if (cursed) {
			String curse=CurseRating.label(t,zh);
			if (source<0) {
				int w=-1-source;
				String piece=why+" · "+curse;
				if (group==RING) {
					if (ringAtWell==null) ringAtWell=new boolean[wells.size()];
					needsMisc |= ringAtWell[w];
					ringAtWell[w]=true;
				}
				wornAtWell[w]=wornAtWell[w]==null ? piece : wornAtWell[w]+(zh ? "、" : ", ")+piece;
				drinkTargets++;
			} else if (cleanse>0) {
				String line="F"+cleanse+(source>LAST ? (zh ? " 购买祛邪卷 → " : " buy scroll → ")
						: (zh ? " 祛邪卷 → " : " scroll → "))+why+" · "+curse;
				int at=0;
				while (at<cleanses.size() && scrollFloors.get(at)<=cleanse) at++;
				scrollFloors.add(at,cleanse);
				cleanses.add(at,line);
			}
			why+=" ["+curse+(cleanse>0 ? "·F"+Math.max(f,cleanse)+(source<0 ? (zh ? "饮泉" : " drink") : (zh ? "解除" : " clean"))
					: (zh ? "·待祛邪" : "·pending cleanse"))+"]";
			if (tier>0) investment=CurseRating.scale(investment,CurseRating.percent(raw,f,cleanse,LAST));
		}
		if (tier>0 && t[3].equals("GHOST")) {
			ghostId=equipment.size();
			ghostLabel=why;
			ghostTier=tier;
		}
		if (t[3].equals("GHOST")) why+=zh ? " (幽灵)" : " (Ghost)";
		if (t[3].equals("WANDMAKER")) why+=zh ? " (杖匠)" : " (Wandmaker)";
		if (cursed && cleanse==0 && (group==RING || group==WAND)) stashed.add(why);
		if (detailed && !origin.isEmpty() && (group==RING || group==WAND)) conditionalPicks.add(why);
		if (investment>target) {
			target=investment;
			targetWhy=why+(zh ? "（加分 " : " (points ")+investment+(zh ? "）" : ")");
			targetPick=group==MELEE ? equipment.size() : 0;
		}
		if (group==RING || group==WAND) {
			if (group==RING && profile.ringPoints(name)>0) {
				energy |= name.equals("RingOfEnergy");
				accuracy |= name.equals("RingOfAccuracy");
				might |= name.equals("RingOfMight");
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
			int deadline=f<=SEWERS ? SEWERS : f<=PRISON ? PRISON : CAVES;
			points=CurseRating.scale(points,CurseRating.percent(raw,f,cleanse,deadline));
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
		int finalPct=CurseRating.percent(raw,f,cleanse,LAST);
		if (group==ARMOR && name.equals("PlateArmor") && plus>=1 && (plateId==0 ||
				(10+6*plus)*finalPct>(10+6*plateLevel)*platePercent)) {
			platePercent=finalPct;
			plateLevel=plus; plateId=equipment.size(); plateWhy=why;
		}
		if (tier>0 && f<=CAVES && group==ARMOR) {
			int bonus=0;
			String plan=why;
			if (tier==5 && plus>=1) {
				// Spend leftover scrolls only on plate. Reserve two rolls for the bow.
				// At 15 strength plate needs +6. Don't borrow F14 resources.
				int gap=Math.max(0,18-str[CAVES]);
				int goal=gap*(gap+1)/2;
				int need=Math.max(0,goal-plus);
				if (need==0 || upgrades[CAVES]>=need+(profile==EliteProfile.HUNTRESS ? 2 : 0)) {
					bonus=18+Math.min(4,2*(plus-1));
					if (need>0) plan+=" → +"+goal+(zh ? " 需"+need+"卷" : " ("+need+" scrolls)");
				}
			} else if (usable<=CAVES && plus>=1 && tier>=3) {
				int maxDR=tier*(2+plus);
				if (maxDR>=15) bonus=13;
				else if (tier==4) bonus=6;
			}
			bonus=CurseRating.scale(bonus,supportPct);
			if (bonus>caveBonus) { caveBonus=bonus; caveWhy=plan; cavePick=equipment.size(); }
		}
		if (usable>f && usable<=LAST) why+=zh ? " (F"+usable+"可用)" : " (use F"+usable+")";
		if (tier>0 && detailed && (!cursed || cleanse>0) && !t[3].equals("GHOST") && usable<=LAST && rewardQuality[group]>0
				&& grade(group,tier,plus)>=rewardQuality[group] && Math.max(usable,cleanse)<substituteFloor[group]) {
			substituteFloor[group]=Math.max(usable,cleanse);
			substitute[group]=why;
		}
		if (usable>PRISON) return;
		if (tier>0) {
			if (plus<1) return;
			// +3 leather has 3–10 DR, +1 mail 1–9. A +3 T2 weapon
			// is our conservative carry-over proxy for a +1 T3.
			int value=grade(group,tier,plus);
			if (usable<=SEWERS) ready[group]=Math.min(ready[group],usable);
			if (tier>=3 || plus>=3) ready[group+2]=Math.min(ready[group+2],usable);
			if (usable<=SEWERS) {
				int pct=CurseRating.percent(raw,f,cleanse,SEWERS);
				record(group,Math.max(1,CurseRating.scale(value,pct)),CurseRating.scale(points-2*Math.max(0,usable-2),pct),why);
			}
			if (tier>=3 || plus>=3) {
				int pct=CurseRating.percent(raw,f,cleanse,PRISON);
				record(group+2,Math.max(1,CurseRating.scale(value,pct)),CurseRating.scale(points,pct),why);
			}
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
