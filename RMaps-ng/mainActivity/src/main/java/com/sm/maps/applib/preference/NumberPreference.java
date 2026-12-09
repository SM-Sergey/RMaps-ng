package com.sm.maps.applib.preference;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.TypedArray;
import android.preference.Preference;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Настройка числового значения ползунком в диалоге.
 *
 * Диапазон определяется по ключу настройки:
 *  - pref_crosshair_border  → 0..5  (белая кайма крестика)
 *  - остальные              → 1..20 (например, толщина кругов расстояния)
 */
public class NumberPreference extends Preference {

	private int mValue = 1;
	private int mMin = 1;
	private int mMax = 20;

	public NumberPreference(Context context, AttributeSet attrs) {
		super(context, attrs);
		initRange();
	}

	public NumberPreference(Context context) {
		super(context);
		initRange();
	}

	private void initRange() {
		if ("pref_crosshair_border".equals(getKey())) {
			mMin = 0;
			mMax = 5;
		} else {
			mMin = 1;
			mMax = 20;
		}
	}

	@Override
	protected Object onGetDefaultValue(TypedArray a, int index) {
		return a.getInt(index, mMin);
	}

	@Override
	protected void onSetInitialValue(boolean restoreValue, Object defaultValue) {
		int def = mMin;
		try {
			if (defaultValue != null)
				def = Integer.parseInt(String.valueOf(defaultValue));
		} catch (Exception ignored) {
		}
		setValue(restoreValue ? getPersistedInt(def) : def);
	}

	public int getValue() {
		return mValue;
	}

	public void setValue(int value) {
		value = Math.max(mMin, Math.min(mMax, value));
		if (mValue != value) {
			mValue = value;
			persistInt(value);
			notifyChanged();
		}
		updateSummary();
	}

	private void updateSummary() {
		setSummary(mValue + " px");
	}

	@Override
	protected void onBindView(View view) {
		super.onBindView(view);
		updateSummary();
	}

	@Override
	protected void onClick() {
		final Context ctx = getContext();

		final LinearLayout ll = new LinearLayout(ctx);
		ll.setOrientation(LinearLayout.VERTICAL);
		final int pad = (int) (16 * ctx.getResources().getDisplayMetrics().density);
		ll.setPadding(pad, pad, pad, pad);

		final TextView tv = new TextView(ctx);
		tv.setText(mValue + " px");
		tv.setTextSize(20);
		ll.addView(tv);

		final SeekBar sb = new SeekBar(ctx);
		sb.setMax(mMax - mMin);
		sb.setProgress(mValue - mMin);
		ll.addView(sb);

		sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
			public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
				tv.setText((mMin + progress) + " px");
			}

			public void onStartTrackingTouch(SeekBar seekBar) {
			}

			public void onStopTrackingTouch(SeekBar seekBar) {
			}
		});

		new AlertDialog.Builder(ctx)
				.setTitle(getTitle())
				.setView(ll)
				.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
					public void onClick(DialogInterface dialog, int which) {
						final int v = mMin + sb.getProgress();
						if (callChangeListener(v))
							setValue(v);
					}
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}
}
