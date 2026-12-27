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
    for file in ('HuntressSearch','HuntressScore','Challenges','EliteProfile','BowRolls','EliteReport','CurseRating','LootSource'):
        (root/(file+'.java')).write_bytes((src/(file+'.java')).read_bytes())
    java('Actor','public class Actor {public static void clear(){}}',pkg+'.actors')
    java('HeroClass','public enum HeroClass {WARRIOR,MAGE,ROGUE,HUNTRESS,DUELIST,CLERIC; public String title(){return name();} public boolean isUnlocked(){return true;}}',pkg+'.actors.hero')
    # Use the project's RNG and real enchantment tables and exclusion methods with inert effects.
    import re
    repo=Path(sys.argv[1] if len(sys.argv)>1 else '.')
    (root/'Random.java').write_bytes((repo/'SPD-classes/src/main/java/com/watabou/utils/Random.java').read_bytes())
    java('Game','public class Game { public static void reportException(Throwable t){throw new AssertionError(t);} }','com.watabou.noosa')
    weapon=(src/'items/weapon/Weapon.java').read_text()
    tables=weapon[weapon.index('public static final Class<?>[] common'):weapon.index('public static final Class<?>[] curses')]
    methods=weapon[weapon.index('public static Enchantment random( '):weapon.index('public static Enchantment randomCurse(')]
    methods=methods[:methods.rindex('@SuppressWarnings')]
    effects=''.join('static class '+n+' extends Enchantment {}' for n in re.findall(r'(\w+)\.class',tables))
    java('Weapon','''
import java.util.*;
import com.watabou.utils.Random;
public class Weapon {
 public Enchantment enchantment;
 static class Reflection {
  static Object newInstance(Class<?> c){try{return c.getDeclaredConstructor().newInstance();}catch(Exception e){throw new AssertionError(e);}}
 }
 public static class Enchantment {
  public String name(){return getClass().getSimpleName();}
 '''+tables+effects+methods+'}}',pkg+'.items.weapon')
    java('SpiritBow','public class SpiritBow extends Weapon {}',pkg+'.items.weapon')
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
    settings=(src/'SPDSettings.java').read_text()
    threshold=settings[settings.index('public static int eliteMinimum()'):settings.index('//Version info')]
    java('Trial','''
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.*;
import com.watabou.utils.Random;
import java.util.*;
import com.watabou.utils.*;
import static com.watabou.utils.FileUtils.fs;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
class SPDSettings {
 static Map<String,Integer> saved=new HashMap<>();
 static int getInt(String key,int fallback){return saved.getOrDefault(key,fallback);}
 static void put(String key,int n){saved.put(key,n);}
'''+threshold+'''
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
 static class Hero {HeroClass heroClass=GamesInProgress.selectedClass;}
 static class Level {String[] enhancementSeedSnapshot;}
 static Hero hero; static Level level;
 static void initSeed(){seed++;}
 static boolean isChallenged(int flag){return (challenges&flag)!=0;}
 static void deleteGame(int slot,boolean sweep){
  if(sweep||slot!=2||!GamesInProgress.gameExists(2))throw new AssertionError("wrong slot");
  fs.put("game2/game.dat",null); deletes++;
 }
}
class RunSeedReport {
 static String label(String cls){return cls.substring(cls.lastIndexOf('.')+1);}
}
class InitialSeedPreview {
 static Bundle cached; static String[][] legacy;
 static void rememberReport(Bundle b){cached=b;}
 static Bundle savedReport(){return cached;}
 static int missing; static boolean replace;
 static Bundle floor(int d,int b){
  if(replace && d==12)fs.get("game2/game.dat").put("enhancement_seed_preview_id",-1);
  if(d==missing)return null;
  Bundle x=new Bundle();x.put("entries",legacy==null?new String[0]:legacy[d]);return x;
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
 static String sandals=item("artifacts.SandalsOfNature",0);
 static String[] good={sandals,ring,wand,pos,pos,pos,leather,shortsword,mail,sword,plate},bad={plate};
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
  fs.clear();EliteReport.clear();InitialSeedPreview.legacy=null;InitialSeedPreview.cached=null;Dungeon.hero=null; Dungeon.level=null; Dungeon.deletes=opens=errors=0;
  Dungeon.seedPreviewStatus="complete"; Dungeon.seed=100; Dungeon.daily=false; SPDSettings.mask=441;SPDSettings.custom="";
  InitialSeedPreview.missing=0;InitialSeedPreview.replace=false; GamesInProgress.curSlot=2;
  fs.put("game1/game.dat",new Bundle());fs.put("bones.dat",new Bundle());fs.get("bones.dat").put("level",1);
  return new HuntressSearch(false);
 }
 static void open(String[] first){
  opens++;if(Bones.take()==null||Bones.take()!=null)throw new AssertionError("bones");
  Dungeon.hero=new Dungeon.Hero();Dungeon.level=new Dungeon.Level();
  Dungeon.level.enhancementSeedSnapshot=first;
  Bundle g=new Bundle(),h=new Bundle(),d=new Bundle(),l=new Bundle();
  BowRolls.save(g);h.put("class",GamesInProgress.selectedClass.name());h.put("lvl",1);g.put("hero",h);g.put("seed",Dungeon.seed);
  g.put("enhancement_seed_preview_id",++Dungeon.seedPreviewId);
  g.put("challenges",441);g.put("branch",0);g.put("depth",1);g.put("custom_seed","");
  l.put("enhancement_seed_snapshot",first.clone());d.put("level",l);
  fs.put("game2/game.dat",g);fs.put("game2/depth1.dat",d);
 }
 public static void main(String[] args){
  check("six selected",Challenges.activeChallenges(441)==6 && HuntressSearch.available());
  check("bow alone cannot bypass gear",!score(ring,wand).pass() && score(ring,wand).total()==63);
  check("fresh minimum 145",SPDSettings.eliteMinimum()==145&&score(good).minimum==145);
  SPDSettings.eliteMinimum(999);check("upper bound",SPDSettings.eliteMinimum()==180);
  SPDSettings.eliteMinimum(-1);check("lower bound",SPDSettings.eliteMinimum()==80);
  SPDSettings.eliteMinimum(105);
  check("full strong loadout",score(good).pass());
  check("correct preset",HuntressSearch.MASK==441);
  check("old threshold configurable",score(good).minimum==105);
  check("low support needs more",!score(pos,pos,pos,leather,shortsword,mail,sword).pass());
  check("late armor cannot carry",score(bad).early()==0&&!score(bad).pass());
  check("no scroll spending",score(plate,item("scrolls.ScrollOfUpgrade",0)).total()==score(bad).total());
  check("unusable leather",score(item("armor.LeatherArmor",1)).early()==0);
  check("strength timing",score(pos,item("armor.LeatherArmor",1)).early()==13);
  check("future support counts",score(ring.replace("false","true"),wand+".curses.Foo").total()>50);
  check("exclude remains and statues",score(ring.replace("HEAP","REMAINS"),wand.replace("HEAP","STATUE")).total()==0);
  check("shop stock and mimic rewards count",score(ring.replace("HEAP","FOR_SALE"),wand.replace("HEAP","MIMIC")).strongPair());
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
  check("purchasable stone",score(stone.replace("HEAP","FOR_SALE")).early()==score(stone).early());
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
  HuntressSearch b=reset();b.run(()->{open(bad);if(opens==501)b.cancel();});
  check("continuous past 500 and cleanup",errors==0&&opens==501&&Dungeon.deletes==501&&!GamesInProgress.gameExists(2)&&!fs.containsKey("game2/depth1.dat"));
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
  check("carry +3",score(sandals,pos,leather.replace("|1|false","|3|false"),shortsword.replace("|1|false","|3|false"),ring,wand,plate).pass());
  check("no carry +2",score(pos,item("armor.LeatherArmor",2),item("weapon.melee.Shortsword",2)).gates()==1);
  f=floors(pos,leather,shortsword);f[6]=new String[]{pos,pos,mail,sword};f[13]=new String[]{pos,pos,pos,scroll,scroll,scroll,scroll,item("armor.PlateArmor",1)};
  HuntressScore p=HuntressScore.evaluate(f,441,true);
  check("plate plan",!p.pass()&&p.total()==68&&p.explain(true).contains("需2卷"));
  f[13]=new String[]{pos,pos,pos,scroll,scroll,scroll,scroll,item("armor.PlateArmor",1),item("rings.RingOfHaste",0)};
  f[2]=new String[]{item("potions.PotionOfHealing",0)};
  HuntressScore exact=HuntressScore.evaluate(f,441,true);
  check("old 80 not elite",!exact.pass()&&exact.total()==91);
  f[2]=new String[]{stone};
  HuntressScore below=HuntressScore.evaluate(f,441,true);
  check("below elite",!below.pass()&&below.total()==90);
  f[2]=new String[0];
  f[14]=f[13];f[13]=new String[0];
  check("F14 ring forbidden",!HuntressScore.evaluate(f,441,true).hasSupport());
  f[13]=new String[]{pos,pos,scroll,scroll,scroll,scroll,scroll,scroll,scroll,item("armor.PlateArmor",1)};
  check("15 str five upgrades",HuntressScore.evaluate(f,441,true).explain(true).contains("需5卷"));
  f[13][6]=ring;
  check("15 str short even with F14",!HuntressScore.evaluate(f,441,true).explain(true).contains("需5卷"));
  check("early checkpoint",HuntressScore.through(f,441,false,3).gates()==1);
  check("prison checkpoint",HuntressScore.through(f,441,false,8).gates()==2);
  f[14]=new String[0];
  f[13]=new String[]{pos,pos,pos,scroll,scroll,scroll,scroll,scroll,item("armor.PlateArmor",0)};
  HuntressScore zero=HuntressScore.evaluate(f,441,true);
  check("plain plate upgrade",!zero.hasPlate()&&zero.total()<p.total());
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
  check("no support penalty",before.total()==77&&!before.hasSupport());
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
  check("F9 wand counts",nine.total()==84&&nine.hasSupport()&&nine.explain(true).contains("杖匠"));
  demo[8]=new String[]{pos,scroll,maker}; demo[9]=new String[0];
  check("F8 wand removes one penalty",HuntressScore.evaluate(demo,441,true).total()==92);
  demo[13]=new String[]{pos,scroll,item("armor.PlateArmor",1),ring};
  check("late ring qualifies for diversity",HuntressScore.evaluate(demo,441,true).explain(true).contains("戒指＋法杖 +8"));
  demo[8]=new String[]{pos,scroll,maker,ring};
  demo[13]=new String[]{pos,scroll,item("armor.PlateArmor",1)};
  check("both F8 roles",!HuntressScore.evaluate(demo,441,true).explain(true).contains("8层内缺"));
  String acid=item("wands.WandOfCorrosion",0),regen=item("wands.WandOfRegrowth",0);
  String haste=item("rings.RingOfHaste",0),furor=item("rings.RingOfFuror",0),arcana=item("rings.RingOfArcana",0);
  check("wandmaker cannot pair with itself",score(maker,acid.replace("HEAP","WANDMAKER")).total()==score(maker).total());
  check("wandmaker choose complementary",score(wand,maker,acid.replace("HEAP","WANDMAKER")).total()==score(wand).total()+8);
  check("acid regrowth",score(acid,regen).total()==score(acid).total()+5);
  check("acid blast",score(acid,wand).total()==score(acid).total()+8);
  check("haste blast",score(haste,wand).total()==score(haste).total()+score(wand).total()+23);
  check("sharp haste",score(ring,haste).total()==score(ring).total()+5);
  check("sharp furor",score(ring,furor).total()==score(ring).total()+5);
  check("single combo cap",score(ring,haste,furor).total()==score(ring,furor).total());
  check("retain later synergy",score(ring,haste.replace("false","true")).total()==score(ring,haste).total());
  check("shop pair",score(ring,haste.replace("HEAP","FOR_SALE")).total()==score(ring,haste).total());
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
  String plusPlate=item("armor.PlateArmor",1);
  String[] strong={sandals,pos,pos,pos,pos,pos,pos,leather,shortsword,mail,sword,ring,wand,acid,scroll,scroll,scroll,scroll};
  f=floors(strong);
  f[17]=new String[]{plate};
  check("F17 cannot rescue",!HuntressScore.evaluate(f,441,true).pass());
  f[16]=new String[]{plusPlate};
  check("F16 inclusive",HuntressScore.evaluate(f,441,true).pass());
  f[16]=new String[]{item("armor.PlateArmor",0),item("armor.ScaleArmor",5)};
  check("no manufactured plate",!HuntressScore.evaluate(f,441,true).pass());
  for(String wrong:new String[]{"REMAINS","STATUE","FIRE"}){
   f[16]=new String[]{plusPlate.replace("HEAP",wrong)};
   check("no risky plate "+wrong,!HuntressScore.evaluate(f,441,true).pass());
  }
  f[16]=new String[]{plate.replace("false","true"),plate+"items.armor.curses.Bulk"};
  check("discounted cursed plate eligible",HuntressScore.evaluate(f,441,true).pass());
  f[16]=new String[]{plusPlate.replace("HEAP","LOCKED_CHEST")};
  check("regular locked chest",HuntressScore.evaluate(f,441,true).pass());
  f[16]=new String[0];f[14]=new String[]{plusPlate};
  check("F14 natural plate qualifies",HuntressScore.evaluate(f,441,true).pass());
  check("mutually exclusive ghost plate",!score(sandals,pos,leather,item("weapon.melee.Shortsword",3).replace("HEAP","GHOST"),
       plate.replace("HEAP","GHOST"),item("armor.LeatherArmor",3),ring,wand,acid).pass());
  check("one support even if high score",!score(pos,pos,pos,pos,pos,pos,leather,shortsword,mail,sword,
       item("rings.RingOfSharpshooting",3),plate,item("artifacts.EtherealChains",0),item("weapon.melee.Glaive",3)).pass());
  e=reset();Dungeon.seedPreviewStatus="hunt:16";e.run(()->open(good));
  check("F16 mismatch protects save",errors==1&&Dungeon.deletes==0);
  e=reset();InitialSeedPreview.missing=16;e.run(()->open(good));
  check("missing F16 protects save",errors==1&&Dungeon.deletes==0);
  String[] favorites={"Furor","Energy","Haste","Sharpshooting","Accuracy","Energy"};
  for(HeroClass hc:HeroClass.values()){
   GamesInProgress.selectedClass=hc;
   String fav=item("rings.RingOf"+favorites[hc.ordinal()],1);
   check(hc+" preferred ring",score(fav).early()==25 && score(fav).hasSupport());
   check(hc+" hunter resources",score(lab,energy,scroll).early()==(hc==HeroClass.HUNTRESS?4:0));
   reset();HuntressSearch batch=new HuntressSearch(true);
   String[] hit={sandals,pos,pos,pos,pos,pos,pos,leather,shortsword,mail,sword,fav,wand,acid,plate};
   check(hc+" qualifies",score(hit).pass());
   batch.run(()->{open(opens==0?bad:hit);if(opens>=2)batch.cancel();});
   check(hc+" keeps correct class",batch.matched()&&opens==2&&errors==0&&Dungeon.deletes==1&&
     BowRolls.enabled()==(hc==HeroClass.HUNTRESS)&&batch.message().contains(hc.name()));
   check(hc+" must find plate",!score(strong).pass());
  }
  GamesInProgress.selectedClass=HeroClass.HUNTRESS;
  e=reset();e.run(()->{open(good);GamesInProgress.selectedClass=HeroClass.CLERIC;});
  check("changed class protects slot",errors==1&&Dungeon.deletes==0);
  GamesInProgress.selectedClass=HeroClass.HUNTRESS;
  e=reset();e.run(()->{open(good);fs.get("game2/game.dat").getBundle("hero").put("class","MAGE");});
  check("other hero save protected",errors==1&&Dungeon.deletes==0);
  GamesInProgress.randomizedClass=true;
  check("random disabled",!HuntressSearch.available());
  GamesInProgress.randomizedClass=false;
  reset();
  SpiritBow bow=new SpiritBow();
  BowRolls.start(true);
  Random.pushGenerator(321);
  long reference=Random.Long();Random.popGenerator();
  Random.pushGenerator(321);
  String forecast=BowRolls.preview(bow);
  check("prediction isolated",Random.Long()==reference);
  for(int n=0;n<50;n++)Random.Long();
  Weapon.Enchantment[] first=BowRolls.consume(bow);
  check("prediction equals actual",forecast.equals(BowRolls.names(first)));
  bow.enchantment=first[1];
  Bundle saved=new Bundle();BowRolls.save(saved);
  String next=BowRolls.preview(bow);
  check("other weapon does not advance",BowRolls.consume(new Weapon()).length==3&&next.equals(BowRolls.preview(bow)));
  BowRolls.start(false);BowRolls.load(saved);
  check("restore next roll",BowRolls.enabled()&&next.equals(BowRolls.names(BowRolls.consume(bow))));
  BowRolls.load(new Bundle());
  check("old saves vanilla",!BowRolls.enabled());
  Dungeon.daily=true;BowRolls.load(saved);Dungeon.daily=false;
  check("daily vanilla",!BowRolls.enabled());
  Random.popGenerator();
  for(int n=0;n<2000;n++){
   Dungeon.seed=n;bow.enchantment=null;BowRolls.start(true);
   Weapon.Enchantment[] opts=BowRolls.consume(bow);bow.enchantment=opts[n%3];
   String preview=BowRolls.preview(bow);
   Weapon.Enchantment[] second=BowRolls.consume(bow);
   Set<Class<?>> distinct=new HashSet<>();distinct.add(bow.enchantment.getClass());
   for(Weapon.Enchantment x:second)distinct.add(x.getClass());
   if(distinct.size()!=4||!preview.equals(BowRolls.names(second)))throw new AssertionError("second at "+n);
  }
  check("2000 repeatable second rolls, unique exclusions",true);
  BowRolls.start(true);
  check("no points without confirmed resources",score(ring,wand).total()==63);
  check("seeded roll on confirmed resources",score(lab,energy,scroll,ring,wand).total()>67);
  BowRolls.start(false);
  GamesInProgress.selectedClass=HeroClass.MAGE;
  check("mage needs two actual pieces",!score(item("wands.WandOfCorrosion",2)).strongPair());
  check("mage two rewards from same quest never pair",!score(item("wands.WandOfCorrosion",2).replace("HEAP","WANDMAKER"),
    item("wands.WandOfFrost",1).replace("HEAP","WANDMAKER")).strongPair());
  check("mage complementary staff",score(item("wands.WandOfCorrosion",2),item("wands.WandOfFrost",1)).strongPair());
  GamesInProgress.selectedClass=HeroClass.HUNTRESS;
  Random.pushGenerator(777);
  Weapon.Enchantment one=Weapon.Enchantment.randomCommon(bow.enchantment.getClass());
  Weapon.Enchantment two=Weapon.Enchantment.randomUncommon(bow.enchantment.getClass());
  Weapon.Enchantment three=Weapon.Enchantment.random(bow.enchantment.getClass(),one.getClass(),two.getClass());
  long after=Random.Long();
  Random.popGenerator();
  Random.pushGenerator(777);
  Weapon.Enchantment[] vanilla=BowRolls.consume(bow);
  check("switch off same vanilla choices and stream",vanilla[0].getClass()==one.getClass()&&vanilla[1].getClass()==two.getClass()
   &&vanilla[2].getClass()==three.getClass()&&Random.Long()==after);
  Random.popGenerator();
  f=floors(sandals,pos,leather,shortsword,scroll);
  f[4]=new String[]{item("rings.RingOfAccuracy",0)};
  f[6]=new String[]{pos,pos,sword,mail,scroll,scroll};
  f[9]=new String[]{wand};
  f[13]=new String[]{pos,pos,pos,scroll,scroll,scroll,plusPlate};
  HuntressScore at105=HuntressScore.evaluate(f,441,true);
  check("105 accepts",at105.total()==105 && at105.pass());
  SPDSettings.eliteMinimum(106);
  check("one point below selected minimum",!HuntressScore.evaluate(f,441,true).pass());
  check("previous rating frozen",at105.pass()&&at105.explain(true).contains("门槛 105"));
  SPDSettings.eliteMinimum(105);
  f[13]=new String[]{pos,pos,pos,scroll,scroll,plusPlate};
  HuntressScore at104=HuntressScore.evaluate(f,441,true);
  check("104 rejects",at104.total()==104 && !at104.pass());
  // Compare constrained Ghost routes and report the replacement from the retained route.
  GamesInProgress.selectedClass=HeroClass.HUNTRESS;
  String ghostArmor=leather.replace("HEAP","GHOST"),ghostWeapon=shortsword.replace("HEAP","GHOST");
  f=floors(pos,ring,wand,leather,scroll);
  f[3]=new String[]{sandals};
  f[2]=new String[]{ghostArmor,ghostWeapon};
  f[6]=new String[]{pos,pos,sword,mail,scroll,scroll};
  f[12]=new String[]{pos,pos,pos,scroll,scroll,scroll,plate};
  HuntressScore gw=HuntressScore.evaluate(f,441,true);
  check("recommend weapon when floor provides armor",gw.pass()&&gw.ghostHint().contains("武器")
    &&gw.explain(true).contains("护甲可替代 · F1 皮甲 +1"));
  f[1]=new String[]{pos,ring,wand,shortsword,scroll};
  HuntressScore ga=HuntressScore.evaluate(f,441,true);
  check("recommend armor when floor provides weapon",ga.pass()&&ga.ghostHint().contains("护甲")
    &&ga.explain(true).contains("武器可替代 · F1 Shortsword +1"));
  f[1]=new String[]{pos,ring,wand,shortsword,leather,scroll};
  check("tie explicit",HuntressScore.evaluate(f,441,true).explain(true).contains("两项同分"));
  f[2]=new String[]{ghostWeapon,plusPlate.replace("HEAP","GHOST")};
  f[12]=new String[]{pos,pos,pos,scroll,scroll,scroll};
  HuntressScore gp=HuntressScore.evaluate(f,441,true);
  check("required ghost plate",gp.pass()&&gp.ghostHint().contains("板甲")&&gp.explain(true).contains("缺天然强化板甲"));
  e=reset();e.run(()->open(good));
  check("live report",EliteReport.available()&&e.message().equals(EliteReport.text())&&e.progress().contains("1"));
  check("stable count",e.passed(0)==1&&e.passed(1)==1&&e.passed(2)==1);
  Bundle archive=new Bundle();EliteReport.save(2,archive);
  EliteReport.load(2,new Bundle());
  check("reopen from preview before next save",e.message().equals(EliteReport.text()));
  InitialSeedPreview.cached=null;EliteReport.load(2,archive);
  check("reopen from game without sidecar",e.message().equals(EliteReport.text()));
  Dungeon.seed++;check("other seed protected",!EliteReport.available());Dungeon.seed--;
  Dungeon.daily=true;check("daily excluded",!EliteReport.available());Dungeon.daily=false;
  Dungeon.hero.heroClass=HeroClass.CLERIC;
  check("other class protected",!EliteReport.available());
  Dungeon.hero.heroClass=HeroClass.HUNTRESS;
  EliteReport.clear();Bundle manual=new Bundle();EliteReport.save(2,manual);
  InitialSeedPreview.legacy=f;
  EliteReport.load(2,manual);
  check("new manual six-challenge excluded",!EliteReport.available());
  GamesInProgress.selectedClass=null;
  EliteReport.load(2,new Bundle());
  check("legacy report uses saved class",EliteReport.available()&&EliteReport.text().contains("重算")
    &&!EliteReport.text().contains("局入选")&&GamesInProgress.selectedClass==null);
  check("actual reward matches advice",EliteReport.ghostAdvice("items.weapon.melee.Shortsword",1,"","items.armor.PlateArmor",1,"").contains("板甲"));
  check("different enchant hides advice",EliteReport.ghostAdvice("items.weapon.melee.Shortsword",1,"Grim","items.armor.PlateArmor",1,"").isEmpty());
  check("changed rewards hide advice",EliteReport.ghostAdvice("items.weapon.melee.Shortsword",1,"","items.armor.PlateArmor",0,"").isEmpty());
  EliteReport.load(2,new Bundle());InitialSeedPreview.missing=16;
  check("incomplete legacy cache",!EliteReport.available());
  GamesInProgress.selectedClass=HeroClass.HUNTRESS;
  String rc=item("scrolls.ScrollOfRemoveCurse",0);
  String annoying=shortsword.replace("false","true")+"items.weapon.curses.Annoying";
  String moving=shortsword+"items.weapon.curses.Displacing";
  String bulk=leather+"items.armor.curses.Bulk";
  String hunger=leather+"items.armor.curses.Metabolism";
  String boundRing=ring.replace("false","true"),boundWand=wand.replace("false","true");
  check("curse type matters",score(pos,moving).early()>score(pos,annoying).early()
    &&score(pos,bulk).early()>score(pos,hunger).early());
  check("challenge weights",score(pos,annoying).early()<HuntressScore.evaluate(floors(pos,annoying),0,true).early()
    &&score(pos,hunger).early()<HuntressScore.evaluate(floors(pos,hunger),0,true).early());
  check("untreated gear can pass",score(sandals,pos,pos,pos,pos,pos,pos,annoying,bulk,mail,sword,ring,wand,plate,acid,scroll,scroll,scroll).pass());
  check("no cursed rune or artifact",score(stone.replace("false","true"),item("artifacts.EtherealChains",1).replace("false","true")).early()==0);
  check("stashed support still qualifies",score(sandals,pos,pos,pos,pos,pos,pos,leather,shortsword,mail,sword,boundWand,boundRing,plate).pass());
  check("both held",score(boundRing,boundWand).explain(true).contains("待祛邪") &&
     score(boundRing,boundWand).strongPair() && score(boundRing,boundWand).total()<score(ring,wand).total());
  check("cleanse at pickup",score(pos,annoying,rc).early()==score(pos,shortsword).early());
  check("no double spend",score(pos,annoying,bulk,rc).early()==score(pos,shortsword,bulk).early());
  check("stacked scrolls",score(pos,annoying,bulk,rc.replace("|1|0|","|2|0|")).early()==score(pos,shortsword,leather).early());
  check("shop scroll purchasable",score(pos,annoying,rc.replace("HEAP","FOR_SALE")).early()==score(pos,shortsword).early());
  check("untreated plus zero never qualifies",score(pos,annoying,item("armor.LeatherArmor",0)+"items.armor.curses.Bulk",rc).gates()==0);
  f=floors(pos,annoying,leather,ring,wand);
  f[4]=new String[]{rc};
  check("no early credit for late cure",HuntressScore.evaluate(f,441,true).early()==score(f[1]).early());
  f[4]=new String[0];f[3]=new String[]{rc};
  HuntressScore soon=HuntressScore.evaluate(f,441,true);
  check("nearby scroll useful",soon.early()>score(f[1]).early()&&soon.explain(true).contains("F3 祛邪卷")&&soon.explain(true).contains("喧闹"));
  f=floors(rc); f[2]=new String[]{pos,hunger,shortsword};
  check("can bank a scroll",HuntressScore.evaluate(f,441,true).early()==score(pos,leather,shortsword).early());
  f=floors(strong);f[16]=new String[]{item("armor.PlateArmor",0)+"items.armor.curses.Bulk",rc};
  check("cleansing never creates +1",!HuntressScore.evaluate(f,441,true).hasPlate());
  f[16]=new String[]{plusPlate+"items.armor.curses.Multiplicity"};
  int cursedScore=HuntressScore.evaluate(f,441,true).total();
  f[16]=new String[]{plusPlate+"items.armor.curses.Bulk"};
  check("plate effects differ",HuntressScore.evaluate(f,441,true).total()>cursedScore);
  String healthWell="R|levels.rooms.special.MagicWellRoom|1|2|actors.blobs.WaterOfHealth";
  String hiddenWell=healthWell.replace("special.Magic","secret.Secret");
  String otherWell=healthWell.replace("Health","Awareness");
  String entropy=item("armor.LeatherArmor",2).replace("false","true")+"items.armor.curses.AntiEntropy";
  String lightning=item("wands.WandOfLightning",1).replace("false","true");
  f=floors(lightning);f[2]=new String[]{pos,entropy,healthWell,rc};
  HuntressScore sample=HuntressScore.evaluate(f,441,true);
  String tip=sample.explain(true);
  check("F2 drink for anti-entropy, keep scroll for lightning",tip.contains("F2 生命之泉")&&tip.contains("反熵·F2饮泉")
    &&tip.contains("F2 祛邪卷 → F1 雷霆 +1")&&!tip.contains("待祛邪"));
  check("same floor scroll cannot be spent twice",tip.indexOf("祛邪卷 →")==tip.lastIndexOf("祛邪卷 →"));
  check("drink cleanses all worn slots",score(pos,annoying,bulk,boundRing,healthWell).early()==score(pos,shortsword,leather,ring,healthWell).early());
  check("single drink never targets a wand",score(boundWand,healthWell).explain(true).contains("失控·待祛邪")
    &&score(boundWand,healthWell).early()==score(boundWand).early()+5);
  check("hidden well counts",score(pos,hiddenWell,hunger).early()==score(pos,healthWell,leather).early());
  check("unknown or awareness well excluded",score(pos,hunger,otherWell,healthWell.substring(0,healthWell.lastIndexOf('|'))).early()==score(pos,hunger).early());
  check("no slot for second armor",!score(pos,healthWell,healthWell,hunger,entropy).explain(true).contains("代谢")
    &&score(pos,healthWell,healthWell,hunger,entropy).explain(true).contains("反熵"));
  String twoWells=score(pos,healthWell,hiddenWell.replace("|1|2|","|5|7|"),hunger,entropy).explain(true);
  check("distinct wells allow armor swap",twoWells.contains("代谢")&&twoWells.contains("反熵"));
  check("well cannot give a missing weapon",score(pos,healthWell,entropy,annoying.replace("HEAP","STATUE")).gates()==0);
  String ring2=item("rings.RingOfHaste",1).replace("false","true");
  String ring3=item("rings.RingOfArcana",1).replace("false","true");
  String multi=score(boundRing,ring2,ring3,healthWell).explain(true);
  check("two rings max with misc slot",multi.contains("双戒")&&multi.contains("咒戒·待祛邪")&&multi.indexOf("咒戒·待祛邪")==multi.lastIndexOf("咒戒·待祛邪"));
  f=floors(healthWell);f[2]=new String[]{pos,entropy};
  check("no backtracking assumed",HuntressScore.evaluate(f,441,true).explain(true).contains("反熵·待祛邪"));
  f=floors(pos,entropy,rc);f[8]=new String[]{healthWell};
  check("late well cannot displace timely armor scroll",HuntressScore.evaluate(f,441,true).explain(true).contains("F1 祛邪卷 → F1 皮甲"));
  f=floors(pos,entropy);f[4]=new String[]{healthWell};
  check("late well gives no early credit",HuntressScore.evaluate(f,441,true).early()==score(pos,entropy).early());
  f=floors(strong);f[16]=new String[]{plusPlate+"items.armor.curses.Multiplicity",hiddenWell};
  check("late plate can be cleansed",HuntressScore.evaluate(f,441,true).explain(true).contains("分身·F16饮泉"));
  f[16]=new String[]{item("armor.PlateArmor",0)+"items.armor.curses.Bulk",healthWell};
  check("drink cannot create +1",!HuntressScore.evaluate(f,441,true).hasPlate());
  f=floors(good);f[2]=new String[]{entropy,healthWell,rc};
  InitialSeedPreview.legacy=f;
  Bundle prev=archive.getBundle(EliteReport.KEY);
  prev.remove("loot_plan");
  prev.put("text","女猎手 · 第 37 局入选。\\n旧分配");
  EliteReport.load(2,archive);
  check("incomplete cache keeps original report",EliteReport.text().contains("旧分配"));
  InitialSeedPreview.missing=0;
  EliteReport.load(2,archive);
  check("old report keeps attempt when refreshed",EliteReport.text().contains("第 37 局")&&EliteReport.text().contains("F2 生命之泉")
    &&!EliteReport.text().contains("旧分配"));
  check("display refresh leaves accepted snapshot intact",prev.getString("text").contains("旧分配"));
  prev.put("pair","different pair");
  check("do not swap old ghost advice",EliteReport.text().contains("旧分配"));
  String boxRing=ring.replace("HEAP","CRYSTAL_CHEST"),boxWand=wand.replace("HEAP","CRYSTAL_CHEST");
  check("true chests share key",!score(boxRing,boxWand).strongPair()&&score(boxRing,boxWand).explain(true).contains("二选一"));
  check("chest pick considers other equipment",score(boxWand,boxRing,acid).strongPair()&&score(boxRing,boxWand,haste).strongPair());
  check("chest order independent score",score(boxWand,boxRing,acid).total()==score(boxRing,boxWand,acid).total());
  f=floors(boxWand,boxRing);f[7]=new String[]{boxRing,boxWand};
  check("separate vaults grant separate keys",HuntressScore.evaluate(f,441,true).strongPair());
  f=floors(boxRing,boxWand);f[6]=new String[]{maker,regen.replace("HEAP","WANDMAKER")};
  check("choose across wandmaker and vault",HuntressScore.evaluate(f,441,true).strongPair());
  for(String src:new String[]{"MIMIC","NORMAL_MIMIC","GOLDEN_MIMIC","CRYSTAL_MIMIC","EBONY_MIMIC","FOR_SALE"}){
   check(src+" source independent of key",score(boxWand,ring.replace("HEAP",src)).strongPair());
   check(src+" has readable label",score(ring.replace("HEAP",src)).explain(true).contains(LootSource.label(src,true))&&!LootSource.label(src,true).isEmpty());
   f=floors(strong);f[16]=new String[]{plusPlate.replace("HEAP",src)};
   check(src+" plate counts",HuntressScore.evaluate(f,441,true).pass());
  }
  String shopRC=rc.replace("HEAP","FOR_SALE");
  f=floors(pos,annoying,hunger);f[6]=new String[]{shopRC};
  check("no borrowing from shop before floor 6",HuntressScore.evaluate(f,441,true).early()==score(pos,annoying,hunger).early());
  f=floors(pos,annoying,hunger,shopRC);
  String receipt=HuntressScore.evaluate(f,441,true).explain(true);
  check("shop limited to real stock",receipt.contains("购买祛邪卷")&&receipt.indexOf("购买祛邪卷")==receipt.lastIndexOf("购买祛邪卷"));
  check("prefer free scroll at same depth",!score(pos,annoying,shopRC,rc).explain(true).contains("购买祛邪卷"));
  check("well saves purchase",!score(pos,annoying,shopRC,healthWell).explain(true).contains("购买祛邪卷"));
  f=floors();
  f[4]=new String[]{item("rings.RingOfAccuracy",2).replace("HEAP","GOLDEN_MIMIC")};
  f[8]=new String[]{item("rings.RingOfArcana",1).replace("HEAP","NORMAL_MIMIC"),
   item("wands.WandOfMagicMissile",1).replace("HEAP","WANDMAKER"),item("wands.WandOfTransfusion",1).replace("HEAP","WANDMAKER")};
  f[13]=new String[]{haste,item("wands.WandOfFrost",0).replace("false","true")};
  String reproduction=HuntressScore.evaluate(f,441,true).explain(true);
  check("F4 and F8 mimics cover early ring",reproduction.contains("F4 精准 +2")&&reproduction.contains("F8 奥术 +1")
    &&reproduction.contains("13层内优选戒指＋法杖 +8")&&reproduction.contains("8层内缺优选法杖 -5"));
  f[6]=new String[]{shopRC};
  check("bank shop scroll for late frost even on score tie",HuntressScore.evaluate(f,441,true).explain(true).contains("F6 购买祛邪卷 → F13 冰霜"));
  f[4][0]=f[4][0].replace("GOLDEN_MIMIC","MIMIC");
  f[8][0]=f[8][0].replace("NORMAL_MIMIC","MIMIC");
  String legacyLoot=HuntressScore.evaluate(f,441,true).explain(true);
  check("legacy mimic entries preserve early ring coverage without guessing subtype",
    legacyLoot.contains("宝箱怪·旧记录")&&legacyLoot.contains("8层内缺优选法杖 -5")
    &&!legacyLoot.contains("黄金宝箱怪")&&!legacyLoot.contains("普通宝箱怪"));
  SPDSettings.eliteMinimum(105);
  HuntressSearch frozen=reset();
  SPDSettings.eliteMinimum(180);
  frozen.run(()->{open(good);frozen.cancel();});
  check("worker and progress use start setting",frozen.matched()&&frozen.progress().contains("≥105")&&frozen.message().contains("门槛 105"));
  check("stored report unaffected by new minimum",EliteReport.text().contains("门槛 105")&&HuntressSearch.minimumScore()==180);
  SPDSettings.saved.clear();
  for(HeroClass hc2:HeroClass.values()){
   GamesInProgress.selectedClass=hc2;
   check(hc2+" defaults to 145",score(good).minimum==145&&new HuntressSearch(false).progress().contains("≥145"));
  }
  GamesInProgress.selectedClass=HeroClass.HUNTRESS;
  BowRolls.start(false);
  String[] edge145={sandals,pos,pos,pos,acid,item("potions.PotionOfHealing",0),item("armor.LeatherArmor",3),shortsword,mail,sword,plate,
   item("rings.RingOfSharpshooting",2),item("wands.WandOfBlastWave",3)};
  String[] edge144={sandals,pos,pos,pos,acid,healthWell,item("armor.LeatherArmor",2),shortsword,mail,sword,plate,
   item("rings.RingOfSharpshooting",3),item("wands.WandOfBlastWave",3)};
  check("default accepts exactly 145",score(edge145).total()==145&&score(edge145).pass());
  check("default rejects 144",score(edge144).total()==144&&!score(edge144).pass());
  HuntressSearch defaultRun=reset();
  defaultRun.run(()->{open(opens==0?edge144:edge145);if(opens>=2)defaultRun.cancel();});
  check("default search discards 144 then keeps 145",defaultRun.matched()&&Dungeon.deletes==1&&opens==2&&defaultRun.message().contains("门槛 145"));
  String[] noArt=java.util.Arrays.copyOfRange(edge145,1,edge145.length);
  check("145 alone insufficient",score(noArt).total()==145&&!score(noArt).pass());
  for(String relicItem:new String[]{item("artifacts.EtherealChains",0),item("artifacts.TimekeepersHourglass",0),sandals}){
   f=floors(noArt);f[13]=new String[]{relicItem};
   HuntressScore chosen=HuntressScore.evaluate(f,441,true);
   check("F13 inclusive "+relicItem,HuntressScore.through(f,441,false,13).caveReady()&&chosen.pass()&&chosen.explain(true).contains("13层内神器_ F13"));
   f[13]=new String[0];f[14]=new String[]{relicItem};
   check("F14 too late "+relicItem,!HuntressScore.evaluate(f,441,true).pass());
  }
  check("unrelated artifact",!score(item("artifacts.HornOfPlenty",0),ring).caveReady());
  check("cursed relic",score(ring,sandals.replace("false","true")).caveReady()&&score(ring,sandals.replace("false","true")).explain(true).contains("需祛邪"));
  check("ignore remains",!score(ring,sandals.replace("HEAP","REMAINS")).caveReady());
  check("one crystal key",!score(boxRing,sandals.replace("HEAP","CRYSTAL_CHEST")).caveReady());
  check("crystal mimic independent",score(boxRing,sandals.replace("HEAP","CRYSTAL_MIMIC")).caveReady());
  f=floors(noArt);f[8]=new String[]{haste.replace("HEAP","CRYSTAL_CHEST"),sandals.replace("HEAP","CRYSTAL_CHEST")};
  check("choose legal relic over surplus ring",HuntressScore.evaluate(f,441,true).pass()&&HuntressScore.through(f,441,false,13).caveReady());
  for(HeroClass relicHero:HeroClass.values()){
   GamesInProgress.selectedClass=relicHero;
   check("artifact rule "+relicHero,!score(ring,wand).caveReady()&&score(wand,sandals).caveReady());
  }
  GamesInProgress.selectedClass=HeroClass.HUNTRESS;
  HuntressSearch artifactRun=reset();
  artifactRun.run(()->{Dungeon.seedPreviewStatus=opens==0?"hunt:13":"complete";open(opens==0?noArt:edge145);if(opens>=2)artifactRun.cancel();});
  check("discard missing artifact then keep match",artifactRun.matched()&&errors==0&&opens==2&&Dungeon.deletes==1);
  System.out.println(count+" checks passed");
 }
}
''')
    run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-source','8','-target','8','-Xlint:-options','-d',td]+[str(f) for f in root.glob('*.java')],check=True)
    run(['java','-cp',td,pkg+'.Trial'],check=True)
