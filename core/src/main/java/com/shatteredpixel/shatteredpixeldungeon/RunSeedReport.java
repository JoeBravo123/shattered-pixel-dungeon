/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */

package com.shatteredpixel.shatteredpixeldungeon;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalMimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GoldenMimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.EbonyMimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Statue;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.ArmoredStatue;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultMirror;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.AmbitiousImpRoom;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SacrificialFire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.WaterOfHealth;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.WaterOfAwareness;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

/** Actual generated floor data, not a rerun of Dungeon.init or a future seed simulation. */
public final class RunSeedReport {
	private RunSeedReport() {}
	private static final String PREFIX="com.shatteredpixel.shatteredpixeldungeon.";
	static String mimicSource(Mimic mob) {
		if (mob instanceof CrystalMimic) return "CRYSTAL_MIMIC";
		if (mob instanceof GoldenMimic) return "GOLDEN_MIMIC";
		if (mob instanceof EbonyMimic) return "EBONY_MIMIC";
		return "NORMAL_MIMIC";
	}
	public static String[] capture(Level level) {
		ArrayList<String> lines=new ArrayList<>();
		for(Heap heap:level.heaps.valueList()) {
			for(Item item:heap.items) append(lines,item,heap.pos,heap.type.name());
		}
		for(Mob mob:level.mobs) {
			if(mob instanceof VaultMirror) {
				append(lines,((VaultMirror)mob).reward,mob.pos,"VAULT_MIRROR");
			} else if(mob instanceof Mimic) {
				Mimic mimic=(Mimic)mob;
				if(mimic.items!=null) for(Item item:mimic.items) append(lines,item,mob.pos,mimicSource(mimic));
			} else if(mob instanceof Statue) {
				append(lines,((Statue)mob).weapon(),mob.pos,"STATUE");
				if(mob instanceof ArmoredStatue) append(lines,((ArmoredStatue)mob).armor(),mob.pos,"STATUE");
			}
		}
		for(Blob blob:level.blobs.values()) if(blob instanceof SacrificialFire) append(lines,((SacrificialFire)blob).previewPrize(),-1,"FIRE");
		lines.addAll(captureRooms(level));
		if(Dungeon.branch==0 && hasImpRoom(level))
			for(Item reward:Imp.Quest.rewardOptions) append(lines,reward,-1,"IMP");
		Collections.sort(lines);
		return lines.toArray(new String[0]);
	}
	public static boolean hasImpRoom(Level level) {
		if(level instanceof RegularLevel) for(Room room:((RegularLevel)level).rooms())
			if(room instanceof AmbitiousImpRoom) return true;
		return false;
	}
	public static boolean hasImpRoom(String[] entries) {
		if(entries!=null) for(String line:entries)
			if(line.startsWith("R|"+PREFIX+"levels.rooms.quest.AmbitiousImpRoom|")) return true;
		return false;
	}
	public static boolean hasCatalyst(String[] entries) {
		if(entries!=null) for(String line:entries)
			if(line.startsWith("I|"+PREFIX+"items.trinkets.TrinketCatalyst|")) return true;
		return false;
	}
	private static boolean key(String cls) {return cls.startsWith(PREFIX+"items.keys.");}
	private static boolean special(String cls) {return cls.contains(".secret.") || cls.contains(".special.") || cls.contains(".quest.");}
	static void append(ArrayList<String> lines,Item item,int pos,String type) {
		String effect="";
		if(item instanceof Weapon && ((Weapon)item).enchantment!=null) effect=((Weapon)item).enchantment.getClass().getName();
		if(item instanceof Armor && ((Armor)item).glyph!=null) effect=((Armor)item).glyph.getClass().getName();
		append(lines,item,pos,type,effect);
	}
	static void append(ArrayList<String> lines,Item item,int pos,String type,String effect) {
		if(item!=null) lines.add("I|"+item.getClass().getName()+"|"+pos+"|"+type+"|"+item.quantity()+"|"+item.trueLevel()+"|"+item.cursed+"|"+effect);
	}
	private static Bundle[] array(Bundle b,String key) {
		if(!b.contains(key)) return new Bundle[0];
		Bundle[] result=b.getBundleArray(key); return result==null? new Bundle[0]:result;
	}
	private static boolean wellRoom(String cls) {
		return cls.equals(PREFIX+"levels.rooms.special.MagicWellRoom") ||
				cls.equals(PREFIX+"levels.rooms.secret.SecretWellRoom");
	}
	private static boolean wellWater(String cls) {
		return cls.equals(WaterOfHealth.class.getName()) || cls.equals(WaterOfAwareness.class.getName());
	}
	// Blob cells are authoritative; room.center() may draw RNG and is not the actual well position.
	static boolean wellInRoom(int[] cur,int start,int width,int left,int top,int right,int bottom) {
		if(cur==null || width<=0 || start<0) return false;
		for(int i=0;i<cur.length;i++) if(cur[i]>0) {
			int x=(start+i)%width, y=(start+i)/width;
			if(x>left && x<right && y>top && y<bottom) return true;
		}
		return false;
	}
	private static String roomEntry(String cls,int left,int top,String water) {
		String entry="R|"+cls+"|"+left+"|"+top;
		return water.isEmpty()?entry:entry+"|"+water;
	}
	private static ArrayList<String> captureRooms(Level level) {
		ArrayList<String> lines=new ArrayList<>();
		if(level instanceof RegularLevel) for(Room room:((RegularLevel)level).rooms()) {
			String cls=room.getClass().getName();
			if(!special(cls)) continue;
			String water="";
			if(wellRoom(cls)) for(Blob blob:level.blobs.values()) {
				String type=blob.getClass().getName();
				if(wellWater(type) && wellInRoom(blob.cur,0,level.width(),room.left,room.top,room.right,room.bottom)) {
					water=type;
					break;
				}
			}
			lines.add(roomEntry(cls,room.left,room.top,water));
		}
		return lines;
	}
	private static ArrayList<String> savedRooms(Bundle level) {
		ArrayList<String> lines=new ArrayList<>();
		Bundle[] blobs=array(level,"blobs");
		for(Bundle room:array(level,"rooms")) {
			String cls=room.getString("__className");
			if(!special(cls)) continue;
			int left=room.getInt("left"), top=room.getInt("top");
			String water="";
			if(wellRoom(cls)) for(Bundle blob:blobs) {
				String type=blob.getString("__className");
				if(wellWater(type) && blob.contains("cur") &&
						wellInRoom(blob.getIntArray("cur"),blob.getInt("start"),level.getInt("width"),
								left,top,room.getInt("right"),room.getInt("bottom"))) {
					water=type;
					break;
				}
			}
			lines.add(roomEntry(cls,left,top,water));
		}
		return lines;
	}
	// Recover types in old snapshots only when the original room still has matching live/saved water.
	// Never substitute a speculative water type for an actual room, and never erase an original type.
	static String[] enrichWellRooms(String[] entries,java.util.List<String> rooms) {
		if(entries==null) return null;
		String[] result=entries.clone();
		for(int i=0;i<result.length;i++) {
			String[] v=result[i].split("\\|",-1);
			if(v.length!=4 || !v[0].equals("R") || !wellRoom(v[1])) continue;
			for(String room:rooms) if(room.startsWith(result[i]+"|")) {
				String type=room.substring(result[i].length()+1);
				if(wellWater(type)) {result[i]=room;break;}
			}
		}
		return result;
	}
	private static String[] readSaved(Bundle level) {
		ArrayList<String> lines=new ArrayList<>();
		for(Bundle heap:array(level,"heaps")) {
			for(Bundle item:array(heap,"items")) {
				String cls=item.getString("__className");
				lines.add("I|"+cls+"|"+heap.getInt("pos")+"|"+heap.getString("type")+"|"+item.getInt("quantity")+"|"+item.getInt("level")+"|"+item.getBoolean("cursed"));
			}
		}
		lines.addAll(savedRooms(level));
		Collections.sort(lines); return lines.toArray(new String[0]);
	}
	static String label(String cls) {
		String key=cls.startsWith(PREFIX)?cls.substring(PREFIX.length()):cls;
		if (key.startsWith("levels.rooms.")) {
			String simple=key.substring(key.lastIndexOf('.')+1);
			String roomName=Messages.get("runseedreport.room_name_"+simple.toLowerCase(Locale.ROOT));
			if (!Messages.NO_TEXT_FOUND.equals(roomName)) return roomName;
		}
		String name=Messages.get(key+".name");
		if(!Messages.NO_TEXT_FOUND.equals(name)) return name;
		String simple=cls.substring(cls.lastIndexOf('.')+1);
		return simple.replace('$',' ').replaceAll("([a-z])([A-Z])","$1 $2");
	}
	public static String describe(int depth,int branch) {
		if(depth==0) return overview();
		Bundle predicted=InitialSeedPreview.floor(depth,branch);
		if(!Dungeon.levelHasBeenGenerated(depth,branch)) {
			if(predicted==null) return Enhancements.tr("该层尚未生成，暂无预测。","Not generated; no forecast for this floor.")
					+"\n\n"+InitialSeedPreview.statusText();
			StringBuilder preview=new StringBuilder(Enhancements.tr("开局种子预测（实际生成可能不同）","Initial seed prediction (actual generation may differ)"));
			String[] entries=predicted.getStringArray("entries");
			format(preview,entries);
			appendExtras(preview,depth,branch,entries);
			return preview.toString();
		}
		String[] entries; int width; boolean initial=false; boolean saved=false;
		if(depth==Dungeon.depth && branch==Dungeon.branch) {
			Level level=Dungeon.level; width=level.width();
			initial=level.enhancementSeedSnapshot!=null;
			entries=initial?enrichWellRooms(level.enhancementSeedSnapshot,captureRooms(level)):capture(level);
		} else {
			try {
				Bundle level=FileUtils.bundleFromFile(GamesInProgress.depthFile(GamesInProgress.curSlot,depth,branch)).getBundle("level");
				if(level.isNull()) return Enhancements.tr("存档数据不可用。","Saved floor unavailable.");
				width=level.getInt("width");
				initial=level.contains("enhancement_seed_snapshot");
				entries=initial?enrichWellRooms(level.getStringArray("enhancement_seed_snapshot"),savedRooms(level)):readSaved(level);
				saved=true;
			} catch(IOException | RuntimeException ex) {return Enhancements.tr("无法读取该层存档。","Unable to read saved floor.");}
		}
		StringBuilder out=new StringBuilder(initial?Enhancements.tr("初始生成快照","Initial generation snapshot"):
			saved?Enhancements.tr("上次保存时的剩余地面物品（不含怪物掉落预览）","Last saved remaining ground items (no mob loot preview)"):
			Enhancements.tr("当前剩余物品与容器（已拾取物品不会出现）","Current remaining items and containers (collected items omitted)"));
		format(out,entries);
		if(predicted!=null) {
			String[] pred=predicted.getStringArray("entries");
			if(pred!=null) {
				ArrayList<String> rewards=new ArrayList<>();
				for(String line:pred) if((line.contains("|-1|GHOST|") || line.contains("|-1|WANDMAKER|") || line.contains("|-1|IMP|"))
						&& !hasRewardSource(entries,line)) rewards.add(line);
				if(!rewards.isEmpty()) {
					section(out,Enhancements.tr("预测任务奖励","Predicted quest rewards"),rewards);
				}
			}
		}
		appendExtras(out,depth,branch,entries);
		return out.toString();
	}
	private static boolean hasRewardSource(String[] entries,String line) {
		String[] v=line.split("\\|",-1);
		if(v.length<4 || entries==null) return false;
		for(String e:entries) {
			String[] x=e.split("\\|",-1);
			if(x.length>=4 && x[0].equals("I") && x[3].equals(v[3])) return true;
		}
		return false;
	}
	/** Overview reads immutable initial forecasts, never runs the generator.
	 * If there is no cache, fall back to available generated floor snapshots. */
	private static String overview() {
		String[][] floors=new String[26][];
		boolean cached=false;
		for(int d=1;d<=25;d++) {
			Bundle b=InitialSeedPreview.floor(d,0);
			if(b!=null) {
				floors[d]=b.getStringArray("entries");
				cached=true;
			}
		}
		{
			for(int d=1;d<=25;d++) {
				if(floors[d]!=null || !Dungeon.levelHasBeenGenerated(d,0)) continue;
				try {
					if(d==Dungeon.depth && Dungeon.branch==0) {
						Level level=Dungeon.level;
						floors[d]=level.enhancementSeedSnapshot!=null?level.enhancementSeedSnapshot:capture(level);
					} else {
						Bundle level=FileUtils.bundleFromFile(GamesInProgress.depthFile(GamesInProgress.curSlot,d,0)).getBundle("level");
						if(!level.isNull()) floors[d]=level.contains("enhancement_seed_snapshot")
								?level.getStringArray("enhancement_seed_snapshot"):readSaved(level);
					}
				} catch(IOException | RuntimeException ignored) {}
			}
		}
		StringBuilder out=new StringBuilder(cached
				?Enhancements.tr("开局预测 · 实际结果可能不同","Initial forecast · actual results may differ")
				:Enhancements.tr("无开局缓存，仅显示已有楼层记录","No initial cache · available floor records only"));
		if (BowRolls.enabled() && Dungeon.hero!=null) {
			SpiritBow bow=Dungeon.hero.belongings.getItem(SpiritBow.class);
			if (bow!=null) out.append(Enhancements.tr("\n灵能弓下次注魔 · ","\nNext bow scroll · ")).append(BowRolls.preview(bow));
		}
		String status=InitialSeedPreview.statusText();
		if(!status.isEmpty()) out.append("\n").append(status);
		int catalyst=0,imp=0;
		for(int d=1;d<=25;d++) {
			if(catalyst==0 && hasCatalyst(floors[d])) catalyst=d;
			if(imp==0 && hasImpRoom(floors[d])) imp=d;
		}
		String[] trinkets=InitialSeedPreview.trinkets();
		String catalystTitle=Enhancements.tr("魔能触媒炼金产物","Trinket catalyst products")+floorSuffix(catalyst);
		if(trinkets!=null && trinkets.length>0) section(out,catalystTitle,java.util.Arrays.asList(trinkets));
		else unavailable(out,catalystTitle);
		overviewRewards(out,floors,"GHOST",Enhancements.tr("幽灵奖励","Ghost rewards"),0);
		overviewRewards(out,floors,"WANDMAKER",Enhancements.tr("老杖匠奖励","Wandmaker rewards"),0);
		int rewardFloor=overviewRewards(out,floors,"IMP",Enhancements.tr("小恶魔任务与最终奖励","Imp quest and final rewards"),imp);
		int vaultFloor=imp>0?imp:rewardFloor;
		if(vaultFloor>0) appendVault(out,vaultFloor);
		return out.toString();
	}
	private static String floorSuffix(int depth) {
		return depth>0?Enhancements.tr(" · 第"," · Floor ")+depth+Enhancements.tr("层",""):"";
	}
	private static void unavailable(StringBuilder out,String title) {
		out.append("\n\n_").append(title).append("_\n")
			.append(Enhancements.tr("暂无数据","No data available"));
	}
	private static int overviewRewards(StringBuilder out,String[][] floors,String source,String title,int knownFloor) {
		int first=0;
		for(int d=1;d<floors.length;d++) {
			if(floors[d]==null) continue;
			ArrayList<String> rewards=new ArrayList<>();
			for(String line:floors[d]) {
				String[] v=line.split("\\|",-1);
				if(v.length>=7 && v[0].equals("I") && v[3].equals(source)) rewards.add(line);
			}
			if(!rewards.isEmpty()) {
				if(first==0) first=d;
				section(out,title+floorSuffix(d),rewards);
			}
		}
		if(first==0) unavailable(out,title+floorSuffix(knownFloor));
		return first;
	}
	private static void appendExtras(StringBuilder out,int depth,int branch,String[] entries) {
		if(branch!=0) return;
		// Only the relevant floor repeats the details. Do not repeat an obsolete forecast
		// on an actually generated floor unless the initial snapshot confirms the item.
		boolean generated=Dungeon.levelHasBeenGenerated(depth,branch);
		if(hasCatalyst(entries) || (!generated && depth==InitialSeedPreview.catalystFloor())) {
			String[] trinkets=InitialSeedPreview.trinkets();
			if(trinkets!=null) section(out,Enhancements.tr("魔能触媒炼金产物（预测四选一）","Trinket catalyst products (four predicted choices)"),java.util.Arrays.asList(trinkets));
			else unavailable(out,Enhancements.tr("魔能触媒炼金产物","Trinket catalyst products"));
		}
		if(hasImpRoom(entries) || (!generated && depth==InitialSeedPreview.impFloor())) appendVault(out,depth);
	}
	private static void appendVault(StringBuilder out,int depth) {
		Bundle vault=InitialSeedPreview.vault(depth);
		out.append("\n\n_").append(Enhancements.tr("小恶魔宝库途中物品","Imp vault loot")).append("_");
		if(vault==null) {
			out.append("\n").append(Enhancements.tr("暂无宝库预分析数据（旧缓存需新开局；也可能分析未完成）。","No vault preview (start a new run for older caches; preview may also have failed)."));
		} else {
			out.append("\n").append(Enhancements.tr("按房间预测，实战可能不同；最终奖励已单列。","Predicted by room; actual loot may differ. Final rewards listed separately."));
			for(int n=0;n<vault.getInt("count");n++) {
				Bundle group=vault.getBundle("room_"+n);
				String cls=group.getString("class");
				String[] items=group.getStringArray("entries");
				if(items!=null) section(out,cls.isEmpty()?Enhancements.tr("其他区域","Other area"):label(cls),java.util.Arrays.asList(items));
			}
		}
	}

