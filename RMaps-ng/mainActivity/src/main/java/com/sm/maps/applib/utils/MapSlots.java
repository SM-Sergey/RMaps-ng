package com.sm.maps.applib.utils;

import android.content.SharedPreferences;

/**
 * Привязка карт к кнопкам быстрого выбора (слоты 1, 2, 3) на главном экране.
 * Хранится в общих настройках: ключи pref_map_slot_1/2/3 содержат ID карты
 * (например "mapnik", "usermap_xxx") или пустую строку, если слот свободен.
 */
public class MapSlots {
	public static final String[] SLOT_KEYS = new String[] {
			"pref_map_slot_1", "pref_map_slot_2", "pref_map_slot_3"
	};

	public static String getMapForSlot(SharedPreferences prefs, int slot) {
		if (slot < 1 || slot > 3)
			return "";
		final String id = prefs.getString(SLOT_KEYS[slot - 1], "");
		return id == null ? "" : id;
	}

	public static int getSlotForMap(SharedPreferences prefs, String mapId) {
		if (mapId == null || mapId.length() == 0)
			return 0;
		for (int i = 0; i < 3; i++) {
			if (mapId.equals(prefs.getString(SLOT_KEYS[i], "")))
				return i + 1;
		}
		return 0;
	}

	public static void bindMap(SharedPreferences prefs, String mapId, int slot) {
		final SharedPreferences.Editor ed = prefs.edit();
		if (mapId != null && mapId.length() > 0) {
			// Сначала снимаем карту с любого слота, где она уже привязана.
			for (int i = 0; i < 3; i++) {
				if (mapId.equals(prefs.getString(SLOT_KEYS[i], "")))
					ed.putString(SLOT_KEYS[i], "");
			}
		}
		if (slot >= 1 && slot <= 3 && mapId != null && mapId.length() > 0)
			ed.putString(SLOT_KEYS[slot - 1], mapId);
		ed.commit();
	}
}
