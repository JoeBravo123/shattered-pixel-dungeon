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

import com.shatteredpixel.shatteredpixeldungeon.Enhancements;
import com.shatteredpixel.shatteredpixeldungeon.Enhancements.Feature;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.CheckBox;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;

public class WndEnhancements extends Window {
	private final CheckBox[] toggles = new CheckBox[Feature.values().length];
	private RedButton mapButton, seedButton;

	public WndEnhancements() {
		int w = PixelScene.landscape() ? 200 : 120;
		RenderedTextBlock title = PixelScene.renderTextBlock(Enhancements.tr("增强功能", "Enhancements"), 9);
		title.hardlight(TITLE_COLOR);
		title.setPos((w - title.width()) / 2f, 0);
		add(title);
		RenderedTextBlock intro = PixelScene.renderTextBlock(Enhancements.tr(
				"各功能独立开关，仅提供信息预览。每日挑战中停用。",
				"Independent, read-only helpers. Disabled in daily runs."), 6);
		intro.maxWidth(w);
		intro.setPos(0, title.bottom() + 3);
		add(intro);
		float y = intro.bottom() + 3;
		Feature[] features = Feature.values();
		for (int i = 0; i < features.length; i++) {
			final Feature f = features[i];
			CheckBox check = new CheckBox(f.label()) {
				@Override protected void onClick() {
					super.onClick();
					f.enabled(checked());
					refreshMapButton();
				}
			};
			toggles[i] = check;
			check.checked(f.enabled());
			if (PixelScene.landscape()) {
				check.setRect((i%2)*(w/2+1), y, w/2-1, 15);
				if(i%2==1 || i==features.length-1) y=check.bottom()+1;
			} else {
				check.setRect(0,y,w,15); y=check.bottom()+1;
			}
			add(check);
		}
		if (Enhancements.inAdventure()) {
			mapButton = new RedButton(Enhancements.tr("查看本层地图", "Current floor map")) {
				@Override protected void onClick() {
					if (Enhancements.mapAvailable() && Enhancements.readyForPreview()) ShatteredPixelDungeon.scene().addToFront(new WndEnhancementMap());
				}
			};
			mapButton.setRect(0, y + 2, w, 16);
			add(mapButton);
			y = mapButton.bottom() + 1;
			seedButton = new RedButton(Enhancements.tr("查看本局种子", "Current run seed")) {
				@Override protected void onClick() {
					if (Enhancements.active(Feature.SEED_REPORT) && Enhancements.readyForPreview()) ShatteredPixelDungeon.scene().addToFront(new WndRunSeedReport());
				}
			};
			seedButton.setRect(0,y+2,w,16); add(seedButton);
			y=seedButton.bottom()+1;
			refreshMapButton();
		}
		RedButton reset = new RedButton(Enhancements.tr("全部关闭", "Disable all")) {
			@Override protected void onClick() {
				for (int i = 0; i < toggles.length; i++) {
					Feature.values()[i].enabled(false);
					toggles[i].checked(false);
				}
				refreshMapButton();
			}
		};
		reset.setRect(0, y + 2, w, 16);
		add(reset);
		resize(w, (int)Math.ceil(reset.bottom()));
	}
	private void refreshMapButton() {
		if (mapButton != null) mapButton.enable(Enhancements.mapAvailable());
		if (seedButton != null) seedButton.enable(Enhancements.active(Feature.SEED_REPORT));
	}
}
