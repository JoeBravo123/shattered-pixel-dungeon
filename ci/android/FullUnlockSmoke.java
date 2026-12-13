package com.shatteredpixel.shatteredpixeldungeon;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.journal.*;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;
import java.lang.reflect.Proxy;
import java.nio.file.Path;

// No scene, rendering or hero required. Use the actual profile persistence APIs.
public final class FullUnlockSmoke {
    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Path dir = java.nio.file.Files.createTempDirectory("shpd-unlock-");
        Game.version = "4.0.3";
        Game.versionCode = 932;
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(),
                new Class<?>[]{Files.class}, (proxy, method, argv) -> {
                    if (method.getName().equals("absolute")) return new FileHandle((String)argv[0]);
                    throw new UnsupportedOperationException(method.getName());
                });
        FileUtils.setDefaultFileProperties(Files.FileType.Absolute, dir.toString()+"/");
        try {
            // Reproduce the first-run HeroSelect/Journal entry: no TitleScene ever runs.
            Badges.loadGlobal();
            Journal.loadGlobal();
            verify();
            require(FileUtils.fileExists(Badges.BADGES_FILE), "badges.dat not persisted");
            require(FileUtils.fileExists(Journal.JOURNAL_FILE), "journal.dat not persisted");

            Class<?> item = Catalog.MELEE_WEAPONS.items().iterator().next();
            Class<?> entity = Bestiary.REGIONAL.entities().iterator().next();
            Catalog.countUses(item, 7);
            Bestiary.countEncounters(entity, 9);
            Journal.saveGlobal();
            // Read persisted flags separately, not only the automatic unlock path.
            require(Badges.restore(FileUtils.bundleFromFile(Badges.BADGES_FILE)).size()
                    == Badges.Badge.values().length, "persisted badges");
            Bundle journal = FileUtils.bundleFromFile(Journal.JOURNAL_FILE);
            for (boolean seen : journal.getBooleanArray("catalog_seen")) require(seen, "persisted catalog flag");
            for (boolean seen : journal.getBooleanArray("bestiary_seen")) require(seen, "persisted bestiary flag");
            int catalogCount=0, bestiaryCount=0;
            for(Catalog c:Catalog.values()) catalogCount+=c.totalItems();
            for(Bestiary b:Bestiary.values()) bestiaryCount+=b.totalEntities();
            require(journal.getBooleanArray("catalog_seen").length==catalogCount,"persisted catalog count");
            require(journal.getBooleanArray("bestiary_seen").length==bestiaryCount,"persisted bestiary count");
            Document.unload();
            Document.restore(journal);
            for(Document d:Document.values()) for(String p:d.pageNames()) require(d.isPageRead(p),"persisted document "+d+":"+p);

            Badges.unload();
            Journal.unload();
            Badges.loadGlobal();
            Journal.loadGlobal();
            verify();
            require(Catalog.useCount(item)==7, "usage counter was reset");
            require(Bestiary.encounterCount(entity)==9, "encounter counter was reset");
            System.out.println("FULL_UNLOCK_PROFILE_PASS: fresh load, persisted flags, reload, counters");
            verifyDeathRemainsIsolation(dir);
            verifyWellRoomRecords();
        } finally {
            java.nio.file.Files.walk(dir).sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try { java.nio.file.Files.deleteIfExists(p); } catch(java.io.IOException e) { throw new RuntimeException(e); }
            });
        }
    }

    @SuppressWarnings("unchecked")
    private static void verifyDeathRemainsIsolation(Path dir) throws Exception {
        // Reproduce death on floor 3, then speculative generation reaching floor 3.
        Bundle remains = new Bundle();
        remains.put("level", 3);
        remains.put("branch", 0);
        remains.put("hero_class", HeroClass.WARRIOR);
        FileUtils.bundleToFile("bones.dat", remains);
        byte[] before = java.nio.file.Files.readAllBytes(dir.resolve("bones.dat"));
        Dungeon.daily = Dungeon.dailyReplay = false;
        Dungeon.challenges = 0;
        Dungeon.customSeedText = "";
        Dungeon.branch = 0;
        java.lang.reflect.Field field = InitialSeedPreview.class.getDeclaredField("sim");
        field.setAccessible(true);
        ThreadLocal<Boolean> scope = (ThreadLocal<Boolean>) field.get(null);
        scope.set(true);
        FileUtils.beginPreviewReadOnly();
        try {
            require(InitialSeedPreview.simulating(), "preview scope missing");
            boolean blocked = false;
            try { FileUtils.bundleToFile("bones.dat", new Bundle()); }
            catch (IllegalStateException expected) { blocked = true; }
            require(blocked, "preview write guard disabled");
            for (int pass=0; pass<2; pass++) {
                for (int depth=1; depth<=25; depth++) {
                    Dungeon.depth = depth;
                    require(Bones.get()==null, "preview consumed death remains at "+depth);
                }
            }
            require(java.util.Arrays.equals(before, java.nio.file.Files.readAllBytes(dir.resolve("bones.dat"))),
                    "preview modified bones.dat");
        } finally {
            FileUtils.endPreviewReadOnly();
            scope.remove();
        }
        Dungeon.depth = 3;
        java.util.ArrayList<com.shatteredpixel.shatteredpixeldungeon.items.Item> loot = Bones.get();
        require(loot!=null && loot.size()==1 &&
                loot.get(0) instanceof com.shatteredpixel.shatteredpixeldungeon.items.remains.SealShard,
                "real floor lost death remains");
        require(FileUtils.bundleFromFile("bones.dat").getInt("level")==0, "real floor did not consume remains");
        require(Bones.get()==null, "remains consumed twice");
        System.out.println("SEED_PREVIEW_BONES_PASS: repeated preview preserved floor-3 remains; real generation consumed once");
    }

    private static void verifyWellRoomRecords() {
        int[] health=new int[100], awareness=new int[100];
        health[22]=1; awareness[77]=1;
        require(RunSeedReport.wellInRoom(health,0,10,1,1,4,4),"health room position");
        require(!RunSeedReport.wellInRoom(awareness,0,10,1,1,4,4),"other well leaked into room");
        require(RunSeedReport.wellInRoom(new int[]{1},77,10,6,6,9,9),"saved trimmed blob position");
        String prefix="com.shatteredpixel.shatteredpixeldungeon.";
        String room="R|"+prefix+"levels.rooms.special.MagicWellRoom|1|1";
        String secret="R|"+prefix+"levels.rooms.secret.SecretWellRoom|6|6";
        String typed=room+"|"+prefix+"actors.blobs.WaterOfHealth";
        String typedSecret=secret+"|"+prefix+"actors.blobs.WaterOfAwareness";
        String[] original={room,secret};
        String[] enriched=RunSeedReport.enrichWellRooms(original,java.util.Arrays.asList(typed,typedSecret));
        require(enriched[0].equals(typed) && enriched[1].equals(typedSecret),"well type recovery");
        require(original[0].equals(room),"original snapshot mutated");
        require(RunSeedReport.enrichWellRooms(enriched,java.util.Collections.<String>emptyList())[0].equals(typed),"used well type erased");
        require(RunSeedReport.enrichWellRooms(original,java.util.Collections.<String>emptyList())[0].equals(room),"invented absent well");
        System.out.println("SEED_PREVIEW_WELLS_PASS: room mapping, saved blob offsets, legacy snapshots");
    }

    private static void verify() {
        for(Badges.Badge b:Badges.Badge.values()) require(Badges.isUnlocked(b),"badge "+b);
        for(HeroClass h:HeroClass.values()) require(h.isUnlocked(),"hero "+h);
        for(Catalog c:Catalog.values()) require(c.totalSeen()==c.totalItems(),"catalog "+c);
        for(Bestiary b:Bestiary.values()) require(b.totalSeen()==b.totalEntities(),"bestiary "+b);
        for(Document d:Document.values()) for(String p:d.pageNames()) require(d.isPageRead(p),"document "+d+":"+p);
    }
}
