#!/usr/bin/env node
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import process from 'node:process';

const ROOT = path.resolve(import.meta.dirname, '..');
const APK_RELATIVE = path.join('app', 'build', 'outputs', 'apk', 'prod', 'release');
const SIGNED_APK = path.join(ROOT, APK_RELATIVE, 'app-prod-release.apk');
const UNSIGNED_APK = path.join(ROOT, APK_RELATIVE, 'app-prod-release-unsigned.apk');
const EXPECTED_PACKAGE = 'com.jaquisoft.jaquisms';
const BUCKET = process.env.R2_BUCKET || 'jaquisoft-downloads';
const PREFIX = 'jaquisms';
const WRANGLER = process.env.WRANGLER_BIN || 'npx --yes wrangler';

const MIN_ANDROID = {
  26: '8.0', 27: '8.1', 28: '9', 29: '10', 30: '11', 31: '12', 32: '12L',
  33: '13', 34: '14', 35: '15', 36: '16',
};

// Gradle 8.11.1 supports JDK 17-23; newer Android Studio JBRs (25+) break the build.
const MIN_JAVA = 17;
const MAX_JAVA = 23;

function javaMajorVersion(javaHome) {
  const javaBin = path.join(javaHome, 'bin', process.platform === 'win32' ? 'java.exe' : 'java');
  const result = spawnSync(javaBin, ['-version'], { encoding: 'utf8' });
  const output = `${result.stderr || ''}${result.stdout || ''}`;
  const match = output.match(/version "(\d+)/);
  return match ? Number(match[1]) : null;
}

function resolveJavaHome() {
  const candidates = [];
  if (process.env.JAVA_HOME) candidates.push(process.env.JAVA_HOME);
  if (process.platform === 'win32') {
    candidates.push('C:\\Program Files\\Android\\Android Studio\\jbr');
    const jdks = path.join(process.env.USERPROFILE || '', '.jdks');
    if (existsSync(jdks)) {
      for (const entry of readdirSync(jdks)) candidates.push(path.join(jdks, entry));
    }
  }
  const usable = candidates.filter((dir) => {
    if (!dir) return false;
    const javaBin = path.join(dir, 'bin', process.platform === 'win32' ? 'java.exe' : 'java');
    if (!existsSync(javaBin)) return false;
    const major = javaMajorVersion(dir);
    return major !== null && major >= MIN_JAVA && major <= MAX_JAVA;
  });
  if (usable.length === 0) {
    fail(`No se encontró un JDK ${MIN_JAVA}-${MAX_JAVA} (Gradle 8.11.1 no soporta Java 24+). Instala uno o define JAVA_HOME.`);
  }
  return usable[0];
}

const JAVA_HOME = resolveJavaHome();

function keystoreStoreFile() {
  const text = readFileSync(path.join(ROOT, 'keystore.properties'), 'utf8');
  const line = text.split(/\r?\n/).find((entry) => /^\s*storeFile\s*=/.test(entry));
  if (!line) fail('keystore.properties no define storeFile.');
  const raw = line.slice(line.indexOf('=') + 1).trim();
  const unescaped = raw.replace(/\\:/g, ':').replace(/\\\\/g, '\\');
  return path.isAbsolute(unescaped) ? unescaped : path.resolve(ROOT, unescaped);
}

function fail(message) {
  console.error(`\nERROR: ${message}`);
  process.exit(1);
}

function info(message) {
  console.log(message);
}

function parseArgs(argv) {
  const args = { channel: 'stable', skipBuild: false, dryRun: false, skipExistsCheck: false };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    const next = () => {
      const value = argv[i + 1];
      if (!value || value.startsWith('--')) fail(`Falta el valor de ${arg}`);
      i += 1;
      return value;
    };
    switch (arg) {
      case '--notes-es': args.notesEs = next(); break;
      case '--notes-en': args.notesEn = next(); break;
      case '--apk': args.apk = path.resolve(next()); break;
      case '--expected-version': args.expectedVersion = next(); break;
      case '--public-base-url': args.publicBaseUrl = next().replace(/\/+$/, ''); break;
      case '--channel': args.channel = next(); break;
      case '--skip-build': args.skipBuild = true; break;
      case '--skip-exists-check': args.skipExistsCheck = true; break;
      case '--dry-run': args.dryRun = true; break;
      case '--help':
      case '-h':
        console.log(`Uso: node scripts/publish-r2-release.mjs \\
  --notes-es <archivo.txt> --notes-en <archivo.txt> \\
  --public-base-url https://pub-<hash>.r2.dev [opciones]

Opciones:
  --channel stable|beta       Canal del manifiesto (por defecto stable)
  --skip-build                No ejecutar :app:assembleProdRelease
  --apk <archivo>             Usa un APK prod firmado de GitHub Actions
  --expected-version <x.y.z>  Versión requerida al usar --apk
  --skip-exists-check         No comprobar por HTTPS si el APK ya existe
  --dry-run                   Generar manifiestos y mostrar comandos sin subir

Variables de entorno:
  CLOUDFLARE_API_TOKEN        Token R2 con escritura solo en el bucket
  CLOUDFLARE_ACCOUNT_ID       ID de cuenta Cloudflare
  R2_BUCKET                   Bucket (por defecto jaquisoft-downloads)
  WRANGLER_BIN                Comando de Wrangler (por defecto "npx --yes wrangler")`);
        process.exit(0);
        break;
      default:
        fail(`Opción desconocida: ${arg}`);
    }
  }
  if (!args.notesEs || !args.notesEn) fail('--notes-es y --notes-en son obligatorios.');
  if (args.apk && !args.expectedVersion) fail('--apk requiere --expected-version.');
  if (!args.publicBaseUrl) fail('--public-base-url es obligatorio.');
  if (!['stable', 'beta'].includes(args.channel)) fail('--channel debe ser stable o beta.');
  if (!args.publicBaseUrl.startsWith('https://')) fail('--public-base-url debe usar HTTPS.');
  if (/[^\x21-\x7E]/.test(args.publicBaseUrl)) {
    fail('--public-base-url contiene caracteres invisibles o no ASCII (suele pasar al copiar de la web). Escribe la URL a mano.');
  }
  if (args.publicBaseUrl.includes('<hash>')) fail('Sustituye <hash> por el host real que muestra R2.');
  return args;
}

