package com.sm.maps.applib;

import java.io.File;
import java.io.InputStream;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.openintents.filemanager.FileManagerActivity;
import org.openintents.filemanager.intents.FileManagerIntents;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.Editor;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceCategory;
import android.preference.PreferenceGroup;
import android.preference.PreferenceManager;
import android.widget.Toast;

import com.sm.maps.applib.R;
import com.sm.maps.applib.constants.PrefConstants;
import com.sm.maps.applib.kml.XMLparser.PredefMapsParser;
import com.sm.maps.applib.preference.MixedMapsPreference;
import com.sm.maps.applib.preference.UserMapsPrefActivity;
import com.sm.maps.applib.tileprovider.TileSourceBase;
import com.sm.maps.applib.utils.CheckBoxPreferenceExt;
import com.sm.maps.applib.utils.SettingsDb;
import com.sm.maps.applib.utils.Ut;

public class MainPreferences extends PreferenceActivity implements OnSharedPreferenceChangeListener, PrefConstants {
	private static String PNG = ".png";
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		registerForContextMenu(getListView());

		final SharedPreferences aPref = PreferenceManager.getDefaultSharedPreferences(this);
		
		final ArrayList<String> arrEntry = new ArrayList<String>();
		arrEntry.add("Default");
		final ArrayList<String> arrEntryValues = new ArrayList<String>();
		arrEntryValues.add("");
		final File folderCursors = Ut.getRMapsMainDir(this, "icons/cursors");
		if(folderCursors != null) {
			File[] files = folderCursors.listFiles();
			if(files != null) {
				for (int i = 0; i < files.length; i++) {
					if(files[i].getName().toLowerCase().endsWith(PNG)) {
						arrEntry.add(files[i].getName());
						arrEntryValues.add(files[i].getName());
					}
				}
			}
		}
		
		final String sdf = aPref.getString("pref_dir_main", "NO");
		if(sdf.equalsIgnoreCase("NO")) {
			final Editor editor = aPref.edit();
			editor.putString("pref_dir_main", Ut.getExternalStorageDirectory()+"/rmaps/");
			editor.putString("pref_dir_maps", Ut.getExternalStorageDirectory()+"/rmaps/maps/");
			editor.putString("pref_dir_import", Ut.getExternalStorageDirectory()+"/rmaps/import/");
			editor.putString("pref_dir_export", Ut.getExternalStorageDirectory()+"/rmaps/export/");
			editor.commit();
		}
		
		// Load the preferences from an XML resource
		addPreferencesFromResource(R.xml.mainpreferences);

		((ListPreference) findPreference("pref_person_icon")).setEntries((String[])arrEntry.toArray(new String[arrEntry.size()]));
		((ListPreference) findPreference("pref_person_icon")).setEntryValues((String[])arrEntryValues.toArray(new String[arrEntry.size()]));
		((ListPreference) findPreference("pref_arrow_icon")).setEntries((String[])arrEntry.toArray(new String[arrEntry.size()]));
		((ListPreference) findPreference("pref_arrow_icon")).setEntryValues((String[])arrEntryValues.toArray(new String[arrEntry.size()]));
		
		findPreference("pref_dir_main").setSummary(aPref.getString("pref_dir_main", Ut.getExternalStorageDirectory()+"/rmaps/"));
		findPreference("pref_dir_maps").setSummary(aPref.getString("pref_dir_maps", Ut.getExternalStorageDirectory()+"/rmaps/maps/"));
		findPreference("pref_main_usermaps").setSummary("Maps from "+aPref.getString("pref_dir_maps", Ut.getExternalStorageDirectory()+"/rmaps/maps/"));
		findPreference("pref_dir_import").setSummary(aPref.getString("pref_dir_import", Ut.getExternalStorageDirectory()+"/rmaps/import/"));
		findPreference("pref_dir_export").setSummary(aPref.getString("pref_dir_export", Ut.getExternalStorageDirectory()+"/rmaps/export/"));
		
