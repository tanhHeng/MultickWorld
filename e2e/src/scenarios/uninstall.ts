import { playArrival } from '../bot.ts';
import assert from 'node:assert/strict';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_uninstall'];

const seedPattern = /^Seed: \[(-?\d+)\]$/;
const seed = async (session: BotSession) => (await session.command('seed', seedPattern)).match(seedPattern)![1]!;

// D30: the save keeps working after the mod is removed, and a child save opens on its own.
export default async function uninstall(ctx: ScenarioContext): Promise<void> {
  let session = await ctx.connect('mw_uninstall');
  let mainSeed: string;
  try {
    mainSeed = await seed(session);
    assert.notEqual(mainSeed, '12345', 'main and alpha need distinct seeds');
    await session.command('world create alpha 12345', /^Created world alpha$/, 30_000);
    await Promise.all([
      ctx.playSwitch ? playArrival(session.bot, 'alpha', 30_000) : undefined,
      session.command('world tp alpha', /^mw_uninstall moved to world alpha$/, 30_000),
    ]);
    assert.equal(await seed(session), '12345');
  } finally {
    session.close();
  }
  console.log('Created alpha and moved into it with the mod installed');

  await ctx.relaunchWithoutMod();
  session = await ctx.connect('mw_uninstall');
  try {
    assert.equal(await seed(session), mainSeed);
    await session.command('world list', /^Unknown or incomplete command/);
  } finally {
    session.close();
  }
  console.log('Without the mod, the save loaded and the player joined main');

  await ctx.relaunchWithoutMod({ universe: 'world/worlds', world: 'alpha' });
  session = await ctx.connect('mw_uninstall');
  try {
    assert.equal(await seed(session), '12345');
  } finally {
    session.close();
  }
  console.log('Without the mod, the alpha save opened on its own');
}
