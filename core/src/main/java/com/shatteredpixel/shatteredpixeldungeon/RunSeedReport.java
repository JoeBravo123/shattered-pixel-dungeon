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
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Statue;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.ArmoredStatue;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SacrificialFire;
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
	public static String[] capture(Level level) {
		ArrayList<String> lines=new ArrayList<>();
		for(Heap heap:level.heaps.valueList()) {
			for(Item item:heap.items) append(lines,item,heap.pos,heap.type.name());
		}
		for(Mob mob:level.mobs) {
			if(mob instanceof Mimic) {
				Mimic mimic=(Mimic)mob;
				if(mimic.items!=null) for(Item item:mimic.items) append(lines,item,mob.pos,"MIMIC");
			} else if(mob instanceof Statue) {
				append(lines,((Statue)mob).weapon(),mob.pos,"STATUE");
				if(mob instanceof ArmoredStatue) append(lines,((ArmoredStatue)mob).armor(),mob.pos,"STATUE");
			}
		}
		for(Blob blob:level.blobs.values()) if(blob instanceof SacrificialFire) append(lines,((SacrificialFire)blob).previewPrize(),-1,"FIRE");
		if(level instanceof RegularLevel) for(Room room:((RegularLevel)level).rooms()) {
			String cls=room.getClass().getName();
			if(special(cls)) lines.add("R|"+cls+"|"+room.left+"|"+room.top);
		}
		Collections.sort(lines);
		return lines.toArray(new String[0]);
	}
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
	private static String[] readSaved(Bundle level) {
		ArrayList<String> lines=new ArrayList<>();
		for(Bundle heap:array(level,"heaps")) {
			for(Bundle item:array(heap,"items")) {
				String cls=item.getString("__className");
				lines.add("I|"+cls+"|"+heap.getInt("pos")+"|"+heap.getString("type")+"|"+item.getInt("quantity")+"|"+item.getInt("level")+"|"+item.getBoolean("cursed"));
			}
		}
		for(Bundle room:array(level,"rooms")) {
			String cls=room.getString("__className");
			if(special(cls)) lines.add("R|"+cls+"|"+room.getInt("left")+"|"+room.getInt("top"));
		}
		Collections.sort(lines); return lines.toArray(new String[0]);
	}
	private static String label(String cls) {
		String key=cls.startsWith(PREFIX)?cls.substring(PREFIX.length()):cls;
		String name=Messages.get(key+".name");
		if(!Messages.NO_TEXT_FOUND.equals(name)) return name;
		String simple=cls.substring(cls.lastIndexOf('.')+1);
		return simple.replace('$',' ').replaceAll("([a-z])([A-Z])","$1 $2");
	}
	public static String describe(int depth,int branch) {
		Bundle predicted=InitialSeedPreview.floor(depth,branch);
		if(!Dungeon.levelHasBeenGenerated(depth,branch)) {
			if(predicted==null) return Enhancements.tr("该层尚未生成。当前存档没有开局分析缓存。","Not generated. This run has no initial seed cache.");
			StringBuilder preview=new StringBuilder(Enhancements.tr("开局种子预测（实际生成可能不同）","Initial seed prediction (actual generation may differ)"));
			format(preview,predicted.getStringArray("entries"),predicted.getInt("width"));
			return preview.toString();
		}
		String[] entries; int width; boolean initial=false; boolean saved=false;
		if(depth==Dungeon.depth && branch==Dungeon.branch) {
			Level level=Dungeon.level; width=level.width();
			initial=level.enhancementSeedSnapshot!=null;
			entries=initial?level.enhancementSeedSnapshot:capture(level);
		} else {
			try {
				Bundle level=FileUtils.bundleFromFile(GamesInProgress.depthFile(GamesInProgress.curSlot,depth,branch)).getBundle("level");
				if(level.isNull()) return Enhancements.tr("存档数据不可用。","Saved floor unavailable.");
				width=level.getInt("width");
				initial=level.contains("enhancement_seed_snapshot");
				entries=initial?level.getStringArray("enhancement_seed_snapshot"):readSaved(level);
				saved=true;
			} catch(IOException | RuntimeException ex) {return Enhancements.tr("无法读取该层存档。","Unable to read saved floor.");}
		}
		StringBuilder out=new StringBuilder(initial?Enhancements.tr("初始生成快照","Initial generation snapshot"):
			saved?Enhancements.tr("上次保存时的剩余地面物品（不含怪物掉落预览）","Last saved remaining ground items (no mob loot preview)"):
			Enhancements.tr("当前剩余物品与容器（已拾取物品不会出现）","Current remaining items and containers (collected items omitted)"));
		format(out,entries,width);
		if(predicted!=null) {
			String[] pred=predicted.getStringArray("entries");
			if(pred!=null) {
				ArrayList<String> rewards=new ArrayList<>();
				for(String line:pred) if(line.contains("|-1|GHOST|") || line.contains("|-1|WANDMAKER|") || line.contains("|-1|IMP|")) rewards.add(line);
				if(!rewards.isEmpty()) {
					out.append("\n\n").append(Enhancements.tr("开局预测的任务奖励","Initial predicted quest rewards"));
					format(out,rewards.toArray(new String[0]),width);
				}
			}
		}
		if(depth==1 && branch==0) {
			String[] trinkets=InitialSeedPreview.trinkets();
			if(trinkets!=null) {
				out.append("\n\n").append(Enhancements.tr("预测饰品选项","Predicted trinket choices"));
				format(out,trinkets,width);
			}
		}
		return out.toString();
	}
	private static void format(StringBuilder out,String[] entries,int width) {
		if(entries==null || width<=0) {out.append("\n").append(Enhancements.tr("无数据","No data")); return;}
		for(String line:entries) {
			String[] v=line.split("\\|",-1);
			if((v.length==7 || v.length==8) && v[0].equals("I")) {
				try {
					int pos=Integer.parseInt(v[2]), qty=Integer.parseInt(v[4]), lvl=Integer.parseInt(v[5]);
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
					if(pos>=0) out.append(" (").append(pos%width+1).append(",").append(pos/width+1).append(")");
					if(!v[3].equals("HEAP")) out.append(" ").append(sourceLabel(v[3]));
				} catch(NumberFormatException ignored) {}
			} else if(v.length==4 && v[0].equals("R")) {
				out.append("\n").append(v[1].contains(".secret.")?Enhancements.tr("暗房：","Secret: "):Enhancements.tr("特殊房间：","Special: "))
					.append(label(v[1])).append(" (").append(v[2]).append(",").append(v[3]).append(")");
			}
		}
	}
	private static String sourceLabel(String type) {
		switch(type) {
			case "GHOST": return Enhancements.tr("[幽灵奖励]","[Ghost reward]");
			case "WANDMAKER": return Enhancements.tr("[老杖匠奖励]","[Wandmaker reward]");
			case "IMP": return Enhancements.tr("[小恶魔奖励]","[Imp reward]");
			case "TRINKET": return Enhancements.tr("[饰品]","[Trinket]");
			case "FIRE": return Enhancements.tr("[献祭奖励]","[Sacrifice reward]");
			case "CHEST": return Enhancements.tr("[宝箱]","[Chest]");
			case "LOCKED_CHEST": return Enhancements.tr("[上锁宝箱]","[Locked chest]");
			case "CRYSTAL_CHEST": return Enhancements.tr("[水晶宝箱]","[Crystal chest]");
			case "MIMIC": return Enhancements.tr("[宝箱怪]","[Mimic]");
			case "STATUE": return Enhancements.tr("[雕像]","[Statue]");
			case "FOR_SALE": return Enhancements.tr("[商店]","[Shop]");
			case "TOMB": return Enhancements.tr("[墓碑]","[Tomb]");
			case "SKELETON": return Enhancements.tr("[骸骨]","[Skeleton]");
			default: return type;
		}
	}
}
