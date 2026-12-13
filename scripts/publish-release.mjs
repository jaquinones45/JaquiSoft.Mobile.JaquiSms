#!/usr/bin/env node
// Envoltorio de publicacion: arma todas las banderas de publish-r2-release.mjs
// para la version actual del proyecto y valida lo esencial antes de subir.
import { spawnSync } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import path from 'node:path';
import process from 'node:process';

const ROOT = path.resolve(import.meta.dirname, '..');
const APK_DIR = path.join('app', 'build', 'outputs', 'apk', 'prod', 'release');
const APK_PATH = path.join(APK_DIR, 'app-prod-release.apk');
const APK_METADATA = path.join(APK_DIR, 'output-metadata.json');
const DEFAULT_PUBLIC_BASE_URL = 'https://pub-32f1b85b672b4ec0a1c51cb08dd67067.r2.dev';

function fail(message) {
  console.error(`\nERROR: ${message}\n`);
  process.exit(1);
}

function info(message) {
  console.log(message);
}

function usage() {
  console.log(`Uso: node scripts/publish-release.mjs [version] [opciones]

Publica el APK prodRelease en R2 (scripts/publish-r2-release.mjs) usando
docs/releases/<version>.es.txt y .en.txt.

Opciones:
  --build                  Recompila :app:assembleProdRelease antes de publicar
                           (sin esta bandera reutiliza el APK ya compilado y
                           verifica que su version coincida)
  --apk <archivo>          Usa el APK firmado de GitHub Actions. Indica su version.
  --dry-run                Muestra lo que haria sin subir nada
  --channel <canal>        Canal de publicacion (por defecto: stable)
  --public-base-url <url>  URL publica de R2 (por defecto el host de JaquiSMS)
  --help                   Muestra esta ayuda

Ejemplos (PowerShell):
  node scripts/publish-release.mjs                # publica la version actual
  node scripts/publish-release.mjs --build        # recompila y publica
  node scripts/publish-release.mjs 1.0.5 --apk ruta/JaquiSMS-1.0.5.apk --dry-run
  node scripts/publish-release.mjs --dry-run      # prueba sin subir`);
}

function parseArgs(argv) {
  const options = {
    version: null,
    build: false,
    dryRun: false,
    channel: 'stable',
    publicBaseUrl: DEFAULT_PUBLIC_BASE_URL,
  };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    switch (arg) {
      case '--build': options.build = true; break;
      case '--apk': {
        const file = argv[++i];
        if (!file || file.startsWith('--') || options.apk) fail('--apk requiere un unico archivo.');
        options.apk = path.resolve(file);
        break;
      }
      case '--dry-run': options.dryRun = true; break;
      case '--channel': options.channel = argv[++i] || fail('--channel requiere un valor.'); break;
      case '--public-base-url': options.publicBaseUrl = argv[++i] || fail('--public-base-url requiere un valor.'); break;
      case '--help': case '-h': usage(); process.exit(0); break;
      default:
        if (arg.startsWith('-')) fail(`Opcion desconocida: ${arg}. Usa --help.`);
        if (options.version) fail(`Version duplicada: ${options.version} y ${arg}.`);
        options.version = arg;
    }
  }
  return options;
}

function gradleVersion() {
  const text = readFileSync(path.join(ROOT, 'app', 'build.gradle.kts'), 'utf8');
  const name = text.match(/versionName\s*=\s*"([^"]+)"/);
  const code = text.match(/versionCode\s*=\s*(\d+)/);
  if (!name || !code) fail('No se pudo leer versionCode/versionName de app/build.gradle.kts.');
  return { versionName: name[1], versionCode: Number(code[1]) };
}

function builtApkVersion() {
  if (!existsSync(APK_METADATA)) fail(`No existe ${path.relative(ROOT, APK_METADATA)}. Ejecuta con --build.`);
  const metadata = JSON.parse(readFileSync(APK_METADATA, 'utf8'));
  const element = metadata.elements?.[0];
  if (!element) fail('output-metadata.json sin elementos; recompila con --build.');
  return { versionName: element.versionName, versionCode: element.versionCode };
}

