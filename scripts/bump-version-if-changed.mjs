#!/usr/bin/env node
// Compara las fuentes de la app con la ultima version creada y, si cambiaron,
// incrementa versionCode/versionName. No publica nada.
import { createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { appendFileSync, existsSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import process from 'node:process';

const ROOT = path.resolve(import.meta.dirname, '..');
const GRADLE_FILE = path.join(ROOT, 'app', 'build.gradle.kts');
const STATE_FILE = path.join(ROOT, 'docs', 'releases', 'version-state.json');
const NOTES_DIR = path.join(ROOT, 'docs', 'releases');
const DEVELOP_BASE = { versionCode: 5, major: 1, minor: 0, patch: 4 };
const ANDROID_MAX_VERSION_CODE = 2_100_000_000;

const FINGERPRINT_DIRS = ['app/src/main'];
const FINGERPRINT_FILES = [
  'app/build.gradle.kts',
  'app/proguard-rules.pro',
  'build.gradle.kts',
  'settings.gradle.kts',
  'gradle/libs.versions.toml',
  'gradle/wrapper/gradle-wrapper.properties',
];

function fail(message) {
  console.error(`\nERROR: ${message}\n`);
  process.exit(1);
}

function info(message = '') {
  console.log(message);
}

function usage() {
  info(`Uso: node scripts/bump-version-if-changed.mjs [opciones]

Compara app/src/main y los archivos de build con la huella guardada en
docs/releases/version-state.json. Si cambiaron, sube versionCode (+1) y el
ultimo numero de versionName (1.0.2 -> 1.0.3).

Al incrementar, crea las notas ES/EN de la version nueva a partir de los
commits posteriores al gitHead guardado. Las notas existentes nunca se
sobrescriben.

Opciones:
  --dry-run     Muestra que haria, sin escribir nada.
  --build       Compila :app:assembleProdRelease (firmado si hay keystore).
  --force       Incrementa la version aunque no haya cambios.
  --init        Solo registra la huella actual como linea base (no incrementa).
  --notes-only  Solo genera las notas de la siguiente version (no incrementa).
  --no-notes    Incrementa la version sin generar notas.
  --ci-run N    Calcula la version de develop para la ejecucion N de GitHub Actions.
  --help        Muestra esta ayuda.

No publica en R2. Para eso usa scripts/publish-release.mjs con tu token.`);
}

function parseArgs(argv) {
  const flags = { dryRun: false, build: false, force: false, init: false, notesOnly: false, noNotes: false, help: false };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    switch (arg) {
      case '--dry-run': flags.dryRun = true; break;
      case '--build': flags.build = true; break;
      case '--force': flags.force = true; break;
      case '--init': flags.init = true; break;
      case '--notes-only': flags.notesOnly = true; break;
      case '--no-notes': flags.noNotes = true; break;
      case '--ci-run': {
        const run = argv[++i];
        if (flags.ciRun || !/^[1-9]\d*$/.test(run ?? '') || !Number.isSafeInteger(Number(run))) {
          fail('--ci-run requiere un unico numero de ejecucion entero positivo.');
        }
        flags.ciRun = Number(run);
        break;
      }
      case '--help': case '-h': flags.help = true; break;
      default: fail(`Opcion desconocida: ${arg}`);
    }
  }
  if (flags.ciRun && (flags.build || flags.force || flags.init || flags.notesOnly || flags.noNotes)) {
    fail('--ci-run solo se puede combinar con --dry-run.');
  }
  if (flags.notesOnly && (flags.build || flags.init || flags.dryRun)) {
    fail('--notes-only solo se puede combinar con --force.');
  }
  if (flags.noNotes && flags.notesOnly) {
    fail('--no-notes no se puede combinar con --notes-only.');
  }
  return flags;
}

function readVersion(source) {
  const code = source.match(/^\s*versionCode\s*=\s*(\d+)\s*$/m);
  const name = source.match(/^\s*versionName\s*=\s*"([^"]+)"\s*$/m);
  if (!code || !name) fail('No pude leer versionCode/versionName de app/build.gradle.kts');
  return { versionCode: Number(code[1]), versionName: name[1] };
}

function bumpVersionName(versionName) {
  const parts = versionName.split('.');
  for (let i = parts.length - 1; i >= 0; i -= 1) {
    if (/^\d+$/.test(parts[i])) {
      parts[i] = String(Number(parts[i]) + 1);
      return parts.join('.');
    }
  }
  fail(`versionName "${versionName}" no tiene ningun componente numerico para incrementar`);
}

function collectFiles(absoluteDir, accumulator) {
  for (const entry of readdirSync(absoluteDir, { withFileTypes: true })) {
    const absolute = path.join(absoluteDir, entry.name);
    if (entry.isDirectory()) collectFiles(absolute, accumulator);
    else if (entry.isFile()) accumulator.push(absolute);
  }
}

