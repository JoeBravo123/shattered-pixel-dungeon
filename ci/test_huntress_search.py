#!/usr/bin/env python3
"""Run from an applied R10 tree with Python 3.9+ and JDK 17+. Never opens game data."""
from pathlib import Path
from tempfile import TemporaryDirectory
from subprocess import run
import sys
pkg='com.shatteredpixel.shatteredpixeldungeon'
src=Path(sys.argv[1] if len(sys.argv)>1 else '.')/'core/src/main/java'/pkg.replace('.','/')
utils='com.watabou.utils'
with TemporaryDirectory() as td:
    root=Path(td)
    def java(name,code,p=pkg):
        (root/(name+'.java')).write_text('package '+p+';\n'+code,encoding='utf8')
    for file in ('HuntressSearch','HuntressScore','Challenges'):
        (root/(file+'.java')).write_bytes((src/(file+'.java')).read_bytes())
    java('Actor','public class Actor {public static void clear(){}}',pkg+'.actors')
    java('HeroClass','public enum HeroClass {HUNTRESS, ROGUE}',pkg+'.actors.hero')
    java('Item','public class Item {}',pkg+'.items')
    java('Dewdrop','public class Dewdrop extends Item {}',pkg+'.items')
    java('Bundle','''
import java.util.*;
public class Bundle extends HashMap<String,Object> {
 public boolean isNull(){return false;}
 public boolean contains(String k){return containsKey(k);}
 public int getInt(String k){return (int)getLong(k);}
 public long getLong(String k){return ((Number)getOrDefault(k,0)).longValue();}
 public String getString(String k){return (String)getOrDefault(k,"");}
 public String[] getStringArray(String k){return (String[])get(k);}
 public Bundle getBundle(String k){return (Bundle)get(k);}
 public boolean getBoolean(String k){return Boolean.TRUE.equals(get(k));}
}
''',utils)
    java('FileUtils','''
import java.util.*;
import java.io.*;
public class FileUtils {
 public static final Map<String,Bundle> fs=new HashMap<>();
 public static long fileLength(String p){return !fs.containsKey(p)?0:fs.get(p)==null?1:42;}
 public static List<String> filesInDir(String p){
  List<String> r=new ArrayList<>();
  for(String k:fs.keySet())if(k.startsWith(p+"/")) r.add(k.substring(p.length()+1));
  return r;
 }
 public static Bundle bundleFromFile(String k)throws IOException{
  if(fs.get(k)==null)throw new IOException(); return fs.get(k);
 }
 public static void bundleToFile(String k,Bundle b){fs.put(k,b);}
 public static boolean deleteFile(String k){return fs.remove(k)!=null;}
}
''',utils)
    bones=(src/'Bones.java').read_text(encoding='utf8')
    defer=bones[bones.index('private static final ThreadLocal<Boolean> candidate'):bones.index('public static void leave()')]
    get=bones[bones.index('if (candidate.get()!=null'):bones.index('Bundle emptyBones =')]
    java('Bones','''
import java.util.*; import java.io.*; import com.watabou.utils.*;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
class Bones {
 static final String BONES_FILE="bones.dat", LEVEL="level";
 static int depth=1; static Item item; static Object heroClass=new Object();
 static class RemainsItem {static Item get(Object o){return new Item();}}
'''+defer+'static ArrayList<Item> take(){'+get+'throw new AssertionError();}}')
    java('Trial','''
import java.util.*;
import com.watabou.utils.*;
import static com.watabou.utils.FileUtils.fs;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
class SPDSettings {
 static int mask=441; static String custom="";
 static int challenges(){return HuntressSearch.active()?HuntressSearch.MASK:mask;}
 static String customSeed(){return HuntressSearch.active()?"":custom;}
}
class Enhancements {
 static String tr(String a,String b){return a;}
 enum Feature {SEED_REPORT; boolean enabled(){return true;}}
}
class GamesInProgress {
 static int curSlot=2,MAX_SLOTS=6;
 static boolean randomizedClass=false;
 static HeroClass selectedClass=HeroClass.HUNTRESS;
 static boolean gameExists(int s){return FileUtils.fileLength(gameFile(s))>1;}
 static String gameFolder(int s){return "game"+s;}
 static String gameFile(int s){return gameFolder(s)+"/game.dat";}
 static String depthFile(int s,int d,int b){return gameFolder(s)+"/depth"+d+".dat";}
 static void setUnknown(int s){}
}
class Dungeon {
 static String seedPreviewStatus="complete"; static boolean daily,dailyReplay; static String customSeedText="";
 static int depth=1,branch=0,challenges=441,deletes;
 static long seed=100,seedPreviewId;
 static class Hero {HeroClass heroClass=HeroClass.HUNTRESS;}
 static class Level {String[] enhancementSeedSnapshot;}
 static Hero hero; static Level level;
 static void initSeed(){seed++;}
 static boolean isChallenged(int flag){return (challenges&flag)!=0;}
 static void deleteGame(int slot,boolean sweep){
  if(sweep||slot!=2||!GamesInProgress.gameExists(2))throw new AssertionError("wrong slot");
  fs.put("game2/game.dat",null); deletes++;
 }
}
class InitialSeedPreview {
 static int missing; static boolean replace;
 static Bundle floor(int d,int b){
  if(replace && d==12)fs.get("game2/game.dat").put("enhancement_seed_preview_id",-1);
  if(d==missing)return null;
  Bundle x=new Bundle();x.put("entries",new String[0]);return x;
 }
 static void removeSlotCache(int slot){}
}
class ShatteredPixelDungeon {static void reportException(Throwable t){Trial.errors++;}}
public class Trial {
 static int count,errors,opens;
 static String item(String c,int n){return "I|items."+c+"|9|HEAP|1|"+n+"|false|";}
 static String ring=item("rings.RingOfSharpshooting",0),wand=item("wands.WandOfBlastWave",0);
 static String pos=item("potions.PotionOfStrength",0),plate=item("armor.PlateArmor",3);
 static String leather=item("armor.LeatherArmor",1),shortsword=item("weapon.melee.Shortsword",1);
 static String mail=item("armor.MailArmor",1),sword=item("weapon.melee.Sword",1);
 static String[] good={ring,wand,pos,pos,pos,leather,shortsword,mail,sword},bad={plate};
 static String[] earlyStrong(){return new String[]{pos,pos,pos,item("armor.LeatherArmor",3),item("weapon.melee.Shortsword",3)};}
 static String[][] floors(String... first){
  String[][] f=new String[20][0];f[1]=first;return f;
 }
 static HuntressScore score(String... entries){return HuntressScore.evaluate(floors(entries),441,true);}
 static void check(String name,boolean b){
  if(!b)throw new AssertionError(name);
  System.out.println("PASS "+name);count++;
 }
 static HuntressSearch reset(){
  fs.clear();Dungeon.hero=null; Dungeon.level=null; Dungeon.deletes=opens=errors=0;
  Dungeon.seedPreviewStatus="complete"; Dungeon.seed=100; Dungeon.daily=false; SPDSettings.mask=441;SPDSettings.custom="";
  InitialSeedPreview.missing=0;InitialSeedPreview.replace=false; GamesInProgress.curSlot=2;
  fs.put("game1/game.dat",new Bundle());fs.put("bones.dat",new Bundle());fs.get("bones.dat").put("level",1);
  return new HuntressSearch();
 }
 static void open(String[] first){
  opens++;if(Bones.take()==null||Bones.take()!=null)throw new AssertionError("bones");
  Dungeon.hero=new Dungeon.Hero();Dungeon.level=new Dungeon.Level();
  Dungeon.level.enhancementSeedSnapshot=first;
  Bundle g=new Bundle(),h=new Bundle(),d=new Bundle(),l=new Bundle();
  h.put("class","HUNTRESS");h.put("lvl",1);g.put("hero",h);g.put("seed",Dungeon.seed);
  g.put("enhancement_seed_preview_id",++Dungeon.seedPreviewId);
  g.put("challenges",441);g.put("branch",0);g.put("depth",1);g.put("custom_seed","");
  l.put("enhancement_seed_snapshot",first.clone());d.put("level",l);
  fs.put("game2/game.dat",g);fs.put("game2/depth1.dat",d);
 }
 public static void main(String[] args){
  check("six selected",Challenges.activeChallenges(441)==6 && HuntressSearch.available());
  check("bow alone cannot bypass gear",!score(ring,wand).pass() && score(ring,wand).total()==63);
  check("full strong loadout",score(good).pass());
  check("correct preset",HuntressSearch.MASK==441);
  check("new threshold",HuntressScore.TOTAL_MIN==80);
  check("low support needs more",!score(pos,pos,pos,leather,shortsword,mail,sword).pass());
  check("late armor cannot carry",score(bad).early()==0&&!score(bad).pass());
  check("no scroll spending",score(plate,item("scrolls.ScrollOfUpgrade",0)).total()==score(bad).total());
  check("unusable leather",score(item("armor.LeatherArmor",1)).early()==0);
  check("strength timing",score(pos,item("armor.LeatherArmor",1)).early()==13);
  check("no cursed points",score(ring.replace("false","true"),wand+".curses.Foo").total()==0);
  check("no risky sources",score(ring.replace("HEAP","FOR_SALE"),wand.replace("HEAP","MIMIC"),
    ring.replace("HEAP","REMAINS"),ring.replace("HEAP","CRYSTAL_CHEST")).total()==0);
  check("one ghost choice",score(pos,item("armor.LeatherArmor",1).replace("HEAP","GHOST"),
    item("weapon.melee.Spear",1).replace("HEAP","GHOST")).early()==13);
  check("one wand choice",score(wand.replace("HEAP","WANDMAKER"),item("wands.WandOfFrost",0).replace("HEAP","WANDMAKER")).early()==20);
  String[][] f=floors();f[6]=good;f[12]=bad;
  check("early gate",HuntressScore.evaluate(f,441,true).early()==0 && !HuntressScore.evaluate(f,441,true).pass());
  f=floors(pos,item("armor.LeatherArmor",1),item("potions.PotionOfHealing",0));
  check("challenge effects",HuntressScore.evaluate(f,441,true).early()==17&&HuntressScore.evaluate(f,441|6,true).early()==0);
  String lab="R|levels.rooms.special.LaboratoryRoom|1|2";
  String scroll=item("scrolls.ScrollOfUpgrade",0), stone=item("stones.StoneOfEnchantment",0);
  String energy=item("EnergyCrystal",0).replace("|1|0|","|6|0|");
  check("regrowth with barren land",score(item("wands.WandOfRegrowth",0)).early()==20);
  check("corrosion",score(item("wands.WandOfCorrosion",0)).early()==20);
  check("blast wave",score(wand).early()==20);
  check("lab alone",score(lab,energy).early()==0);
  check("no pot",score(energy,scroll).early()==0);
  check("one early opportunity",score(lab,energy,scroll).early()==4);
  check("one short",score(lab,energy.replace("|6|","|5|"),scroll).early()==1);
  check("two opportunities",score(lab,energy,energy,scroll,scroll).early()==6);
  check("early stone",score(stone).early()==3);
  check("capped",score(lab,energy,energy,scroll,scroll,stone).early()==6);
  check("non-guaranteed stone",score(stone.replace("HEAP","FOR_SALE")).early()==0);
  f=floors(scroll,energy); f[4]=new String[]{lab};
  check("F4 lab too late for opening",HuntressScore.evaluate(f,441,true).early()==0);
  f=floors(scroll,energy); f[5]=new String[]{lab};
  check("outside sewers",HuntressScore.evaluate(f,441,true).early()==0);
  HuntressSearch a=reset();Bundle other=fs.get("game1/game.dat");
  a.run(()->open(opens==0?bad:good));
  check("keep actual second run",errors==0&&a.matched()&&opens==2&&Dungeon.deletes==1&&Dungeon.seed==101&&
    fs.get("game2/game.dat").getLong("seed")==101&&Dungeon.level.enhancementSeedSnapshot==good);
  check("other save preserved",fs.get("game1/game.dat")==other);
  check("consume bones on match",fs.get("bones.dat").getInt("level")==0);
  HuntressSearch b=reset();b.run(()->open(bad));
  check("cap and cleanup",errors==0&&opens==500&&Dungeon.deletes==500&&!GamesInProgress.gameExists(2)&&!fs.containsKey("game2/depth1.dat"));
  check("all misses keep bones",fs.get("bones.dat").getInt("level")==1);
  HuntressSearch c=reset();c.run(()->{open(bad);c.cancel();});
  check("cancel between runs",opens==1&&Dungeon.deletes==1&&!c.matched());
  HuntressSearch d=reset();d.run(()->{open(good);d.cancel();});
  check("cancel preserves a hit",d.matched()&&Dungeon.deletes==0);
  HuntressSearch e=reset();fs.put("game2/game.dat",new Bundle());e.run(()->open(bad));
  check("existing save",opens==0&&Dungeon.deletes==0);
  e=reset();fs.put("game2/depth1.dat.spdtmp",new Bundle());e.run(()->open(bad));
  check("interrupted save",opens==0&&Dungeon.deletes==0);
  e=reset();Dungeon.daily=true;e.run(()->open(bad));check("daily",opens==0);
  e=reset();SPDSettings.custom="ABC";SPDSettings.mask=4;
  e.run(()->{if(!SPDSettings.customSeed().isEmpty()||SPDSettings.challenges()!=441)throw new AssertionError();open(good);});
  check("preset scoped",e.matched()&&SPDSettings.challenges()==4&&SPDSettings.customSeed().equals("ABC")&&!HuntressSearch.active());
  e=reset();GamesInProgress.curSlot=1;e.run(()->open(bad));check("slot changed",opens==0);
  e=reset();e.run(()->{open(bad);Dungeon.challenges=0;});
  check("mask changed",errors==1&&Dungeon.deletes==0&&!HuntressSearch.active());Dungeon.challenges=441;
  e=reset();InitialSeedPreview.replace=true;e.run(()->open(bad));
  check("replaced save during scoring",errors==1&&Dungeon.deletes==0&&GamesInProgress.gameExists(2));
  e=reset();InitialSeedPreview.missing=8;e.run(()->open(bad));
  check("missing forecast",errors==1&&Dungeon.deletes==0&&opens==1);
  e=reset();e.run(()->{open(bad);fs.remove("game2/depth1.dat");});
  check("save IO error",errors==1&&Dungeon.deletes==0);
  e=reset();e.run(()->open(new String[]{"bad"}));
  check("bad report",errors==1&&Dungeon.deletes==0);
  check("no ghost double dip",score(pos,leather.replace("HEAP","GHOST"),shortsword.replace("HEAP","GHOST")).gates()==0);
  check("no +0 substitution",score(pos,item("armor.LeatherArmor",0),shortsword,ring,wand).gates()==0);
  check("full sewers only",score(pos,leather,shortsword,ring,wand).gates()==1&&!score(pos,leather,shortsword,ring,wand).pass());
  check("too little str",score(pos,pos,leather,shortsword,mail,sword,ring,wand).gates()==1);
  check("carry +3",score(pos,leather.replace("|1|false","|3|false"),shortsword.replace("|1|false","|3|false"),ring,wand).pass());
  check("no carry +2",score(pos,item("armor.LeatherArmor",2),item("weapon.melee.Shortsword",2)).gates()==1);
  f=floors(pos,leather,shortsword);f[6]=new String[]{pos,pos,mail,sword};f[13]=new String[]{pos,pos,pos,scroll,scroll,scroll,scroll,item("armor.PlateArmor",1)};
  HuntressScore p=HuntressScore.evaluate(f,441,true);
  check("plate plan",!p.pass()&&p.total()==57&&p.explain(true).contains("需2卷"));
  f[13]=new String[]{pos,pos,pos,scroll,scroll,scroll,scroll,item("armor.PlateArmor",1),item("rings.RingOfHaste",0)};
  f[2]=new String[]{item("potions.PotionOfHealing",0)};
  HuntressScore exact=HuntressScore.evaluate(f,441,true);
  check("80 accepts",exact.pass()&&exact.total()==80);
  f[2]=new String[]{stone};
  HuntressScore below=HuntressScore.evaluate(f,441,true);
  check("79 rejects",!below.pass()&&below.total()==79);
  f[2]=new String[0];
  f[14]=f[13];f[13]=new String[0];
  check("F14 forbidden",HuntressScore.evaluate(f,441,true).total()==39);
  f[13]=new String[]{pos,pos,scroll,scroll,scroll,scroll,scroll,scroll,scroll,item("armor.PlateArmor",1)};
  check("15 str five upgrades",HuntressScore.evaluate(f,441,true).explain(true).contains("需5卷"));
  f[13][6]=ring;
  check("15 str short even with F14",!HuntressScore.evaluate(f,441,true).explain(true).contains("需5卷"));
  check("early checkpoint",HuntressScore.through(f,441,false,3).gates()==1);
  check("prison checkpoint",HuntressScore.through(f,441,false,8).gates()==2);
  f[13]=new String[]{pos,pos,pos,scroll,scroll,scroll,scroll,scroll,item("armor.PlateArmor",0)};
  HuntressScore zero=HuntressScore.evaluate(f,441,true);
  check("plain plate upgrade",zero.explain(true).contains("需3卷")&&zero.total()<p.total());
  f[13]=new String[]{pos,pos,pos,scroll,scroll,scroll,item("armor.PlateArmor",1)};
  check("reserve two bow rolls",!HuntressScore.evaluate(f,441,true).explain(true).contains("需2卷"));
  f[13]=new String[]{pos,pos,pos,item("armor.ScaleArmor",2)};
  check("scale alt",HuntressScore.evaluate(f,441,true).explain(true).contains("鳞甲"));
  f[10]=f[6];f[6]=new String[0];
  check("late weapon",HuntressScore.evaluate(f,441,true).gates()==1);
  f[9]=f[10];f[10]=new String[0];f[6]=f[1];f[1]=new String[0];
  check("late sewers",HuntressScore.evaluate(f,441,true).gates()==0);
  int arc=score(item("rings.RingOfArcana",0)).total(),acc=score(item("rings.RingOfAccuracy",0)).total();
  check("ring order",score(item("rings.RingOfHaste",0)).total()>arc && arc>acc && acc==score(item("rings.RingOfFuror",0)).total());
  e=reset();Dungeon.seedPreviewStatus="hunt:3";InitialSeedPreview.missing=4;
  HuntressSearch stop=e; e.run(()->{open(bad);stop.cancel();});
  check("verified short rejection",errors==0&&opens==1&&Dungeon.deletes==1);
  e=reset();Dungeon.seedPreviewStatus="hunt:3";e.run(()->open(good));
  check("forecast disagreement protects save",errors==1&&Dungeon.deletes==0);
  e=reset();Dungeon.seedPreviewStatus="partial:4";e.run(()->open(bad));
  check("real partial never deleted",errors==1&&Dungeon.deletes==0);
  e=reset();Dungeon.seedPreviewStatus="hunt:8";e.run(()->open(good));
  check("prison disagreement protects save",errors==1&&Dungeon.deletes==0);
  f=floors();f[3]=new String[]{pos,leather,shortsword};f[8]=new String[]{pos,pos,mail,sword};
  check("F3 F8 inclusive",HuntressScore.evaluate(f,441,true).gates()==2);
  f[9]=f[8];f[8]=new String[0];
  check("F9 too late",HuntressScore.evaluate(f,441,true).gates()==1);
  f[8]=new String[]{pos,mail,sword};f[9]=new String[]{pos};
  check("F9 strength too late",HuntressScore.evaluate(f,441,true).gates()==1);
  f[4]=f[3];f[3]=new String[0];
  check("F4 too late",HuntressScore.evaluate(f,441,true).gates()==0);
  f[3]=new String[]{leather,shortsword};f[4]=new String[]{pos};
  check("F4 strength too late",HuntressScore.evaluate(f,441,true).gates()==0);
  e=reset();Dungeon.seedPreviewStatus="hunt:13";e.run(()->open(good));
  check("score disagreement protects save",errors==1&&Dungeon.deletes==0);
  check("scope always cleared",!HuntressSearch.active());
  // The old score jumped from 76 to 80 when a redundant leather armor appeared.
  String[][] demo=floors(scroll);
  demo[2]=new String[]{pos,item("armor.LeatherArmor",3).replace("HEAP","GHOST"),shortsword,item("potions.PotionOfHealing",0)};
  demo[3]=new String[]{lab,energy.replace("|6|","|5|"),scroll};
  demo[4]=new String[]{pos,scroll};
  demo[6]=new String[]{pos,sword,scroll};demo[8]=new String[]{pos,scroll};demo[12]=new String[]{pos,scroll};
  demo[13]=new String[]{pos,scroll,item("armor.PlateArmor",1)};
  String spare=item("armor.LeatherArmor",0);
  HuntressScore before=HuntressScore.evaluate(demo,441,true);
  check("no support penalty",before.total()==66&&!before.hasSupport());
  demo[7]=new String[]{spare};
  check("obsolete armor gives zero",HuntressScore.evaluate(demo,441,true).total()==before.total());
  demo[7]=new String[]{spare,spare};
  check("second obsolete armor gives zero",HuntressScore.evaluate(demo,441,true).total()==before.total());
  demo[7]=new String[]{spare,spare,spare};
  check("third obsolete piece costs one",HuntressScore.evaluate(demo,441,true).total()==before.total()-1);
  demo[7]=new String[]{spare,spare,spare,spare,spare,spare};
  check("surplus capped",HuntressScore.evaluate(demo,441,true).total()==before.total()-3);
  demo[7]=new String[]{item("armor.PlateArmor",0)};
  check("spare plate gives two",HuntressScore.evaluate(demo,441,true).total()==before.total()+2);
  demo[7]=new String[]{item("armor.PlateArmor",0).replace("false","true")};
  check("cursed donor excluded",HuntressScore.evaluate(demo,441,true).total()==before.total());
  demo[7]=new String[0];
  String maker=wand.replace("HEAP","WANDMAKER");
  demo[9]=new String[]{maker};
  HuntressScore nine=HuntressScore.evaluate(demo,441,true);
  check("F9 wand counts",nine.total()==73&&nine.hasSupport()&&nine.explain(true).contains("杖匠"));
  demo[8]=new String[]{pos,scroll,maker}; demo[9]=new String[0];
  check("F8 wand removes one penalty",HuntressScore.evaluate(demo,441,true).total()==81);
  demo[13]=new String[]{pos,scroll,item("armor.PlateArmor",1),ring};
  check("late ring qualifies for diversity",HuntressScore.evaluate(demo,441,true).explain(true).contains("戒指＋法杖 +8"));
  demo[8]=new String[]{pos,scroll,maker,ring};
  demo[13]=new String[]{pos,scroll,item("armor.PlateArmor",1)};
  check("both F8 roles",!HuntressScore.evaluate(demo,441,true).explain(true).contains("8层缺"));
  String acid=item("wands.WandOfCorrosion",0),regen=item("wands.WandOfRegrowth",0);
  String haste=item("rings.RingOfHaste",0),furor=item("rings.RingOfFuror",0),arcana=item("rings.RingOfArcana",0);
  check("wandmaker cannot pair with itself",score(maker,acid.replace("HEAP","WANDMAKER")).total()==score(maker).total());
  check("wandmaker choose complementary",score(wand,maker,acid.replace("HEAP","WANDMAKER")).total()==score(wand).total()+5);
  check("acid regrowth",score(acid,regen).total()==score(acid).total()+5);
  check("acid blast",score(acid,wand).total()==score(acid).total()+5);
  check("haste blast",score(haste,wand).total()==score(haste).total()+score(wand).total()+23);
  check("sharp haste",score(ring,haste).total()==score(ring).total()+5);
  check("sharp furor",score(ring,furor).total()==score(ring).total()+5);
  check("single combo cap",score(ring,haste,furor).total()==score(ring,furor).total());
  check("no cursed pair",score(ring,haste.replace("false","true")).total()==score(ring).total());
  check("no shop pair",score(ring,haste.replace("HEAP","FOR_SALE")).total()==score(ring).total());
  check("arcana proven enchant",score(pos,arcana,shortsword+"items.weapon.enchantments.Elastic").total()==score(pos,arcana,shortsword).total()+5);
  check("arcana no hypothetical roll",score(arcana,stone).total()==score(arcana).total()+3);
  check("no arcana from discarded item",score(pos,arcana,shortsword,item("weapon.melee.Dirk",0)+"items.weapon.enchantments.Grim").total()==score(pos,arcana,shortsword).total());
  check("no support despite score",score(pos,pos,pos,pos,pos,pos,item("armor.LeatherArmor",3),item("weapon.melee.Spear",3),plate,item("weapon.melee.Glaive",3),item("artifacts.HornOfPlenty",0)).total()>=80 &&
   !score(pos,pos,pos,pos,pos,pos,item("armor.LeatherArmor",3),item("weapon.melee.Spear",3),plate,item("weapon.melee.Glaive",3),item("artifacts.HornOfPlenty",0)).pass());
  check("select top five rings",score(ring).hasSupport()&&score(haste).hasSupport()&&score(arcana).hasSupport()
      &&score(item("rings.RingOfAccuracy",0)).hasSupport()&&score(furor).hasSupport()&&!score(item("rings.RingOfWealth",0)).hasSupport());
  f=floors(earlyStrong());
  f[8]=new String[]{item("weapon.melee.Sword",1),item("armor.MailArmor",1)};
  check("equal replacements add nothing",HuntressScore.evaluate(f,441,true).total()==score(earlyStrong()).total());
  f[8]=new String[]{item("weapon.melee.Sword",2),item("armor.MailArmor",2)};
  check("better replacements add marginal value",HuntressScore.evaluate(f,441,true).total()==score(earlyStrong()).total()+5);
  f=floors(ring,wand); f[8]=new String[]{ring,wand}; f[13]=new String[]{ring,wand};
  check("same support never stacks",HuntressScore.evaluate(f,441,true).total()==score(ring,wand).total());
  f=floors(); f[14]=new String[]{ring,wand};
  check("F14 supplies cannot qualify",!HuntressScore.evaluate(f,441,true).hasSupport());
  System.out.println(count+" checks passed");
 }
}
''')
    run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-source','8','-target','8','-Xlint:-options','-d',td]+[str(f) for f in root.glob('*.java')],check=True)
    run(['java','-cp',td,pkg+'.Trial'],check=True)
