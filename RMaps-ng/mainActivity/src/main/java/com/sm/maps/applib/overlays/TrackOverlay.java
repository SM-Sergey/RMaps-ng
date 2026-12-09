package com.sm.maps.applib.overlays;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.andnav.osm.util.GeoPoint;

import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Message;
import android.view.MotionEvent;

import com.sm.maps.applib.MainActivity;
import com.sm.maps.applib.kml.PoiManager;
import com.sm.maps.applib.kml.Track;
import com.sm.maps.applib.utils.SimpleThreadFactory;
import com.sm.maps.applib.utils.Ut;
import com.sm.maps.applib.view.TileView;
import com.sm.maps.applib.view.TileViewOverlay;

public class TrackOverlay extends TileViewOverlay {

	/** Набор отрисованных данных, заменяемый атомарно (без мигания при перестройке). */
	private static class RenderData {
		final Path[] paths;
		final Paint[] paints;
		final RectF[] bounds;

		RenderData(int n) {
			paths = new Path[n];
			paints = new Paint[n];
			bounds = new RectF[n];
		}
	}

	/** Запас вокруг экрана при построении путей (в долях экрана). */
	private static final float BUILD_MARGIN_SCREENS = 1.0f;
	/** Запас при отрисовке, px. */
	private static final float DRAW_MARGIN_PX = 96f;

	private int mLastZoom;
	private volatile Track[] mTracks;
	private double[][] mTrackBbox;          // {minLatE6, maxLatE6, minLonE6, maxLonE6}
	private volatile Point mBaseCoords;
	private volatile GeoPoint mBaseLocation;
	private PoiManager mPoiManager;
	private TrackThread mThread;
	private volatile boolean mThreadRunned = false;
	private volatile TileView mOsmv;
	private Handler mMainMapActivityCallbackHandler;
	private boolean mStopDraw = false;
	private MainActivity mMainActivity;
	private com.sm.maps.applib.view.TileView.OpenStreetMapViewProjection mProjection;
	private volatile double mBuildTS = 1.0;

	private volatile RenderData mRenderData;
	private volatile int mBuildLat, mBuildLon, mBuildLatSpan, mBuildLonSpan;
	private boolean mLoggedDraw = false;

	protected ExecutorService mThreadExecutor = Executors.newSingleThreadExecutor(new SimpleThreadFactory("TrackOverlay"));

	private class TrackThread extends Thread {

