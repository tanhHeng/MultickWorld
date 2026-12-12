import { resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parseArgs } from 'node:util';
import { connect } from './bot.ts';
import { prepareRunDir, startServer } from './server.ts';
import type { ScenarioContext, ScenarioModule } from './types.ts';

const { values } = parseArgs({
  options: {
    mc: { type: 'string' },
    scenario: { type: 'string' },
    port: { type: 'string', default: '25565' },
  },
  strict: true,
});

async function run(): Promise<void> {
  if (!values.mc || !values.scenario) throw new Error('Required options: --mc <ver> --scenario <name>');
  const port = Number(values.port);
  if (!Number.isInteger(port) || port < 1 || port > 65535) throw new Error(`Invalid port: ${values.port}`);
  const imported = await import(`./scenarios/${values.scenario}.ts`) as ScenarioModule;
  await prepareRunDir(values.mc, port, imported.users);
  const server = await startServer(values.mc, 900_000, imported.systemProperties ?? {});
  try {
    const context: ScenarioContext = {
      mc: values.mc,
      port,
      logFile: resolve(import.meta.dirname, '../../versions', values.mc, 'run/logs/latest.log'),
      connect: (username) => connect({ port, username, version: values.mc! }),
    };
    await imported.default(context);
  } finally {
    let stopper;
    try {
      stopper = await connect({ port, username: imported.users[0]!, version: values.mc });
      stopper.bot.chat('/stop');
    } catch { /* The server may already be stopping or unreachable. */ }
    const exit = await Promise.race([
      server.exited.then(() => true),
      sleep(60_000, false, { ref: false }),
    ]);
    if (!exit) server.kill();
    stopper?.close();
  }
}

run().catch((error: unknown) => {
  console.error(error);
  process.exitCode = 1;
});
