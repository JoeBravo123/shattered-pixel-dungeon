package com.shatteredpixel.shatteredpixeldungeon;

/** Source codes shared by the initial forecast, floor viewer and elite report. */
final class LootSource {
	private LootSource() {}

	static String label(String source, boolean zh) {
		switch (source) {
			case "MIMIC": return zh ? "宝箱怪·旧记录" : "Mimic (legacy)";
			case "NORMAL_MIMIC": return zh ? "普通宝箱怪" : "Mimic";
			case "GOLDEN_MIMIC": return zh ? "黄金宝箱怪" : "Golden mimic";
			case "CRYSTAL_MIMIC": return zh ? "水晶宝箱怪" : "Crystal mimic";
			case "EBONY_MIMIC": return zh ? "黑檀宝箱怪" : "Ebony mimic";
			case "CRYSTAL_CHEST": return zh ? "水晶宝箱" : "Crystal chest";
			case "FOR_SALE": return zh ? "商店购买" : "Shop purchase";
			default: return "";
		}
	}
}
