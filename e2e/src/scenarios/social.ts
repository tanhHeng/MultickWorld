import { playArrival, playerLoaded } from '../bot.ts';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { setTimeout as sleep } from 'node:timers/promises';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_a', 'mw_b', 'mw_c'] as const;
const [alice, bob, carol] = users;

interface Observer {
  session: BotSession;
  lines: string[];
}

function observe(session: BotSession): Observer {
  const lines: string[] = [];
  session.bot.on('messagestr', line => { lines.push(line); });
  return { session, lines };
}

async function until(predicate: () => boolean, message: string, timeout = 5_000) {
  const deadline = performance.now() + timeout;
  while (!predicate()) {
    assert.ok(performance.now() < deadline, message);
    await sleep(20);
  }
}

async function onceEach(line: string, observers: readonly Observer[], timeout = 5_000) {
  await Promise.all(observers.map(async ({ session, lines }) => {
    const start = lines.length;
    const label = `${session.bot.username}: ${line}`;
    await until(() => lines.includes(line, start), `Missing ${label}`, timeout);
    await sleep(1_000);
    assert.equal(lines.slice(start).filter(message => message === line).length, 1, `Repeated ${label}`);
  }));
}

async function move(ctx: ScenarioContext, session: BotSession, world: string) {
  if (ctx.playSwitch) {
    const arrived = playArrival(session.bot, world, 15_000);
    session.bot.chat(`/world tp ${world}`);
    return arrived;
  }
  const { _client: client } = session.bot;
  const socket = client.socket;
  const signal = AbortSignal.timeout(15_000);
  const arrived = Promise.all([once(client, 'login', { signal }), once(client, 'position', { signal })]);
  session.bot.chat(`/world tp ${world}`);
  await arrived;
  assert.equal(client.socket, socket);
  playerLoaded(session.bot);
}

export default async function social(ctx: ScenarioContext): Promise<void> {
  const a = observe(await ctx.connect(alice));
  let bobSession: BotSession | undefined;
  let c: BotSession | undefined;
  try {
    bobSession = await ctx.connect(bob);
    const b = observe(bobSession);
    const both = [a, b];
    const tabsMatch = () => a.session.bot.players[bob] !== undefined && b.session.bot.players[alice] !== undefined;
    await b.session.command('world create alpha', /^Created world alpha$/, 30_000);
    const starts = both.map(watch => watch.lines.length);
    await Promise.all([onceEach('mw_b moved to world alpha', both, 15_000), move(ctx, b.session, 'alpha')]);
    for (const [i, watch] of both.entries()) {
      const lines = watch.lines.slice(starts[i]);
      assert.ok(!lines.includes('mw_b left the game') && !lines.includes('mw_b joined the game'),
        `${watch.session.bot.username} saw a join or leave during the move`);
    }

    for (const [sender, recipient, input, expected] of [
      [a, b, 'hello from main', '<mw_a> hello from main'],
      [b, a, 'hello from alpha', '<mw_b> hello from alpha'],
      [a, b, '/say x', '[mw_a] x'],
      [b, a, '/me waves', '* mw_b waves'],
    ] as const) {
      const relayed = onceEach(expected, [recipient]);
      sender.session.bot.chat(input);
      await relayed;
    }
    console.log('Move announcement and four decorated cross-world chat messages arrived exactly once');

    await until(tabsMatch, 'The tabs did not include both players after the move');
    await sleep(3_000);
    assert.ok(tabsMatch(), 'A foreign tab entry disappeared');
    b.session.bot.chat('/gamemode spectator mw_b');
    await until(() => a.session.bot.players[bob]?.gamemode === 3, 'Main did not receive alpha’s spectator update');

    const [joined] = await Promise.all([ctx.connect(carol).then(session => c = session), onceEach('mw_c joined the game', both)]);
    await joined.command('world tp main', /^You are already in world main$/);
    await until(() => both.every(watch => watch.session.bot.players[carol] !== undefined), 'Carol did not appear in both tabs');
    const left = onceEach('mw_c left the game', both);
    joined.close();
    c = undefined;
    await Promise.all([left, until(() => both.every(watch => watch.session.bot.players[carol] === undefined), 'Carol remained in a tab')]);
    console.log('Both tabs tracked Carol’s join and leave; spectator mode crossed worlds');

    for (const destination of ['main', 'alpha']) {
      await move(ctx, b.session, destination);
      await until(tabsMatch, `The tabs did not include both players after arrival in ${destination}`);
    }

    const interrupted = onceEach('mw_b left the game', [a]);
    b.session.bot.chat('/world tp main');
    b.session.close();
    bobSession = undefined;
    await Promise.all([interrupted, until(() => a.session.bot.players[bob] === undefined, 'Bob remained in the tab after disconnecting')]);
    const [, rejoined] = await Promise.all([
      onceEach('mw_b joined the game', [a]), ctx.connect(bob).then(session => bobSession = session),
    ]);
    console.log('Both tabs survived two more moves; Bob left once and could reconnect after interrupting a move');

    if (ctx.playSwitch) {
      console.log('Skipping in-flight duplicate login on <1.20.2: no configuration phase');
      return;
    }

    const { bot } = rejoined;
    const client = bot._client;
    const signal = AbortSignal.timeout(10_000);
    const destinationConfig = new Promise<void>((resolve, reject) => {
      signal.addEventListener('abort', () => reject(signal.reason), { once: true });
      // Runs right after minecraft-protocol's own start_configuration listener; withholding its finish_configuration
      // reply keeps the destination's join task pending, so the connection stays in configuration.
      client.once('start_configuration', () => {
        client.removeAllListeners('finish_configuration');
        client.once('finish_configuration', () => resolve());
      });
    });
    bot.chat('/world tp main');
    await destinationConfig;
    await until(() => a.session.bot.players[bob] === undefined, 'Bob remained listed while in transit');
    if (ctx.proxy) {
      await assert.rejects(ctx.connect(bob), /before spawn/);
      console.log('Velocity rejected the duplicate login of the moving Bob');
      return;
    }
    // A Windows TCP reset can hide the kick packet; the session ending with one left and one joined message is the result.
    const ended = Promise.withResolvers<void>();
    bot.once('end', () => ended.resolve());
    signal.addEventListener('abort', () => ended.reject(new Error('Duplicate login did not end the moving session')));
    bot.on('error', () => {});
    await Promise.all([
      ended.promise, onceEach('mw_b left the game', [a]), onceEach('mw_b joined the game', [a]),
      ctx.connect(bob).then(session => bobSession = session),
    ]);
    console.log('Duplicate login replaced Bob while the destination held his connection in configuration');
  } finally {
    c?.close();
    bobSession?.close();
    a.session.close();
  }
}
