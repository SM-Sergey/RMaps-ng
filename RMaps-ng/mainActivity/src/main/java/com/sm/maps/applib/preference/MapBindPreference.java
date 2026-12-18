package com.sm.maps.applib.preference;

import android.content.SharedPreferences;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceManager;

import com.sm.maps.applib.R;
import com.sm.maps.applib.utils.MapSlots;

/**
 * Пункт настроек карты «Кнопка быстрого выбора» — привязывает карту к одной из
 * кнопок быстрого выбора (1..8 или M) на главном экране.
 */
public class MapBindPreference {
	private static final String[] ENTRIES = {
			"Не привязана", "Кнопка 1", "Кнопка 2", "Кнопка 3", "Кнопка 4",
			"Кнопка 5", "Кнопка 6", "Кнопка 7", "Кнопка 8", "Кнопка M"
	};
	private static final String[] VALUES = { "0", "1", "2", "3", "4", "5", "6", "7", "8", "9" };

	public static void addTo(PreferenceCategory category, final String mapId) {
		final android.content.Context ctx = category.getContext();
		final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(ctx);

		final ListPreference pref = new ListPreference(ctx);
		pref.setKey(mapId + "_mapbind");
		pref.setPersistent(false);
		pref.setTitle(R.string.pref_map_bind);
		pref.setEntries(ENTRIES);
		pref.setEntryValues(VALUES);

		pref.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
			public boolean onPreferenceChange(Preference p, Object newValue) {
				final int slot = Integer.parseInt(String.valueOf(newValue));
				MapSlots.bindMap(PreferenceManager.getDefaultSharedPreferences(ctx), mapId, slot);
				((ListPreference) p).setSummary(entryFor(slot));
				return true;
			}
		});

		category.addPreference(pref);

		// ВАЖНО: значение выставляем ПОСЛЕ addPreference, т.к. onSetInitialValue
		// при присоединении сбрасывает значение preference в null.
		final int current = MapSlots.getSlotForMap(prefs, mapId);
		pref.setValue(String.valueOf(current));
		pref.setSummary(entryFor(current));
	}

	private static CharSequence entryFor(int slot) {
		for (int i = 0; i < VALUES.length; i++) {
			if (VALUES[i].equals(String.valueOf(slot)))
				return ENTRIES[i];
		}
		return ENTRIES[0];
	}
}
