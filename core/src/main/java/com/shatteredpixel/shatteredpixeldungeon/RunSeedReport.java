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
		if(level instanceof RegularLevel) for(Room room:((RegularLevel)level).rooms()) {
			String cls=room.getClass().getName();
			if(special(cls)) lines.add("R|"+cls+"|"+room.left+"|"+room.top);
		}
		Collections.sort(lines);
		return lines.toArray(new String[0]);
	}
	private static boolean special(String cls) {return cls.contains(".secret.") || cls.contains(".special.") || cls.contains(".quest.");}
	private static void append(ArrayList<String> lines,Item item,int pos,String type) {
		if(item!=null) lines.add("I|"+item.getClass().getName()+"|"+pos+"|"+type+"|"+item.quantity()+"|"+item.trueLevel()+"|"+item.cursed);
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
		if(!Dungeon.levelHasBeenGenerated(depth,branch)) return Enhancements.tr("该层尚未生成，暂无实际数据。未来楼层的种子预测尚未实现。","Not generated. Future-floor seed prediction is not implemented.");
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
		if(entries==null || width<=0) return out.append("\n").append(Enhancements.tr("无数据","No data")).toString();
		for(String line:entries) {
			String[] v=line.split("\\|",-1);
			if(v.length==7 && v[0].equals("I")) {
				try {
					int pos=Integer.parseInt(v[2]), qty=Integer.parseInt(v[4]), lvl=Integer.parseInt(v[5]);
					out.append("\n").append(label(v[1]));
					if(lvl!=0) out.append(lvl>0?" +":" ").append(lvl);
					if(qty>1) out.append(" ×").append(qty);
					if(Boolean.parseBoolean(v[6])) out.append(Enhancements.tr(" [诅咒]"," [cursed]"));
					out.append(" (").append(pos%width+1).append(",").append(pos/width+1).append(") ");
					if(!v[3].equals("HEAP")) out.append(v[3]);
				} catch(NumberFormatException ignored) {}
			} else if(v.length==4 && v[0].equals("R")) {
				out.append("\n").append(v[1].contains(".secret.")?Enhancements.tr("暗房：","Secret: "):Enhancements.tr("特殊房间：","Special: "))
					.append(label(v[1])).append(" (").append(v[2]).append(",").append(v[3]).append(")");
			}
		}
		return out.toString();
	}
}