	/** Presentation only: coordinates remain in the existing snapshot/cache schema. */
	private static void format(StringBuilder out,String[] entries) {
		if(entries==null || entries.length==0) {
			out.append("\n").append(Enhancements.tr("暂无条目","No entries"));
			return;
		}
		ArrayList<String> equipment=new ArrayList<>(), consumables=new ArrayList<>(),
				other=new ArrayList<>(), rooms=new ArrayList<>(), secrets=new ArrayList<>(),
				rewards=new ArrayList<>();
		for(String line:entries) {
			String[] v=line.split("\\|",-1);
			if((v.length==4 || v.length==5) && v[0].equals("R")) {
				(v[1].contains(".secret.")?secrets:rooms).add(line);
			} else if((v.length==7 || v.length==8) && v[0].equals("I")) {
				String cls=v[1];
				if(key(cls)) continue;
				if(v[3].equals("GHOST") || v[3].equals("WANDMAKER") || v[3].equals("IMP") || v[3].equals("FIRE") || v[3].equals("VAULT_MIRROR"))
					rewards.add(line);
				else if(cls.startsWith(PREFIX+"items.weapon.") || cls.startsWith(PREFIX+"items.armor.")
						|| cls.startsWith(PREFIX+"items.rings.") || cls.startsWith(PREFIX+"items.wands.")
						|| cls.startsWith(PREFIX+"items.artifacts.") || cls.startsWith(PREFIX+"items.trinkets."))
					equipment.add(line);
				else if(cls.startsWith(PREFIX+"items.potions.") || cls.startsWith(PREFIX+"items.scrolls.")
						|| cls.startsWith(PREFIX+"items.food.") || cls.startsWith(PREFIX+"items.stones.")
						|| cls.startsWith(PREFIX+"items.seeds.") || cls.startsWith(PREFIX+"items.bombs."))
					consumables.add(line);
				else other.add(line);
			}
		}
		int crystalChests=0;
		boolean crystalMimic=false;
		for (String line:entries) {
			if (line.contains("|CRYSTAL_CHEST|")) crystalChests++;
			if (line.contains("|CRYSTAL_MIMIC|")) crystalMimic=true;
		}
		if (crystalChests>1) out.append(Enhancements.tr("\n水晶宝箱共用一把钥匙，只能选一个。","\nCrystal chests share one key. Choose one."));
		if (crystalMimic) out.append(Enhancements.tr("\n水晶宝箱怪不耗钥匙，可另开真箱。","\nCrystal mimics need no key. Open the real chest separately."));
		section(out,Enhancements.tr("装备","Equipment"),equipment);
		section(out,Enhancements.tr("消耗品","Consumables"),consumables);
		section(out,Enhancements.tr("其他物品","Other items"),other);
		section(out,Enhancements.tr("特殊房间","Special rooms"),rooms);
		section(out,Enhancements.tr("隐藏房间","Secret rooms"),secrets);
		section(out,Enhancements.tr("任务与特殊奖励","Quest and special rewards"),rewards);
	}
	private static void section(StringBuilder out,String title,java.util.List<String> lines) {
		ArrayList<String> visible=new ArrayList<>();
		for(String line:lines) {String[] parts=line.split("\\|",-1); if(parts.length>=2 && !key(parts[1])) visible.add(line);}
		if(visible.isEmpty()) return;
		out.append("\n\n_").append(title).append("_");
		for(String line:visible) {
			String[] v=line.split("\\|",-1);
			if((v.length==7 || v.length==8) && v[0].equals("I")) {
				try {
					int qty=Integer.parseInt(v[4]), lvl=Integer.parseInt(v[5]);
					String name=label(v[1]);
					if(v.length==8 && !v[7].isEmpty()) {
						String effectKey=v[7].startsWith(PREFIX)?v[7].substring(PREFIX.length()):v[7];
						String enchanted=Messages.get(effectKey+".name",(Object) name);
						if(!Messages.NO_TEXT_FOUND.equals(enchanted)) name=enchanted;
						else name += " ["+label(v[7])+"]";
					}
					out.append("\n").append(name);
					if(lvl!=0) out.append(lvl>0?" +":" ").append(lvl);
					if(qty>1) out.append(" ×").append(qty);
					if(Boolean.parseBoolean(v[6])) out.append(Enhancements.tr(" [诅咒]"," [cursed]"));
					if(!v[3].equals("HEAP") && !v[3].equals("TRINKET")) out.append(" ").append(sourceLabel(v[3]));
				} catch(NumberFormatException ignored) {}
			} else if((v.length==4 || v.length==5) && v[0].equals("R")) {
				out.append("\n").append(label(v[1]));
				if(wellRoom(v[1])) {
					String water=v.length==5 && wellWater(v[4])?label(v[4]):
							Enhancements.tr("类型未记录","type not recorded");
					out.append(" (").append(water).append(")");
				}
			}
		}
	}
	static String sourceLabel(String type) {
		String special=LootSource.label(type,Enhancements.tr("中","en").equals("中"));
		if (!special.isEmpty()) return "["+special+"]";
		switch(type) {
			case "GHOST": return Enhancements.tr("[幽灵奖励]","[Ghost reward]");
			case "WANDMAKER": return Enhancements.tr("[老杖匠奖励]","[Wandmaker reward]");
			case "IMP": return Enhancements.tr("[小恶魔最终奖励]","[Imp final reward]");
			case "VAULT_MIRROR": return Enhancements.tr("[宝库镜像奖励]","[Vault mirror reward]");
			case "TRINKET": return Enhancements.tr("[饰品]","[Trinket]");
			case "FIRE": return Enhancements.tr("[献祭奖励]","[Sacrifice reward]");
			case "CHEST": return Enhancements.tr("[宝箱]","[Chest]");
			case "LOCKED_CHEST": return Enhancements.tr("[上锁宝箱]","[Locked chest]");
			case "STATUE": return Enhancements.tr("[雕像]","[Statue]");
			case "TOMB": return Enhancements.tr("[墓碑]","[Tomb]");
			case "SKELETON": return Enhancements.tr("[骸骨]","[Skeleton]");
			case "REMAINS": return Enhancements.tr("[遗骸]","[Remains]");
			default: return type;
		}
	}
}
