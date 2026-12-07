"""Apply the profile-only unlock variant to an ephemeral Android CI checkout."""
from pathlib import Path

ROOT = Path("core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/")
EDITS = [
  [
    "Badges.java",
    "\tpublic static void saveGlobal(){",
    "\t/** Profile-only unlocks for the separate full-unlock Android edition. */\n\tpublic static boolean unlockEnhancedProfile() {\n\t\tloadGlobal();\n\t\tboolean firstVictory = !global.contains(Badge.VICTORY);\n\t\tfor (Badge badge : Badge.values()) {\n\t\t\tif (global.add(badge)) saveNeeded = true;\n\t\t}\n\t\tsaveGlobal();\n\t\treturn firstVictory;\n\t}\n\n\tpublic static void saveGlobal(){"
  ],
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
    "journal/Journal.java",
    "\tpublic static void saveGlobal(){",
    "\t/** Merge unlock flags without changing use or encounter counters. */\n\tpublic static void unlockEnhancedProfile() {\n\t\tloadGlobal();\n\t\tCatalog.unlockEnhancedProfile();\n\t\tBestiary.unlockEnhancedProfile();\n\t\tDocument.unlockEnhancedProfile();\n\t\tsaveGlobal();\n\t}\n\n\tpublic static void saveGlobal(){"
  ],
  [
    "scenes/TitleScene.java",
    "\t\tsuper.create();",
    "\t\tsuper.create();\n\n\t\t// This injection exists only in the separate Android full-unlock build.\n\t\tif (Badges.unlockEnhancedProfile()) SPDSettings.victoryNagged(true);\n\t\tcom.shatteredpixel.shatteredpixeldungeon.journal.Journal.unlockEnhancedProfile();"
  ]
]

for filename, before, after in EDITS:
    path = ROOT / filename
    source = path.read_text(encoding="utf-8")
    assert source.count(before) == 1, f"Unlock patch anchor changed: {filename}"
    path.write_text(source.replace(before, after), encoding="utf-8")
    print("Applied full-unlock variant:", filename)
