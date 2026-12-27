package com.shatteredpixel.shatteredpixeldungeon;

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;

import java.io.IOException;
import java.util.Arrays;

import static com.shatteredpixel.shatteredpixeldungeon.Enhancements.tr;

/** One explicit elite search on the existing interlevel worker. Never resumed from a save. */
public final class HuntressSearch {
	public interface Start { void open() throws IOException; }
	private final HeroClass heroClass=GamesInProgress.selectedClass;
	public static final int MIN_SCORE=80, DEFAULT_SCORE=145, MAX_SCORE=180;
	public static int clampScore(int value) {
		return Math.max(MIN_SCORE,Math.min(MAX_SCORE,value));
	}
	private final int minimum=SPDSettings.eliteMinimum();
	private final boolean seededBow;
	public HuntressSearch(boolean bow) { seededBow=bow && heroClass==HeroClass.HUNTRESS; }
	static final int MASK = Challenges.CHAMPION_ENEMIES | Challenges.STRONGER_BOSSES
			| Challenges.NO_FOOD | Challenges.NO_HERBALISM | Challenges.SWARM_INTELLIGENCE | Challenges.DARKNESS;
	// Only the interlevel worker reads temporary settings. Nothing is written to preferences.
	private static final ThreadLocal<Integer> batch = new ThreadLocal<>();
	static boolean active() { return batch.get()!=null; }
	static int minimumScore() {
		Integer frozen=batch.get();
		return frozen==null ? SPDSettings.eliteMinimum() : frozen;
	}
	private volatile int sewerPass, prisonPass, platePass;
	private final int slot = GamesInProgress.curSlot, mask = MASK;
	private final boolean zh = tr("中","en").equals("中");
	private long attempt;
	private volatile long evaluated;
	private volatile boolean stop;
	private volatile String message;
	private volatile boolean matched;

	public static boolean available() {
		return GamesInProgress.selectedClass!=null && !GamesInProgress.randomizedClass && GamesInProgress.selectedClass.isUnlocked();
	}

	public void cancel() { stop=true; }
	public boolean matched() { return matched; }
	public String message() { return message; }
	public String progress() {
		return (stop ? tr("正在停止","Stopping") : tr("已评估","Evaluated"))+"  "+evaluated+"  ·  ≥"+minimum;
	}

	public int passed(int stage) {
		return stage==0 ? sewerPass : stage==1 ? prisonPass : platePass;
	}

	private boolean context() {
		return slot>=1 && slot<=GamesInProgress.MAX_SLOTS && slot==GamesInProgress.curSlot
				&& active() && mask==SPDSettings.challenges() && SPDSettings.customSeed().isEmpty()
				&& available() && GamesInProgress.selectedClass==heroClass && !Dungeon.daily && !Dungeon.dailyReplay
				&& "".equals(Dungeon.customSeedText);
	}

	private String levelFile() { return GamesInProgress.depthFile(slot,1,0); }

	private boolean empty() {
		if (!context() || Dungeon.hero!=null || GamesInProgress.gameExists(slot)
				|| FileUtils.fileLength(GamesInProgress.gameFile(slot))>1) return false;
		for (String name : FileUtils.filesInDir(GamesInProgress.gameFolder(slot))) {
			if (name.startsWith("depth") || name.endsWith(".spdtmp") || name.equals("seed-preview-e3.dat"))
				return false;
		}
		return true;
	}

	private void checkSave(long seed, long id) throws IOException {
		if (!context() || Dungeon.hero==null || Dungeon.hero.heroClass!=heroClass
				|| Dungeon.depth!=1 || Dungeon.branch!=0 || Dungeon.challenges!=mask || Dungeon.seed!=seed
				|| id==0 || Dungeon.seedPreviewId!=id || Dungeon.level==null
				|| Dungeon.level.enhancementSeedSnapshot==null) throw new IOException("Invalid session");
		Bundle game=FileUtils.bundleFromFile(GamesInProgress.gameFile(slot));
		Bundle hero=game.getBundle("hero");
		Bundle level=FileUtils.bundleFromFile(levelFile()).getBundle("level");
		if (hero.isNull() || level.isNull() || !game.contains("seed") || game.getLong("seed")!=seed
				|| game.getLong("enhancement_seed_preview_id")!=id || game.getInt("challenges")!=mask
				|| !game.contains("branch") || game.getInt("branch")!=0 || game.getInt("depth")!=1
				|| !game.contains("custom_seed") || !game.getString("custom_seed").isEmpty()
				|| game.getBoolean("daily") || game.getBoolean("daily_replay")
				|| !BowRolls.matches(game,seededBow) || !heroClass.name().equals(hero.getString("class")) || hero.getInt("lvl")!=1
				|| !level.contains("enhancement_seed_snapshot") || !Arrays.equals(
				level.getStringArray("enhancement_seed_snapshot"),Dungeon.level.enhancementSeedSnapshot))
			throw new IOException("Candidate save changed or incomplete");
	}

