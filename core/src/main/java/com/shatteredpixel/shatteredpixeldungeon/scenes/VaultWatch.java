package com.shatteredpixel.shatteredpixeldungeon.scenes;

import com.badlogic.gdx.files.FileHandle;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.watabou.utils.FileUtils;

// Only active in a live Imp vault. Do not take any game locks or touch saves.
final class VaultWatch implements Runnable {
	private static final String NAME = "vault-stall.txt";
	private final Thread render = Thread.currentThread();
	private final int depth = Dungeon.depth;
	private volatile Thread actor;
	private volatile long tick = System.nanoTime();
	private volatile boolean closed;
	private volatile int cell, hp;
	private volatile boolean boss;

	void start() {
		Thread worker = new Thread(this, "Vault frame monitor");
		worker.setDaemon(true);
		worker.start();
	}

	void frame(Thread turn) {
		actor = turn;
		cell = Dungeon.hero.pos;
		hp = Dungeon.hero.HP;
		boss = Dungeon.level.locked;
		tick = System.nanoTime();
	}

	void close() { closed = true; }

	@Override public void run() {
		while (!closed) {
			try {
				Thread.sleep(1000);
			} catch (InterruptedException stop) {
				return;
			}
			if (closed || System.nanoTime() - tick < 4000000000L) continue;
			try {
				String context = "Vault F"+depth+" pos "+cell+" HP "+hp+(boss ? " locked" : " open");
				FileHandle file = FileUtils.getFileHandle(NAME);
				file.writeString(context, false, "UTF-8");
				for (Thread t : new Thread[]{render, actor}) {
					if (closed || t == null) break;
					String role = t == render ? "UI" : "Turn";
					file.writeString("\n"+role+" "+t.getState(), true, "UTF-8");
					StackTraceElement[] frames = t.getStackTrace();
					for (int i=0; i<Math.min(frames.length, 5); i++) {
						String cls = frames[i].getClassName();
						String line = cls.substring(cls.lastIndexOf('.')+1)+"."+frames[i].getMethodName()+" "+frames[i].getLineNumber();
						file.writeString("\n"+line.substring(0, Math.min(34,line.length())), true, "UTF-8");
					}
				}
			} catch (RuntimeException | LinkageError ignored) {
				// Some native runtimes cannot introspect other threads.
			}
			return;
		}
	}

	static String take() {
		try {
			FileHandle file = FileUtils.getFileHandle(NAME);
			if (file.exists() && file.length() <= 2048) {
				String text = file.readString("UTF-8");
				file.delete();
				if (text.startsWith("Vault F")) return text;
			}
		} catch (RuntimeException ignored) { }
		return null;
	}
}
