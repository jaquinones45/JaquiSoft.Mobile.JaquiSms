import { spawnSync } from 'node:child_process';
import { existsSync, readdirSync } from 'node:fs';
import { homedir } from 'node:os';
import path from 'node:path';

const root = path.resolve(import.meta.dirname, '..');
const args = new Set(process.argv.slice(2));
const windows = process.platform === 'win32';
const env = { ...process.env };
const buildFiles = [
  '.gitattributes', '.gitignore', '.githooks', '.github/workflows', 'app', 'gradle', 'gradlew',
  'gradlew.bat', 'build.gradle.kts', 'gradle.properties', 'settings.gradle.kts',
  'package.json', 'pnpm-lock.yaml', 'scripts',
];

function fail(message) {
  console.error(message);
  process.exit(1);
}

function git(args) {
  const result = spawnSync('git', args, { cwd: root, encoding: 'utf8' });
  if (result.status !== 0) {
    fail(result.error?.message ?? (result.stderr.trim() || result.stdout.trim() || 'La verificación de Git falló.'));
  }
  return result.stdout;
}

function verifyStagedFiles() {
  const modified = git(['diff', '--name-only', '-z', '--', ...buildFiles]);
  const untracked = git(['ls-files', '--others', '--exclude-standard', '-z', '--', ...buildFiles]);
  const files = (modified + untracked).split('\0').filter(Boolean);
  if (files.length > 0) {
    fail(`Prepara los cambios de Android y CI que quieres comprobar antes del commit:\n${files.join('\n')}`);
  }
  git(['diff', '--cached', '--check']);
  return git(['diff', '--cached', '--raw', '--no-abbrev', '-z', '--', ...buildFiles]);
}

for (const arg of args) {
  if (arg !== '--offline' && arg !== '--staged') fail(`Opción desconocida: ${arg}`);
}
const staged = args.has('--staged') ? verifyStagedFiles() : null;

if (windows && !env.JAVA_HOME) {
  const installedJdks = path.join(homedir(), '.jdks');
  if (existsSync(installedJdks)) {
    const jdk = readdirSync(installedJdks).find((name) =>
      /^jdk-17(?:[.+-]|$)/.test(name) && existsSync(path.join(installedJdks, name, 'bin', 'java.exe')));
    if (jdk) env.JAVA_HOME = path.join(installedJdks, jdk);
  }
}

const tasks = [
  ':app:lintDevDebug', ':app:testDevDebugUnitTest', ':app:assembleDevDebug',
  ':app:lintProdRelease', ':app:testProdReleaseUnitTest', ':app:assembleProdRelease',
  ':app:bundleProdRelease',
];
if (env.ROBOLECTRIC_DEPS) env.ORG_GRADLE_PROJECT_robolectricDeps = env.ROBOLECTRIC_DEPS;
const offline = args.has('--offline') || env.JAQUISMS_VERIFY_OFFLINE === '1';
const wrapper = windows ? ['/d', '/c', 'gradlew.bat'] : ['./gradlew'];
const gradleArgs = [...wrapper, '--console=plain', ...(offline ? ['--offline'] : []), ...tasks];
const result = spawnSync(windows ? 'cmd.exe' : 'sh', gradleArgs, {
  cwd: root,
  env,
  stdio: 'inherit',
});
if (result.status !== 0) fail(result.error?.message ?? 'La verificación de Android falló.');
if (staged !== null && staged !== verifyStagedFiles()) {
  fail('Los archivos preparados de Android o CI cambiaron durante la verificación. Vuelve a intentar el commit.');
}
