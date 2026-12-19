package com.shatteredpixel.shatteredpixeldungeon;

import com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon.Enchantment;
import com.watabou.utils.Bundle;
import com.watabou.utils.Random;

/** Per-run, opt-in roll stream. The first displayed set has index zero. */
public final class BowRolls {
	private static final String KEY="enhanced_bow_roll_v1";
	private static int next = -1;
	private BowRolls() {}

	public static void start(boolean optIn) { next=optIn ? 0 : -1; }
	static boolean enabled() { return next>=0 && !Dungeon.daily && !Dungeon.dailyReplay; }
	static void save(Bundle b) { if (enabled()) b.put(KEY,next); }
	static void load(Bundle b) {
		next=b.contains(KEY) && !Dungeon.daily && !Dungeon.dailyReplay ? b.getInt(KEY) : -1;
	}
	static boolean matches(Bundle b, boolean expected) {
		return expected ? enabled() && next==0 && b.contains(KEY) && b.getInt(KEY)==0
				: !enabled() && !b.contains(KEY);
	}

	// Same three vanilla draws for both modes. Only the Spirit Bow scroll may opt in.
	private static Enchantment[] draw(Class<? extends Enchantment> existing) {
		Enchantment a=Enchantment.randomCommon(existing);
		Enchantment b=Enchantment.randomUncommon(existing);
		return new Enchantment[]{a,b,Enchantment.random(existing,a.getClass(),b.getClass())};
	}

	static Enchantment[] predict(long seed, int index, Class<? extends Enchantment> existing) {
		// Keep other threads out of the shared stack even outside the preview scope.
		synchronized (Random.class) {
			Random.pushGenerator((seed ^ 0x42574f5343524f4cL) + 0x9e3779b97f4a7c15L*index);
			try { return draw(existing); }
			finally { Random.popGenerator(); }
		}
	}

	public static Enchantment[] consume(Weapon weapon) {
		Class<? extends Enchantment> existing=weapon.enchantment==null ? null : weapon.enchantment.getClass();
		if (!(weapon instanceof SpiritBow) || !enabled()) return draw(existing);
		Enchantment[] choices=predict(Dungeon.seed,next,existing);
		// The scroll has been consumed. Cancelling the choices still spends this roll.
		next++;
		return choices;
	}

	static String names(Enchantment[] options) {
		return options[0].name()+" / "+options[1].name()+" / "+options[2].name();
	}

	static String preview(SpiritBow bow) {
		return names(predict(Dungeon.seed,next,bow.enchantment==null ? null : bow.enchantment.getClass()));
	}
}
