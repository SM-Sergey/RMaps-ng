package com.sm.maps.applib.utils;

import android.content.SharedPreferences;

/**
 * Привязка карт к кнопкам быстрого выбора на главном экране.
 * Слоты 1..8 — кнопки 1..8, слот {@link #SLOT_M} — кнопка M.
 * Хранится в общих настройках: ключи pref_map_slot_1..8 и pref_map_slot_m
 * содержат ID карты (например "mapnik", "usermap_xxx") или пустую строку,
 * если слот свободен.
 */
public class MapSlots {
	public static final int SLOT_COUNT = 8;
	public static final int SLOT_M = 9;
	public static final String SLOT_M_KEY = "pref_map_slot_m";
	public static final String[] SLOT_KEYS = new String[] {
			"pref_map_slot_1", "pref_map_slot_2", "pref_map_slot_3", "pref_map_slot_4",
			"pref_map_slot_5", "pref_map_slot_6", "pref_map_slot_7", "pref_map_slot_8"
	};

	public static String getMapForSlot(SharedPreferences prefs, int slot) {
		if (slot == SLOT_M) {
			final String id = prefs.getString(SLOT_M_KEY, "");
			return id == null ? "" : id;
		}
		if (slot < 1 || slot > SLOT_COUNT)
			return "";
		final String id = prefs.getString(SLOT_KEYS[slot - 1], "");
		return id == null ? "" : id;
	}

	public static int getSlotForMap(SharedPreferences prefs, String mapId) {
		if (mapId == null || mapId.length() == 0)
			return 0;
		for (int i = 0; i < SLOT_COUNT; i++) {
			if (mapId.equals(prefs.getString(SLOT_KEYS[i], "")))
				return i + 1;
		}
		if (mapId.equals(prefs.getString(SLOT_M_KEY, "")))
			return SLOT_M;
		return 0;
	}

	public static void bindMap(SharedPreferences prefs, String mapId, int slot) {
		final SharedPreferences.Editor ed = prefs.edit();
		if (mapId != null && mapId.length() > 0) {
			// Сначала снимаем карту с любого слота, где она уже привязана.
			for (int i = 0; i < SLOT_COUNT; i++) {
				if (mapId.equals(prefs.getString(SLOT_KEYS[i], "")))
					ed.putString(SLOT_KEYS[i], "");
			}
			if (mapId.equals(prefs.getString(SLOT_M_KEY, "")))
				ed.putString(SLOT_M_KEY, "");

			if (slot >= 1 && slot <= SLOT_COUNT)
				ed.putString(SLOT_KEYS[slot - 1], mapId);
			else if (slot == SLOT_M)
				ed.putString(SLOT_M_KEY, mapId);
		}
		ed.commit();
	}
}