function quoteArg(value) {
  if (process.platform === 'win32') {
    return /[\s"&|<>^]/.test(value) ? `"${value}"` : value;
  }
  return /[^\w@%+=:,./-]/.test(value) ? `'${value.replace(/'/g, `'\\''`)}'` : value;
}

function run(command, args, options = {}) {
  const printable = args.map(quoteArg).join(' ');
  info(`> ${command} ${printable}`);
  const shell = options.shell ?? true;
  const result = spawnSync(command, shell ? args.map(quoteArg) : args, {
    cwd: ROOT,
    stdio: options.capture ? 'pipe' : 'inherit',
    encoding: 'utf8',
    shell,
    env: { ...process.env, ...(JAVA_HOME ? { JAVA_HOME } : {}) },
  });
  if (result.status !== 0) {
    const detail = options.capture ? `\n${result.stdout || ''}\n${result.stderr || ''}` : '';
    fail(`Falló: ${command} ${args.join(' ')}${detail}`);
  }
  return (result.stdout || '').trim();
}

function readSdkDir() {
  if (process.env.ANDROID_HOME) return process.env.ANDROID_HOME;
  const local = path.join(ROOT, 'local.properties');
  if (!existsSync(local)) fail('No hay ANDROID_HOME ni local.properties con sdk.dir.');
  const line = readFileSync(local, 'utf8')
    .split(/\r?\n/)
    .find((entry) => entry.startsWith('sdk.dir='));
  if (!line) fail('local.properties no define sdk.dir.');
  return line.slice('sdk.dir='.length).replace(/\\:/g, ':').replace(/\\\\/g, '\\').trim();
}

function buildToolsDir() {
  const sdk = readSdkDir();
  const toolsRoot = path.join(sdk, 'build-tools');
  if (!existsSync(toolsRoot)) fail(`No existe ${toolsRoot}.`);
  const versions = readdirSync(toolsRoot)
    .filter((name) => /^\d+(\.\d+)*$/.test(name))
    .sort((a, b) => {
      const pa = a.split('.').map(Number);
      const pb = b.split('.').map(Number);
      for (let i = 0; i < Math.max(pa.length, pb.length); i += 1) {
        if ((pa[i] || 0) !== (pb[i] || 0)) return (pa[i] || 0) - (pb[i] || 0);
      }
      return 0;
    });
  if (versions.length === 0) fail(`No hay build-tools en ${toolsRoot}.`);
  return path.join(toolsRoot, versions.at(-1));
}

function readNotes(file, label) {
  if (!existsSync(file)) fail(`No existe el archivo de notas ${label}: ${file}`);
  const lines = readFileSync(file, 'utf8')
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean);
  if (lines.length === 0) fail(`El archivo de notas ${label} está vacío: ${file}`);
  return lines;
}

async function fetchText(url) {
  const response = await fetch(url, { cache: 'no-store' });
  if (response.status === 404) return null;
  if (!response.ok) throw new Error(`${url} respondió ${response.status}`);
  return response.text();
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const apkFile = args.apk ?? SIGNED_APK;

  if (!args.apk) {
    if (!existsSync(path.join(ROOT, 'keystore.properties'))) {
      fail('No existe keystore.properties. Consulta docs/ANDROID_SIGNING.md y configura la firma antes de publicar.');
    }
    const storeFile = keystoreStoreFile();
    if (!existsSync(storeFile)) {
      fail(`El keystore de keystore.properties no existe: ${storeFile}\nCorrige storeFile (ruta absoluta con barras normales, por ejemplo C:/Users/jaqui/keys/jaquisms-release.jks) o genera la clave antes de publicar.`);
    }
    if (!args.skipBuild) {
      run(process.platform === 'win32' ? 'gradlew.bat' : './gradlew', [':app:assembleProdRelease']);
    }
  }

  if (!existsSync(apkFile) || !statSync(apkFile).isFile()) {
    if (!args.apk && existsSync(UNSIGNED_APK)) {
      fail(`Solo existe ${path.relative(ROOT, UNSIGNED_APK)}. Revisa keystore.properties y la ruta del keystore.`);
    }
    fail(`No se encontró el APK firmado: ${path.relative(ROOT, apkFile)}.`);
  }

  const tools = buildToolsDir();
  const java = path.join(JAVA_HOME, 'bin', process.platform === 'win32' ? 'java.exe' : 'java');
  const apksigner = path.join(tools, 'lib', 'apksigner.jar');
  const aapt2 = path.join(tools, process.platform === 'win32' ? 'aapt2.exe' : 'aapt2');

  const certs = run(java, ['-jar', apksigner, 'verify', '--verbose', '--print-certs', apkFile], { capture: true, shell: false });
  if (/Android Debug/i.test(certs)) fail('El APK está firmado con la clave de debug. No se publica.');
  info('Firma verificada (release).');

  const badging = run(aapt2, ['dump', 'badging', apkFile], { capture: true, shell: false });
  const packageMatch = badging.match(/^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'/m);
  if (!packageMatch) fail('No se pudo leer el badging del APK.');
  const [, packageName, versionCodeRaw, versionName] = packageMatch;
  if (packageName !== EXPECTED_PACKAGE) fail(`Paquete inesperado: ${packageName}. Se esperaba ${EXPECTED_PACKAGE}.`);
  if (!/^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$/.test(versionName) || /-dev$|-staging$/.test(versionName)) {
    fail(`versionName no publicable: ${versionName}.`);
  }
  if (args.expectedVersion && versionName !== args.expectedVersion) {
    fail(`El APK declara ${versionName}, pero la versión solicitada es ${args.expectedVersion}.`);
  }
  const versionCode = Number(versionCodeRaw);
  const minSdkMatch = badging.match(/^minSdkVersion:'(\d+)'/m);
  if (!minSdkMatch) fail('No se pudo leer sdkVersion del APK.');
  const minSdk = Number(minSdkMatch[1]);
  const nativeMatch = badging.match(/^native-code: (.+)$/m);
  const architectures = nativeMatch
    ? nativeMatch[1].split(/\s+/).map((value) => value.replace(/'/g, '')).filter(Boolean)
    : ['universal'];

  const buffer = readFileSync(apkFile);
  const sha256 = createHash('sha256').update(buffer).digest('hex');
  const sizeBytes = buffer.length;
  const notesEs = readNotes(path.resolve(ROOT, args.notesEs), 'es');
  const notesEn = readNotes(path.resolve(ROOT, args.notesEn), 'en');

  const releasePath = `${PREFIX}/releases/${versionName}/JaquiSMS-${versionName}.apk`;
  const downloadUrl = `${args.publicBaseUrl}/${releasePath}`;
  const manifest = {
    version: versionName,
    versionCode,
    channel: args.channel,
    status: 'available',
    publishedAt: new Date().toISOString(),
    minAndroidVersion: MIN_ANDROID[minSdk] || `Android ${minSdk}`,
    minSdk,
    sizeBytes,
    downloadUrl,
    sha256,
    architectures,
    releaseNotes: { es: notesEs, en: notesEn },
  };

  let history = [];
  if (!args.dryRun) {
    try {
      const raw = await fetchText(`${args.publicBaseUrl}/${PREFIX}/releases.json`);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (!Array.isArray(parsed?.releases)) throw new Error('releases.json sin array releases');
        history = parsed.releases;
      }
    } catch (error) {
      fail(`No se pudo leer releases.json (${error.message}). Se aborta para no perder el historial.`);
    }
    if (history.some((release) => release.version === versionName)) {
      fail(`La versión ${versionName} ya existe en releases.json. Una versión no se reutiliza.`);
    }
    const maxCode = history.reduce((max, release) => Math.max(max, Number(release.versionCode) || 0), 0);
    if (versionCode <= maxCode) {
      fail(`versionCode ${versionCode} debe ser mayor que el máximo publicado (${maxCode}).`);
    }
    if (!args.skipExistsCheck) {
      const head = await fetch(downloadUrl, { method: 'HEAD', cache: 'no-store' });
      if (head.status === 200) fail(`El APK ya existe en ${downloadUrl}. No se sobrescribe; publica otra versión.`);
    }
  } else {
    info('Dry run: no se consulta el historial remoto ni se sube nada.');
  }

  const outputDir = path.join(ROOT, 'build', 'release', versionName);
  mkdirSync(outputDir, { recursive: true });
  const latestFile = path.join(outputDir, 'latest.json');
  const historyFile = path.join(outputDir, 'releases.json');
  const checksumFile = path.join(outputDir, `JaquiSMS-${versionName}.apk.sha256`);
  const uploadApk = path.join(outputDir, `JaquiSMS-${versionName}.apk`);
  writeFileSync(uploadApk, buffer);
  writeFileSync(latestFile, `${JSON.stringify(manifest, null, 2)}\n`);
  writeFileSync(historyFile, `${JSON.stringify({ releases: [manifest, ...history] }, null, 2)}\n`);
  writeFileSync(checksumFile, `${sha256}  JaquiSMS-${versionName}.apk\n`);

  info(`\nVersión: ${versionName} (versionCode ${versionCode}, minSdk ${minSdk}, ${architectures.join(', ')})`);
  info(`APK: ${(sizeBytes / 1024 / 1024).toFixed(2)} MiB`);
  info(`SHA-256: ${sha256}`);
  info(`Descarga: ${downloadUrl}`);
  info(`Manifiestos generados en ${path.relative(ROOT, outputDir)}`);

  const uploads = [
    [uploadApk, `${BUCKET}/${releasePath}`, 'application/vnd.android.package-archive', 'public, max-age=31536000, immutable'],
    [checksumFile, `${BUCKET}/${PREFIX}/releases/${versionName}/JaquiSMS-${versionName}.apk.sha256`, 'text/plain; charset=utf-8', 'public, max-age=31536000, immutable'],
    [historyFile, `${BUCKET}/${PREFIX}/releases.json`, 'application/json', 'public, max-age=300'],
    [latestFile, `${BUCKET}/${PREFIX}/latest.json`, 'application/json', 'public, max-age=60, must-revalidate'],
  ];

  if (args.dryRun) {
    info('\nComandos que se ejecutarían:');
    for (const [file, key, contentType, cacheControl] of uploads) {
      console.log(`${WRANGLER} r2 object put "${key}" --file "${path.relative(ROOT, file)}" --content-type "${contentType}" --cache-control "${cacheControl}" --remote`);
    }
    return;
  }

  if (!process.env.CLOUDFLARE_API_TOKEN || !process.env.CLOUDFLARE_ACCOUNT_ID) {
    fail('Define CLOUDFLARE_API_TOKEN y CLOUDFLARE_ACCOUNT_ID en el entorno (nunca en el repo).');
  }

  for (const [file, key, contentType, cacheControl] of uploads) {
    run(WRANGLER, ['r2', 'object', 'put', key, '--file', path.relative(ROOT, file), '--content-type', contentType, '--cache-control', cacheControl, '--remote']);
  }

  const published = JSON.parse(await fetchText(`${args.publicBaseUrl}/${PREFIX}/latest.json?ts=${Date.now()}`));
  if (published.version !== versionName || published.sha256 !== sha256) {
    fail('La verificación posterior falló: latest.json no coincide con lo publicado.');
  }
  const apkHead = await fetch(downloadUrl, { method: 'HEAD', cache: 'no-store' });
  if (!apkHead.ok) fail(`El APK no responde por HTTPS (${apkHead.status}).`);
  info(`\nPublicado y verificado: ${downloadUrl}`);
}

main().catch((error) => fail(error.stack || error.message));
