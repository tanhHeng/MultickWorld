import { execFile, spawn } from 'node:child_process';
import { createHash, randomBytes } from 'node:crypto';
import { once } from 'node:events';
import { copyFile, mkdir, mkdtemp, readdir, readFile, rename, rm, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { promisify } from 'node:util';
import { FABRIC_API } from './mods.ts';
import { prepareRunDir, startServer } from './server.ts';
import type { ModSet, SaveLocation, ScenarioModule, ServerHandle } from './types.ts';

const cacheDir = resolve(import.meta.dirname, '../.cache');
const installerVersion = '1.1.2';
const locale = ['-Duser.language=en', '-Duser.country=US'];
// PaperMC's stable Velocity 4.3.1 build 45 supports the 1.21.11 protocol.
const velocityJar = 'velocity-4.3.1-45.jar';
const velocitySha256 = '0844bcabdcdb4f5b875906fd4c3365bc1bb76918e42bc595ed88ad195258dd75';

function backendJava(mc: string): string {
  if (mc.localeCompare('1.20.4', 'en', { numeric: true }) > 0) return 'java';
  const home = process.env.JAVA17_HOME;
  if (!home) throw new Error(`Set JAVA17_HOME to a JDK 17 installation for Minecraft ${mc} production runs`);
  return resolve(home, 'bin/java');
}

export default async function startProduction(repoRoot: string, runDir: string, mc: string, port: number,
  scenario: ScenarioModule, modSet: ModSet | undefined, terrain: boolean, timeoutMs: number): Promise<ServerHandle> {
  const java = backendJava(mc);
  const target = mc === '1.20.5' ? '1.20.6' : mc;
  const args = [`:${target}:build`, '--console=plain'];
  const build = process.platform === 'win32'
    ? spawn('cmd.exe', ['/d', '/s', '/c', `gradlew.bat ${args.join(' ')}`], { cwd: repoRoot, stdio: 'inherit' })
    : spawn('./gradlew', args, { cwd: repoRoot, stdio: 'inherit' });
  const [code, signal] = await once(build, 'close');
  if (code !== 0) throw new Error(`Gradle build failed (${signal ?? code})`);

  const properties = await readFile(resolve(repoRoot, 'gradle.properties'), 'utf8');
  const loader = gradleProperty(properties, 'loader_version');
  const mod = `multickworld-${gradleProperty(properties, 'mod_version')}+${target}.jar`;
  const backendPort = modSet?.velocity ? port + 1 : port;
  const modsDir = resolve(runDir, 'mods');
  await prepareRunDir(runDir, backendPort, scenario.users, terrain);
  await rm(modsDir, { recursive: true, force: true });
  await mkdir(modsDir);
  await mkdir(cacheDir, { recursive: true });

  const [launcher, proxy] = await Promise.all([
    fabricLauncher(mc, loader),
    modSet?.velocity ? prepareVelocity(runDir, port, backendPort, mc) : undefined,
    copyFile(resolve(repoRoot, 'versions', target, 'build/libs', mod), resolve(modsDir, mod)),
    ...[FABRIC_API[mc]!, ...(modSet?.modrinth ?? [])].map((id) => installMod(id, modsDir)),
  ]);
  const systemProperties = Object.entries(scenario.systemProperties ?? {}).map(([key, value]) => `-Dmultickworld.${key}=${value}`);
  const backend = await startServer(java, [...locale, ...systemProperties, '-jar', launcher, 'nogui'], runDir, timeoutMs, /Done \(/);
  if (!proxy) return backend;

  let velocity: ServerHandle;
  try {
    velocity = await startServer('java', ['-Dterminal.jline=false', '-jar', proxy.jar], proxy.dir, timeoutMs, /Listening on /);
  } catch (error) {
    backend.kill();
    await backend.exited;
    throw error;
  }
  void velocity.exited.then(backend.kill);
  return {
    consoleCommand: backend.consoleCommand,
    kill: backend.kill,
    exited: backend.exited.then(async (status) => {
      velocity.kill();
      await velocity.exited;
      return status;
    }),
  };
}

/** Starts the backend again on `runDir` without MultickWorld; Fabric API and the mod set stay installed. */
export async function relaunchWithoutMod(repoRoot: string, runDir: string, mc: string, save: SaveLocation | undefined,
  timeoutMs: number): Promise<ServerHandle> {
  const java = backendJava(mc);
  const properties = await readFile(resolve(repoRoot, 'gradle.properties'), 'utf8');
  const launcher = await fabricLauncher(mc, gradleProperty(properties, 'loader_version'));
  const modsDir = resolve(runDir, 'mods');
  await Promise.all((await readdir(modsDir)).filter((name) => name.startsWith('multickworld-'))
    .map((name) => rm(resolve(modsDir, name))));
  const saveArgs = save ? ['--universe', save.universe, '--world', save.world] : [];
  return startServer(java, [...locale, '-jar', launcher, 'nogui', ...saveArgs], runDir, timeoutMs, /Done \(/);
}

function gradleProperty(properties: string, key: string): string {
  const value = new RegExp(`^${key}=(.*)$`, 'm').exec(properties)?.[1]?.trim();
  if (!value) throw new Error(`Missing ${key} in gradle.properties`);
  return value;
}

async function readCached(path: string): Promise<Buffer | undefined> {
  try {
    return await readFile(path);
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code !== 'ENOENT') throw error;
    return undefined;
  }
}

async function download(url: string): Promise<Buffer> {
  console.log(`Downloading ${url}`);
  const response = await fetch(url);
  if (!response.ok) throw new Error(`Download failed (${response.status}): ${url}`);
  return Buffer.from(await response.arrayBuffer());
}

async function verifiedJar(path: string, url: string, algorithm: 'sha512' | 'sha256', expected: string): Promise<void> {
  const cached = await readCached(path);
  const bytes = cached ?? await download(url);
  const actual = createHash(algorithm).update(bytes).digest('hex');
  if (actual !== expected) throw new Error(`${algorithm} mismatch for ${path}: expected ${expected}, got ${actual}`);
  if (!cached) await writeFile(path, bytes);
}

async function installMod(id: string, modsDir: string): Promise<void> {
  const metadata = resolve(cacheDir, `modrinth-${id}.json`);
  const cached = await readCached(metadata);
  const bytes = cached ?? await download(`https://api.modrinth.com/v2/version/${id}`);
  const version = JSON.parse(bytes.toString('utf8')) as {
    files: { primary: boolean; filename: string; url: string; hashes: { sha512: string } }[];
  };
  const file = version.files.find(({ primary }) => primary) ?? (version.files.length === 1 ? version.files[0] : undefined);
  if (!file) throw new Error(`No primary Modrinth file for ${id}`);
  const path = resolve(cacheDir, `modrinth-${id}.jar`);
  await verifiedJar(path, file.url, 'sha512', file.hashes.sha512);
  if (!cached) await writeFile(metadata, bytes);
  await copyFile(path, resolve(modsDir, file.filename));
}

async function fabricLauncher(mc: string, loader: string): Promise<string> {
  const name = `fabric-server-mc.${mc}-loader.${loader}-launcher.${installerVersion}.jar`;
  const path = resolve(cacheDir, name);
  if (await readCached(path)) return path;

  // Fabric Meta publishes no hash for its generated launcher; check its embedded version metadata before caching.
  const bytes = await download(`https://meta.fabricmc.net/v2/versions/loader/${mc}/${loader}/${installerVersion}/server/jar`);
  const tmpDir = await mkdtemp(resolve(cacheDir, 'fabric-launcher-'));
  const tmpJar = resolve(tmpDir, name);
  try {
    await writeFile(tmpJar, bytes);
    await promisify(execFile)('jar', ['xf', tmpJar, 'install.properties', 'META-INF/MANIFEST.MF'], { cwd: tmpDir });
    const [properties, manifest] = await Promise.all([
      readFile(resolve(tmpDir, 'install.properties'), 'utf8'),
      readFile(resolve(tmpDir, 'META-INF/MANIFEST.MF'), 'utf8'),
    ]);
    const entries = properties.split(/\r?\n/);
    if (!entries.includes(`game-version=${mc}`) || !entries.includes(`fabric-loader-version=${loader}`)
      || !manifest.split(/\r?\n/).includes(`Implementation-Version: ${installerVersion}`)) {
      throw new Error(`Fabric launcher metadata mismatch for ${name}`);
    }
    await rename(tmpJar, path);
  } finally {
    await rm(tmpDir, { recursive: true, force: true });
  }
  return path;
}

async function prepareVelocity(runDir: string, port: number, backendPort: number, mc: string) {
  const jar = resolve(cacheDir, velocityJar);
  await verifiedJar(jar, `https://fill-data.papermc.io/v1/objects/${velocitySha256}/${velocityJar}`, 'sha256', velocitySha256);
  const dir = resolve(runDir, '../run-velocity');
  const configDir = resolve(runDir, 'config');
  const secret = randomBytes(32).toString('hex');
  await Promise.all([mkdir(dir, { recursive: true }), mkdir(configDir, { recursive: true })]);
  await Promise.all([
    writeFile(resolve(dir, 'velocity.toml'), `config-version = "2.9"
bind = "0.0.0.0:${port}"
online-mode = false
player-info-forwarding-mode = "modern"
forwarding-secret-file = "forwarding.secret"

[servers]
main = "127.0.0.1:${backendPort}"
try = ["main"]

# An omitted table enables Velocity's example host routes.
[forced-hosts]

# Scenario bots relog and send commands faster than Velocity's default rate limits allow.
[advanced]
login-ratelimit = 0
command-rate-limit = 0
`),
    writeFile(resolve(dir, 'forwarding.secret'), secret, { mode: 0o600 }),
    mc.localeCompare('1.18.2', 'en', { numeric: true }) <= 0
      ? writeFile(resolve(configDir, 'FabricProxy.toml'), `Velocity = true\nsecret = "${secret}"\n`, { mode: 0o600 })
      : writeFile(resolve(configDir, 'FabricProxy-Lite.toml'), `secret = "${secret}"\n`, { mode: 0o600 }),
  ]);
  return { dir, jar };
}