function normalizeGradle(text) {
  return text
    .replace(/^(\s*versionCode\s*=\s*)\d+(\s*)$/m, '$1<versionCode>$2')
    .replace(/^(\s*versionName\s*=\s*)"[^"]*"(\s*)$/m, '$1"<versionName>"$2');
}

function writeGradleVersion(source, version) {
  const updated = source
    .replace(/^(\s*versionCode\s*=\s*)\d+(\s*)$/m, `$1${version.versionCode}$2`)
    .replace(/^(\s*versionName\s*=\s*)"[^"]*"(\s*)$/m, `$1"${version.versionName}"$2`);
  writeFileSync(GRADLE_FILE, updated, 'utf8');
}

function prepareDevelopVersion(flags, source, current) {
  const versionCode = DEVELOP_BASE.versionCode + flags.ciRun;
  const versionName = `${DEVELOP_BASE.major}.${DEVELOP_BASE.minor}.${DEVELOP_BASE.patch + flags.ciRun}`;
  if (versionCode > ANDROID_MAX_VERSION_CODE) fail('La version calculada excede el limite de Android.');
  if (versionCode < current.versionCode ||
      (versionCode === current.versionCode && versionName !== current.versionName)) {
    fail(`La version calculada ${versionName} (${versionCode}) entra en conflicto con ${current.versionName} (${current.versionCode}).`);
  }

  info(`Version de develop: ${versionName} (versionCode ${versionCode}, ejecucion ${flags.ciRun}).`);
  if (flags.dryRun) return;

  writeGradleVersion(source, { versionCode, versionName });
  if (process.env.GITHUB_OUTPUT) {
    appendFileSync(process.env.GITHUB_OUTPUT, `version_name=${versionName}\nversion_code=${versionCode}\n`, 'utf8');
  }
}

function fingerprint() {
  const files = [];
  for (const relativeDir of FINGERPRINT_DIRS) {
    const absoluteDir = path.join(ROOT, relativeDir);
    if (existsSync(absoluteDir) && statSync(absoluteDir).isDirectory()) {
      collectFiles(absoluteDir, files);
    }
  }
  for (const relative of FINGERPRINT_FILES) {
    const absolute = path.join(ROOT, relative);
    if (existsSync(absolute)) files.push(absolute);
  }

  const hash = createHash('sha256');
  hash.update('jaquisms-app-source-v1\0');
  for (const absolute of files.sort()) {
    const relative = path.relative(ROOT, absolute).replaceAll('\\', '/');
    let content = readFileSync(absolute);
    if (relative === 'app/build.gradle.kts') {
      content = Buffer.from(normalizeGradle(content.toString('utf8')), 'utf8');
    }
    hash.update(relative);
    hash.update('\0');
    hash.update(content);
    hash.update('\0');
  }
  return { fingerprint: hash.digest('hex'), fileCount: files.length };
}

function readState() {
  if (!existsSync(STATE_FILE)) return null;
  try {
    return JSON.parse(readFileSync(STATE_FILE, 'utf8'));
  } catch (error) {
    fail(`No pude leer ${path.relative(ROOT, STATE_FILE)}: ${error.message}`);
  }
}

function gitHead() {
  const result = spawnSync('git', ['rev-parse', 'HEAD'], { cwd: ROOT, encoding: 'utf8' });
  return result.status === 0 ? result.stdout.trim() : null;
}

function writeState(state) {
  const payload = {
    versionCode: state.versionCode,
    versionName: state.versionName,
    fingerprint: state.fingerprint,
    gitHead: gitHead(),
    updatedAt: new Date().toISOString(),
  };
  writeFileSync(STATE_FILE, `${JSON.stringify(payload, null, 2)}\n`, 'utf8');
}

const NOTE_SKIP_PATTERN = /^(chore|ci|build|test|docs)(\([^)]*\))?!?:/i;
const CONVENTIONAL_PREFIX = /^[a-z]+(\([^)]*\))?!?:\s*/i;

function noteLinesFromCommits(baseHead) {
  if (!baseHead) return { lines: [], reason: 'version-state.json no tiene gitHead' };
  const known = spawnSync('git', ['cat-file', '-e', `${baseHead}^{commit}`], { cwd: ROOT });
  if (known.status !== 0) {
    return { lines: [], reason: `el commit ${baseHead.slice(0, 7)} no existe en este clon` };
  }
  const result = spawnSync('git', ['log', `${baseHead}..HEAD`, '--no-merges', '--reverse', '--pretty=format:%s'], {
    cwd: ROOT,
    encoding: 'utf8',
  });
  if (result.status !== 0) return { lines: [], reason: 'git log fallo' };

  const seen = new Set();
  const lines = [];
  for (const raw of result.stdout.split(/\r?\n/)) {
    const subject = raw.trim();
    if (!subject || NOTE_SKIP_PATTERN.test(subject)) continue;
    const text = subject.replace(CONVENTIONAL_PREFIX, '').trim();
    if (!text || seen.has(text.toLowerCase())) continue;
    seen.add(text.toLowerCase());
    lines.push(text.charAt(0).toUpperCase() + text.slice(1));
  }
  return { lines, reason: null };
}

