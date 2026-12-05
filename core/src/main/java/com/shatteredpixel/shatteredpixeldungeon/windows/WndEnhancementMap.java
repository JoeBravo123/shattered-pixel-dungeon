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
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.tiles.TerrainFeaturesTilemap;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Image;

/** Composites native scene layers into a read-only, cropped floor miniature. */
public class WndEnhancementMap extends Window {
	public WndEnhancementMap() {
		int w = Math.min(PixelScene.uiCamera.width-16, PixelScene.landscape()? 224 : 164);
		if (!Enhancements.mapAvailable() || !Enhancements.readyForPreview()) {
			RenderedTextBlock msg = PixelScene.renderTextBlock(Enhancements.tr("请等角色行动结束后重试。","Wait for your turn, then try again."), 6);
			msg.maxWidth(w); msg.setPos(0,0); add(msg);
			resize(w,(int)Math.ceil(msg.bottom()+2)); return;
		}
		Level level = Dungeon.level;
		boolean full = Feature.FLOOR_MAP.enabled();
		boolean loot = Feature.LOOT.enabled();
		int cols = level.width(), rows = level.height();
		RenderedTextBlock title = PixelScene.renderTextBlock(Enhancements.tr("本层地图 · ", "Floor map · ") + Dungeon.depth, 9);
		title.hardlight(TITLE_COLOR);
		title.setPos((w-title.width())/2f, 0);
		add(title);
		RenderedTextBlock legend = PixelScene.renderTextBlock(
				Enhancements.tr("绿：角色", "Green: hero")
				+ (full ? Enhancements.tr("  紫：暗门  红：陷阱", "  Purple: secret door  Red: trap") : "")
				+ (loot ? Enhancements.tr("  黄：物品", "  Yellow: loot") : ""), 6);
		legend.maxWidth(w);
		// Trim unused rock margins, preserving the original terrain coordinates internally.
		boolean[] draw=new boolean[level.length()];
		int minX=cols, minY=rows, maxX=-1, maxY=-1;
		for(int cell=0;cell<level.length();cell++) {
			boolean seen=visibleCell(level,cell,full);
			draw[cell]=seen && (!plainWall(level.map[cell]) || boundaryWall(level,cell,full));
			Heap heap=loot?level.heaps.get(cell):null;
			if(draw[cell] || (heap!=null && !heap.items.isEmpty()) || cell==Dungeon.hero.pos) {
				int cx=cell%cols,cy=cell/cols;
				minX=Math.min(minX,cx); maxX=Math.max(maxX,cx);
				minY=Math.min(minY,cy); maxY=Math.max(maxY,cy);
			}
		}
		if(maxX<minX || maxY<minY) {minX=0;minY=0;maxX=cols-1;maxY=rows-1;}
		minX=Math.max(0,minX-1); minY=Math.max(0,minY-1);
		maxX=Math.min(cols-1,maxX+1); maxY=Math.min(rows-1,maxY+1);
		int viewCols=maxX-minX+1,viewRows=maxY-minY+1;
		float top=title.bottom()+3;
		float available=Math.max(32,PixelScene.uiCamera.height-34-top-legend.height());
		float tile=Math.min((w-2f)/viewCols,available/viewRows);
		float left=(w-viewCols*tile)/2f;
		ColorBlock bg=new ColorBlock(viewCols*tile,viewRows*tile,0xFF000000);
		bg.x=left; bg.y=top; add(bg);

		// Use the same terrain, occlusion, raised geometry and wall frames as the real scene.
		// Brighten the hero's current vision slightly; outside it remain readable without fog.
		for(int cy=minY;cy<=maxY;cy++) for(int cx=minX;cx<=maxX;cx++) {
			int cell=cy*cols+cx;
			if(!draw[cell]) continue;
			float x=left+(cx-minX)*tile,y=top+(cy-minY)*tile;
			float light=level.heroFOV[cell]?1f:0.72f;
			for(Image img:GameScene.previewTerrainLayers(cx,cy)) {
				img.brightness(light);
				addTile(img,x,y,tile);
			}
		}
		// Keep spoiler markers above all terrain and decorative overlays, including hidden traps.
		for(int cy=minY;cy<=maxY;cy++) for(int cx=minX;cx<=maxX;cx++) {
			int cell=cy*cols+cx;
			float x=left+(cx-minX)*tile,y=top+(cy-minY)*tile;
			if(draw[cell]) {
				Trap trap=level.traps.get(cell);
				if(full && trap!=null && !trap.visible) {
					Image icon=TerrainFeaturesTilemap.getTrapVisual(trap);
					if(icon!=null) addTile(icon,x,y,tile);
				}
				if(full && level.map[cell]==Terrain.SECRET_DOOR) marker(x,y,tile,0xFFDA69EF);
				if(full && trap!=null && trap.active) marker(x,y,tile,0xFFEF6254);
			}
			if(loot) {
				Heap heap=level.heaps.get(cell);
				if(heap!=null && !heap.items.isEmpty()) {
					addTile(new ItemSprite(heap),x,y,tile);
					marker(x,y,tile,0xFFFFD75E);
				}
			}
			if(cell==Dungeon.hero.pos) {
				ColorBlock dot=new ColorBlock(tile*.65f,tile*.65f,0xFF55DF83);
				dot.x=x+tile*.175f; dot.y=y+tile*.175f; add(dot);
			}
		}
		legend.setPos(0,top+viewRows*tile+3); add(legend);
		resize(w,(int)Math.ceil(legend.bottom()+2));
	}
	// Render a one-tile wall outline, not the solid rock filling the unused map rectangle.
	private static boolean plainWall(int terrain) {
		return terrain==Terrain.WALL || terrain==Terrain.WALL_DECO;
	}
	private static boolean visibleCell(Level level,int cell,boolean full) {
		return full || level.visited[cell] || level.mapped[cell] || level.heroFOV[cell];
	}
	private static boolean boundaryWall(Level level,int cell,boolean full) {
		int cols=level.width(), rows=level.height(), cx=cell%cols, cy=cell/cols;
		for(int dy=-1;dy<=1;dy++) for(int dx=-1;dx<=1;dx++) {
			if(dx==0 && dy==0) continue;
			int x=cx+dx,y=cy+dy;
			if(x<0 || y<0 || x>=cols || y>=rows) continue;
			int other=y*cols+x;
			// In loot-only mode, do not infer unknown neighbouring rooms.
			if(visibleCell(level,other,full) && !plainWall(level.map[other])) return true;
		}
		return false;
	}
	private void addTile(Image img,float x,float y,float tile) {
		if(img.width()<=0 || img.height()<=0) return;
		img.origin.set(0,0);
		float scale=tile/Math.max(img.width(),img.height());
		img.scale.set(scale);
		img.x=x; img.y=y; add(img);
	}
	private void marker(float x,float y,float tile,int color) {
		ColorBlock mark=new ColorBlock(tile,Math.max(.5f,tile*.20f),color);
		mark.x=x; mark.y=y; add(mark);
	}
}
