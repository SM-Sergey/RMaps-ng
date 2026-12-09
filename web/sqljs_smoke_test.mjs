// Verifies the exact sql.js loading path used by web/index.html:
//   - load vendor/sql-wasm.js (UMD) via require
//   - pass the .wasm as `wasmBinary` (no fetch/XHR, same as the browser file:// path)
//   - open the real map DB and run the tile query
//   - confirm the base64 WASM_B64 embedded in index.html decodes to the identical wasm bytes
import { createRequire } from 'module';
import { readFileSync } from 'fs';
import { fileURLToPath } from 'url';
import path from 'path';

const require = createRequire(import.meta.url);
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(__dirname, '..');

const mapDbPath = path.join(root, 'ркка-1928.sqlitedb');
const wasmPath = path.join(__dirname, 'vendor', 'sql-wasm.wasm');
const indexHtmlPath = path.join(__dirname, 'index.html');

let failures = 0;
function check(name, ok) {
  console.log((ok ? 'PASS' : 'FAIL') + ': ' + name);
  if (!ok) failures++;
}

const initSqlJs = require(path.join(__dirname, 'vendor', 'sql-wasm.js'));
const wasmBytes = new Uint8Array(readFileSync(wasmPath));
check('sql-wasm.js loaded and exports initSqlJs', typeof initSqlJs === 'function');

const SQL = await initSqlJs({ wasmBinary: wasmBytes });
check('initSqlJs({ wasmBinary }) resolved', !!SQL && typeof SQL.Database === 'function');

const db = new SQL.Database(new Uint8Array(readFileSync(mapDbPath)));
const res = db.exec('SELECT image FROM tiles WHERE x=6200 AND y=2536 AND z=4');
const tile = res && res.length && res[0].values && res[0].values[0] && res[0].values[0][0];
check('tile query returns a blob via sql.js', tile instanceof Uint8Array);
check('tile blob is PNG (89 50 4E 47)', !!tile && tile[0] === 0x89 && tile[1] === 0x50 && tile[2] === 0x4e && tile[3] === 0x47);

const zr = db.exec('SELECT MIN(z), MAX(z), COUNT(*) FROM tiles');
check('zoom range 4..7 / 284 tiles via sql.js', zr[0].values[0][0] === 4 && zr[0].values[0][1] === 7 && zr[0].values[0][2] === 284);

// geo DB via sql.js
const geoDb = new SQL.Database(new Uint8Array(readFileSync(path.join(root, 'geodata.db'))));
const g = geoDb.exec('SELECT (SELECT COUNT(*) FROM points), (SELECT COUNT(*) FROM tracks), (SELECT COUNT(*) FROM trackpoints)');
const [p, t, tp] = g[0].values[0];
check('geodata counts via sql.js (2216/547/306827)', p === 2216 && t === 547 && tp === 306827);

// Verify embedded base64 in index.html matches the vendor wasm exactly
const html = readFileSync(indexHtmlPath, 'utf8');
const m = html.match(/var WASM_B64 = "([^"]+)"/);
check('WASM_B64 found in index.html', !!m);
if (m) {
  const decoded = Buffer.from(m[1], 'base64');
  const same = decoded.length === wasmBytes.length && Buffer.compare(decoded, Buffer.from(wasmBytes)) === 0;
  check(`index.html WASM_B64 decodes to identical wasm (${decoded.length} bytes)`, same);
}

console.log(`\nИтог: ${failures === 0 ? 'ALL PASS' : failures + ' FAIL'}`);
process.exit(failures === 0 ? 0 : 1);
