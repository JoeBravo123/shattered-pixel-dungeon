"""Apply the profile-only unlock variant to an ephemeral Android CI checkout."""
from pathlib import Path

ROOT = Path("core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/")
EDITS = [
  [
    "journal/Catalog.java",
    "\tpublic static void unload(){",
    "\tstatic void unlockEnhancedProfile() {\n\t\tfor (Catalog cat : values()) {\n\t\t\tfor (java.util.Map.Entry<Class<?>, Boolean> entry : cat.seen.entrySet()) {\n\t\t\t\tif (!entry.getValue()) {\n\t\t\t\t\tentry.setValue(true);\n\t\t\t\t\tJournal.saveNeeded = true;\n\t\t\t\t}\n\t\t\t}\n\t\t}\n\t}\n\n\tpublic static void unload(){"
  ],
  [
    "journal/Bestiary.java",
    "\tpublic static void unload(){",
    "\tstatic void unlockEnhancedProfile() {\n\t\tfor (Bestiary cat : values()) {\n\t\t\tfor (java.util.Map.Entry<Class<?>, Boolean> entry : cat.seen.entrySet()) {\n\t\t\t\tif (!entry.getValue()) {\n\t\t\t\t\tentry.setValue(true);\n\t\t\t\t\tJournal.saveNeeded = true;\n\t\t\t\t}\n\t\t\t}\n\t\t}\n\t}\n\n\tpublic static void unload(){"
  ],
  [
    "journal/Document.java",
    "\tpublic static void unload(){",
    "\tstatic void unlockEnhancedProfile() {\n\t\tfor (Document doc : values()) {\n\t\t\tfor (java.util.Map.Entry<String, Integer> page : doc.pagesStates.entrySet()) {\n\t\t\t\tif (page.getValue() != READ) {\n\t\t\t\t\tpage.setValue(READ);\n\t\t\t\t\tJournal.saveNeeded = true;\n\t\t\t\t}\n\t\t\t}\n\t\t}\n\t}\n\n\tpublic static void unload(){"
  ],
  [
    "Badges.java",
    "\t\t\t} catch (IOException e) {\n\t\t\t\tglobal = new HashSet<>();\n\t\t\t}\n\t\t}\n\t}\n\n\tpublic static void saveGlobal(){",
    "\t\t\t} catch (IOException e) {\n\t\t\t\tglobal = new HashSet<>();\n\t\t\t}\n\t\t}\n\t\t// Apply after the actual profile is restored, regardless of entry scene.\n\t\tif (!InitialSeedPreview.simulating()) {\n\t\t\tboolean changed = false;\n\t\t\tfor (Badge badge : Badge.values()) changed |= global.add(badge);\n\t\t\tif (changed) saveNeeded = true;\n\t\t\tif (saveNeeded) saveGlobal();\n\t\t}\n\t}\n\n\tpublic static void saveGlobal(){"
  ],
  [
    "journal/Journal.java",
    "\t\tif (loaded){\n\t\t\treturn;\n\t\t}",
    "\t\tif (loaded){\n\t\t\tmergeEnhancedProfile();\n\t\t\treturn;\n\t\t}"
  ],
  [
    "journal/Journal.java",
    "\t\tloaded = true;\n\t}",
    "\t\tloaded = true;\n\t\tmergeEnhancedProfile();\n\t}\n\n\tprivate static void mergeEnhancedProfile() {\n\t\tif (com.shatteredpixel.shatteredpixeldungeon.InitialSeedPreview.simulating()) return;\n\t\tCatalog.unlockEnhancedProfile();\n\t\tBestiary.unlockEnhancedProfile();\n\t\tDocument.unlockEnhancedProfile();\n\t\tif (saveNeeded) saveGlobal();\n\t}"
  ],
  [
    "scenes/WelcomeScene.java",
    "\t\t\t\t\tif (GamesInProgress.curSlot == -1 || Rankings.INSTANCE.totalNumber > 0){\n\t\t\t\t\t\tSPDSettings.intro(false);\n\t\t\t\t\t\tShatteredPixelDungeon.switchScene(TitleScene.class);\n\t\t\t\t\t} else {\n\t\t\t\t\t\tShatteredPixelDungeon.switchScene(HeroSelectScene.class);\n\t\t\t\t\t}",
    "\t\t\t\t\t// Full-unlock edition: allow enhancement settings before the first run.\n\t\t\t\t\tSPDSettings.intro(false);\n\t\t\t\t\tSPDSettings.victoryNagged(true);\n\t\t\t\t\tShatteredPixelDungeon.switchScene(TitleScene.class);"
  ],
  [
    "scenes/HeroSelectScene.java",
    "\t\tBadges.loadGlobal();\n\t\tJournal.loadGlobal();",
    "\t\tBadges.loadGlobal();\n\t\tJournal.loadGlobal();\n\t\t// Direct entry or older preview profile must expose the run options immediately.\n\t\tSPDSettings.intro(false);\n\t\tSPDSettings.victoryNagged(true);"
  ],
  [
    "scenes/TitleScene.java",
    "\t\tBadges.loadGlobal();\n\t\tif (Badges.isUnlocked(Badges.Badge.VICTORY)",
    "\t\tBadges.loadGlobal();\n\t\tcom.shatteredpixel.shatteredpixeldungeon.journal.Journal.loadGlobal();\n\t\tSPDSettings.intro(false);\n\t\tSPDSettings.victoryNagged(true);\n\t\tif (Badges.isUnlocked(Badges.Badge.VICTORY)"
  ]
]

for filename, before, after in EDITS:
    path = ROOT / filename
    source = path.read_text(encoding="utf-8")
    assert source.count(before) == 1, f"Unlock patch anchor changed: {filename}"
    path.write_text(source.replace(before, after), encoding="utf-8")
    print("Applied full-unlock variant:", filename)