		@Override
		public void run() {
			Ut.d("run TrackThread");
			android.util.Log.i("RMS_TRACK", "thread start, mTracks=" + (mTracks == null ? "null" : mTracks.length));

			try {
				if (mTracks == null) {
					mTracks = mPoiManager.getTrackChecked(true);
					android.util.Log.i("RMS_TRACK", "getTrackChecked -> " + (mTracks == null ? "null" : mTracks.length));
					if (mTracks == null) {
						Ut.d("Track is null. Stoped??");
						mStopDraw = true;
						return;
					}
					computeBboxes();
					Ut.d("Track loaded");
				}

				final com.sm.maps.applib.view.TileView.OpenStreetMapViewProjection pj = mProjection;
				final TileView osmv = mOsmv;
				if (pj == null || osmv == null)
					return;

				final int viewW = osmv.getWidth();
				final int viewH = osmv.getHeight();
				final int marginX = (int) (viewW * BUILD_MARGIN_SCREENS);
				final int marginY = (int) (viewH * BUILD_MARGIN_SCREENS);

				final RenderData data = new RenderData(mTracks.length);
				// Локальные базы, чтобы не гонять их между потоками
				final Point buildBaseCoords = new Point();
				final GeoPoint buildBaseLocation = new GeoPoint(0, 0);
				final Point p1 = new Point();
				final Point p2 = new Point();
				final long t0 = System.currentTimeMillis();
				int built = 0;

				for (int i = 0; i < mTracks.length; i++) {
					if (mStopDraw)
						break;
					final Track t = mTracks[i];
					if (t == null)
						continue;
					try {
						// --- Отсечение по видимой области: трек вне экрана (с запасом) не строим ---
						if (!isTrackInScreenArea(pj, i, p1, p2, viewW, viewH, marginX, marginY))
							continue;

						final Path path = pj.toPixelsTrackPoints(
								mPoiManager.getGeoDatabase().getTrackPoints(t.getId()),
								buildBaseCoords, buildBaseLocation);
						if (path == null || path.isEmpty())
							continue;

						final Paint paint = new Paint();
						paint.setAntiAlias(true);
						paint.setStyle(Paint.Style.STROKE);
						paint.setStrokeCap(Paint.Cap.ROUND);
						paint.setColor(t.Color);
						paint.setStrokeWidth(t.Width);
						paint.setAlpha(Color.alpha(t.ColorShadow));
						// Нулевая тень не нужна — setShadowLayer(0,...) включает дорогой режим
						if (t.ShadowRadius > 0)
							paint.setShadowLayer((float) t.ShadowRadius, 0, 0, t.ColorShadow);

						final RectF bounds = new RectF();
						path.computeBounds(bounds, true);

						data.paths[i] = path;
						data.paints[i] = paint;
						data.bounds[i] = bounds;
						built++;

						if (!mStopDraw)
							Message.obtain(mMainMapActivityCallbackHandler, Ut.MAPTILEFSLOADER_SUCCESS_ID).sendToTarget();
					} catch (Exception e) {
						data.paths[i] = null;
					}
				}

				if (mStopDraw)
					return;

				// Запоминаем, для какой области строили (для решения о перестройке при панораме)
				final org.andnav.osm.util.BoundingBoxE6 vbb = osmv.getVisibleBoundingBoxE6();
				mBuildLat = osmv.mLatitudeE6;
				mBuildLon = osmv.mLongitudeE6;
				mBuildLatSpan = vbb.getLatitudeSpanE6();
				mBuildLonSpan = vbb.getLongitudeSpanE6();
				mBuildTS = osmv.getTouchScale();

				// Атомарная замена: старые пути видны до этого момента
				mBaseCoords = buildBaseCoords;
				mBaseLocation = buildBaseLocation;
				mRenderData = data;

				android.util.Log.i("RMS_TRACK", "built " + built + "/" + mTracks.length
						+ " tracks in " + (System.currentTimeMillis() - t0) + " ms, zoom=" + mLastZoom);
			} catch (Exception e) {
				android.util.Log.e("RMS_TRACK", "thread error", e);
				e.printStackTrace();
			} finally {
				mThreadRunned = false;
			}
		}
	}

	public TrackOverlay(MainActivity mainActivity, PoiManager poiManager, Handler aHandler) {
		mMainActivity = mainActivity;
		mMainMapActivityCallbackHandler = aHandler;
		mTracks = null;
		mPoiManager = poiManager;
		mBaseCoords = new Point();
		mBaseLocation = new GeoPoint(0, 0);
		mLastZoom = -1;
		mBuildTS = 1.0;
		mThread = new TrackThread();
		mThread.setName("Track thread");
	}

	@Override
	public void Free() {
		if (mPoiManager != null)
			mPoiManager.StopProcessing();
		if (mProjection != null)
			mProjection.StopProcessing();
		mThreadExecutor.shutdown();
		super.Free();
	}

	public void setStopDraw(boolean stopdraw) {
		mStopDraw = stopdraw;
	}

	/** Пересчитывает bbox каждого трека (один раз при загрузке). */
	private void computeBboxes() {
		if (mTracks == null)
			return;
		mTrackBbox = new double[mTracks.length][];
		for (int i = 0; i < mTracks.length; i++) {
			final Track t = mTracks[i];
			if (t == null)
				continue;
			final List<Track.TrackPoint> pts = t.getPoints();
			if (pts == null || pts.isEmpty())
				continue;
			double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
			double minLon = Double.MAX_VALUE, maxLon = -Double.MAX_VALUE;
			for (Track.TrackPoint p : pts) {
				if (p.lat < minLat)
					minLat = p.lat;
				if (p.lat > maxLat)
					maxLat = p.lat;
				if (p.lon < minLon)
					minLon = p.lon;
				if (p.lon > maxLon)
					maxLon = p.lon;
			}
			mTrackBbox[i] = new double[] { minLat * 1E6, maxLat * 1E6, minLon * 1E6, maxLon * 1E6 };
		}
	}

