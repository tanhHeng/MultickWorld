import { playArrival, playerLoaded } from '../bot.ts';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { readFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import type { BotSession, ScenarioContext } from '../types.ts';

const worlds = ['main', 'alpha', 'beta'];
export const users = worlds.map(world => `mw_${world}`);
const granted = ['minecraft:story/root', 'minecraft:story/mine_stone', 'minecraft:story/iron_tools'];
const predicate = granted.map(id => `${id}=true`).join(',');

type Progress = { criteria: Record<string, string>; done: boolean };

async function save(session: BotSession, path: string) {
  await session.command('save-all flush', /^Saved the game$/, 30_000);
  const { DataVersion, ...entries } = JSON.parse(await readFile(path, 'utf8'));
  const progress: Record<string, Progress> = entries;
  for (const id of granted) {
    assert.ok(progress[id]?.done, `${path}: missing ${id}`);
    assert.ok(Object.keys(progress[id].criteria).length > 0, `${path}: no dates for ${id}`);
  }
  return progress;
}

async function checkGranted(session: BotSession) {
  const reply = await session.command(`execute if entity @s[advancements={${predicate}}]`, /^Test (passed|failed)/);
  assert.match(reply, /^Test passed/, `${session.bot.username}: lost advancements`);
}

export default async function advancements(ctx: ScenarioContext): Promise<void> {
  const sessions: BotSession[] = [];
  const before: { path: string; progress: Record<string, Progress> }[] = [];
  try {
    for (const [index, world] of worlds.entries()) {
      const session = await ctx.connect(users[index]);
      sessions.push(session);
      const { bot } = session;
      if (world !== 'main') {
        await session.command(`world create ${world}`, new RegExp(`^Created world ${world}$`), 30_000);
        await Promise.all([
          ctx.playSwitch ? playArrival(bot, world, 30_000) : undefined,
          session.command(`world tp ${world}`, new RegExp(`^${bot.username} moved to world ${world}$`), 30_000),
        ]);
        playerLoaded(bot);
        await session.command(`world tp ${world}`, new RegExp(`^You are already in world ${world}$`));
      }
      await session.command('advancement grant @s everything', /^Granted \d+ advancements to /, 30_000);
      await checkGranted(session);
      const root = world === 'main' ? 'world' : `world/worlds/${world}`;
      const path = resolve(ctx.logFile, '../..', root, 'advancements', `${bot.player.uuid}.json`);
      before.push({ path, progress: await save(session, path) });
    }

    for (let round = 1; round <= 5; round++) {
      // Vanilla sends each client the recipe list only after reloading player advancements.
      const reloaded = sessions.map(({ bot }) =>
        once(bot._client, 'declare_recipes', { signal: AbortSignal.timeout(30_000) }).catch(error => {
          throw new Error(`${bot.username}: reload ${round} did not deliver recipes`, { cause: error });
        }));
      await Promise.all([...reloaded, sessions[0].command('reload', /^Reloading!$/)]);
      await Promise.all(sessions.map(checkGranted));
      console.log(`Reload ${round}: advancements retained in ${worlds.join(', ')}`);
    }

    await Promise.all(sessions.map(async (session, index) => {
      const { path, progress } = before[index];
      assert.deepEqual(await save(session, path), progress, `${worlds[index]}: saved advancements changed`);
    }));
  } finally {
    for (const session of sessions) session.close();
  }
}
