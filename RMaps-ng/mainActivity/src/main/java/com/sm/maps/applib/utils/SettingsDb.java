package com.sm.maps.applib.utils;

import java.io.File;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.util.Log;

/**
 * Резервная копия настроек приложения в SQLite-базе на /sdcard (rmaps/data/settings.db).
 *
 * Настройки по-прежнему хранятся в SharedPreferences, но автоматически дублируются
 * в эту базу при каждом изменении. Это позволяет восстановить настройки после
 * переустановки приложения или очистки данных, а также скопировать базу вручную.
 */
public class SettingsDb {
	private static final String TAG = "SettingsDb";

	public static final String DB_FILE_NAME = "settings.db";
	private static final String TABLE = "settings";
	private static final String SET_SEP = "\u0001";

	private static File getDbFile(Context ctx) {
		File dir = Ut.getRMapsMainDir(ctx, "data");
		if (!dir.exists())
			dir.mkdirs();
		return new File(dir, DB_FILE_NAME);
	}

	/** Файл базы с настройками (для показа пользователю). */
	public static File getBackupFile(Context ctx) {
		return getDbFile(ctx);
	}

	private static SQLiteDatabase open(Context ctx) {
		final SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(getDbFile(ctx), null);
		db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE
				+ " (key TEXT PRIMARY KEY, value TEXT, updated INTEGER)");
		return db;
	}

	/** Есть ли уже сохранённые настройки в базе. */
	public static boolean hasBackup(Context ctx) {
		SQLiteDatabase db = null;
		Cursor c = null;
		try {
			if (!getDbFile(ctx).exists())
				return false;
			db = open(ctx);
			c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE, null);
			return c.moveToFirst() && c.getInt(0) > 0;
		} catch (Exception e) {
			Log.w(TAG, "hasBackup failed", e);
			return false;
		} finally {
			if (c != null) c.close();
			if (db != null) db.close();
		}
	}

	/** Полная синхронизация: все настройки из SharedPreferences в SQLite. */
	public static boolean backupAll(Context ctx, SharedPreferences prefs) {
		SQLiteDatabase db = null;
		try {
			db = open(ctx);
			db.beginTransaction();
			try {
				db.execSQL("DELETE FROM " + TABLE);
				final SQLiteStatement st = db.compileStatement(
						"INSERT OR REPLACE INTO " + TABLE + " (key, value, updated) VALUES (?, ?, ?)");
				final long now = System.currentTimeMillis();
				for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
					final String enc = encode(e.getValue());
					if (enc == null)
						continue;
					st.clearBindings();
					st.bindString(1, e.getKey());
					st.bindString(2, enc);
					st.bindLong(3, now);
					st.executeInsert();
				}
				db.setTransactionSuccessful();
			} finally {
				db.endTransaction();
			}
			return true;
		} catch (Exception e) {
			Log.w(TAG, "backupAll failed", e);
			return false;
		} finally {
			if (db != null) db.close();
		}
	}

	/** Зеркалирование одного изменённого ключа. */
	public static void writeOne(Context ctx, SharedPreferences prefs, String key) {
		if (key == null)
			return;
		SQLiteDatabase db = null;
		try {
			db = open(ctx);
			final Object value = prefs.getAll().get(key);
			if (value == null) {
				db.execSQL("DELETE FROM " + TABLE + " WHERE key = ?", new Object[] { key });
			} else {
				final String enc = encode(value);
				if (enc == null)
					return;
				final SQLiteStatement st = db.compileStatement(
						"INSERT OR REPLACE INTO " + TABLE + " (key, value, updated) VALUES (?, ?, ?)");
				st.bindString(1, key);
				st.bindString(2, enc);
				st.bindLong(3, System.currentTimeMillis());
				st.executeInsert();
			}
		} catch (Exception e) {
			Log.w(TAG, "writeOne failed", e);
		} finally {
			if (db != null) db.close();
		}
	}

	/** Восстановление всех настроек из SQLite в SharedPreferences. Возвращает число ключей. */
	public static int restoreAll(Context ctx, SharedPreferences prefs) {
		SQLiteDatabase db = null;
		Cursor c = null;
		int restored = 0;
		try {
			if (!getDbFile(ctx).exists())
				return 0;
			db = open(ctx);
			c = db.rawQuery("SELECT key, value FROM " + TABLE, null);
			final SharedPreferences.Editor ed = prefs.edit();
			while (c.moveToNext()) {
				final String key = c.getString(0);
				final String value = c.getString(1);
				if (key == null || value == null)
					continue;
				try {
					if (value.startsWith("s:")) {
						ed.putString(key, value.substring(2));
					} else if (value.startsWith("i:")) {
						ed.putInt(key, Integer.parseInt(value.substring(2)));
					} else if (value.startsWith("l:")) {
						ed.putLong(key, Long.parseLong(value.substring(2)));
					} else if (value.startsWith("f:")) {
						ed.putFloat(key, Float.parseFloat(value.substring(2)));
					} else if (value.startsWith("b:")) {
						ed.putBoolean(key, Boolean.parseBoolean(value.substring(2)));
					} else if (value.startsWith("S:")) {
						ed.putStringSet(key, decodeSet(value.substring(2)));
					}
					restored++;
				} catch (Exception e) {
					Log.w(TAG, "skip invalid value for key " + key, e);
				}
			}
			ed.commit();
			return restored;
		} catch (Exception e) {
			Log.w(TAG, "restoreAll failed", e);
			return restored;
		} finally {
			if (c != null) c.close();
			if (db != null) db.close();
		}
	}

	private static String encode(Object v) {
		if (v == null)
			return null;
		if (v instanceof String)
			return "s:" + v;
		if (v instanceof Integer)
			return "i:" + v;
		if (v instanceof Long)
			return "l:" + v;
		if (v instanceof Float)
			return "f:" + v;
		if (v instanceof Boolean)
			return "b:" + v;
		if (v instanceof Set) {
			final StringBuilder sb = new StringBuilder("S:");
			boolean first = true;
			for (Object o : (Set<?>) v) {
				if (!first)
					sb.append(SET_SEP);
				sb.append(o);
				first = false;
			}
			return sb.toString();
		}
		return "s:" + v;
	}

	private static Set<String> decodeSet(String s) {
		final Set<String> out = new HashSet<String>();
		if (s.length() == 0)
			return out;
		for (String part : s.split(SET_SEP, -1))
			out.add(part);
		return out;
	}
}