	/** Пересекается ли bbox трека с видимой областью (расширенной на margin)? */
	private boolean isTrackInScreenArea(
			final com.sm.maps.applib.view.TileView.OpenStreetMapViewProjection pj, final int idx,
			final Point p1, final Point p2, final int viewW, final int viewH, final int marginX, final int marginY) {
		final double[] bbox = mTrackBbox[idx];
		if (bbox == null)
			return true;

		// Углы bbox: северо-запад (maxLat, minLon) и юго-восток (minLat, maxLon)
		final int northLat = (int) bbox[1];
		final int southLat = (int) bbox[0];
		final int westLon = (int) bbox[2];
		final int eastLon = (int) bbox[3];

		if (pj.isFastProjection()) {
			pj.toPixelsFast(northLat, westLon, p1);
			pj.toPixelsFast(southLat, eastLon, p2);
		} else {
			pj.toPixels(new GeoPoint(northLat, westLon), p1);
			pj.toPixels(new GeoPoint(southLat, eastLon), p2);
		}

		final int left = Math.min(p1.x, p2.x);
		final int right = Math.max(p1.x, p2.x);
		final int top = Math.min(p1.y, p2.y);
		final int bottom = Math.max(p1.y, p2.y);

		return right >= -marginX && left <= viewW + marginX
				&& bottom >= -marginY && top <= viewH + marginY;
	}

	/** Сдвинулся ли вид настолько, что построенных данных уже не хватает? */
	private boolean viewMovedOutOfBuildArea(final TileView osmv) {
		if (mBuildLatSpan <= 0 || mBuildLonSpan <= 0)
			return false;
		return Math.abs(osmv.mLatitudeE6 - mBuildLat) > mBuildLatSpan / 2
				|| Math.abs(osmv.mLongitudeE6 - mBuildLon) > mBuildLonSpan / 2;
	}

	@Override
	protected void onDraw(Canvas c, TileView osmv) {
		if (mStopDraw) {
			if (!mLoggedDraw) {
				mLoggedDraw = true;
				android.util.Log.i("RMS_TRACK", "onDraw: mStopDraw=true, skip");
			}
			return;
		}
		if (!mLoggedDraw) {
			mLoggedDraw = true;
			android.util.Log.i("RMS_TRACK", "onDraw called, mTracks=" + (mTracks == null ? "null" : mTracks.length));
		}

		final int zoom = osmv.getZoomLevel();
		final double ts = osmv.getTouchScale();

		// --- Решение о перестройке путей ---
		boolean rebuild = false;
		if (!mThreadRunned) {
			if (mTracks == null || mLastZoom != zoom) {
				rebuild = true;
			} else if (!osmv.mInZoom && Math.abs(ts - mBuildTS) > 0.001) {
				// масштаб меняем только когда жест завершён (не перестраиваем на каждый пиксель пинча)
				rebuild = true;
			} else if (!osmv.mInZoom && mRenderData != null && viewMovedOutOfBuildArea(osmv)) {
				// уехали за построенную область — нужно достроить
				rebuild = true;
			}
		}

		if (rebuild) {
			mLastZoom = zoom;
			mOsmv = osmv;
			mProjection = osmv.getProjection();
			mThreadRunned = true;
			mThreadExecutor.execute(mThread);
			// НЕ выходим: пока строятся новые данные, рисуем старые (без мигания)
		}

		final RenderData data = mRenderData;
		final Point baseCoords = mBaseCoords;
		final GeoPoint baseLocation = mBaseLocation;
		if (data == null || baseCoords == null || baseLocation == null)
			return;

		final com.sm.maps.applib.view.TileView.OpenStreetMapViewProjection pj = osmv.getProjection();
		final Point screenCoords = new Point();
		pj.toPixels(baseLocation, screenCoords);

		final int dx = screenCoords.x - baseCoords.x;
		final int dy = screenCoords.y - baseCoords.y;

		c.save();
		if (dx != 0 || dy != 0)
			c.translate(dx, dy);

		// Во время пинча масштабируем уже построенные пути, чтобы они совпадали с картой
		final float scale = (float) (ts / mBuildTS);
		if (Math.abs(scale - 1f) > 0.001f)
			c.scale(scale, scale, screenCoords.x, screenCoords.y);

		final int w = osmv.getWidth();
		final int h = osmv.getHeight();

		for (int i = 0; i < data.paths.length; i++) {
			final Path path = data.paths[i];
			if (path == null)
				continue;

			// --- Отсечение при отрисовке: не рисуем пути за пределами экрана ---
			final RectF b = data.bounds[i];
			if (b != null) {
				if (b.right + dx < -DRAW_MARGIN_PX || b.left + dx > w + DRAW_MARGIN_PX
						|| b.bottom + dy < -DRAW_MARGIN_PX || b.top + dy > h + DRAW_MARGIN_PX)
					continue;
			}

			c.drawPath(path, data.paints[i]);
		}
		c.restore();
	}

