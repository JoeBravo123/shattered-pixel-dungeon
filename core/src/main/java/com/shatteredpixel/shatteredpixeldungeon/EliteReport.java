package com.shatteredpixel.shatteredpixeldungeon;

import com.watabou.utils.Bundle;
import static com.shatteredpixel.shatteredpixeldungeon.Enhancements.tr;

/** A snapshot of the accepted run. Never reroll, load a level or infer an attempt number. */
public final class EliteReport {
	static final String KEY="elite_report_v1";
	private static Bundle report;
	private static int slot;
	private static boolean tried, allowRebuild;

	private EliteReport() {}

	static void clear() {
		report=null;
		slot=-1;
		tried=false;
		allowRebuild=HuntressSearch.active();
	}

	static void load(int save,Bundle game) {
		clear();
		allowRebuild=!game.contains("elite_manual_v1");
		if (game.contains(KEY)) {
			report=game.getBundle(KEY);
			slot=save;
		}
	}

	static void save(int save,Bundle game) {
		if (save==slot && valid(report)) game.put(KEY,report);
		else if (!allowRebuild && eligible()) game.put("elite_manual_v1",true);
	}

	private static boolean eligible() {
		return Dungeon.hero!=null && Dungeon.seedPreviewId!=0 && Dungeon.challenges==HuntressSearch.MASK
				&& !Dungeon.daily && !Dungeon.dailyReplay && "".equals(Dungeon.customSeedText)
				&& "complete".equals(Dungeon.seedPreviewStatus);
	}

	private static boolean valid(Bundle b) {
		return b!=null && !b.isNull() && eligible() && b.getLong("id")==Dungeon.seedPreviewId
				&& b.getLong("seed")==Dungeon.seed && Dungeon.hero.heroClass.name().equals(b.getString("hero"))
				&& b.contains("text") && !b.getString("text").isEmpty();
	}

	private static Bundle snapshot(HuntressScore score,String text) {
		Bundle b=new Bundle();
		b.put("id",Dungeon.seedPreviewId);
		b.put("seed",Dungeon.seed);
		b.put("hero",Dungeon.hero.heroClass.name());
		b.put("text",text);
		b.put("minimum",score.minimum);
		b.put("loot_plan",true);
		b.put("ghost",score.ghostHint());
		b.put("pair",score.ghostKey());
		return b;
	}

	static void record(HuntressScore score,String text) {
		slot=GamesInProgress.curSlot;
		report=snapshot(score,text);
		tried=true;
		InitialSeedPreview.rememberReport(report);
	}

	// Called on scene creation or explicit open, never once per frame.
	public static boolean available() {
		if (!eligible()) return false;
		if (slot==GamesInProgress.curSlot && valid(report)) return true;
		if (!allowRebuild || (tried && slot==GamesInProgress.curSlot)) return false;
		slot=GamesInProgress.curSlot;
		tried=true;
		report=null;
		try {
			Bundle cached=InitialSeedPreview.savedReport();
			if (valid(cached)) {
				report=cached;
				return true;
			}
			// Older builds stored floor entries but no proof that search was used.
			// Label a qualifying reconstruction explicitly and never change selectedClass.
			boolean zh=tr("中","en").equals("中");
			HuntressScore score=forecast(zh);
			if (score==null || !score.pass()) return false;
			report=snapshot(score,Dungeon.hero.heroClass.title()+tr(" · 按开局缓存重算，楼层为预测。\n",
					" · Reconstructed from the initial forecast.\n")+score.explain(zh));
			return true;
		} catch (RuntimeException ex) {
			return false;
		}
	}

	private static HuntressScore forecast(boolean zh) {
		String[][] floors=new String[HuntressScore.LAST+1][];
		for (int d=1;d<=HuntressScore.LAST;d++) {
			Bundle f=InitialSeedPreview.floor(d,0);
			if (f==null || !f.contains("entries")) return null;
			floors[d]=f.getStringArray("entries");
		}
		return HuntressScore.through(floors,Dungeon.challenges,zh,HuntressScore.LAST,
				EliteProfile.valueOf(Dungeon.hero.heroClass.name()),
				report!=null && report.contains("minimum") ? report.getInt("minimum") : 105);
	}

	public static String text() {
		if (!available()) return tr("本局报告不可用。","Report unavailable for this run.");
		String original=report.getString("text");
		if (report.getBoolean("loot_plan")) return original;
		// Display-only refresh for existing runs. Preserve the accepted snapshot,
		// attempt number and Ghost decision; never regenerate a missing forecast.
		try {
			boolean zh=tr("中","en").equals("中");
			HuntressScore score=forecast(zh);
			if (score!=null && score.pass()
					&& score.ghostKey().equals(report.getString("pair"))
					&& score.ghostHint().equals(report.getString("ghost"))) {
				return original.substring(0,original.indexOf('\n')+1)
						+tr("按开局缓存重算，已消耗的资源请忽略。\n",
							"Updated from the initial forecast. Ignore spent resources.\n")+score.explain(zh);
			}
		} catch (RuntimeException ignored) {
			// Old, incomplete or incompatible data must not hide the original report.
		}
		return original;
	}

	public static String ghostAdvice(String weapon,int weaponLevel,String enchant,String armor,int armorLevel,String glyph) {
		String key=weapon+"|"+weaponLevel+"|"+enchant+"|"+armor+"|"+armorLevel+"|"+glyph;
		return available() && key.equals(report.getString("pair")) ? report.getString("ghost") : "";
	}
}
