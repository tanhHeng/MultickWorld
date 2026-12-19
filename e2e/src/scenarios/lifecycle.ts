import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { setTimeout as sleep } from 'node:timers/promises';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_life'];
export const systemProperties = { idleStopSeconds: '10' };

const gameTime = /^The time is \d+$/;
const listRow = /^● [a-z0-9_-]+ · (?:stopped|running · \d+ online)$/;

async function worldList(session: BotSession): Promise<string[]> {
  const lines: string[] = [];
  const collect = (line: string): void => { if (listRow.test(line)) lines.push(line); };
  session.bot.on('messagestr', collect);
  try {
    session.bot.chat('/world list');
    // This command's reply comes after all the lines from /world list on the same connection.
    await session.command('time query gametime', gameTime);
    return lines;
  } finally {
    session.bot.removeListener('messagestr', collect);
  }
}

async function createAlpha(session: BotSession): Promise<number> {
  const sent: number[] = [];
  const latencies: number[] = [];
  const drained = Promise.withResolvers<void>();
  let createdAt = 0;
  let repliesBeforeCreation = 0;
  const observe = (line: string): void => {
    if (line === 'Created world alpha') {
      createdAt = performance.now();
      repliesBeforeCreation = latencies.length;
    } else if (gameTime.test(line)) {
      const sentAt = sent.shift();
      if (sentAt === undefined) return;
      latencies.push(performance.now() - sentAt);
    }
    if (createdAt !== 0 && sent.length === 0) drained.resolve();
  };
  const probe = (): void => {
    if (createdAt !== 0) return;
    sent.push(performance.now());
    session.bot.chat('/time query gametime');
  };
  session.bot.on('messagestr', observe);
  const startedAt = performance.now();
  const created = session.waitForChat(/^(?:Created world alpha|World alpha failed to start: .*)$/, 30_000).then(line => {
    assert.equal(line, 'Created world alpha');
  });
  const interval = setInterval(probe, 250);
  try {
    await Promise.all([session.command('world create alpha 12345', /^Creating world alpha\.\.\.$/).then(probe), created]);
    clearInterval(interval);
    assert.equal(await Promise.race([drained.promise.then(() => true), sleep(1_000, false, { ref: false })]), true,
      'A game-time query did not reply during startup');
    assert.ok(repliesBeforeCreation >= 3, `Only ${repliesBeforeCreation} game-time replies before alpha was created`);
    assert.ok(latencies.every(ms => ms <= 1_000), `Game-time reply latencies: ${latencies.map(Math.round).join(', ')} ms`);
    console.log(`Created world alpha in ${Math.round(createdAt - startedAt)} ms; ${repliesBeforeCreation} game-time replies before creation, max ${Math.round(Math.max(...latencies))} ms`);
    return createdAt;
  } finally {
    clearInterval(interval);
    session.bot.removeListener('messagestr', observe);
  }
}

export default async function lifecycle(ctx: ScenarioContext): Promise<void> {
  const session = await ctx.connect(users[0]!);
  try {
    assert.deepEqual(await worldList(session), ['● main · running · 1 online']);
    const createdAt = await createAlpha(session);
    assert.deepEqual(await worldList(session), ['● main · running · 1 online', '● alpha · running · 0 online']);
    await session.command('world create alpha', /^World alpha already exists$/);
    await session.command('world create Bad', /^Invalid world name 'Bad': use 1-32 characters of a-z, 0-9, _ and -$/);
    await session.command('world delete main', /^World main cannot be deleted$/);
    await session.command('world delete nope', /^World nope does not exist$/);

    let idleMs: number;
    while (true) {
      const stopped = (await worldList(session)).includes('● alpha · stopped');
      idleMs = performance.now() - createdAt;
      assert.ok(idleMs <= 30_000, 'Alpha did not stop within 30 s');
      if (stopped) break;
      await sleep(250);
    }
    assert.ok(idleMs >= 10_000, `Alpha stopped after only ${Math.round(idleMs)} ms`);
    console.log(`● alpha · stopped after ${Math.round(idleMs)} ms`);

    session.bot.chat('/world create beta');
    console.log(await session.command('world delete beta', /^Deleted world beta$/, 30_000));
    assert.deepEqual(await worldList(session), ['● main · running · 1 online', '● alpha · stopped']);
    console.log(await session.command('world delete alpha', /^Deleted world alpha$/));
    console.log(await session.command('world create gamma', /^Created world gamma$/, 30_000));
    assert.deepEqual(await worldList(session), ['● main · running · 1 online', '● gamma · running · 0 online']);
    // ViaFabric tears down the JVM-wide ViaVersion manager on halt; three child stops must leave it running.
    assert.doesNotMatch(await readFile(ctx.logFile, 'utf8'), /ViaVersion has been disabled/);
  } finally {
    session.close();
  }
}
