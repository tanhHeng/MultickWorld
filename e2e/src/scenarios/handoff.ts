import { playArrival, playerLoaded } from '../bot.ts';
import type { Bot } from 'mineflayer';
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

interface CarpetClient {
  readonly registered: Promise<void>;
  readonly initialSeed: unknown;
  readonly updates: number;
  readonly frozen: number | undefined;
}

function carpetClient(bot: Bot): CarpetClient {
  const client = bot._client;
  const channel = 'carpet:hello';
  const registered = Promise.withResolvers<void>();
  let sentHello = false;
  let frozen: number | undefined;
  let updates = 0;
  let initialSeed: unknown;
  client.once('login', packet => { initialSeed = packet.hashedSeed; });
  client.on('login', () => { frozen = undefined; });
  // Carpet 1.4.112: HI/HELLO carry a version string, DATA carries named big-endian NBT.
  client.registerChannel(channel, ['container', [
    { name: 'id', type: 'varint' },
    { name: 'body', type: ['switch', { compareTo: 'id', fields: { 1: 'nbt' }, default: 'restBuffer' }] },
  ]]);
  client.on(channel, ({ id, body }) => {
    if (id === 69) {
      sentHello = true;
      client.writeChannel(channel, { id: 420, body });
    } else if (id === 1) {
      if (sentHello && body.value.Rules) registered.resolve();
      const state = body.value.TickingState;
      if (state) {
        frozen = state.value.is_paused.value;
        updates++;
      }
    }
  });
  return {
    registered: registered.promise,
    get initialSeed() { return initialSeed; },
    get updates() { return updates; },
    get frozen() { return frozen; },
  };
}

/** Scoreboard entries held by a client that keeps them across logins, as clients from 1.20.6 do. */
function heldScoreboard({ bot }: BotSession) {
  const held = new Set<string>();
  const duplicates: string[] = [];
  const track = (entry: string, action: number) => {
    if (action === 1) held.delete(entry);
    else if (action === 0) {
      if (held.has(entry)) duplicates.push(entry);
      held.add(entry);
    }
  };
  bot._client.on('scoreboard_objective', ({ name, action }) => track(`objective ${name}`, action));
  bot._client.on('teams', ({ team, mode }) => track(`team ${team}`, mode));
  return (expected: string[]) => {
    assert.deepEqual(duplicates, [], 'Scoreboard entries were added twice');
    assert.deepEqual([...held].sort(), expected);
  };
}

function watchArrivals(session: BotSession, ctx: ScenarioContext) {
  const { bot } = session;
  const client = bot._client;
  const socket = client.socket;
  const interruptions: string[] = [];
  let logins = 0;
  let frozen: boolean | undefined;
  bot.on('end', reason => { interruptions.push(`end: ${reason}`); });
  bot.on('kicked', reason => { interruptions.push(`kicked: ${reason}`); });
  client.on('login', () => { logins++; });
  if (!ctx.carpetTick) client.on('set_ticking_state', packet => { frozen = packet.is_frozen; });

  return {
    get frozen() { return frozen; },
    async arrive(name: string, send: () => void) {
      const before = logins;
      const signal = AbortSignal.timeout(30_000);
      const arrived = ctx.playSwitch ? playArrival(bot, name, 30_000)
        : Promise.all([once(client, 'login', { signal }), once(client, 'position', { signal })]);
      send();
      await arrived;
      assert.deepEqual(interruptions, []);
      assert.equal(client.socket, socket);
      assert.equal(logins, before + 1, `expected one new play login for ${name}`);
      playerLoaded(bot);
      console.log(`Arrived in ${name} on the same socket`);
    },
  };
}

