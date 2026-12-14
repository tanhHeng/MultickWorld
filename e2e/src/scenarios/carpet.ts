import { playArrival, playerLoaded } from '../bot.ts';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { readFile } from 'node:fs/promises';
import { setTimeout as sleep } from 'node:timers/promises';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_carpet', 'mw_mover'] as const;

const pushLimit = /^current value: 123 \(modified value\)$/;
const scriptResult = /^\s*= 2\s+\(/;

async function waitFor(predicate: () => Promise<boolean>, message: string) {
  const deadline = performance.now() + 20_000;
  while (!await predicate()) {
    assert.ok(performance.now() < deadline, message);
    await sleep(100);
  }
}

function arrival(ctx: ScenarioContext, { bot }: BotSession, destination: string) {
  if (ctx.playSwitch) return playArrival(bot, destination, 15_000);
  const client = bot._client;
  const signal = AbortSignal.timeout(15_000);
  return Promise.all([once(client, 'login', { signal }), once(client, 'position', { signal })])
    .then(() => playerLoaded(bot));
}

function unexpectedErrors(log: string): string[] {
  return log.split(/\r?\n/).filter(line => !line.includes('[TISCM Mapping/ERROR]: Failed to get yarn mapping')
    && /\/ERROR\]:|\b[\w.$]*(?:Exception|Error)(?::|$)/.test(line));
}

export default async function carpet(ctx: ScenarioContext): Promise<void> {
  const main = await ctx.connect(users[0]);
  let mover: BotSession | undefined;
  const failures: Error[] = [];
  // Keep probing later lifecycle steps even when an earlier assertion fails.
  async function step(label: string, check: () => Promise<unknown>) {
    try {
      await check();
      console.log(`PASS: ${label}`);
    } catch (cause) {
      const failure = new Error(`${label}: ${String(cause)}`, { cause });
      console.error(`FAIL: ${failure.message}`);
      failures.push(failure);
    }
  }
  try {
    const version = /^Carpet Mod version: /;
    const carpetReply = await main.command('carpet', /^Carpet Mod version: |^Unknown or incomplete command/, 5_000)
      .catch((cause: unknown) => { throw new Error('/carpet is missing; run with --prod --mods carpet', { cause }); });
    assert.match(carpetReply, version, '/carpet is missing; run with --prod --mods carpet');
    await step('main changed pushLimit', () => main.command('carpet pushLimit 123', /^pushLimit: 123,/));
    await step('main subscribed to TPS', () => main.command('log tps', /^mw_carpet subscribed to tps\.$/));
    await step('main ran Scarpet before creating alpha', () => main.command('script run 1+1', scriptResult));

    const moving = mover = await ctx.connect(users[1]);
    // Windows may reset the socket instead of delivering a kick during a failed handoff.
    moving.bot.on('error', () => {});
    await step('created alpha', async () => {
      const result = await main.command('world create alpha', /^(?:Created world alpha|World alpha failed to start: .*)$/, 30_000);
      assert.equal(result, 'Created world alpha');
    });
    await step('mover arrived in alpha', async () => {
      const arrived = arrival(ctx, moving, 'alpha');
      moving.bot.chat('/world tp alpha');
      await arrived;
      await moving.command('world tp alpha', /^You are already in world alpha$/);
    });
    await step('alpha saw the global pushLimit', () => moving.command('carpet pushLimit', pushLimit));
    await step('alpha rejected Scarpet', async () => {
      const reply = await moving.command('script run 1+1', /^Scarpet runs only in world main$|^\s*= 2\s+\(/);
      assert.equal(reply, 'Scarpet runs only in world main');
    });
    const alphaPlayers = /^alpha \(running, (\d+) player\(s\)\)$/;
    async function expectAlphaPlayers(expected: string, message: string) {
      await waitFor(async () => (await main.command('world list', alphaPlayers)).match(alphaPlayers)?.[1] === expected, message);
    }
    await step('fake player spawned in alpha', async () => {
      moving.bot.chat('/player cbot spawn');
      await expectAlphaPlayers('2', 'Alpha did not reach two players after spawning cbot');
    });
    await step('fake player left alpha', async () => {
      moving.bot.chat('/player cbot kill');
      await expectAlphaPlayers('1', 'Alpha did not return to one player after killing cbot');
    });
    await step('reload completed in main and alpha without errors', async () => {
      const before = await readFile(ctx.logFile, 'utf8');
      await moving.command('reload', /^Reloading!$/);
      await waitFor(async () => {
        const reloadLog = (await readFile(ctx.logFile, 'utf8')).slice(before.length);
        assert.deepEqual(unexpectedErrors(reloadLog), []);
        return reloadLog.includes('Reloaded resources for world main')
          && reloadLog.includes('Reloaded resources for world alpha');
      }, 'Reload did not complete in both worlds');
    });

    await step('deleting alpha returned the mover to main', async () => {
      await Promise.all([arrival(ctx, moving, 'main'), main.command('world delete alpha', /^Deleted world alpha$/, 30_000)]);
      await main.command('world list', /^main \(running, 2 player\(s\)\)$/);
    });
    await step('main retained the modified pushLimit', () => main.command('carpet pushLimit', pushLimit));
    await step('main still ran Scarpet after deleting alpha', () => main.command('script run 1+1', scriptResult));
    await step('main retained the TPS subscription', () => main.command('log', /^\s*- tps:\s+Subscribed\s+\[X\]$/));
    await step('TIS listed raids using its server reference', () => main.command('raid list', /^No raid exists$/));
    await step('server logged no errors', async () => assert.deepEqual(unexpectedErrors(await readFile(ctx.logFile, 'utf8')), []));
    if (failures.length) throw new AggregateError(failures, 'Carpet compatibility assertions failed');
  } finally {
    main.close();
    mover?.close();
  }
}
