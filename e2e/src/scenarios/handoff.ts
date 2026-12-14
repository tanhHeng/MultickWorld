import { playerLoaded } from '../bot.ts';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { setTimeout as sleep } from 'node:timers/promises';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_hand', 'mw_watch'];
export const systemProperties = { idleStopSeconds: '10' };

const seedPattern = /^Seed: \[(-?\d+)\]$/;
const timePattern = /^The time is (\d+)$/;
const seed = async (session: BotSession) => (await session.command('seed', seedPattern)).match(seedPattern)![1]!;
const time = async (session: BotSession) => Number((await session.command('time query gametime', timePattern)).match(timePattern)![1]!);

function watchArrivals(session: BotSession) {
  const { bot } = session;
  const client = bot._client;
  const socket = client.socket;
  const interruptions: string[] = [];
  let logins = 0;
  let frozen: boolean | undefined;
  bot.on('end', reason => { interruptions.push(`end: ${reason}`); });
  bot.on('kicked', reason => { interruptions.push(`kicked: ${reason}`); });
  client.on('login', () => { logins++; });
  client.on('set_ticking_state', packet => { frozen = packet.is_frozen; });

  return {
    get frozen() { return frozen; },
    async arrive(name: string, send: () => void) {
      const before = logins;
      const signal = AbortSignal.timeout(30_000);
      const login = once(client, 'login', { signal });
      const position = once(client, 'position', { signal });
      send();
      await Promise.all([login, position]);
      assert.deepEqual(interruptions, []);
      assert.equal(client.socket, socket);
      assert.equal(logins, before + 1, `expected one new play login for ${name}`);
      playerLoaded(bot);
      console.log(`Arrived in ${name} on the same socket`);
    },
  };
}

export default async function handoff(ctx: ScenarioContext): Promise<void> {
  let hand = await ctx.connect(users[0]!);
  const watch = await ctx.connect(users[1]!);
  let arrivals = watchArrivals(hand);
  const move = (name: string) => arrivals.arrive(name, () => hand.bot.chat(`/world tp ${name}`));
  const disconnect = async () => {
    const ended = once(hand.bot, 'end', { signal: AbortSignal.timeout(10_000) });
    hand.close();
    await ended;
  };
  const reconnect = async (expectedSeed: string) => {
    hand = await ctx.connect(users[0]!);
    arrivals = watchArrivals(hand);
    assert.equal(await seed(hand), expectedSeed);
  };

  try {
    const mainSeed = await seed(watch);
    assert.notEqual(mainSeed, '12345', 'main and alpha need distinct seeds');
    await hand.command('world create alpha 12345', /^Created world alpha$/, 30_000);
    await move('alpha');
    assert.equal(await seed(hand), '12345');
    await hand.command('world tp alpha', /^You are already in world alpha$/);

    await hand.command('give @s minecraft:apple 1', /^Gave 1 .* to mw_hand$/);
    await move('main');
    const countApples = 'clear @s minecraft:apple 0';
    await hand.command(countApples, /^No items were found on player mw_hand$/);
    await move('alpha');
    await hand.command(countApples, /^Found 1 matching item\(s\) on player mw_hand$/);
    console.log('Alpha inventory retained its apple; main had none');

    await hand.command('tick freeze', /^The game is frozen$/);
    const [alphaBefore, mainBefore] = await Promise.all([time(hand), time(watch)]);
    await sleep(2_000);
    const [alphaAfter, mainAfter] = await Promise.all([time(hand), time(watch)]);
    assert.equal(alphaAfter, alphaBefore);
    assert.ok(mainAfter - mainBefore >= 20, `main advanced only ${mainAfter - mainBefore} ticks`);
    assert.equal(arrivals.frozen, true);
    await move('main');
    assert.equal(await seed(hand), mainSeed);
    assert.equal(arrivals.frozen, false);
    await move('alpha');
    assert.equal(await time(hand), alphaBefore);
    assert.equal(arrivals.frozen, true);
    // Clients before 1.20.5 word this translation differently.
    const running = hand.bot.registry.version['>=']('1.20.5') ? /^The game is running normally$/ : /^The game runs normally$/;
    await hand.command('tick unfreeze', running);
    console.log(`Alpha stayed frozen at ${alphaBefore}, including after re-entry; main advanced ${mainAfter - mainBefore} ticks`);

    await move('main');
    for (let trip = 1; trip <= 3; trip++) {
      await move('alpha');
      assert.equal(await seed(hand), '12345');
      await move('main');
      assert.equal(await seed(hand), mainSeed);
      console.log(`Round trip ${trip} completed without end or kicked`);
    }

    await move('alpha');
    await disconnect();
    await reconnect('12345');
    console.log('Relog joined alpha directly');

    if (ctx.proxy) {
      await assert.rejects(ctx.connect(users[0]!), /before spawn/);
      console.log('Velocity rejected the duplicate login; the alpha session stayed');
    } else {
      // A Windows TCP reset (more likely behind ViaFabric) can hide the kick packet, and the logged reason races the
      // client closing first; the old session ending while the new one spawns in alpha is the duplicate-login result.
      const old = hand.bot;
      old.on('error', () => {});
      const ended = new Promise<void>((resolve, reject) => {
        old.once('end', () => resolve());
        AbortSignal.timeout(10_000).addEventListener('abort', () => reject(new Error('Duplicate login did not end the old session within 10 s')));
      });
      await Promise.all([ended, reconnect('12345')]);
      console.log('Duplicate login replaced the old alpha session');
    }

    await disconnect();
    const deadline = performance.now() + 30_000;
    while (await watch.command('world list', /^alpha \((?:stopped|running, \d+ player\(s\))\)$/) !== 'alpha (stopped)') {
      assert.ok(performance.now() < deadline, 'Alpha did not stop within 30 s');
      await sleep(250);
    }
    await reconnect('12345');
    console.log('Relog lazily started and joined alpha');

    const deleted = watch.waitForChat(/^Deleted world alpha$/, 30_000);
    await Promise.all([deleted, arrivals.arrive('main', () => watch.bot.chat('/world delete alpha'))]);
    assert.equal(await seed(hand), mainSeed);
    await disconnect();
    await reconnect(mainSeed);
    console.log('Deleted world alpha; evicted player relogged in main');

    await hand.command('world create beta', /^Created world beta$/, 30_000);
    await move('beta');
  } finally {
    hand.close();
    watch.close();
  }
}
