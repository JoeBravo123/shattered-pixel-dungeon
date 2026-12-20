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
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndEnhancementMap;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRunSeedReport;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;

/** Read-only, opt-in helpers. Never identify items, advance RNG, or mutate a level. */
public final class Enhancements {
	private Enhancements() {}

	public enum Feature {
		ITEM_IDENTITY("item_identity", "物品真实名称", "True item names"),
		ITEM_DETAILS("item_details", "装备等级与诅咒", "Item levels and curses"),
		ENEMY_STATS("enemy_stats", "敌人详细属性", "Enemy statistics"),
		FLOOR_MAP("floor_map", "楼层全图与暗门", "Floor map and secrets"),
		LOOT("loot", "宝箱与物品预览", "Loot and chest preview"),
		SEED_REPORT("seed_report", "本局种子分析", "Current run seed report");

		private final String key, zh, en;
		Feature(String key, String zh, String en) {
			this.key = key; this.zh = zh; this.en = en;
		}
		public String label() { return tr(zh, en); }
		public boolean enabled() { return SPDSettings.enhancement(key); }
		public void enabled(boolean enabled) { SPDSettings.enhancement(key, enabled); }
	}

	public static String tr(String zh, String en) {
		return Messages.lang().code().startsWith("zh") ? zh : en;
	}

	public static boolean inAdventure() {
		return ShatteredPixelDungeon.scene() instanceof GameScene
				&& Dungeon.hero != null && Dungeon.level != null
				&& !Dungeon.daily && !Dungeon.dailyReplay;
	}

	public static boolean active(Feature feature) {
		return feature.enabled() && inAdventure();
	}

	public static boolean readyForPreview() {
		return inAdventure() && Dungeon.hero.isAlive() && Dungeon.hero.ready
				&& com.shatteredpixel.shatteredpixeldungeon.actors.Actor.idleOrCurrent(Dungeon.hero);
	}

	/** Shared entry point for HUD and settings; rejected taps must have feedback. */
	public static void openPreview(boolean seedReport) {
		if (!(seedReport ? active(Feature.SEED_REPORT) : mapAvailable())) return;
		if (!readyForPreview()) {
			GameScene.show(new WndMessage(tr("请等角色行动结束后再查看。", "Wait for your turn before opening the preview.")));
			return;
		}
		GameScene.show(seedReport ? new WndRunSeedReport() : new WndEnhancementMap());
	}

	public static boolean mapAvailable() {
		return active(Feature.FLOOR_MAP) || active(Feature.LOOT);
	}

	public static String itemInfo(Item item) {
		String original = item.info();
		if (!inAdventure()) return original;
		StringBuilder extra = new StringBuilder();
		if (Feature.ITEM_IDENTITY.enabled() && !item.isIdentified()) {
			extra.append(tr("真实名称：", "True name: ")).append(item.trueName());
		}
		if (Feature.ITEM_DETAILS.enabled()) {
			if (item.isUpgradable() && !item.levelKnown) {
				if (extra.length() > 0) extra.append("\n");
				extra.append(tr("实际等级：", "Actual level: ")).append(item.level());
			}
			if (!item.cursedKnown && (item.isUpgradable() || item.cursed)) {
				if (extra.length() > 0) extra.append("\n");
				extra.append(item.cursed ? tr("存在诅咒", "Cursed") : tr("无诅咒", "Not cursed"));
			}
		}
		return extra.length() == 0 ? original : original + "\n\n" + extra;
	}

	public static String heapInfo(Heap heap) {
		String original = heap.info();
		if (!active(Feature.LOOT) || heap.items.isEmpty()) return original;
		StringBuilder extra = new StringBuilder(tr("容器内容：", "Contents: "));
		int count = 0;
		for (Item item : heap.items) {
			if (count == 4) { extra.append(" …"); break; }
			if (count++ > 0) extra.append(" / ");
			extra.append(item.trueName());
			if (item.quantity() > 1) extra.append(" ×").append(item.quantity());
		}
		return original + "\n\n" + extra;
	}

	// Relative to the hero at the instant the champion enters view.
	public static String bearing(int from, int to, int width) {
		int x=to%width-from%width, y=to/width-from/width;
		String h=x<0 ? "左" : x>0 ? "右" : "";
		String v=y<0 ? "上" : y>0 ? "下" : "";
		String ns=y<0 ? "N" : y>0 ? "S" : "";
		String ew=x<0 ? "W" : x>0 ? "E" : "";
		return tr(h+v,ns+ew);
	}

	public static String mobInfo(Mob mob) {
		String original = mob.info();
		if (mob instanceof Mimic && active(Feature.LOOT)) {
			original = RunSeedReport.sourceLabel(RunSeedReport.mimicSource((Mimic)mob))+"\n"+original;
		}
		if (!active(Feature.ENEMY_STATS)) return original;
		return original + "\n\n" + tr("生命：", "HP: ") + mob.HP + "/" + mob.HT
				+ "  " + tr("基础闪避：", "Base evasion: ") + mob.defenseSkill
				+ "  " + tr("经验：", "XP: ") + mob.EXP;
	}
}