		findPreference("pref_dir_main").setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference preference) {
				pickDir(R.string.pref_dir_main, Uri.parse(aPref.getString("pref_dir_main", Ut.getExternalStorageDirectory()+"/rmaps/")));
				return false;
			}
		});
		findPreference("pref_dir_maps").setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference preference) {
				pickDir(R.string.pref_dir_maps, Uri.parse(aPref.getString("pref_dir_maps", Ut.getExternalStorageDirectory()+"/rmaps/maps/")));
				return false;
			}
		});
		findPreference("pref_dir_import").setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference preference) {
				pickDir(R.string.pref_dir_import, Uri.parse(aPref.getString("pref_dir_import", Ut.getExternalStorageDirectory()+"/rmaps/import/")));
				return false;
			}
		});
		findPreference("pref_dir_export").setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference preference) {
				pickDir(R.string.pref_dir_export, Uri.parse(aPref.getString("pref_dir_export", Ut.getExternalStorageDirectory()+"/rmaps/export/")));
				return false;
			}
		});
		

		final PreferenceGroup prefMapsgroup = (PreferenceGroup) findPreference("pref_predefmaps_mapsgroup");
		final PreferenceGroup prefOverlaysgroup = (PreferenceGroup) findPreference("pref_predefmaps_overlaysgroup");

		final SAXParserFactory fac = SAXParserFactory.newInstance();
		SAXParser parser = null;
		try {
			parser = fac.newSAXParser();
			if(parser != null){
				final InputStream in = getResources().openRawResource(R.raw.predefmaps);
				parser.parse(in, new PredefMapsParser(prefMapsgroup, prefOverlaysgroup, this));
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		final File folder = Ut.getRMapsMapsDir(this);
		LoadUserMaps(folder);

		final ListPreference filterPref = (ListPreference) findPreference("pref_usermaps_filter");
		if (filterPref != null)
			filterPref.setSummary(filterPref.getEntry());
		
		findPreference("pref_main_mixmaps").setIntent(new Intent(getApplicationContext(), MixedMapsPreference.class));

		findPreference("pref_uncheck_all_maps").setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference preference) {
				uncheckAllPredefMaps();
				return true;
			}
		});

		addSettingsBackupPreferences();

		getPreferenceScreen().getSharedPreferences().registerOnSharedPreferenceChangeListener(this);
	}

	/** Пункты резервного копирования настроек в SQLite (/sdcard/rmaps/data/settings.db). */
	private void addSettingsBackupPreferences() {
		final PreferenceGroup screen = getPreferenceScreen();
		if (screen == null)
			return;

		final Preference backupPref = new Preference(this);
		backupPref.setKey("pref_settings_backup");
		backupPref.setTitle(R.string.pref_settings_backup_title);
		try {
			backupPref.setSummary(getString(R.string.pref_settings_backup_summary,
					SettingsDb.getBackupFile(this).getAbsolutePath()));
		} catch (Exception e) {
			backupPref.setSummary(R.string.pref_settings_backup_summary);
		}
		backupPref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference preference) {
				final boolean ok = SettingsDb.backupAll(MainPreferences.this,
						PreferenceManager.getDefaultSharedPreferences(MainPreferences.this));
				Toast.makeText(MainPreferences.this,
						ok ? R.string.message_settings_backup_done : R.string.message_settings_backup_failed,
						Toast.LENGTH_SHORT).show();
				return true;
			}
		});

		final Preference restorePref = new Preference(this);
		restorePref.setKey("pref_settings_restore");
		restorePref.setTitle(R.string.pref_settings_restore_title);
		restorePref.setSummary(R.string.pref_settings_restore_summary);
		restorePref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference preference) {
				new AlertDialog.Builder(MainPreferences.this)
						.setTitle(R.string.pref_settings_restore_title)
						.setMessage(R.string.message_settings_restore_confirm)
						.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
							@Override
							public void onClick(DialogInterface dialog, int which) {
								final int n = SettingsDb.restoreAll(MainPreferences.this,
										PreferenceManager.getDefaultSharedPreferences(MainPreferences.this));
								Toast.makeText(MainPreferences.this,
										n > 0 ? getString(R.string.message_settings_restore_done, n)
												: getString(R.string.message_settings_restore_empty),
										Toast.LENGTH_LONG).show();
							}
						})
						.setNegativeButton(android.R.string.cancel, null)
						.show();
				return true;
			}
		});

		final PreferenceCategory cat = new PreferenceCategory(this);
		cat.setTitle(R.string.prefcat_settings_backup);
		screen.addPreference(cat);
		screen.addPreference(backupPref);
		screen.addPreference(restorePref);
	}

	private void uncheckAllPredefMaps() {
		final SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(this).edit();
		uncheckGroup((PreferenceGroup) findPreference("pref_predefmaps_mapsgroup"), editor);
		uncheckGroup((PreferenceGroup) findPreference("pref_predefmaps_overlaysgroup"), editor);
		editor.commit();
		Toast.makeText(this, R.string.pref_uncheck_all_maps, Toast.LENGTH_SHORT).show();
	}

	private void uncheckGroup(PreferenceGroup group, SharedPreferences.Editor editor) {
		if (group == null)
			return;
		final int n = group.getPreferenceCount();
		for (int i = 0; i < n; i++) {
			final Preference p = group.getPreference(i);
			if (p instanceof CheckBoxPreferenceExt) {
				((CheckBoxPreferenceExt) p).setChecked(false);
				editor.putBoolean(((CheckBoxPreferenceExt) p).getCheckedKey(), false);
			}
		}
	}
	
	private void pickDir(int id, Uri uri) {
		Intent intent = new Intent(MainPreferences.this, FileManagerActivity.class);
		intent.setAction(FileManagerIntents.ACTION_PICK_DIRECTORY);
		intent.setData(uri);
		startActivityForResult(intent, id & 0xFFFF);
	}

	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);

		if(requestCode == (R.string.pref_dir_main & 0xFFFF) 
				|| requestCode == (R.string.pref_dir_maps & 0xFFFF)
				|| requestCode == (R.string.pref_dir_import & 0xFFFF)
				|| requestCode == (R.string.pref_dir_export & 0xFFFF)) {
			if (resultCode == RESULT_OK && data != null) {
				// obtain the filename
				String filename = Uri.decode(data.getDataString());
				if (filename != null) {
					// Get rid of URI prefix:
					if (filename.startsWith("file://")) {
						filename = filename.substring(7);
					}

					String prefName = "";
					if(requestCode == (R.string.pref_dir_main & 0xFFFF)) {
						prefName = "pref_dir_main";
					} else if(requestCode == (R.string.pref_dir_maps & 0xFFFF)) {
						prefName = "pref_dir_maps";
					} else if(requestCode == (R.string.pref_dir_import & 0xFFFF)) {
						prefName = "pref_dir_import";
					} else if(requestCode == (R.string.pref_dir_export & 0xFFFF)) {
						prefName = "pref_dir_export";
					}

					final SharedPreferences aPref = PreferenceManager.getDefaultSharedPreferences(this);
					final Editor editor = aPref.edit();
					editor.putString(prefName, filename);
					editor.commit();
					
					onSharedPreferenceChanged(aPref, prefName);
				}

			}
		}
	}

	private void LoadUserMaps(final File folder) {
		// Cash file preferences
		final PreferenceGroup prefUserMapsgroup = (PreferenceGroup) findPreference("pref_usermaps_mapsgroup");
		prefUserMapsgroup.removeAll();

		final SharedPreferences aPref = PreferenceManager.getDefaultSharedPreferences(this);
		final Editor prefEditor = aPref.edit();
		
		final File[] files = folder.listFiles();
		if (files != null) {
			final List<File> mapFiles = new ArrayList<File>();
			for (int i = 0; i < files.length; i++) {
				if (files[i].getName().toLowerCase().endsWith(getString(R.string.mnm))
						|| files[i].getName().toLowerCase().endsWith(getString(R.string.tar))
						|| files[i].getName().toLowerCase().endsWith(getString(R.string.sqlitedb))
						|| files[i].getName().toLowerCase().endsWith(getString(R.string.mbtiles))) {
					mapFiles.add(files[i]);
				}
			}

			// Сортируем доступные оффлайн-карты по алфавиту (по отображаемому имени,
			// с учётом локали — корректно для кириллицы).
			final Collator collator = Collator.getInstance();
			collator.setStrength(Collator.PRIMARY);
			Collections.sort(mapFiles, new Comparator<File>() {
				public int compare(File a, File b) {
					final String nameA = aPref.getString(
							PREF_USERMAPS_ + Ut.FileName2ID(a.getName()) + "_name", a.getName());
					final String nameB = aPref.getString(
							PREF_USERMAPS_ + Ut.FileName2ID(b.getName()) + "_name", b.getName());
					int result = collator.compare(nameA, nameB);
					if (result == 0)
						result = collator.compare(a.getName(), b.getName());
					return result;
				}
			});

			final String filter = aPref.getString("pref_usermaps_filter", "0");
			for (int i = 0; i < mapFiles.size(); i++) {
				final File file = mapFiles.get(i);
				final String name = Ut.FileName2ID(file.getName());

				prefEditor.putString(PREF_USERMAPS_ + name + "_baseurl", file.getAbsolutePath());

				final boolean enabled = aPref.getBoolean(PREF_USERMAPS_ + name + "_enabled", false);
				if (("1".equals(filter) && !enabled) || ("2".equals(filter) && enabled))
					continue;

				final CheckBoxPreferenceExt pref = new CheckBoxPreferenceExt(this, PREF_USERMAPS_ + name + "_enabled", false);
				pref.setKey(PREF_USERMAPS_ + name);
				pref.setTitle(aPref.getString(PREF_USERMAPS_ + name + "_name", file.getName()));
				pref.setSummary(file.getAbsolutePath());
				pref.setIntent(new Intent(this, UserMapsPrefActivity.class)
						.putExtra("Key", PREF_USERMAPS_ + name)
						.putExtra("ID", TileSourceBase.USERMAP_ + name)
						.putExtra("Name", file.getName())
						.putExtra("AbsolutePath", file.getAbsolutePath())
						);
				prefUserMapsgroup.addPreference(pref);
			}
		}
		
		prefEditor.commit();
	}

    @Override
    protected void onDestroy() {
        getPreferenceScreen().getSharedPreferences().unregisterOnSharedPreferenceChangeListener(this);

        super.onDestroy();
    }

	public void onSharedPreferenceChanged(SharedPreferences aPref, String aKey) {
		Ut.w(aKey);

		if(aKey.equalsIgnoreCase("pref_dir_maps")){
			findPreference("pref_main_usermaps").setSummary("Maps from "+aPref.getString("pref_dir_maps", Ut.getExternalStorageDirectory()+"/rmaps/maps/"));
			findPreference(aKey).setSummary(aPref.getString("pref_dir_maps", Ut.getExternalStorageDirectory()+"/rmaps/maps/"));


			final File dir = new File(aPref.getString("pref_dir_maps", Ut.getExternalStorageDirectory()+"/rmaps/maps/").concat("/").replace("//", "/"));
			if(!dir.exists()){
				if (android.os.Environment.getExternalStorageState().equals(android.os.Environment.MEDIA_MOUNTED)){
					dir.mkdirs();
				}
			}
			if(dir.exists())
				LoadUserMaps(dir);
		}
		else if(Ut.equalsIgnoreCase(aKey, 0, 9, "pref_dir_")) {
			findPreference("pref_dir_main").setSummary(aPref.getString("pref_dir_main", Ut.getExternalStorageDirectory()+"/rmaps/"));
			findPreference("pref_dir_import").setSummary(aPref.getString("pref_dir_import", Ut.getExternalStorageDirectory()+"/rmaps/import/"));
			findPreference("pref_dir_export").setSummary(aPref.getString("pref_dir_export", Ut.getExternalStorageDirectory()+"/rmaps/export/"));
		}
		else if(aKey.equalsIgnoreCase("pref_locale")) {
			Locale locale = ((MapApplication) getApplication()).getDefLocale();
			final String lang = aPref.getString("pref_locale", " ");
			if(lang.equalsIgnoreCase("zh_CN")) {
				locale = Locale.SIMPLIFIED_CHINESE;
			} else if(lang.equalsIgnoreCase("zh_TW")) {
				locale = Locale.TRADITIONAL_CHINESE;
			} else if(!lang.equalsIgnoreCase("") && !lang.equalsIgnoreCase(" ")) {
	            locale = new Locale(lang);
			} 
			Locale.setDefault(locale);
            Configuration config = getBaseContext().getResources().getConfiguration();
            config.locale = locale;
            getBaseContext().getResources().updateConfiguration(config, getBaseContext().getResources().getDisplayMetrics());
            
            finish();
            Intent myIntent = new Intent(MainPreferences.this, MainPreferences.class);
            startActivity(myIntent);
		}
		else if(aKey.equalsIgnoreCase("pref_usermaps_filter")) {
			final ListPreference filterPref = (ListPreference) findPreference(aKey);
			if (filterPref != null)
				filterPref.setSummary(filterPref.getEntry());
			LoadUserMaps(Ut.getRMapsMapsDir(this));
		}
		else if (Ut.equalsIgnoreCase(aKey, 0, 14, PREF_USERMAPS_)) {
			if (aKey.endsWith("name") && findPreference(aKey.replace("_name", "")) != null) {
				findPreference(aKey.replace("_name", "")).setTitle(aPref.getString(aKey, ""));
			} else if (aKey.endsWith("_enabled") && findPreference(aKey.replace("_enabled", "")) != null) {
				((CheckBoxPreferenceExt) findPreference(aKey.replace("_enabled", ""))).setChecked(aPref.getBoolean(aKey, true));
				// В режимах фильтрации список должен сразу обновиться после смены галочки.
				final String filter = aPref.getString("pref_usermaps_filter", "0");
				if ("1".equals(filter) || "2".equals(filter))
					LoadUserMaps(Ut.getRMapsMapsDir(this));
			}
		} else if (Ut.equalsIgnoreCase(aKey, 0, 16, PREF_PREDEFMAPS_)) {
			final Preference pref = findPreference(aKey+"_screen");
			if(pref != null && pref instanceof CheckBoxPreferenceExt)
				((CheckBoxPreferenceExt) pref).setChecked(aPref.getBoolean(aKey, true));
				
		}
	}
	
}
