package com.shatteredpixel.shatteredpixeldungeon;

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;

import java.io.IOException;
import java.util.ArrayList;

/** In-memory decision points. The last entry is the current prompt, never an undo target. */
public final class TurnHistory {
	private TurnHistory() {}
	private static final ArrayList<Frame> frames = new ArrayList<>(4);
	private static int slot, depth, branch, requested;
	private static long seed;
	private static boolean resumed;

	private static final class Frame {
		final Bundle game, floor;
		final int pos, hp, ht;
		final float time;
		Frame(Hero h, float t) {
			time = t;
			pos = h.pos;
			hp = h.HP;
			ht = h.HT;
			game = Dungeon.gameState(slot, true);
			floor = Dungeon.levelState();
		}
	}

	static void clear() {
		frames.clear();
		requested = 0;
		resumed = false;
	}

	private static boolean sameFloor() {
		return slot == GamesInProgress.curSlot && seed == Dungeon.seed
				&& depth == Dungeon.depth && branch == Dungeon.branch;
	}

	public static void capture(Hero h) {
		if (h != Dungeon.hero || Dungeon.level == null || Dungeon.daily || Dungeon.dailyReplay
				|| InitialSeedPreview.simulating() || HuntressSearch.active() || !h.isAlive()
				|| GamesInProgress.curSlot <= 0 || Game.switchingScene()) return;
		if (!sameFloor()) clear();
		slot = GamesInProgress.curSlot;
		seed = Dungeon.seed;
		depth = Dungeon.depth;
		branch = Dungeon.branch;
		float t = Statistics.duration + Actor.now();
		if (resumed) {
			resumed = false;
			return;
		}
		if (!frames.isEmpty()) {
			Frame last = frames.get(frames.size()-1);
			if (last.time == t && last.pos == h.pos && last.hp == h.HP) return;
		}
		try {
			// Normalize actor times exactly as saveAll does, without disk I/O.
			Actor.fixTime();
			Frame next = new Frame(h, t);
			if (frames.size() == 4) frames.remove(0);
			frames.add(next);
		} catch (RuntimeException failure) {
			clear();
			ShatteredPixelDungeon.reportException(failure);
		}
	}

	public static int available() {
		return Enhancements.readyForPreview() && sameFloor() && requested == 0
				? Math.max(0, frames.size()-1) : 0;
	}

	public static String[] options() {
		String[] labels = new String[available()];
		for (int i=0; i<labels.length; i++) {
			Frame f = frames.get(frames.size()-2-i);
			labels[i] = Enhancements.tr("撤回 "+(i+1)+" 步", "Undo "+(i+1))+"  ·  HP "+f.hp+"/"+f.ht;
		}
		return labels;
	}

	public static boolean select(int steps) {
		if (steps < 1 || steps > available() || Game.switchingScene()) return false;
		requested = steps;
		InterlevelScene.mode = InterlevelScene.Mode.UNDO;
		Game.switchScene(InterlevelScene.class);
		return true;
	}

	// Only called by InterlevelScene, after the old actor thread has stopped.
	public static boolean restore() throws IOException {
		int keep = frames.size() - requested;
		if (!sameFloor() || requested <= 0 || keep < 1 || Dungeon.daily || Dungeon.dailyReplay) {
			clear();
			return false;
		}
		ArrayList<Frame> retained = new ArrayList<>(frames.subList(0,keep));
		Frame target = retained.get(keep-1);
		Dungeon.saveAll();
		try {
			Dungeon.readGame(slot, true, target.game);
			Actor.clear();
			Level restored = Dungeon.readLevel(target.floor);
			if (!sameFloor() || Dungeon.hero == null || Dungeon.hero.pos != target.pos
					|| Dungeon.hero.HP != target.hp || !restored.insideMap(target.pos)) return false;
			Dungeon.switchLevel(restored,target.pos);
			frames.addAll(retained);
			resumed = true;
			return true;
		} catch (RuntimeException | IOException failure) {
			clear();
			ShatteredPixelDungeon.reportException(failure);
			return false;
		}
	}
}