export default async function handoff(ctx: ScenarioContext): Promise<void> {
  let mover: CarpetClient | undefined;
  let watcher: CarpetClient | undefined;
  let hand = await ctx.connect(users[0]!, bot => { if (ctx.carpetTick) mover = carpetClient(bot); });
  const watch = await ctx.connect(users[1]!, bot => { if (ctx.carpetTick) watcher = carpetClient(bot); });
  let arrivals = watchArrivals(hand, ctx);
  const move = (name: string) => arrivals.arrive(name, () => hand.bot.chat(`/world tp ${name}`));
  const disconnect = async () => {
    const ended = once(hand.bot, 'end', { signal: AbortSignal.timeout(10_000) });
    hand.close();
    await ended;
  };
  const reconnect = async (expectedSeed: string, lazy = false) => {
    if (lazy && ctx.playSwitch) {
      const switched = Promise.withResolvers<void>();
      let initialSeed: unknown;
      let starting = false;
      let announcedBeforeSwitch = false;
      const connected = ctx.connect(users[0]!, bot => {
        // The starting notice can precede Mineflayer's first spawn (update_health).
        bot._client.once('login', login => {
          initialSeed = login.hashedSeed;
          const notice = (line: string) => { if (line === 'World alpha is starting...') starting = true; };
          bot.on('messagestr', notice);
          bot._client.once('login', () => {
            announcedBeforeSwitch = starting;
            bot.removeListener('messagestr', notice);
          });
          switched.resolve(playArrival(bot, 'alpha after lazy relog', 60_000, login.entityId));
        });
      });
      await Promise.all([connected.then(session => hand = session), switched.promise]);
      assert.notEqual(initialSeed, undefined);
      assert.deepEqual(initialSeed, watcher?.initialSeed, 'Lazy relog did not land in main');
      assert.ok(announcedBeforeSwitch, 'Missing World alpha is starting... before lazy switch');
    } else {
      hand = await ctx.connect(users[0]!);
    }
    arrivals = watchArrivals(hand, ctx);
    assert.equal(await seed(hand), expectedSeed);
  };

  try {
    const mainSeed = await seed(watch);
    assert.notEqual(mainSeed, '12345', 'main and alpha need distinct seeds');
    await hand.command('world create alpha 12345', /^Created world alpha$/, 30_000);
    // Servers from 1.20.2 reconfigure the client, which then starts with an empty scoreboard.
    const expectScoreboard = ctx.playSwitch ? heldScoreboard(hand) : undefined;
    const mainScoreboard = ['objective mw_shown', 'team mw_team'];
    if (expectScoreboard) {
      await hand.command('scoreboard objectives add mw_shown dummy', /^Created new objective \[mw_shown\]$/);
      await hand.command('scoreboard objectives setdisplay sidebar mw_shown', /^Set display slot sidebar to show objective \[?mw_shown\]?$/);
      await hand.command('team add mw_team', /^Created team \[mw_team\]$/);
      expectScoreboard(mainScoreboard);
    }
    await move('alpha');
    expectScoreboard?.([]);
    assert.equal(await seed(hand), '12345');
    await hand.command('world tp alpha', /^You are already in world alpha$/);

    await hand.command('give @s minecraft:apple 1', /^Gave 1 .* to mw_hand$/);
    await move('main');
    expectScoreboard?.(mainScoreboard);
    const countApples = 'clear @s minecraft:apple 0';
    await hand.command(countApples, /^No items were found on player mw_hand$/);
    await move('alpha');
    const found = hand.bot.registry.version['>=']('1.19.4')
      ? /^Found 1 matching item\(s\) on player mw_hand$/ : /^Found 1 matching items on player mw_hand$/;
    await hand.command(countApples, found);
    console.log('Alpha inventory retained its apple; main had none');

    let mainUpdates = 0;
    if (ctx.carpetTick) {
      assert.ok(mover && watcher);
      await Promise.race([
        Promise.all([watcher.registered, mover.registered]),
        sleep(10_000, undefined, { ref: false }).then(() => { throw new Error('Missing Carpet Rules after HELLO'); }),
      ]);
      mainUpdates = watcher.updates;
      await hand.command('tick freeze on', /^Game is frozen$/);
      await hand.command('tick freeze status', /^Freeze Status: Game is frozen$/);
    } else {
      await hand.command('tick freeze', /^The game is frozen$/);
    }
    const [alphaBefore, mainBefore] = await Promise.all([time(hand), time(watch)]);
    await sleep(2_000);
    const [alphaAfter, mainAfter] = await Promise.all([time(hand), time(watch)]);
    assert.equal(alphaAfter, alphaBefore);
    assert.ok(mainAfter - mainBefore >= 20, `main advanced only ${mainAfter - mainBefore} ticks`);
    if (ctx.carpetTick) {
      assert.equal(mover?.frozen, 1, 'Missing Carpet freeze update in alpha');
      await move('main');
      assert.equal(await seed(hand), mainSeed);
      assert.equal(mover?.frozen, 0, 'Expected running main on arrival');
      await move('alpha');
      assert.equal(await time(hand), alphaBefore);
      assert.equal(mover?.frozen, 1, 'Expected frozen alpha on arrival');
    } else {
      assert.equal(arrivals.frozen, true);
    }
    await move('main');
    assert.equal(await seed(hand), mainSeed);
    if (ctx.carpetTick) {
      assert.equal(mover?.frozen, 0, 'Expected running main on return');
      await hand.command('tick freeze status', /^Freeze Status: Game runs normally$/);
    } else {
      assert.equal(arrivals.frozen, false);
    }
    await move('alpha');
    assert.equal(await time(hand), alphaBefore);
    if (ctx.carpetTick) {
      assert.equal(mover?.frozen, 1, 'Expected frozen alpha on re-entry');
      await hand.command('tick freeze status', /^Freeze Status: Game is frozen$/);
      await hand.command('tick freeze off', /^Game runs normally$/);
      await watch.command('tick freeze status', /^Freeze Status: Game runs normally$/);
      assert.equal(watcher?.updates, mainUpdates, 'Alpha freeze updates reached the main Carpet client');
      await hand.command('tick rate 5', /^Current tps is: 5\.0$/);
      await watch.command('tick rate', /^Current tps is: 20\.0$/);
      await hand.command('tick rate 20', /^Current tps is: 20\.0$/);
    } else {
      assert.equal(arrivals.frozen, true);
      // Clients before 1.20.5 word this translation differently.
      const running = hand.bot.registry.version['>=']('1.20.5') ? /^The game is running normally$/ : /^The game runs normally$/;
      await hand.command('tick unfreeze', running);
    }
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
    while (await watch.command('world list', /^● alpha · (?:stopped|running · \d+ online)$/) !== '● alpha · stopped') {
      assert.ok(performance.now() < deadline, 'Alpha did not stop within 30 s');
      await sleep(250);
    }
    await reconnect('12345', true);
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
