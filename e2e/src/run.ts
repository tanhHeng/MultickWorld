import { mkdir, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parseArgs } from 'node:util';
import { connect } from './bot.ts';
import { FABRIC_API, MOD_SETS } from './mods.ts';
import startProduction, { relaunchWithoutMod } from './prod.ts';
import { prepareRunDir, startServer } from './server.ts';
import type { ScenarioContext, ScenarioModule, ServerHandle } from './types.ts';

const { values } = parseArgs({
  options: {
    mc: { type: 'string' },
    scenario: { type: 'string' },
    port: { type: 'string', default: '25565' },
    prod: { type: 'boolean' },
    mods: { type: 'string' },
    client: { type: 'string' },
    terrain: { type: 'boolean', default: false },
  },
  strict: true,
});

const repoRoot = resolve(import.meta.dirname, '../..');
const startupTimeout = 900_000;

async function run(): Promise<void> {
  const { mc, scenario, prod, mods, terrain } = values;
  if (!mc || !scenario) throw new Error('Required options: --mc <ver> --scenario <name>');
  if (mods !== undefined && !prod) throw new Error('--mods requires --prod');
  if (prod && !Object.hasOwn(FABRIC_API, mc)) throw new Error(`No production pins for Minecraft ${mc}`);
  const sets = MOD_SETS[mc] ?? {};
  let modSet = mods !== undefined && Object.hasOwn(sets, mods) ? sets[mods] : undefined;
  if (mods !== undefined && !modSet) throw new Error(`Unknown mod set ${mods} for Minecraft ${mc}`);
  const carpetTick = mc.localeCompare('1.20.3', 'en', { numeric: true }) < 0;
  if (prod && scenario === 'handoff' && carpetTick) {
    // Each carpet set lists base Carpet before its extensions.
    const baseCarpet = sets.carpet!.modrinth[0]!;
    if (!modSet?.modrinth.includes(baseCarpet)) {
      modSet = { ...modSet, modrinth: [...(modSet?.modrinth ?? []), baseCarpet] };
    }
  }
  const version = values.client ?? mc;
  const port = Number(values.port);
  if (!Number.isInteger(port) || port < 1 || port > 65535) throw new Error(`Invalid port: ${values.port}`);
  if (modSet?.velocity && port === 65535) throw new Error('Velocity requires a backend port at --port + 1');
  const imported = await import(`./scenarios/${scenario}.ts`) as ScenarioModule;
  const runDir = resolve(repoRoot, 'versions', mc, prod ? 'run-prod' : 'run');
  if (mods === 'luckperms') {
    // LuckPerms 5.3 leaves a non-daemon HTTP/2 writer running after downloading translations.
    const config = resolve(runDir, 'config/luckperms');
    await mkdir(config, { recursive: true });
    await writeFile(resolve(config, 'luckperms.conf'), 'auto-install-translations = false\n');
  }
  let server = prod
    ? await startProduction(repoRoot, runDir, mc, port, imported, modSet, terrain, startupTimeout)
    : await startDev(mc, runDir, port, imported, terrain);
  try {
    const context: ScenarioContext = {
      get consoleCommand() { return server.consoleCommand; },
      get exited() { return server.exited; },
      mc,
      playSwitch: mc.localeCompare('1.20.2', 'en', { numeric: true }) < 0,
      carpetTick,
      port,
      logFile: resolve(runDir, 'logs/latest.log'),
      proxy: modSet?.velocity ?? false,
      connect: (username, beforeSpawn) => connect({ port, username, version }, beforeSpawn),
      relaunchWithoutMod: async (save) => {
        if (!prod || modSet?.velocity) throw new Error('relaunchWithoutMod requires --prod without Velocity');
        await stopServer(server, port, imported.users[0]!, version);
        server = await relaunchWithoutMod(repoRoot, runDir, mc, save, startupTimeout);
      },
    };
    await imported.default(context);
  } finally {
    if (imported.users.length) {
      await stopServer(server, port, imported.users[0]!, version);
    } else {
      server.kill();
      await server.exited;
    }
  }
}

async function stopServer(server: ServerHandle, port: number, username: string, version: string): Promise<void> {
  let stopper;
  try {
    stopper = await connect({ port, username, version });
    stopper.bot.chat('/stop');
  } catch { /* The server may already be stopping or unreachable. */ }
  const exit = await Promise.race([
    server.exited.then(() => true),
    sleep(60_000, false, { ref: false }),
  ]);
  if (!exit) {
    server.kill();
    await server.exited;
  }
  stopper?.close();
}

async function startDev(mc: string, runDir: string, port: number, scenario: ScenarioModule, terrain: boolean) {
  await prepareRunDir(runDir, port, scenario.users, terrain);
  const gradleArgs = [`:${mc}:runServer`, '--console=plain', ...Object.entries(scenario.systemProperties ?? {}).map(([key, value]) => `-Pmultickworld.${key}=${value}`)];
  return process.platform === 'win32'
    ? startServer('cmd.exe', ['/d', '/s', '/c', `gradlew.bat ${gradleArgs.join(' ')}`], repoRoot, startupTimeout, /Done \(/)
    : startServer('./gradlew', gradleArgs, repoRoot, startupTimeout, /Done \(/);
}

run().catch((error: unknown) => {
  console.error(error);
  process.exitCode = 1;
});