	private HuntressScore score() throws IOException {
		String[][] floors=new String[HuntressScore.LAST+1][];
		floors[1]=Dungeon.level.enhancementSeedSnapshot;
		int last=HuntressScore.LAST;
		if (("hunt:"+HuntressScore.SEWERS).equals(Dungeon.seedPreviewStatus)) last=HuntressScore.SEWERS;
		else if (("hunt:"+HuntressScore.PRISON).equals(Dungeon.seedPreviewStatus)) last=HuntressScore.PRISON;
		else if (("hunt:"+HuntressScore.CAVES).equals(Dungeon.seedPreviewStatus)) last=HuntressScore.CAVES;
		else if (("hunt:"+HuntressScore.LAST).equals(Dungeon.seedPreviewStatus)) last=HuntressScore.LAST;
		else if (!"complete".equals(Dungeon.seedPreviewStatus)) throw new IOException("Incomplete report");
		for (int d=2; d<=last; d++) {
			Bundle b=InitialSeedPreview.floor(d,0);
			if (b==null || !b.contains("entries")) throw new IOException("Missing forecast");
			floors[d]=b.getStringArray("entries");
		}
		HuntressScore rating=HuntressScore.through(floors,mask,zh,last);
		// A preview can shorten generation but never authorize deletion by itself.
		if ((last==HuntressScore.SEWERS && rating.gates()>0)
				|| (last==HuntressScore.PRISON && rating.gates()>1)
				|| (last==HuntressScore.CAVES && rating.caveReady())
				|| (!"complete".equals(Dungeon.seedPreviewStatus) && rating.pass()))
			throw new IOException("First floor differs from forecast");
		return rating;
	}

	public void run(Start start) {
		int best=0;
		batch.set(minimum);
		try {
			while (!stop) {
				if (!empty()) {
					message=tr("空槽或开局条件已改变，停止搜寻。","Slot or settings changed. Search stopped.");
					return;
				}
				if (++attempt>1) Dungeon.initSeed();
				if (!context()) throw new IOException("Changed settings");
				BowRolls.start(seededBow);
				long seed=Dungeon.seed;
				Bones.beginCandidate();
				try {
					start.open(); // includes Dungeon.switchLevel and the first real save
					long id=Dungeon.seedPreviewId;
					checkSave(seed,id);
					HuntressScore score=score();
					checkSave(seed,id);
					if (score.gates()>=1) sewerPass++;
					if (score.gates()>=2) prisonPass++;
					if (score.gates()==2 && score.caveReady() && score.hasPlate()) platePass++;
					evaluated=attempt;
					if (score.pass()) {
						message=heroClass.title()+" · "+(zh ? "第 "+attempt+" 局入选。首层实测，其余预测。\n"
								: "Kept run "+attempt+". Only F1 is confirmed.\n")+score.explain(zh);
						EliteReport.record(score,message);
						Bones.commitCandidate();
						matched=true;
						return;
					}
					if (score.gates()==2 && score.caveReady() && score.hasPlate())
						best=Math.max(best,score.total());
					// Do not use deleteGame(slot,true): it sweeps all depth files.
					Dungeon.deleteGame(slot,false);
					if (FileUtils.fileLength(GamesInProgress.gameFile(slot))!=1)
						throw new IOException("Delete not verified");
					if (!FileUtils.deleteFile(levelFile())) throw new IOException("Floor cleanup failed");
					InitialSeedPreview.removeSlotCache(slot);
					Actor.clear();
					Dungeon.hero=null;
					Dungeon.level=null;
				} finally {
					Bones.endCandidate();
				}
			}
			message=zh ? "已停止。已淘汰 "+attempt+" 局，过前三层 "+sewerPass+"，监狱 "+prisonPass+
					"，含天然强化板甲 "+platePass+"。"+(best>0 ? "最高分 "+best : "")
					: "Stopped after "+attempt+". F3 "+sewerPass+", F8 "+prisonPass+", plate "+platePass+
					(best>0 ? ". Best "+best : "");
		} catch (IOException | RuntimeException | LinkageError ex) {
			if (slot>=1 && slot<=GamesInProgress.MAX_SLOTS) GamesInProgress.setUnknown(slot);
			message=tr("开局、评分或存档核验异常，已停止。请检查存档槽 ",
					"Start, score or save check failed. Check slot ")+slot+" ("+ex.getClass().getSimpleName()+")";
			ShatteredPixelDungeon.reportException(ex);
		} finally {
			batch.remove();
		}
	}
}
