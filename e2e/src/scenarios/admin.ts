import { playArrival, playerLoaded } from '../bot.ts';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { readFile } from 'node:fs/promises';
import { setTimeout as sleep } from 'node:timers/promises';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_admin', 'mw_other'];

const gameTime = /^The time is \d+$/;
const denied = /^Unknown or incomplete command/;

async function waitForLog(latest: string, pattern: RegExp): Promise<void> {
  const deadline = performance.now() + 20_000;
  while (!pattern.test(await readFile(latest, 'utf8'))) {
    assert.ok(performance.now() < deadline, `Server log did not contain ${pattern}`);
    await sleep(100);
  }
}

async function ban(ctx: ScenarioContext, operator: BotSession, target: BotSession, name: string, disconnect: RegExp): Promise<void> {
  // The logged disconnect reason races the client closing first, and a Windows TCP reset can hide the kick packet.
  // Require the disconnect in the expected world, then prove the ban by main's login rejection, logged before sending.
  const { bot } = target;
  bot.on('error', () => {});
  const ended = Promise.withResolvers<string>();
  bot.once('end', ended.resolve);
  try {
    await Promise.all([
      Promise.race([
        ended.promise,
        sleep(10_000, undefined, { ref: false }).then(() => { throw new Error(`${name} did not disconnect within 10 s`); }),
      ]),
      operator.command(`ban ${name}`, new RegExp(`^Banned ${name}:`)),
    ]);
    await waitForLog(ctx.logFile, disconnect);
    await assert.rejects(ctx.connect(name));
    const profile = ctx.playSwitch ? `.*GameProfile.*\\bname=${name}\\b.*` : name;
    await waitForLog(ctx.logFile, new RegExp(`Disconnecting ${profile} \\(.*\\): You are banned from this server`));
  } finally {
    bot.removeListener('end', ended.resolve);
  }
}

export default async function admin(ctx: ScenarioContext): Promise<void> {
  const latest = ctx.logFile;
  let operator = await ctx.connect('mw_admin');
  let other: BotSession | undefined;
  try {
    other = await ctx.connect('mw_other');
    const enabledPacks = operator.bot.registry.version['>=']('1.20')
      ? /^There are \d+ data pack\(s\) enabled: .*\bvanilla\b/
      : /^There are \d+ data packs enabled: .*\bvanilla\b/;
    const packs = await operator.command('datapack list', enabledPacks);
    await operator.command('world create alpha', /^Created world alpha$/, 30_000);
    const client = operator.bot._client;
    const arrived = ctx.playSwitch ? playArrival(operator.bot, 'alpha', 30_000)
      : once(client, 'start_configuration', { signal: AbortSignal.timeout(30_000) })
        .then(() => once(client, 'position', { signal: AbortSignal.timeout(30_000) }));
    operator.bot.chat('/world tp alpha');
    await arrived;
    playerLoaded(operator.bot);
    await operator.command('world tp alpha', /^You are already in world alpha$/);

    await operator.command('deop mw_other', /^Made mw_other no longer a server operator$/);
    await other.command('time query gametime', denied);
    await operator.command('op mw_other', /^Made mw_other a server operator$/);
    await other.command('time query gametime', gameTime);
    await ban(ctx, operator, other, 'mw_other', /\[Server thread\/INFO\].* mw_other lost connection: /);
    await operator.command('pardon mw_other', /^Unbanned mw_other$/);
    other = await ctx.connect('mw_other');
    console.log('Alpha deopped, opped, banned, and pardoned the player in main');

    await other.command('deop mw_admin', /^Made mw_admin no longer a server operator$/);
    await operator.command('time query gametime', denied);
    await other.command('op mw_admin', /^Made mw_admin a server operator$/);
    await operator.command('time query gametime', gameTime);
    await ban(ctx, other, operator, 'mw_admin', /\[World alpha\/INFO\].* mw_admin lost connection: /);
    await other.command('pardon mw_admin', /^Unbanned mw_admin$/);
    operator = await ctx.connect('mw_admin');
    await operator.command('world tp alpha', /^You are already in world alpha$/);
    console.log('Main updated permissions and kicked the player in alpha; relog returned to alpha');

    await operator.command('reload', /^Reloading!$/);
    await waitForLog(latest, /\[Server thread\/INFO\].*Reloaded resources for world main/);
    await waitForLog(latest, /\[World alpha\/INFO\].*Reloaded resources for world alpha/);
    assert.equal(await operator.command('datapack list', enabledPacks), packs);
    console.log('Alpha /reload completed in main and alpha; /datapack list matched main');
  } finally {
    operator.close();
    other?.close();
  }
}
