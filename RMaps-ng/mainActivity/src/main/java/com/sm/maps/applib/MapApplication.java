package com.sm.maps.applib;

import java.util.Locale;

import org.andnav.osm.util.GeoPoint;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.location.Location;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.sm.maps.applib.utils.SettingsDb;

public class MapApplication extends Application {
	private Locale locale = null;
	private Locale defLocale = null;

	/** Очередь записи настроек в SQLite (чтобы не тормозить UI). */
	private final java.util.concurrent.ExecutorService mSettingsMirrorExecutor =
			java.util.concurrent.Executors.newSingleThreadExecutor();

	/**
	 * Слушатель изменений настроек: дублирует каждое изменение в SQLite-базу
	 * на /sdcard. Держим сильную ссылку — SharedPreferences хранит слушателей слабо.
	 */
	private final SharedPreferences.OnSharedPreferenceChangeListener mSettingsMirror =
			new SharedPreferences.OnSharedPreferenceChangeListener() {
				@Override
				public void onSharedPreferenceChanged(final SharedPreferences prefs, final String key) {
					if (key == null)
						return;
					mSettingsMirrorExecutor.execute(new Runnable() {
						@Override
						public void run() {
							SettingsDb.writeOne(MapApplication.this, prefs, key);
						}
					});
				}
			};

	@Override
	public void onCreate() {
		super.onCreate();

		final SharedPreferences pref = PreferenceManager.getDefaultSharedPreferences(this);

		// После переустановки/очистки данных восстанавливаем настройки из SQLite-копии.
		try {
			if (pref.getAll().isEmpty() && SettingsDb.hasBackup(this)) {
				SettingsDb.restoreAll(this, pref);
			}
		} catch (Exception e) {
			// резервная копия не критична для работы приложения
		}

		// Дублируем все изменения настроек в SQLite.
		pref.registerOnSharedPreferenceChangeListener(mSettingsMirror);
		mSettingsMirrorExecutor.execute(new Runnable() {
			@Override
			public void run() {
				SettingsDb.backupAll(MapApplication.this,
						PreferenceManager.getDefaultSharedPreferences(MapApplication.this));
			}
		});

        Configuration config = getBaseContext().getResources().getConfiguration();
        defLocale = config.locale;
        locale = defLocale;
        
        String lang = pref.getString("pref_locale", "");
		if(lang.equalsIgnoreCase("zh_CN")) {
			locale = Locale.SIMPLIFIED_CHINESE;
		} else if(lang.equalsIgnoreCase("zh_TW")) {
			locale = Locale.TRADITIONAL_CHINESE;
		} else if(!lang.equalsIgnoreCase("") && !lang.equalsIgnoreCase(" ")) {
            locale = new Locale(lang);
		} 
        Locale.setDefault(locale);
        config.locale = locale;
        getBaseContext().getResources().updateConfiguration(config, getBaseContext().getResources().getDisplayMetrics());

        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
            }
            @Override
            public void onActivityStarted(Activity activity) {
            }
            @Override
            public void onActivityResumed(Activity activity) {
            }
            @Override
            public void onActivityPaused(Activity activity) {
            }
            @Override
            public void onActivityStopped(Activity activity) {
            }
            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
            }
            @Override
            public void onActivityDestroyed(Activity activity) {
            }
            @Override
            public void onActivityPostCreated(Activity activity, Bundle savedInstanceState) {
                applyWindowInsets(activity);
            }
        });
    }

    private void applyWindowInsets(final Activity activity) {
        // PreferenceActivity/ListActivity handled by theme listViewStyle (fitsSystemWindows)
        if (activity.findViewById(android.R.id.list) != null)
            return;
        final View content = activity.findViewById(android.R.id.content);
        if (content == null)
            return;
        content.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                final WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(content);
                if (insets != null) {
                    final Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    content.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                }
            }
        });
    }
	
	public Locale getDefLocale() {
		return defLocale;
	}

	@Override
	public void onConfigurationChanged(Configuration newConfig) {
		super.onConfigurationChanged(newConfig);
		SharedPreferences pref = PreferenceManager.getDefaultSharedPreferences(this);
        Configuration config = getBaseContext().getResources().getConfiguration();
        defLocale = config.locale;
        locale = defLocale;
        
        String lang = pref.getString("pref_locale", "");
		if(lang.equalsIgnoreCase("zh_CN")) {
			locale = Locale.SIMPLIFIED_CHINESE;
		} else if(lang.equalsIgnoreCase("zh_TW")) {
			locale = Locale.TRADITIONAL_CHINESE;
		} else if(!lang.equalsIgnoreCase("") && !lang.equalsIgnoreCase(" ")) {
            locale = new Locale(lang);
		} 
        Locale.setDefault(locale);
        config.locale = locale;
        getBaseContext().getResources().updateConfiguration(config, getBaseContext().getResources().getDisplayMetrics());
	}
	
}