function generateNotes(versionName, baseHead) {
  const targets = [
    { label: 'ES', file: path.join(NOTES_DIR, `${versionName}.es.txt`) },
    { label: 'EN', file: path.join(NOTES_DIR, `${versionName}.en.txt`) },
  ];
  const missing = targets.filter(({ file }) => !existsSync(file));
  if (missing.length === 0) {
    info(`\nLas notas ES/EN de ${versionName} ya existen; no se modifican.`);
    return;
  }

  const { lines, reason } = noteLinesFromCommits(baseHead);
  if (lines.length === 0) {
    info(`\nNo pude generar notas automaticas: ${reason ?? 'no hay commits nuevos desde la ultima version'}.`);
    info('Haz commit de los cambios o escribe las notas a mano antes de publicar.');
    return;
  }

  for (const { file } of missing) writeFileSync(file, `${lines.join('\n')}\n`, 'utf8');
  info(`\nNotas generadas para ${versionName} (${missing.map((t) => t.label).join('/')}) desde commits:`);
  for (const line of lines) info(`  - ${line}`);
  info('Revisa y traduce la version EN antes de publicar.');
}

function build() {
  const isWindows = process.platform === 'win32';
  const command = isWindows ? 'gradlew.bat' : './gradlew';
  info('\nCompilando :app:assembleProdRelease ...');
  const result = spawnSync(command, [':app:assembleProdRelease'], {
    cwd: ROOT,
    stdio: 'inherit',
    shell: isWindows,
  });
  if (result.status !== 0) fail('La compilacion fallo. La version ya quedo incrementada; corrige y vuelve a compilar.');
  info('Build OK: app/build/outputs/apk/prod/release/app-prod-release.apk');
}

const flags = parseArgs(process.argv.slice(2));
if (flags.help) {
  usage();
  process.exit(0);
}

const gradleSource = readFileSync(GRADLE_FILE, 'utf8');
const current = readVersion(gradleSource);
if (flags.ciRun) {
  prepareDevelopVersion(flags, gradleSource, current);
  process.exit(0);
}
const currentFingerprint = fingerprint();
const state = readState();
const changed = flags.force || !state || state.fingerprint !== currentFingerprint.fingerprint;

info(`Version actual: ${current.versionName} (code ${current.versionCode})`);
if (!state) {
  info('Sin linea base previa: docs/releases/version-state.json no existe.');
} else {
  info(`Ultima version registrada: ${state.versionName} (code ${state.versionCode})`);
}
info(`Fuentes analizadas: ${currentFingerprint.fileCount} archivos`);

if (flags.init) {
  writeState({ ...current, fingerprint: currentFingerprint.fingerprint });
  info(`\nLinea base registrada para ${current.versionName}. No se incremento la version.`);
  process.exit(0);
}

if (!changed) {
  info('\nSin cambios en las fuentes desde la ultima version. No se incrementa nada.');
  if (flags.build) build();
  process.exit(0);
}

const next = {
  versionCode: current.versionCode + 1,
  versionName: bumpVersionName(current.versionName),
};

info(`\nCambios detectados: ${current.versionName} -> ${next.versionName} (code ${next.versionCode})`);
if (flags.dryRun) {
  info('\n--dry-run: no se escribio nada.');
  process.exit(0);
}

if (flags.notesOnly) {
  generateNotes(next.versionName, state?.gitHead);
  info(`\n--notes-only: la version sigue en ${current.versionName} (code ${current.versionCode}).`);
  process.exit(0);
}

writeGradleVersion(gradleSource, next);
writeState({ ...next, fingerprint: currentFingerprint.fingerprint });
if (!flags.noNotes) generateNotes(next.versionName, state?.gitHead);

info(`\nVersion creada: ${next.versionName} (code ${next.versionCode}).`);
info(`Estado guardado en ${path.relative(ROOT, STATE_FILE)}.`);

const notesEs = path.join(NOTES_DIR, `${next.versionName}.es.txt`);
const notesEn = path.join(NOTES_DIR, `${next.versionName}.en.txt`);
const missingNotes = [notesEs, notesEn].filter((file) => !existsSync(file));
if (missingNotes.length > 0) {
  info('\nFaltan notas de version (la publicacion las exige):');
  for (const file of missingNotes) info(`  - ${path.relative(ROOT, file)}`);
}
info('\nSiguientes pasos:');
info('  1. Revisa y traduce las notas ES/EN de esta version (una vineta por linea).');
info('  2. Revisa el checklist en docs/production/RELEASE_CHECKLIST.md.');
info('  3. Compila y publica: node scripts/publish-release.mjs --dry-run');

if (flags.build) build();
