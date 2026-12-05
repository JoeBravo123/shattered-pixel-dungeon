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
import com.shatteredpixel.shatteredpixeldungeon.RunSeedReport;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ui.Component;

/** One tap on the current seed. No text input, no search, no simulated turns. */
public class WndRunSeedReport extends Window {
	private final int w;
	private final RenderedTextBlock floor, body;
	private final ScrollPane scroll;
	private int depth,branch;
	public WndRunSeedReport() {
		w=Math.min(PixelScene.uiCamera.width-16,PixelScene.landscape()?218:154);
		depth=Dungeon.depth; branch=Dungeon.branch;
		String seed=Dungeon.seed>=0 && Dungeon.seed<DungeonSeed.TOTAL_SEEDS?DungeonSeed.convertToCode(Dungeon.seed):Long.toString(Dungeon.seed);
		RenderedTextBlock title=PixelScene.renderTextBlock(Enhancements.tr("本局种子 · ","Run seed · ")+seed,8);
		title.maxWidth(w); title.hardlight(TITLE_COLOR); title.setPos(0,0); add(title);
		float y=title.bottom()+3;
		RedButton prev=new RedButton("<"){@Override protected void onClick(){if(depth>1){depth--;branch=0;refresh();}}};
		prev.setRect(0,y,19,16); add(prev);
		RedButton next=new RedButton(">"){@Override protected void onClick(){if(depth<26){depth++;branch=0;refresh();}}};
		next.setRect(w-19,y,19,16); add(next);
		RedButton current=new RedButton(Enhancements.tr("本层","Here"),6){@Override protected void onClick(){depth=Dungeon.depth;branch=Dungeon.branch;refresh();}};
		current.setRect(w-54,y,33,16); add(current);
		floor=PixelScene.renderTextBlock(6); floor.setPos(22,y+3); add(floor);
		Component content=new Component();
		body=PixelScene.renderTextBlock(6); body.setHightlighting(false); body.maxWidth(w-4); content.add(body);
		scroll=new ScrollPane(content); add(scroll);
		int h=(int)Math.min(PixelScene.uiCamera.height-30,PixelScene.landscape()?126:212);
		resize(w,h);
		scroll.setRect(0,y+19,w,Math.max(20,h-y-19));
		refresh();
	}
	private void refresh() {
		floor.text(Enhancements.tr("第","Floor ")+depth+(branch!=0?" / B"+branch:Enhancements.tr("层","")));
		body.text(RunSeedReport.describe(depth,branch),w-4);
		body.setPos(0,0);
		scroll.content().setSize(w-3,Math.max(1,body.height()+2));
		scroll.scrollTo(0,0);
		scroll.setRect(scroll.left(),scroll.top(),scroll.width(),scroll.height());
	}
}
