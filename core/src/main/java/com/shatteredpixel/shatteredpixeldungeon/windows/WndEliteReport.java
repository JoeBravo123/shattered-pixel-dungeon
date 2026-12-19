package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.EliteReport;
import com.shatteredpixel.shatteredpixeldungeon.Enhancements;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.IconButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ui.Component;

/** Shared by the initial result, the HUD shortcut and the game menu. */
public class WndEliteReport extends Window {
	public WndEliteReport() {
		int w=Math.min(PixelScene.uiCamera.width-22,PixelScene.landscape()?222:166);
		RenderedTextBlock title=PixelScene.renderTextBlock(Enhancements.tr("六挑搜寻报告","Elite run report"),9);
		title.hardlight(TITLE_COLOR);
		title.setPos(3,(18-title.height())/2f);
		add(title);
		IconButton close=new IconButton(Icons.CLOSE.get()) {
			@Override protected void onClick(){ WndEliteReport.this.hide(); }
		};
		close.setRect(w-18,0,18,18);
		add(close);

		Component content=new Component();
		RenderedTextBlock body=PixelScene.renderTextBlock(7);
		body.setHightlighting(true);
		body.text(EliteReport.text(),w-8);
		body.setPos(3,1);
		content.add(body);
		int full=(int)Math.ceil(body.bottom()+4);
		int h=Math.min(PixelScene.uiCamera.height-32,full+22);
		resize(w,h);
		ScrollPane pane=new ScrollPane(content);
		add(pane);
		content.setSize(w,full);
		pane.setRect(0,21,w,h-22);
		pane.scrollTo(0,0);
	}
}
