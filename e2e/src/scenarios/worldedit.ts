import assert from 'node:assert/strict';
import { once } from 'node:events';
import { readFile } from 'node:fs/promises';
import { setTimeout as sleep } from 'node:timers/promises';
import { playArrival, playerLoaded } from '../bot.ts';
import type { ScenarioContext } from '../types.ts';

export const users = ['mw_edit'];
export const systemProperties = { idleStopSeconds: '5' };

export default async function worldedit(ctx: ScenarioContext): Promise<void> {
  const { bot, command, waitForChat, close } = await ctx.connect(users[0]!);
  bot.on('messagestr', line => console.log(line));
  async function move(world: string) {
    const signal = AbortSignal.timeout(60_000);
    const arrived = ctx.playSwitch ? playArrival(bot, world, 60_000)
      : Promise.all([once(bot._client, 'login', { signal }), once(bot._client, 'position', { signal })]);
    bot.chat(`/world tp ${world}`);
    await arrived;
    playerLoaded(bot);
    await command('tp @s 8.5 220 8.5', /Teleported/);
    const deadline = Date.now() + 10_000;
    while (true) {
      const reply = await command('setblock 8 219 8 stone', /Changed the block|Could not set|That position is not loaded/);
      if (!reply.includes('not loaded')) break;
      assert.ok(Date.now() < deadline, `Target chunk did not load in ${world}`);
      await sleep(100);
    }
    await command('tp @s 8.5 220 8.5', /Teleported/);
  }
  const first = /First position set/i;
  const second = /Second position set/i;
  try {
    await command('world create alpha 12345', /Created world alpha/, 60_000);
    await move('alpha');
    await command('/pos1 0,208,0', first);
    await command('/pos2 15,215,15', second);
    await command('/set glass', /Operation completed/);
    await command('execute if block 0 208 0 glass run say alpha-edited', /alpha-edited/);
    await command('/setbiome nether_wastes', /Biomes were changed/);
    await move('main');
    await command('setblock 9 220 8 stone', /Changed the block/);
    await command('item replace entity @s weapon.mainhand with wooden_axe', /Replaced/);
    const deadline = Date.now() + 30_000;
    // /world list reports stopped before the child finishes saving and firing lifecycle events.
    while (!(await readFile(ctx.logFile, 'utf8')).includes('World alpha stopped')) {
      assert.ok(Date.now() < deadline, 'Alpha did not stop');
      await sleep(500);
    }

    const block = bot.blockAt(bot.entity.position.floored().offset(1, 0, 0));
    assert.equal(block?.name, 'stone');
    await Promise.all([waitForChat(second), bot.activateBlock(block!)]);
    await command('/pos1 9,220,8', first);
    await command('/set gold_block', /Operation completed/);
    await command('execute if block 9 220 8 gold_block run say main-edited', /main-edited/);

    await move('alpha');
    await command('/pos1 4,212,4', first);
    await command('/pos2 11,215,11', second);
    await command('biomeinfo', /nether[ _]wastes/i);
  } finally {
    close();
    assert.doesNotMatch(await readFile(ctx.logFile, 'utf8'), /Currently invalid|Failed to save chunk/i);
  }
}
