// Smoke-тест данных RMaps-ng (запуск: node smoke_test.mjs).
// Использует встроенный модуль node:sqlite (Node 22.5+/24).
// Проверяет тайлы карты, диапазон зумов, математику координат тайлов и счётчики геоданных.
import { DatabaseSync } from 'node:sqlite';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const __dirname = dirname(fileURLToPath(import.meta.url));
const ROOT = join(__dirname, '..');

const MAP_DB = join(ROOT, 'ркка-1928.sqlitedb');
const GEO_DB = join(ROOT, 'geodata.db');

let pass = 0, fail = 0;
const failures = [];

function check(name, cond, detail) {
  if (cond) { pass++; console.log('PASS: ' + name); }
  else { fail++; failures.push(name); console.log('FAIL: ' + name + (detail ? '  [' + detail + ']' : '')); }
}

// PNG magic (8 байт): 89 50 4E 47 0D 0A 1A 0A
const PNG_MAGIC = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
function isPng(bytes) {
  if (!(bytes instanceof Uint8Array) || bytes.length < 8) return false;
  for (let i = 0; i < 8; i++) if (bytes[i] !== PNG_MAGIC[i]) return false;
  return true;
}

// XYZ-математика тайлов (стандартный slippy-map)
function tile2lon(x, z) { return (x / Math.pow(2, z)) * 360 - 180; }
function tile2lat(y, z) {
  return Math.atan(Math.sinh(Math.PI * (1 - (2 * y) / Math.pow(2, z)))) * 180 / Math.PI;
}

console.log('Открытие БД…');
const mapDb = new DatabaseSync(MAP_DB);
const geoDb = new DatabaseSync(GEO_DB);

// --- 1) диапазон зумов ---
const zr = mapDb.prepare('SELECT MIN(z) AS minz, MAX(z) AS maxz, COUNT(*) AS cnt FROM tiles').get();
const minZoom = 17 - zr.maxz;   // leaflet minZoom = 17 - MAX(stored z)
const maxZoom = 17 - zr.minz;   // leaflet maxZoom = 17 - MIN(stored z)
check('zoom range = 10..13', minZoom === 10 && maxZoom === 13, 'got ' + minZoom + '..' + maxZoom);
check('tile count = 284', zr.cnt === 284, 'got ' + zr.cnt);

// --- 2) точный тайловый запрос для нескольких (zoom,x,y) ---
// leaflet zoom -> stored z = 17 - zoom
function tileAt(zoom, x, y) {
  return mapDb.prepare('SELECT image FROM tiles WHERE x=? AND y=? AND z=?').get(x, y, 17 - zoom);
}

// известные углы на zoom 13 (stored z = 4)
const known = [
  { zoom: 13, x: 6200, y: 2536 },
  { zoom: 13, x: 6212, y: 2551 }
];
for (const c of known) {
  const row = tileAt(c.zoom, c.x, c.y);
  check(`tile (zoom ${c.zoom}, ${c.x}, ${c.y}) exists`, !!row);
  if (row) check(`tile (zoom ${c.zoom}, ${c.x}, ${c.y}) is PNG`, isPng(row.image));
}

// для zoom 12/11/10 берём фактический левый-верхний тайл из БД (stored z = 5/6/7)
for (let storedZ = 5; storedZ <= 7; storedZ++) {
  const zoom = 17 - storedZ;
  const corner = mapDb.prepare('SELECT MIN(x) AS minx, MIN(y) AS miny FROM tiles WHERE z=?').get(storedZ);
  check(`tiles present at stored z=${storedZ} (zoom ${zoom})`, !!corner);
  if (corner) {
    const row = tileAt(zoom, corner.minx, corner.miny);
    check(`tile (zoom ${zoom}, ${corner.minx}, ${corner.miny}) exists`, !!row);
    if (row) check(`tile (zoom ${zoom}, ${corner.minx}, ${corner.miny}) is PNG`, isPng(row.image));
  }
}

// --- 3) проверка математики координат тайла ---
// ПРИМЕЧАНИЕ: в постановке задачи для тайла (6200, 2536)@z13 указано lat≈56.4247.
// Это значение НЕ согласуется ни с формулой, ни с фактическими данными:
// фактический диапазон на z13 — y∈[2536..2551], т.е. северная кромка карты
// tile2lat(2536,13) = 56.36525 (а 56.4247 соответствовало бы y≈2533.4 — тайла нет).
// Долгота (92.4609) совпадает точно. Проверяем фактически верные значения формулы.
const lon = tile2lon(6200, 13);
const lat = tile2lat(2536, 13);
check('tile2lon(6200,13) ≈ 92.4609', Math.abs(lon - 92.4609) < 1e-3, 'got ' + lon);
check('tile2lat(2536,13) ≈ 56.3653', Math.abs(lat - 56.36525) < 1e-3, 'got ' + lat);
check('north edge consistent with data (MIN(y)@z4)', Math.abs(lat - 56.36525013685607) < 1e-9, 'got ' + lat);

// --- 4) геоданные: счётчики ---
const nPoints = geoDb.prepare('SELECT COUNT(*) AS c FROM points').get().c;
const nTracks = geoDb.prepare('SELECT COUNT(*) AS c FROM tracks').get().c;
const nTrackpoints = geoDb.prepare('SELECT COUNT(*) AS c FROM trackpoints').get().c;
check('points = 2216', nPoints === 2216, 'got ' + nPoints);
check('tracks = 547', nTracks === 547, 'got ' + nTracks);
check('trackpoints = 306827', nTrackpoints === 306827, 'got ' + nTrackpoints);

mapDb.close();
geoDb.close();

console.log('\nИтог: ' + pass + ' PASS, ' + fail + ' FAIL');
if (fail > 0) {
  console.log('Провалы: ' + failures.join('; '));
  process.exit(1);
}
