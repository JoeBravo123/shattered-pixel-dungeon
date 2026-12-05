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
import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.IconButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ui.Component;

/** One tap on the current seed. No text input, no search, no simulated turns. */
public class WndRunSeedReport extends Window {
	private final int w;
	private final RenderedTextBlock floor, body;
	private final ScrollPane scroll;
	private final IconButton prev, next;
	private final StyledButton current, overview;
	private final float contentTop;
	private int depth,branch;
	public WndRunSeedReport() {
		w=Math.min(PixelScene.uiCamera.width-16,PixelScene.landscape()?218:154);
		depth=Dungeon.depth; branch=Dungeon.branch;
		String seed=Dungeon.seed>=0 && Dungeon.seed<DungeonSeed.TOTAL_SEEDS?DungeonSeed.convertToCode(Dungeon.seed):Long.toString(Dungeon.seed);
		RenderedTextBlock title=PixelScene.renderTextBlock(Enhancements.tr("本局种子 · ","Run seed · ")+seed,8);
		title.maxWidth(w); title.hardlight(TITLE_COLOR); title.setPos((w-title.width())/2f,0); add(title);
		float y=title.bottom()+5;
		prev=new IconButton(Icons.LEFTARROW.get()){@Override protected void onClick(){if(depth>0){depth--;branch=0;refresh();}}};
		prev.setRect(0,y,18,18); add(prev);
		next=new IconButton(Icons.RIGHTARROW.get()){@Override protected void onClick(){if(depth<26){depth++;branch=0;refresh();}}};
		next.setRect(w-18,y,18,18); add(next);
		current=new StyledButton(Chrome.Type.GREY_BUTTON_TR,Enhancements.tr("本层","Here"),6){@Override protected void onClick(){depth=Dungeon.depth;branch=Dungeon.branch;refresh();}};
		current.setRect(w-47,y+1,28,16); add(current);
		overview=new StyledButton(Chrome.Type.GREY_BUTTON_TR,Enhancements.tr("总览","Overview"),6){@Override protected void onClick(){depth=0;branch=0;refresh();}};
		overview.setRect(19,y+1,28,16); add(overview);
		floor=PixelScene.renderTextBlock(8); add(floor);
		floor.setPos(22,y+3);
		contentTop=y+22;
		Component content=new Component();
		body=PixelScene.renderTextBlock(6); body.setHightlighting(true); body.maxWidth(w-6); content.add(body);
		scroll=new ScrollPane(content); add(scroll);
		resize(w,(int)contentTop+32);
		refresh();
	}

	private void refresh() {
		floor.text(depth==0?Enhancements.tr("总览","Summary"):Enhancements.tr("第","Floor ")+depth+Enhancements.tr("层","")+(branch!=0?" / B"+branch:""));
		floor.maxWidth(Math.max(12,w-96));
		floor.setPos((w-floor.width())/2f,prev.top()+(18-floor.height())/2f);
		prev.enable(depth>0);
		overview.enable(depth!=0);
		next.enable(depth<26);
		current.enable(depth!=Dungeon.depth || branch!=Dungeon.branch);
		body.text(RunSeedReport.describe(depth,branch),w-6);
		body.setPos(2,0);
		float contentHeight=Math.max(1,body.height()+3);
		int maxHeight=Math.min(PixelScene.uiCamera.height-30,PixelScene.landscape()?126:212);
		int h=Math.min(maxHeight,(int)Math.ceil(contentTop+Math.max(24,contentHeight)+2));
		resize(w,h);
		scroll.content().setSize(w,contentHeight);
		scroll.setRect(0,contentTop,w,Math.max(12,h-contentTop-2));
		scroll.scrollTo(0,0);
	}
}
