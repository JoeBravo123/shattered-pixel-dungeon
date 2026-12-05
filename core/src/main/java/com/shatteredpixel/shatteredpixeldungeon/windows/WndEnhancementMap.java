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

package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Enhancements;
import com.shatteredpixel.shatteredpixeldungeon.Enhancements.Feature;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ColorBlock;

/** Snapshot only: this window never reveals cells to the actual game map. */
public class WndEnhancementMap extends Window {
	private static final int UNKNOWN = 0xFF111111;
	private static final int FLOOR = 0xFF827B65;
	private static final int WALL = 0xFF3A3936;
	private static final int WATER = 0xFF386B98;
	private static final int SECRET = 0xFFCD62E1;
	private static final int TRAP = 0xFFE2574D;
	private static final int LOOT = 0xFFFFD75E;
	private static final int HERO = 0xFF55DF83;

	public WndEnhancementMap() {
		int w = PixelScene.landscape() ? 210 : 120;
		if (!Enhancements.mapAvailable()) { resize(w, 0); return; }
		Level level = Dungeon.level;
		boolean full = Feature.FLOOR_MAP.enabled();
		boolean loot = Feature.LOOT.enabled();
		int cols = level.width(), rows = level.height();
		RenderedTextBlock title = PixelScene.renderTextBlock(
				Enhancements.tr("本层地图 · ", "Floor map · ") + Dungeon.depth, 9);
		title.hardlight(TITLE_COLOR);
		title.setPos((w-title.width())/2f, 0);
		add(title);
		float tile = Math.min((w-2f)/cols, (PixelScene.landscape()? 91f:143f)/rows);
		float left = (w-cols*tile)/2f, top = title.bottom()+3;
		// Coalesce horizontal runs to keep the scene graph small.
		for (int row = 0; row < rows; row++) {
			int start = 0;
			int color = colorAt(level, row*cols, full, loot);
			for (int col = 1; col <= cols; col++) {
				int next = col == cols ? 0 : colorAt(level, row*cols+col, full, loot);
				if (col == cols || next != color) {
					ColorBlock block = new ColorBlock((col-start)*tile, tile, color);
					block.x = left + start*tile; block.y = top + row*tile;
					add(block);
					start = col; color = next;
				}
			}
		}
		RenderedTextBlock legend = PixelScene.renderTextBlock(
				Enhancements.tr("绿：角色  蓝：水  灰：地面", "Green: hero  Blue: water  Gray: floor")
				+ (full ? Enhancements.tr("\n紫：暗门  红：陷阱", "\nPurple: secrets  Red: traps") : "")
				+ (loot ? Enhancements.tr("\n黄：物品或容器", "\nYellow: loot / container") : ""), 6);
		legend.maxWidth(w);
		legend.setPos(0, top + rows*tile + 3);
		add(legend);
		resize(w, (int)Math.ceil(legend.bottom()+1));
	}
	private static int colorAt(Level level, int cell, boolean full, boolean loot) {
		if (cell == Dungeon.hero.pos) return HERO;
		if (full && level.map[cell] == Terrain.SECRET_DOOR) return SECRET;
		if (full && (level.map[cell] == Terrain.SECRET_TRAP || level.map[cell] == Terrain.TRAP)) return TRAP;
		if (loot && level.heaps.get(cell) != null && !level.heaps.get(cell).items.isEmpty()) return LOOT;
		if (!full && !level.visited[cell] && !level.mapped[cell] && !level.heroFOV[cell]) return UNKNOWN;
		if (level.water[cell]) return WATER;
		return level.solid[cell] ? WALL : FLOOR;
	}
}
