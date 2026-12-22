import { playArrival, playerLoaded } from '../bot.ts';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { readFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_carpet', 'mw_mover', 'cbot', 'mw_claim', 'mw_shadow', 'mw_stop'] as const;

const pushLimit = /^[Cc]urrent value: 123 \(modified value\)$/;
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
    && !line.includes('[TISCM Mapping/ERROR] (OnlineMappingProvider) Failed to get yarn mapping')
    // Vanilla logs this for level-type=flat without generator-settings, then uses the default layers.
    && !line.includes('No key layers in MapLike[{}]')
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
    await step('alpha changed the global pushLimit', async () => {
      await moving.command('carpet pushLimit 124', /^pushLimit: 124,/);
      await main.command('carpet pushLimit', /^[Cc]urrent value: 124 \(modified value\)$/);
    });
    await step('alpha setDefault wrote main carpet.conf', async () => {
      await moving.command('carpet setDefault pushLimit 123', /^Rule pushLimit will now default to 123$/);
      await main.command('carpet pushLimit', pushLimit);
      const save = resolve(ctx.logFile, '../..', 'world');
      assert.match(await readFile(resolve(save, 'carpet.conf'), 'utf8'), /^pushLimit 123$/m);
      await assert.rejects(readFile(resolve(save, 'worlds/alpha/carpet.conf')), { code: 'ENOENT' });
    });
    await step('alpha rejected Scarpet', async () => {
      const reply = await moving.command('script run 1+1', /^Scarpet runs only in world main$|^\s*= 2\s+\(/);
      assert.equal(reply, 'Scarpet runs only in world main');
    });
    const rateReply = (rate: number) => new RegExp(ctx.carpetTick ? `^Current tps is: ${rate}\\.0$` : `^Set the target tick rate to ${rate}\\.0 per second$`);
    async function hudTps(session: BotSession, min: number, max: number, message: string) {
      let footer = '';
      await waitFor(async () => {
        footer = session.bot.tablist.footer.toString();
        const tps = Number(/TPS: (\d+\.\d)/.exec(footer)?.[1]);
        return tps >= min && tps <= max;
      }, message).catch((cause: unknown) => { throw new Error(`${message}; footer: ${JSON.stringify(footer)}`, { cause }); });
    }
    async function moverTo(world: string) {
      const arrived = arrival(ctx, moving, world);
      moving.bot.chat(`/world tp ${world}`);
      await arrived;
      await moving.command(`world tp ${world}`, new RegExp(`^You are already in world ${world}$`));
    }
    await step('L1 alpha subscribed to TPS', () => moving.command('log tps', /^mw_mover subscribed to tps\.$/));
    await step('L2 alpha slowed to 10 TPS', () => moving.command('tick rate 10', rateReply(10)));
    await step('L2 alpha HUD showed alpha TPS', () => hudTps(moving, 8.5, 10, 'mw_mover HUD did not show alpha at 10 TPS'));
    await step('L5 main HUD kept main TPS', async () => {
      await once(main.bot._client, 'playerlist_header', { signal: AbortSignal.timeout(20_000) });
      await hudTps(main, 18, 20, 'mw_carpet HUD did not show main at 20 TPS');
    });
    await step('L2 alpha displayed light queues and kept ticking', async () => {
      async function queueRates(symbol: string) {
        const footer = moving.bot.tablist.footer.toString();
        return footer.includes(`LQ(${symbol})`) && /Light I\/O: \d+[.,]\d+\/\d+[.,]\d+/.test(footer);
      }
      await moving.command('log lightQueue', /^mw_mover subscribed to lightQueue\.$/);
      await waitFor(() => queueRates('O'), 'Missing finite alpha overworld light rates');
      await moving.command('log lightQueue the_nether', /^Subscribed to lightQueue\(the_nether\)$/);
      await waitFor(() => queueRates('N'), 'Missing finite alpha nether light rates');
      await moving.command('log lightQueue', /^mw_mover unsubscribed from lightQueue\.$/);
    });
    await step('L1 alpha rejected a fake named after the main player', async () => {
      await moving.command('player mw_carpet spawn', /^Player mw_carpet is already logged on$/);
      await main.command('log', /^\s*- tps:\s+Subscribed\s+\[X\]$/);
    });
    await step('L3 alpha TNT logged only in alpha', async () => {
      await main.command('log tnt', /^mw_carpet subscribed to tnt\.$/);
      await moving.command('log tnt', /^mw_mover subscribed to tnt\.$/);
      const mainTnt: string[] = [];
      const listener = (line: string) => { if (/^P .* E /.test(line)) mainTnt.push(line); };
      main.bot.on('messagestr', listener);
      try {
        const fuse = moving.bot.registry.version['>=']('1.20.5') ? 'fuse' : 'Fuse';
        const received = await moving.command(`summon tnt ~ ~ ~10 {${fuse}:1}`, /^P .* E /).then(() => true, () => false);
        await sleep(1_000);
        console.log(`alpha TNT: mw_mover received ${received}, mw_carpet received ${JSON.stringify(mainTnt)}`);
        assert.ok(received, 'mw_mover did not receive the alpha TNT log');
        assert.deepEqual(mainTnt, [], 'alpha TNT was logged to mw_carpet in main');
      } finally {
        main.bot.removeListener('messagestr', listener);
      }
    });
    await step('L4 mover HUD switched to main', async () => {
      await moverTo('main');
      await hudTps(moving, 18, 20, 'mw_mover HUD did not switch to main at 20 TPS');
    });
    await step('L1 subscription followed the mover to main', () => moving.command('log', /^\s*- tps:\s+Subscribed\s+\[X\]$/));
    await step('L4 mover HUD switched back to alpha', async () => {
      await moverTo('alpha');
      await hudTps(moving, 8.5, 10, 'mw_mover HUD did not switch back to alpha at 10 TPS');
    });
    await step('L2 alpha restored 20 TPS', () => moving.command('tick rate 20', rateReply(20)));
    const alphaPlayers = /^● alpha · running · (\d+) online$/;
    async function expectAlphaPlayers(expected: string, message: string) {
      await waitFor(async () => (await main.command('world list', alphaPlayers)).match(alphaPlayers)?.[1] === expected, message);
    }
    await step('L2 packet totals changed with both players in alpha and slow main', async () => {
      await main.command('tick rate 1', rateReply(1));
      const arrived = arrival(ctx, main, 'alpha');
      main.bot.chat('/world tp alpha');
      await arrived;
      try {
        await expectAlphaPlayers('2', 'Both players did not arrive in alpha');
        await moving.command('log packets', /^mw_mover subscribed to packets\.$/);
        const signal = AbortSignal.timeout(20_000);
        async function incoming() {
          await once(moving.bot._client, 'playerlist_header', { signal });
          const footer = moving.bot.tablist.footer.toString();
          const sample = /I\/(\d+) O\/\d+/.exec(footer);
          assert.ok(sample, `Missing packet totals: ${footer}`);
          return Number(sample[1]);
        }
        // Discard the first accumulated sample. A burst may straddle a sample boundary.
        const burst = 256;
        let count = await incoming();
        while (count >= burst / 2) count = await incoming();
        do {
          for (let i = 0; i < burst; i++) main.bot.swingArm('right');
          count = await incoming();
        } while (count < burst / 2);
        while (count >= burst / 2) count = await incoming();
        await moving.command('log packets', /^mw_mover unsubscribed from packets\.$/);
      } finally {
        const returned = arrival(ctx, main, 'main');
        main.bot.chat('/world tp main');
        await returned;
        await main.command('tick rate 20', rateReply(20));
      }
    });
    const watchers = [main, moving].map(({ bot }) => {
      const lines: string[] = [];
      bot.on('messagestr', line => { lines.push(line); });
      // Mineflayer's name-keyed roster collapses two profiles with the same name.
      const shadows = new Map<string, boolean>();
      if (bot.supportFeature('playerInfoActionIsBitfield')) {
        bot._client.on('player_info', ({ data }) => {
          for (const { uuid, player, listed } of data) {
            if (player?.name === 'mw_shadow' && !shadows.has(uuid)) shadows.set(uuid, false);
            if (listed !== undefined && shadows.has(uuid)) shadows.set(uuid, Boolean(listed));
          }
        });
        bot._client.on('player_remove', ({ players }) => {
          for (const uuid of players) shadows.delete(uuid);
        });
      } else {
        bot._client.on('player_info', ({ action, data }) => {
          for (const { uuid, name } of data) {
            if (action === 'add_player' && name === 'mw_shadow') shadows.set(uuid, true);
            if (action === 'remove_player') shadows.delete(uuid);
          }
        });
      }
      return { bot, lines, shadows };
    });
    function observe(name: string) {
      const starts = watchers.map(w => w.lines.length);
      return () => watchers.map(({ bot, lines }, i) => ({
        observer: bot.username,
        listed: bot.players[name] !== undefined,
        messages: lines.slice(starts[i]).filter(line => line.startsWith(`${name} `)),
      }));
    }
    async function roster(session: BotSession) {
      return session.command('list', /^There are \d+ of a max of \d+ players online:/);
    }
    async function spawnFake(name: string) {
      // Seed the offline UUID: an uncached name can resolve to a different Mojang account.
      const account = await ctx.connect(name);
      const left = main.waitForChat(new RegExp(`^${name} left the game$`));
      const id = account.bot.player.uuid;
      account.close();
      await left;
      const snapshot = observe(name);
      moving.bot.chat(`/player ${name} spawn`);
      await waitFor(async () => (await roster(moving)).includes(name), `${name} did not spawn in alpha`);
      await waitFor(async () => watchers.every(w => w.bot.players[name] !== undefined), `${name} missing from a tab`);
      await waitFor(async () => snapshot().every(w => w.messages.includes(`${name} joined the game`)),
        `${name} did not join in both chats`);
      console.log(`${name} fake UUID ${main.bot.players[name].uuid}, real UUID ${id}`);
      assert.equal(main.bot.players[name].uuid, id, `Fake and real ${name} must have the same UUID`);
    }
    async function login(name: string, replacing: boolean) {
      const snapshot = observe(name);
      const start = performance.now();
      let real: BotSession | undefined;
      try {
        real = await ctx.connect(name);
        const elapsed = Math.round(performance.now() - start);
        console.log(`${name} spawned in ${elapsed} ms`);
        assert.ok((await roster(real)).includes(name), `${name} could not query its roster`);
        await sleep(1_000);
        const result = snapshot();
        console.log(`${name} after login: ${JSON.stringify(result)}`);
        assert.ok(elapsed < 5_000, `${name} took ${elapsed} ms to spawn`);
        for (const { observer, listed, messages } of result) {
          assert.ok(listed, `${name} missing from ${observer}'s tab`);
          const expected = replacing ? [`${name} left the game`, `${name} joined the game`] : [`${name} joined the game`];
          assert.deepEqual(messages, expected, `${observer} saw unexpected login messages for ${name}`);
        }
      } finally {
        if (!real) {
          console.log(`${name} not admitted after ${Math.round(performance.now() - start)} ms: ${JSON.stringify(snapshot())}`);
          console.log(`${moving.bot.username} saw: ${await roster(moving)}`);
          if (replacing) moving.bot.chat(`/player ${name} kill`);
        }
        real?.close();
        if (real) await waitFor(async () => watchers.every(w => !w.bot.players[name]), `${name} remained listed after logout`);
      }
    }
    await step('K1 fake player spawned in alpha', () => spawnFake('cbot'));
    await step('K1 kill removed cbot from both tabs with one leave each', async () => {
      const snapshot = observe('cbot');
      moving.bot.chat('/player cbot kill');
      await expectAlphaPlayers('1', 'Alpha did not return to one player after killing cbot');
      await sleep(1_000);
      const result = snapshot();
      console.log(`cbot after kill: ${JSON.stringify(result)}`);
      for (const { observer, listed, messages } of result) {
        assert.ok(!listed, `cbot remained in ${observer}'s tab`);
        assert.deepEqual(messages, ['cbot left the game'], `${observer} saw unexpected kill messages`);
      }
    });
    await step('K2 real cbot logged in promptly after kill', () => login('cbot', false));
    await step('K3 spawned an offline account in alpha', () => spawnFake('mw_claim'));
    await step('K3 real account replaced the fake', () => login('mw_claim', true));
    await step('K4 real account shadowed itself in alpha', async () => {
      const account = await ctx.connect('mw_shadow');
      const owner = account.bot.player.uuid;
      try {
        const arrived = arrival(ctx, account, 'alpha');
        account.bot.chat('/world tp alpha');
        await arrived;
        await account.command('world tp alpha', /^You are already in world alpha$/);
        const snapshot = observe('mw_shadow');
        // Shadowing disconnects this account; the server may reset the socket instead of closing it.
        const ended = once(account.bot, 'end', { signal: AbortSignal.timeout(10_000) }).catch((error: NodeJS.ErrnoException) => {
          if (error.code !== 'ECONNRESET') throw error;
        });
        account.bot.chat('/player mw_shadow shadow');
        await ended;
        await sleep(1_000);
        const players = await roster(moving);
        console.log(`mw_shadow after shadow: ${JSON.stringify(snapshot())}; ${players}`);
        assert.equal(players.match(/\bmw_shadow\b/g)?.length, 1, 'Expected one shadow in alpha');
        for (const { bot, shadows } of watchers) {
          assert.deepEqual([...shadows], [[owner, true]], `Expected one listed shadow in ${bot.username}'s tab`);
        }
      } finally {
        account.close();
      }
    });
    await step('K4 real account replaced its shadow', () => login('mw_shadow', true));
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

    await step('K5 fake player present before deletion', () => spawnFake('mw_stop'));
    const afterDelete = observe('mw_stop');
    let deleted = false;
    await step('K5 deleting alpha returned the mover to main', async () => {
      await Promise.all([arrival(ctx, moving, 'main'), main.command('world delete alpha', /^Deleted world alpha$/, 30_000)]);
      deleted = true;
    });
    await step('K5 deleting alpha removed its fake with one leave per observer', async () => {
      await sleep(1_000);
      const result = afterDelete();
      console.log(`mw_stop after delete request (completed=${deleted}): ${JSON.stringify(result)}`);
      for (const { observer, listed, messages } of result) {
        assert.ok(!listed, `mw_stop remained in ${observer}'s tab after deletion`);
        assert.deepEqual(messages, ['mw_stop left the game'], `${observer} saw unexpected deletion messages`);
      }
      await main.command('world list', /^● main · running · 2 online$/);
    });
    await step('K5 real account logged in after deletion', async () => {
      assert.ok(deleted, 'Cannot test login before deletion completes');
      await login('mw_stop', false);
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
