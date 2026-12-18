import assert from 'node:assert/strict';
import { once } from 'node:events';
import { readFile } from 'node:fs/promises';
import { setTimeout as sleep } from 'node:timers/promises';
import { playArrival, playerLoaded } from '../bot.ts';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = [];

async function move(ctx: ScenarioContext, { bot }: BotSession, world: string) {
  const signal = AbortSignal.timeout(30_000);
  const arrived = ctx.playSwitch ? playArrival(bot, world, 30_000)
    : Promise.all([once(bot._client, 'login', { signal }), once(bot._client, 'position', { signal })]);
  bot.chat(`/world tp ${world}`);
  await arrived;
  playerLoaded(bot);
}

async function stop(ctx: ScenarioContext) {
  const timeout = sleep(60_000, 'timeout', { ref: false });
  await ctx.consoleCommand('stop', /Stopping (?:the )?server/i);
  const exit = await Promise.race([ctx.exited, timeout]);
  console.log(`Server exit within 60 s: ${exit}`);
  const log = await readFile(ctx.logFile, 'utf8');
  assert.doesNotMatch(log, /Timed out waiting for the LuckPerms worker thread pool/);
  assert.equal(log.match(/Successfully enabled/g)?.length ?? 0, 1, 'Expected exactly one LuckPerms enable');
  assert.equal(exit, 0);
}

export default async function luckperms(ctx: ScenarioContext): Promise<void> {
  const player = await ctx.connect('mw_lp');
  player.bot.on('kicked', reason => console.log('mw_lp kicked:', reason));
  player.bot.on('messagestr', message => {
    if (/permission to use|Unknown or incomplete command/.test(message)) console.log(message);
  });
  const grant = async (node: string) => {
    const permission = `luckperms.user.${node}`;
    await ctx.consoleCommand(`lp user mw_lp permission set ${permission} true`,
      new RegExp(`Set ${permission.replaceAll('.', '\\.')} to true for mw_lp`));
  };
  // LuckPerms sends several packets asynchronously. Finish the reply before switching protocols.
  const info = async (where: string) => {
    const [header] = await Promise.all([
      player.command('lp user mw_lp info', /User Info: mw_lp/),
      player.waitForChat(/Meta:/),
    ]);
    console.log(`${where}:`, header);
    assert.match(header, /Status: Online/);
    // LuckPerms 5.5.21's CommandManager ignores player commands within 500 ms of each other.
    await sleep(550);
  };
  try {
    // LuckPerms stores permissions outside the save, so clear grants from earlier runs.
    await ctx.consoleCommand('lp user mw_lp permission clear', /mw_lp's permissions were cleared/);
    await grant('info');
    await ctx.consoleCommand('world create alpha 12345', /Created world alpha/, 60_000);
    await info('Main');
    await move(ctx, player, 'alpha');
    await info('Alpha');
    await grant('permission.info');
    console.log('Alpha:', await player.command('lp user mw_lp permission info', /mw_lp's Permissions/));

    // StandardUserManager expires usage after 2 minutes in 5.5.21, 1 minute on older pins.
    // AbstractUserManager schedules UserHousekeeper every 30 seconds. Allow a full sweep after expiry.
    await sleep(ctx.mc === '1.21.11' ? 151_000 : 91_000);
    await grant('parent.info');
    const [parents] = await Promise.all([
      player.command('lp user mw_lp parent info', /mw_lp's Parents/),
      player.waitForChat(/\bdefault\b/),
    ]);
    console.log('Alpha after housekeeping:', parents);
    await sleep(550);
    await move(ctx, player, 'main');
    await info('Back in main');
    await ctx.consoleCommand('world delete alpha', /Deleted world alpha/, 60_000);
    await info('After deletion');
  } finally {
    player.close();
    await stop(ctx);
  }
}
