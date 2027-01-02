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
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultMirror;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import java.util.IdentityHashMap;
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
	public static volatile boolean vaultPhase;
	private static Bundle memory;
	private static long memoryId;
	private static int memorySlot = -1;
	private static boolean pendingPersist;
	private static long failedReadId;
	private static String cacheIssue = "";
	public static boolean simulating() { return Boolean.TRUE.equals(sim.get()); }

	public static void prepareNewRun() {
		EliteReport.clear();
		Dungeon.seedPreviewId = 0;
		Dungeon.seedPreviewStatus = "";
		clearMemory();
		if (Dungeon.hero != null || GamesInProgress.curSlot < 1 ||
				GamesInProgress.selectedClass == null) {
			Dungeon.seedPreviewStatus = "invalid-start";
			return;
		}
		// A new run owns this slot. Never reuse the previous run's preview.
		removeSlotCache(GamesInProgress.curSlot);
		if (!Enhancements.Feature.SEED_REPORT.enabled()) {
			Dungeon.seedPreviewStatus = "disabled";
			return;
		}
		if (Dungeon.daily || Dungeon.dailyReplay) {
			Dungeon.seedPreviewStatus = "daily";
			return;
		}
		final long seed = Dungeon.seed;
		final String seedText = Dungeon.customSeedText;
		final int slot = GamesInProgress.curSlot;
		final int challenges = SPDSettings.challenges();
		final String heroClass = GamesInProgress.selectedClass.name();
		// Keep the token exactly representable by JSON implementations using doubles.
		final long id = ((System.currentTimeMillis() ^ System.nanoTime()) & 0x1fffffffffffffL) | 1L;
		Bundle result = new Bundle();
		result.put("format", FORMAT);
		result.put("game_version", Game.versionCode);
		result.put("seed", seed); result.put("class", heroClass);
		result.put("challenges", challenges); result.put("id", id);
		boolean complete = false, rngScoped = false, fileScoped = false;
		int completedFloors = 0;
		String[][] checkpoint = HuntressSearch.active() ? new String[HuntressScore.LAST+1][] : null;
		int cutoff = 0;
		int activeFloor = 0;
		int impFloor = 0, catalystFloor = 0;
		String failure = "";
		try {
			sim.set(true); progress = 1;
			Random.beginPreview(seed); rngScoped = true;
			FileUtils.beginPreviewReadOnly(); fileScoped = true;
			Dungeon.level = null;
			Dungeon.init();
			result.put("trinkets", peekTrinkets());
			boolean ghost=false, wandmaker=false;
			long start=System.nanoTime();
			for (int depth=1; depth<=25; depth++) {
				progress = depth;
				activeFloor = depth;
				if (Thread.currentThread().isInterrupted())
					throw new IllegalStateException("interrupted");
				if (System.nanoTime()-start>60_000_000_000L)
					throw new IllegalStateException("budget-exhausted");
				Dungeon.depth = depth; Dungeon.branch = 0;
				Level level = Dungeon.newLevel();
				ArrayList<String> lines;
				try {
					lines = new ArrayList<>(Arrays.asList(RunSeedReport.capture(level)));
				} catch (RuntimeException | LinkageError ex) {
					// A failed report extraction must not invalidate the rest of level generation.
					failure = "capture:" + depth + ":" + errorKind(ex);
					Game.reportException(new RuntimeException("Seed report capture failed at floor "+depth, ex));
					continue;
				}
				if (!ghost && Ghost.Quest.weapon != null && Ghost.Quest.armor != null) {
					RunSeedReport.append(lines,Ghost.Quest.weapon,-1,"GHOST",Ghost.Quest.enchant == null ? "" : Ghost.Quest.enchant.getClass().getName());
					RunSeedReport.append(lines,Ghost.Quest.armor,-1,"GHOST",Ghost.Quest.glyph == null ? "" : Ghost.Quest.glyph.getClass().getName());
					ghost=true;
				}
				if (!wandmaker && Wandmaker.Quest.wand1 != null) {
					RunSeedReport.append(lines,Wandmaker.Quest.wand1,-1,"WANDMAKER");
					RunSeedReport.append(lines,Wandmaker.Quest.wand2,-1,"WANDMAKER"); wandmaker=true;
				}
				if (RunSeedReport.hasImpRoom(level)) impFloor=depth;
				if (catalystFloor==0 && RunSeedReport.hasCatalyst(lines.toArray(new String[0]))) catalystFloor=depth;
				Bundle floor = new Bundle();
				floor.put("width", level.width()); floor.put("entries", lines.toArray(new String[0]));
				result.put("floor_"+depth, floor);
				completedFloors++;
				if (checkpoint!=null && depth<=HuntressScore.LAST && completedFloors==depth) {
					checkpoint[depth]=lines.toArray(new String[0]);
					if (depth==HuntressScore.SEWERS || depth==HuntressScore.PRISON || depth==HuntressScore.CAVES || depth==HuntressScore.LAST) {
						HuntressScore rating=HuntressScore.through(checkpoint,challenges,false,depth);
						int needed=depth==HuntressScore.SEWERS ? 1 : 2;
						if (rating.gates()<needed || (depth==HuntressScore.CAVES && !rating.caveReady())
								|| (depth==HuntressScore.LAST && !rating.pass())) {
							cutoff=depth;
							break;
						}
					}
				}
			}
			// Only replay the optional branch after all mainline floors succeeded.
			complete = completedFloors == 25;
			if (complete && impFloor>0) {
				vaultPhase=true;
				try {
					Bundle vault=previewVault(impFloor,seed,seedText);
					if (vault!=null) result.put("vault",vault);
				} catch (RuntimeException | LinkageError ex) {
					Game.reportException(new RuntimeException("Optional Imp vault preview failed",ex));
				} finally { vaultPhase=false; }
			}
		} catch (RuntimeException | LinkageError ex) {
			failure = "generation:" + activeFloor + ":" + errorKind(ex);
			Game.reportException(new RuntimeException("Initial seed preview failed at floor "+activeFloor, ex));
		} finally {
			try {
				Dungeon.level = null; Dungeon.hero = null;
				Actor.clear(); Mob.clearHeldAllies(); Imp.Quest.rewardOptions.clear();
				Dungeon.seed = seed; Dungeon.customSeedText = seedText;
				Dungeon.depth = 1; Dungeon.branch = 0; GameLog.wipe();
			} finally {
				if (fileScoped) FileUtils.endPreviewReadOnly();
				if (rngScoped) Random.endPreview();
				sim.remove(); progress = 0; vaultPhase=false;
			}
		}
		// Caller now executes the original Dungeon.init and first-floor generation.
		result.put("imp_floor",impFloor);
		result.put("catalyst_floor",catalystFloor);
		result.put("floor_count",completedFloors);
		Dungeon.seedPreviewStatus = cutoff>0 ? "hunt:"+cutoff : complete ? "complete" :
				(failure.isEmpty() ? "partial:" + completedFloors : failure);
		if (completedFloors > 0) {
			// Publish successful floors even if a later floor or the cache write failed.
			result.put("status", Dungeon.seedPreviewStatus);
			Dungeon.seedPreviewId = id;
			memory = result; memoryId = id; memorySlot = slot;
			pendingPersist = true;
			persistPending(slot);
		}
	}

	private static String errorKind(Throwable ex) {
		if ("budget-exhausted".equals(ex.getMessage())) return "budget-exhausted";
		if ("interrupted".equals(ex.getMessage())) return "interrupted";
		String message=ex.getMessage();
		String detail=ex.getClass().getSimpleName();
		if(message!=null && !message.isEmpty()) {
			message=message.replace('\n',' ').replace('\r',' ');
			detail+=" ("+message.substring(0,Math.min(140,message.length()))+")";
		}
		StackTraceElement[] trace=ex.getStackTrace();
		if(trace.length>0) {
			String cls=trace[0].getClassName();
			detail+=" @ "+cls.substring(cls.lastIndexOf('.')+1)+"."+trace[0].getMethodName();
			if(trace[0].getLineNumber()>0) detail+=":"+trace[0].getLineNumber();
		}
		return detail;
	}

	private static void clearMemory() {
		memory = null; memoryId = 0; memorySlot = -1;
		pendingPersist = false; failedReadId = 0; cacheIssue = "";
	}

	public static void removeSlotCache(int slot) {
		if (slot < 1 || simulating()) return;
		if (memorySlot == slot) clearMemory();
		try {
			String path = GamesInProgress.gameFolder(slot)+NAME;
			FileUtils.deleteFile(path);
			FileUtils.deleteFile(path+".spdtmp");
		} catch (RuntimeException ex) {
			Game.reportException(new RuntimeException("Unable to clear previous seed preview",ex));
		}
	}

	private static boolean matches(Bundle b, long id, long seed, int challenges, String heroClass) {
		return b != null && !b.isNull() && b.getInt("format")==FORMAT
				&& b.getInt("game_version")==Game.versionCode && b.getLong("id")==id
				&& b.getLong("seed")==seed && b.getInt("challenges")==challenges
				&& heroClass.equals(b.getString("class"));
	}

	private static void persistPending(int slot) {
		if (!pendingPersist || memory == null || memorySlot != slot ||
				memoryId != Dungeon.seedPreviewId || simulating()) return;
		try {
			String path = GamesInProgress.gameFolder(slot)+NAME;
			FileUtils.bundleToFile(path,memory);
			// FileUtils may not propagate a failed Bundle.write. Verify the actual on-disk bundle.
			Bundle written = FileUtils.bundleFromFile(path);
			if (!matches(written,memoryId,memory.getLong("seed"),
					memory.getInt("challenges"),memory.getString("class")))
				throw new IOException("Seed preview readback mismatch");
			for(int depth=1; depth<=25; depth++) {
				String key="floor_"+depth;
				if(memory.contains(key) && (!written.contains(key) ||
						!Arrays.equals(memory.getBundle(key).getStringArray("entries"),
								written.getBundle(key).getStringArray("entries"))))
					throw new IOException("Missing or damaged seed preview floor "+depth);
			}
			pendingPersist = false;
			cacheIssue = "";
		} catch (IOException | RuntimeException ex) {
			cacheIssue = "write:" + errorKind(ex);
			Game.reportException(new RuntimeException("Unable to cache seed preview",ex));
		}
	}

	// If the sidecar cannot be persisted, preserve the already-generated results in the game bundle.
	static void storeFallback(int slot, Bundle game, boolean checkpoint) {
		if (!checkpoint) persistPending(slot);
		if (pendingPersist && memory != null && memorySlot == slot && memoryId == Dungeon.seedPreviewId)
			game.put("enhancement_seed_preview_fallback", memory);
	}

	static void restoreFallback(int slot, Bundle game) {
		clearMemory();
		if (Dungeon.seedPreviewId != 0 && game.contains("enhancement_seed_preview_fallback")) {
			Bundle b=game.getBundle("enhancement_seed_preview_fallback");
			if (!b.isNull() && b.getLong("id")==Dungeon.seedPreviewId) {
				memory=b; memoryId=Dungeon.seedPreviewId; memorySlot=slot;
				pendingPersist=true;
			}
		}
	}

	public static String statusText() {
		Bundle b = cache();
		String status = Dungeon.seedPreviewStatus;
		int n=0;
		if(b!=null) {
			for(int depth=1;depth<=25;depth++) if(b.contains("floor_"+depth)) n++;
			if(n==25) return "";
			if(b.contains("status")) status=b.getString("status");
		}
		String reason;
		if("disabled".equals(status)) reason=Enhancements.tr("开局时未开启种子分析。","Seed analysis was off when this run began.");
		else if("daily".equals(status)) reason=Enhancements.tr("每日挑战不支持预测。","Daily runs do not support predictions.");
		else if("invalid-start".equals(status)) reason=Enhancements.tr("开局条件不满足。","Invalid new-run state.");
		else if(status.startsWith("generation:") || status.startsWith("capture:")) {
			String[] parts=status.split(":",3);
			String error=parts.length>2?parts[2]:"";
			reason=Enhancements.tr("预分析在第 ","Preview failed at floor ")+parts[1]+
					Enhancements.tr(" 层：",": ")+
					("budget-exhausted".equals(error)?Enhancements.tr("超过时间预算","time budget exhausted"):error);
		} else if(!cacheIssue.isEmpty()) reason=Enhancements.tr("缓存不可用：","Cache unavailable: ")+cacheIssue;
		else reason=Enhancements.tr("没有有效的开局预测记录。","No valid initial forecast.");
		return (b!=null?Enhancements.tr("已保留预测 ","Retained forecast ")+n+"/25. ":"")+reason;
	}
	// Identical setup on both passes. No extra RNG draws from the live adventure.
	private static String[] peekTrinkets() {
		Bundle deck=new Bundle();
		Generator.storeInBundle(deck);
		ArrayList<String> trinkets=new ArrayList<>();
		try {
			for(int i=0;i<4;i++) RunSeedReport.append(trinkets,Generator.random(Generator.Category.TRINKET),-1,"TRINKET");
		} finally { Generator.restoreFromBundle(deck); }
		return trinkets.toArray(new String[0]);
	}
	private static Bundle previewVault(int impFloor,long seed,String seedText) {
		Dungeon.seed=seed; Dungeon.customSeedText=seedText; Dungeon.level=null;
		Dungeon.init();
		peekTrinkets();
		long start=System.nanoTime();
		for(int d=1;d<=impFloor;d++) {
			progress=d;
			if(Thread.currentThread().isInterrupted() || System.nanoTime()-start>20_000_000_000L)
				throw new IllegalStateException("Vault replay budget exhausted");
			Dungeon.depth=d; Dungeon.branch=0;
			Level main=Dungeon.newLevel();
			if(d==impFloor && (!RunSeedReport.hasImpRoom(main) || Imp.Quest.rewardOptions.isEmpty())) return null;
		}
		IdentityHashMap<Item,Boolean> finalRewards=new IdentityHashMap<>();
		for(Item reward:Imp.Quest.rewardOptions) finalRewards.put(reward,true);
		Dungeon.depth=impFloor; Dungeon.branch=1; Dungeon.level=null; Actor.clear();
		VaultLevel vault=new VaultLevel();
		vault.createForSeedPreview();
		IdentityHashMap<Room,ArrayList<String>> groups=new IdentityHashMap<>();
		for(Heap heap:vault.heaps.valueList()) for(Item item:heap.items) {
			if(finalRewards.containsKey(item)) continue;
			Room room=vault.room(heap.pos);
			if(!groups.containsKey(room)) groups.put(room,new ArrayList<String>());
			RunSeedReport.append(groups.get(room),item,heap.pos,heap.type.name());
		}
		for(Mob mob:vault.mobs) if(mob instanceof VaultMirror && ((VaultMirror)mob).reward!=null) {
			Room room=vault.room(mob.pos);
			if(!groups.containsKey(room)) groups.put(room,new ArrayList<String>());
			RunSeedReport.append(groups.get(room),((VaultMirror)mob).reward,mob.pos,"VAULT_MIRROR");
		}
		ArrayList<Room> rooms=new ArrayList<>(vault.rooms());
		java.util.Collections.sort(rooms,new java.util.Comparator<Room>() {
			@Override public int compare(Room a,Room b) {
				int n=Integer.compare(a.top,b.top);
				return n!=0?n:Integer.compare(a.left,b.left);
			}
		});
		if(groups.containsKey(null)) rooms.add(null);
		Bundle data=new Bundle();
		int count=0;
		for(Room room:rooms) {
			ArrayList<String> lines=groups.get(room);
			if(lines==null || lines.isEmpty()) continue;
			java.util.Collections.sort(lines);
			Bundle group=new Bundle();
			group.put("class",room==null?"":room.getClass().getName());
			group.put("entries",lines.toArray(new String[0]));
			data.put("room_"+count++,group);
		}
		data.put("count",count);
		data.put("floor",impFloor);
		return data;
	}
	public static int impFloor() {
		Bundle b=cache();
		if(b==null) return 0;
		if(b.contains("imp_floor")) return b.getInt("imp_floor");
		for(int d=17;d<=19;d++) {
			if(!b.contains("floor_"+d)) continue;
			String[] lines=b.getBundle("floor_"+d).getStringArray("entries");
			if(RunSeedReport.hasImpRoom(lines)) return d;
		}
		return 0;
	}
	public static int catalystFloor() {
		Bundle b=cache();
		if(b==null) return 0;
		if(b.contains("catalyst_floor")) return b.getInt("catalyst_floor");
		for(int d=1;d<=25;d++) if(b.contains("floor_"+d)
				&& RunSeedReport.hasCatalyst(b.getBundle("floor_"+d).getStringArray("entries"))) return d;
		return 0;
	}
	public static Bundle vault(int depth) {
		Bundle b=cache();
		if(b==null || !b.contains("vault")) return null;
		Bundle data=b.getBundle("vault");
		return !data.isNull() && data.getInt("floor")==depth ? data : null;
	}
	// Persist the accepted summary with the verified preview immediately, without rewriting game.dat.
	static void rememberReport(Bundle report) {
		Bundle b=cache();
		if (b==null) return;
		b.put(EliteReport.KEY,report);
		pendingPersist=true;
		persistPending(GamesInProgress.curSlot);
	}

	static Bundle savedReport() {
		Bundle b=cache();
		return b!=null && b.contains(EliteReport.KEY) ? b.getBundle(EliteReport.KEY) : null;
	}

	private static Bundle cache() {
		if (Dungeon.seedPreviewId==0 || Dungeon.hero==null || Dungeon.daily || Dungeon.dailyReplay) return null;
		if (Dungeon.initialVersion!=Game.versionCode) {cacheIssue="version"; return null;}
		int slot=GamesInProgress.curSlot;
		try {
			Bundle b=memoryId==Dungeon.seedPreviewId && memorySlot==slot?memory:null;
			if (b==null) {
				if (failedReadId==Dungeon.seedPreviewId) return null;
				b=FileUtils.bundleFromFile(GamesInProgress.gameFolder(slot)+NAME);
			}
			if (!matches(b,Dungeon.seedPreviewId,Dungeon.seed,Dungeon.challenges,Dungeon.hero.heroClass.name())) {
				cacheIssue="identity-mismatch"; failedReadId=Dungeon.seedPreviewId;
				return null;
			}
			memory=b; memoryId=Dungeon.seedPreviewId; memorySlot=slot; return b;
		} catch(IOException | RuntimeException ex) {
			cacheIssue="read:"+errorKind(ex); failedReadId=Dungeon.seedPreviewId;
			Game.reportException(new RuntimeException("Unable to read seed preview",ex));
			return null;
		}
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