function ensureSystemCa() {
  const current = process.env.NODE_OPTIONS || '';
  if (current.includes('--use-system-ca')) return current;
  // Corrige UNABLE_TO_VERIFY_LEAF_SIGNATURE del antivirus con inspeccion TLS.
  return `${current} --use-system-ca`.trim();
}

const options = parseArgs(process.argv.slice(2));
if (options.apk && (options.build || !options.version || !existsSync(options.apk))) {
  fail('Para usar --apk, indica la version, un archivo existente y omite --build.');
}
const gradle = options.apk ? null : gradleVersion();
const version = options.version || gradle?.versionName;
if (!/^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$/.test(version)) fail(`Version invalida: ${version}.`);

if (gradle && version !== gradle.versionName) {
  fail(`pediste ${version} pero app/build.gradle.kts declara ${gradle.versionName} (versionCode ${gradle.versionCode}).\nActualiza versionCode/versionName o publica ${gradle.versionName}.`);
}

const notesEs = path.join('docs', 'releases', `${version}.es.txt`);
const notesEn = path.join('docs', 'releases', `${version}.en.txt`);
for (const notes of [notesEs, notesEn]) {
  if (!existsSync(path.join(ROOT, notes))) {
    fail(`Faltan las notas ${notes}. Crea el archivo antes de publicar.`);
  }
}

if (gradle && !options.build) {
  const built = builtApkVersion();
  if (built.versionName !== version || built.versionCode !== gradle.versionCode) {
    fail(`El APK compilado es ${built.versionName} (versionCode ${built.versionCode}) pero el proyecto esta en ${version} (versionCode ${gradle.versionCode}).\nPublica con --build.`);
  }
}

if (!options.dryRun) {
  const missing = ['CLOUDFLARE_API_TOKEN', 'CLOUDFLARE_ACCOUNT_ID'].filter((name) => !process.env[name]);
  if (missing.length > 0) {
    fail(`faltan variables de entorno: ${missing.join(', ')}.\nEn PowerShell, en esta misma sesion:\n  $env:CLOUDFLARE_API_TOKEN = "<tu token>"\n  $env:CLOUDFLARE_ACCOUNT_ID = "5edaf0897ebd162548efbe6370582fe1"\nNo guardes el token en el repositorio.`);
  }
}

info(`Version: ${version}${gradle ? ` (versionCode ${gradle.versionCode})` : ''}`);
info(`Notas:   ${notesEs} / ${notesEn}`);
info(`Build:   ${options.apk ?? (options.build ? 'recompilar' : 'reutilizar APK compilado')}`);
info(`Destino: ${options.channel}${options.dryRun ? ' (dry-run)' : ''} -> ${options.publicBaseUrl}`);

if (options.build && process.platform === 'win32') {
  // Evita el bloqueo de classes.dex (R8 + daemons + OneDrive).
  spawnSync('gradlew.bat', ['--stop'], { cwd: ROOT, stdio: 'ignore', shell: true });
}

const childArgs = [
  path.join('scripts', 'publish-r2-release.mjs'),
  '--notes-es', notesEs,
  '--notes-en', notesEn,
  '--public-base-url', options.publicBaseUrl,
  '--channel', options.channel,
];
if (options.apk) childArgs.push('--apk', options.apk, '--expected-version', version);
else if (!options.build) childArgs.push('--skip-build');
if (options.dryRun) childArgs.push('--dry-run');

const result = spawnSync(process.execPath, childArgs, {
  cwd: ROOT,
  stdio: 'inherit',
  env: { ...process.env, NODE_OPTIONS: ensureSystemCa() },
});

if (result.error) fail(`No se pudo ejecutar node: ${result.error.message}`);
process.exit(result.status ?? 1);