	@Override
	protected void onDrawFinished(Canvas c, TileView osmv) {
	}

	@Override
	public boolean onSingleTapUp(MotionEvent e, TileView tileView) {
		if (mStopDraw || mTracks == null)
			return false;

		final com.sm.maps.applib.view.TileView.OpenStreetMapViewProjection pj = tileView.getProjection();
		final Point p = new Point();
		final GeoPoint gp = new GeoPoint(0, 0);
		final float tapX = e.getX();
		final float tapY = e.getY();
		final float threshold = 40f * (float) tileView.getTouchScale();

		Track best = null;
		float bestDist = threshold;

		for (int i = 0; i < mTracks.length; i++) {
			final Track t = mTracks[i];
			if (t == null)
				continue;
			final List<Track.TrackPoint> pts = t.getPoints();
			if (pts == null || pts.isEmpty())
				continue;
			for (Track.TrackPoint pt : pts) {
				gp.setCoordsE6(pt.getLatitudeE6(), pt.getLongitudeE6());
				pj.toPixels(gp, tileView.getBearing(), p);
				final float dx = p.x - tapX;
				final float dy = p.y - tapY;
				final float d = dx * dx + dy * dy;
				if (d < bestDist * bestDist) {
					bestDist = (float) Math.sqrt(d);
					best = t;
				}
			}
		}

		if (best != null) {
			showTrackInfo(best);
			return true;
		}
		return false;
	}

	private void showTrackInfo(Track t) {
		if (mMainActivity == null)
			return;
		final AlertDialog.Builder b = new AlertDialog.Builder(mMainActivity);
		b.setTitle(t.Name == null ? "" : t.Name);
		b.setMessage(formatTrackInfo(t));
		b.setPositiveButton(android.R.string.ok, null);
		b.show();
	}

	private String formatTrackInfo(Track t) {
		final StringBuilder sb = new StringBuilder();
		sb.append("Название: ").append(t.Name == null ? "" : t.Name);
		if (t.Descr != null && t.Descr.length() > 0)
			sb.append("\nОписание: ").append(t.Descr);
		sb.append("\nДистанция: ").append(String.format(Locale.UK, "%.2f", t.Distance / 1000.0)).append(" км");
		sb.append("\nВремя: ").append(formatDuration(t.Duration));
		sb.append("\nТочек: ").append(t.Cnt);
		if (t.Date != null)
			sb.append("\nДата: ").append(new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.UK).format(t.Date));
		return sb.toString();
	}

	private String formatDuration(double seconds) {
		final long s = (long) seconds;
		return String.format(Locale.UK, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
	}

	public void clearTrack() {
		mTracks = null;
		mTrackBbox = null;
		mRenderData = null;
	}

}
