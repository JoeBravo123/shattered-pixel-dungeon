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

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.ui.GameLog;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;
import com.watabou.utils.Random;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;

/** Speculative, pre-init replay on the existing interlevel worker. Never runs during play. */
public final class InitialSeedPreview {
	private InitialSeedPreview() {}
	private static final int FORMAT = 3;
	private static final String NAME = "/seed-preview-e3.dat";
	private static final ThreadLocal<Boolean> sim = new ThreadLocal<>();
	public static volatile int progress = 0;
	private static Bundle memory;
	private static long memoryId;
	public static boolean simulating() { return Boolean.TRUE.equals(sim.get()); }

	public static void prepareNewRun() {
		Dungeon.seedPreviewId = 0;
		memory = null; memoryId = 0;
		if (!Enhancements.Feature.SEED_REPORT.enabled() || Dungeon.hero != null ||
				Dungeon.daily || Dungeon.dailyReplay || GamesInProgress.curSlot < 1 ||
				GamesInProgress.selectedClass == null) return;
		final long seed = Dungeon.seed;
		final String seedText = Dungeon.customSeedText;
		final int slot = GamesInProgress.curSlot;
		final int challenges = SPDSettings.challenges();
		final String heroClass = GamesInProgress.selectedClass.name();
		final long id = (System.currentTimeMillis() ^ System.nanoTime()) | 1L;
		Bundle result = new Bundle();
		result.put("format", FORMAT);
		result.put("game_version", Game.versionCode);
		result.put("seed", seed); result.put("class", heroClass);
		result.put("challenges", challenges); result.put("id", id);
		boolean complete = false, rngScoped = false, fileScoped = false;
		try {
			sim.set(true); progress = 1;
			Random.beginPreview(seed); rngScoped = true;
			FileUtils.beginPreviewReadOnly(); fileScoped = true;
			Dungeon.level = null;
			Dungeon.init();
			// Peek at the initial trinket deck, then restore before generating any floor.
			Bundle deck = new Bundle();
			Generator.storeInBundle(deck);
			ArrayList<String> trinkets = new ArrayList<>();
			for (int i=0; i<4; i++) RunSeedReport.append(trinkets,Generator.random(Generator.Category.TRINKET),-1,"TRINKET");
			Generator.restoreFromBundle(deck);
			result.put("trinkets", trinkets.toArray(new String[0]));
			boolean ghost=false, wandmaker=false, imp=false;
			long start=System.nanoTime();
			for (int depth=1; depth<=25; depth++) {
				progress = depth;
				if (Thread.currentThread().isInterrupted() || System.nanoTime()-start>30_000_000_000L)
					throw new IllegalStateException("Seed analysis budget exhausted");
				Dungeon.depth = depth; Dungeon.branch = 0;
				Level level = Dungeon.newLevel();
				ArrayList<String> lines = new ArrayList<>(Arrays.asList(RunSeedReport.capture(level)));
				if (!ghost && Ghost.Quest.weapon != null && Ghost.Quest.armor != null) {
					RunSeedReport.append(lines,Ghost.Quest.weapon,-1,"GHOST",Ghost.Quest.enchant == null ? "" : Ghost.Quest.enchant.getClass().getName());
					RunSeedReport.append(lines,Ghost.Quest.armor,-1,"GHOST",Ghost.Quest.glyph == null ? "" : Ghost.Quest.glyph.getClass().getName());
					ghost=true;
				}
				if (!wandmaker && Wandmaker.Quest.wand1 != null) {
					RunSeedReport.append(lines,Wandmaker.Quest.wand1,-1,"WANDMAKER");
					RunSeedReport.append(lines,Wandmaker.Quest.wand2,-1,"WANDMAKER"); wandmaker=true;
				}
				if (!imp && !Imp.Quest.rewardOptions.isEmpty()) {
					for (Item item:Imp.Quest.rewardOptions) RunSeedReport.append(lines,item,-1,"IMP");
					imp=true;
				}
				Bundle floor = new Bundle();
				floor.put("width", level.width()); floor.put("entries", lines.toArray(new String[0]));
				result.put("floor_"+depth, floor);
			}
			complete = true;
		} catch (RuntimeException | LinkageError ex) {
			Game.reportException(new RuntimeException("Initial seed preview failed", ex));
		} finally {
			try {
				Dungeon.level = null; Dungeon.hero = null;
				Actor.clear(); Mob.clearHeldAllies(); Imp.Quest.rewardOptions.clear();
				Dungeon.seed = seed; Dungeon.customSeedText = seedText;
				Dungeon.depth = 1; Dungeon.branch = 0; GameLog.wipe();
			} finally {
				if (fileScoped) FileUtils.endPreviewReadOnly();
				if (rngScoped) Random.endPreview();
				sim.remove(); progress = 0;
			}
		}
		// Caller now executes the original Dungeon.init and first-floor generation.
		if (complete) {
			try {
				FileUtils.bundleToFile(GamesInProgress.gameFolder(slot)+NAME,result);
				Dungeon.seedPreviewId = id; memory = result; memoryId = id;
			} catch (IOException | RuntimeException ex) {
				Game.reportException(new RuntimeException("Unable to cache seed preview",ex));
			}
		}
	}
	private static Bundle cache() {
		if (Dungeon.seedPreviewId==0 || Dungeon.hero==null || Dungeon.daily || Dungeon.dailyReplay ||
				Dungeon.initialVersion!=Game.versionCode) return null;
		try {
			Bundle b=memoryId==Dungeon.seedPreviewId?memory:null;
			if (b==null) b=FileUtils.bundleFromFile(GamesInProgress.gameFolder(GamesInProgress.curSlot)+NAME);
			if (b==null || b.isNull() || b.getInt("format")!=FORMAT || b.getInt("game_version")!=Game.versionCode ||
					b.getLong("id")!=Dungeon.seedPreviewId || b.getLong("seed")!=Dungeon.seed ||
					b.getInt("challenges")!=Dungeon.challenges || !Dungeon.hero.heroClass.name().equals(b.getString("class"))) return null;
			memory=b; memoryId=Dungeon.seedPreviewId; return b;
		} catch(IOException | RuntimeException ex) {return null;}
	}
	public static Bundle floor(int depth,int branch) {
		if (branch!=0 || depth<1 || depth>25) return null;
		Bundle b=cache();
		return b==null || !b.contains("floor_"+depth) ? null : b.getBundle("floor_"+depth);
	}
	public static String[] trinkets() {
		Bundle b=cache(); return b==null || !b.contains("trinkets") ? null : b.getStringArray("trinkets");
	}
}
