// Сборка web/index.html из шаблона index.template.html + файлов в web/vendor/.
// Запуск: node build.mjs  (используется Node с node:sqlite — здесь он не нужен, только fs/path).
//
// Делает index.html полностью автономным:
//   - встраивает Leaflet CSS/JS,
//   - встраивает sql.js (sql-wasm.js),
//   - встраивает sql-wasm.wasm как base64-строку (передаётся в initSqlJs({wasmBinary})).
import { readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const __dirname = dirname(fileURLToPath(import.meta.url));
const vendor = join(__dirname, 'vendor');

function readVendor(name) {
  return readFileSync(join(vendor, name), 'utf8');
}

// Leaflet: убираем sourceMappingURL-комментарий (относительная ссылка на карту исходников).
let leafletJs = readVendor('leaflet.js');
leafletJs = leafletJs.replace(/\/\/# sourceMappingURL=.*$/m, '');

// Leaflet CSS: заменяем ссылки на PNG-иконки на none, чтобы не было попыток загрузки
// изображений (мы используем только circleMarker/polyline и текстовые кнопки зума).
let leafletCss = readVendor('leaflet.css');
leafletCss = leafletCss
  .replace(/url\(images\/layers\.png\)/g, 'none')
  .replace(/url\(images\/layers-2x\.png\)/g, 'none')
  .replace(/url\(images\/marker-icon\.png\)/g, 'none');

const sqlWasmJs = readVendor('sql-wasm.js');

// WASM -> base64 (Buffer.toString не содержит переводов строк).
const wasmBuffer = readFileSync(join(vendor, 'sql-wasm.wasm'));
const wasmB64 = wasmBuffer.toString('base64');

let template = readFileSync(join(__dirname, 'index.template.html'), 'utf8');

// Используем функции-замены, чтобы '$' в коде Leaflet/sql.js не интерпретировался
// как спецсимвол замены (в строке-замене `$&`, `$'` и т.п. имеют особый смысл).
template = template
  .replace('/*__LEAFLET_CSS__*/', () => leafletCss)
  .replace('/*__LEAFLET_JS__*/', () => leafletJs)
  .replace('/*__SQL_WASM_JS__*/', () => sqlWasmJs)
  .replace('/*__SQL_WASM_B64__*/', () => wasmB64);

const out = join(__dirname, 'index.html');
writeFileSync(out, template);
console.log('OK: записан ' + out + ' (' + Buffer.byteLength(template, 'utf8') + ' байт)');
