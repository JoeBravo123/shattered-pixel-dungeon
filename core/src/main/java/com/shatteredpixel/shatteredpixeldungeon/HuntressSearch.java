package com.shatteredpixel.shatteredpixeldungeon;

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;

import java.io.IOException;
import java.util.Arrays;

import static com.shatteredpixel.shatteredpixeldungeon.Enhancements.tr;

/** One explicit batch on the existing interlevel worker. Never resumed from a save. */
public final class HuntressSearch {
	public interface Start { void open() throws IOException; }
	public static final int LIMIT = 500;
	static final int MASK = Challenges.CHAMPION_ENEMIES | Challenges.STRONGER_BOSSES
			| Challenges.NO_FOOD | Challenges.NO_HERBALISM | Challenges.SWARM_INTELLIGENCE | Challenges.DARKNESS;
	// Only the interlevel worker reads temporary settings. Nothing is written to preferences.
	private static final ThreadLocal<Boolean> batch = new ThreadLocal<>();
	static boolean active() { return Boolean.TRUE.equals(batch.get()); }
	private volatile int sewerPass, prisonPass;
	private final int slot = GamesInProgress.curSlot, mask = MASK;
	private final boolean zh = tr("中","en").equals("中");
	private volatile int attempt;
	private volatile boolean stop;
	private volatile String message;
	private volatile boolean matched;

	public static boolean available() {
		return GamesInProgress.selectedClass==HeroClass.HUNTRESS && !GamesInProgress.randomizedClass;
	}

	public void cancel() { stop=true; }
	public boolean matched() { return matched; }
	public String message() { return message; }
	public String progress() {
		return (stop ? tr("本局评完停止 ", "Stopping after ") : tr("猎人搜寻 ", "Huntress "))
				+attempt+"/"+LIMIT+(zh ? " 下水道" : " S")+sewerPass+(zh ? " 监狱" : " P")+prisonPass;
	}

	private boolean context() {
		return slot>=1 && slot<=GamesInProgress.MAX_SLOTS && slot==GamesInProgress.curSlot
				&& active() && mask==SPDSettings.challenges() && SPDSettings.customSeed().isEmpty()
				&& available() && !Dungeon.daily && !Dungeon.dailyReplay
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
		if (!context() || Dungeon.hero==null || Dungeon.hero.heroClass!=HeroClass.HUNTRESS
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
				|| !"HUNTRESS".equals(hero.getString("class")) || hero.getInt("lvl")!=1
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
				|| (!"complete".equals(Dungeon.seedPreviewStatus) && rating.pass()))
			throw new IOException("First floor differs from forecast");
		return rating;
	}

	public void run(Start start) {
		int best=0, missingSupport=0;
		batch.set(true);
		try {
			while (!stop && attempt<LIMIT) {
				if (!empty()) {
					message=tr("空槽或开局条件已改变，停止搜寻。","Slot or settings changed. Search stopped.");
					return;
				}
				if (++attempt>1) Dungeon.initSeed();
				if (!context()) throw new IOException("Changed settings");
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
					if (score.pass()) {
						message=(zh ? "第 "+attempt+" 局入选。首层实测，其余预测。\n"
								: "Kept run "+attempt+". Only F1 is confirmed.\n")+score.explain(zh);
						Bones.commitCandidate();
						matched=true;
						return;
					}
					if (score.gates()==2) {
						if (!score.hasSupport()) missingSupport++;
						else best=Math.max(best,score.total());
					}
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
			message=(stop ? tr("已停止。","Stopped. ") : tr("本批未命中。","No match. "))
					+(zh ? "已淘汰 "+attempt+" 局。下水道达标 "+sewerPass+" 局，监狱达标 "+prisonPass+" 局。"
					: "Discarded "+attempt+" runs. Sewers "+sewerPass+", prison "+prisonPass+".")
					+(missingSupport==0 ? "" : (zh ? "其中 "+missingSupport+" 局到13层仍缺优选戒指和实用法杖。" :
							" No preferred ring or useful wand by F13 in "+missingSupport+" runs."))
					+(prisonPass==missingSupport ? "" : (zh ? "其余最高分 " : " Best eligible ")+best);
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
