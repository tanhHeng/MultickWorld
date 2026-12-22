import { playArrival, playerLoaded } from '../bot.ts';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { mkdir, rm, writeFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_a', 'mw_b', 'mw_c', 'mw_d', 'mw_fake'];

const gone = /^mw_b is no longer in world w1$/;
const notFound = /^No entity was found$/;
const notPlayer = /^Only players can be teleported to another world$/;
const allWorldsOnly = /@A can only be used as the targets of \/tp with a player destination$/;
const allWorldsOptions = /@A does not take options$/;
const fakePlayer = /^mw_fake is a Carpet bot and cannot switch worlds$/;

interface Place {
  readonly dimension: string;
  readonly position: number[];
}

async function numbers(viewer: BotSession, name: string, tag: string): Promise<number[]> {
  const pattern = new RegExp(`^${name} has the following entity data: \\[(.+)\\]$`);
  return (await viewer.command(`data get entity ${name} ${tag}`, pattern)).match(pattern)![1]!.split(', ').map(parseFloat);
}

/** Reads `name` through `viewer`, which also proves that both are in the same world. */
async function place(viewer: BotSession, name: string): Promise<Place> {
  const pattern = new RegExp(`^${name} has the following entity data: "minecraft:(\\w+)"$`);
  const dimension = (await viewer.command(`data get entity ${name} Dimension`, pattern)).match(pattern)![1]!;
  return { dimension, position: await numbers(viewer, name, 'Pos') };
}

const isClose = (actual: number[], expected: number[], tolerance: number) =>
  actual.every((value, i) => Math.abs(value - expected[i]!) <= tolerance);
const isAt = (actual: Place, expected: Place, tolerance = 1) =>
  actual.dimension === expected.dimension && isClose(actual.position, expected.position, tolerance);

async function assertTogether(viewer: BotSession, mover: string, destination: string) {
  const [actual, expected] = [await place(viewer, mover), await place(viewer, destination)];
  assert.ok(isAt(actual, expected), `${mover} at ${JSON.stringify(actual)}, ${destination} at ${JSON.stringify(expected)}`);
}

interface CommandNode {
  readonly flags: { readonly command_node_type: number; readonly has_custom_suggestions: number };
  readonly children: number[];
  readonly extraNodeData?: { readonly name: string };
}

interface CommandTree {
  readonly nodes: CommandNode[];
  readonly rootIndex: number;
}

function child({ nodes }: CommandTree, parent: CommandNode, name: string): CommandNode {
  const found = parent.children.map(index => nodes[index]!).find(node => node.extraNodeData?.name === name);
  assert.ok(found, `The command tree has no ${name} under ${parent.extraNodeData?.name ?? 'the root'}`);
  return found;
}

const assertWorld = (session: BotSession, world: string) =>
  session.command(`world tp ${world}`, new RegExp(`^You are already in world ${world}$`));

async function writePack(directory: string, functions: Record<string, string[]> = {}) {
  await mkdir(resolve(directory, 'data/mw/functions'), { recursive: true });
  for (const [name, commands] of Object.entries(functions)) {
    await writeFile(resolve(directory, `data/mw/functions/${name}.mcfunction`), commands.join('\n'));
  }
  await writeFile(resolve(directory, 'pack.mcmeta'), JSON.stringify({ pack: { pack_format: 7, description: '' } }));
}

/** Moves a bot so that its saved position differs from every other bot's. */
const aside = ({ bot, command }: BotSession, offset: string) =>
  command(`tp @s ${offset}`, new RegExp(`^Teleported ${bot.username} to `));

export default async function crosstp(ctx: ScenarioContext): Promise<void> {
  const sessions: BotSession[] = [];
  const worlds = new Map<string, string>();
  const saved = new Map<string, Place>();
  async function connect(name: string) {
    const session = await ctx.connect(name);
    sessions.push(session);
    if (!worlds.has(name)) worlds.set(name, 'main');
    // Bots hover where they are put, so that positions can be compared.
    session.bot.physicsEnabled = false;
    return session;
  }
  /** Runs `send` and resolves once the clients have joined `world`; remembers their positions saved in the world they leave. */
  async function switching(movers: BotSession | BotSession[], world: string, send: () => unknown) {
    const bots = [movers].flat();
    for (const session of bots) {
      const name = session.bot.username;
      saved.set(`${name}@${worlds.get(name)}`, await place(session, name));
    }
    const signal = AbortSignal.timeout(30_000);
    const arrived = bots.map(({ bot }) => ctx.playSwitch ? playArrival(bot, world, 30_000)
      : Promise.all([once(bot._client, 'login', { signal }), once(bot._client, 'position', { signal })]));
    await Promise.all([...arrived, send()]);
    for (const { bot } of bots) {
      worlds.set(bot.username, world);
      playerLoaded(bot);
    }
  }
  const worldTp = (session: BotSession, world: string) =>
    switching(session, world, () => session.bot.chat(`/world tp ${world}`));
  const savedPlace = (name: string) => saved.get(`${name}@${worlds.get(name)}`);
  /** Also checks that the placement alone, at the saved position, would not have brought the mover there. */
  async function assertArrived(viewer: BotSession, mover: string, destination: string) {
    await assertTogether(viewer, mover, destination);
    const placement = savedPlace(mover);
    assert.ok(!placement || !isAt(placement, await place(viewer, destination)), `${mover} was saved next to ${destination}`);
  }

  const packs = resolve(dirname(ctx.logFile), '../world/datapacks');
  /** Data packs that main drops to end one hold each; without any, no hold lasts. */
  const holds = ctx.playSwitch ? ['hold1', 'hold2', 'hold3', 'hold4', 'hold5', 'hold6'] : [];
  async function drop(names: string[]) {
    for (const name of names) await rm(resolve(packs, name), { recursive: true, force: true });
    await ctx.consoleCommand('datapack list enabled', /data pack(?:s|\(s\)) enabled/);
  }

  try {
    const a = await connect('mw_a');
    let b = await connect('mw_b');
    const c = await connect('mw_c');
    const lines: string[] = [];
    a.bot.on('messagestr', line => { lines.push(line); });
    let tree: CommandTree | undefined;
    a.bot._client.on('declare_commands', packet => { tree = packet; });
    await a.command('defaultgamemode creative', /^The default game mode is now Creative Mode$/);
    await a.command('gamemode creative @a', /^Set mw_c's game mode to Creative Mode$/);
    if (ctx.playSwitch) {
      // This transport waits for no client reply. Instead, a function keeps a world's thread busy until main drops a data
      // pack: every world takes its packs from main's list.
      const count = (score: string) => `execute store result score ${score} mw run datapack list enabled`;
      await writePack(resolve(packs, 'mw'), {
        base: [count('base'), `scoreboard players remove base mw ${holds.length}`],
        hold: [count('before'), 'tellraw @s "holding"', 'execute if score before mw > base mw run function mw:wait',
          'tellraw @s "released"'],
        wait: [count('now'), 'execute if score now mw = before mw run function mw:wait'],
      });
      for (const name of holds) await writePack(resolve(packs, name));
      await ctx.consoleCommand('reload', /Reloaded resources for world main$/, 60_000);
      await a.command('scoreboard objectives add mw dummy', /^Created new objective \[mw\]$/);
    }
    // New worlds copy the default game mode.
    for (const world of ['w1', 'w2']) await a.command(`world create ${world}`, new RegExp(`^Created world ${world}$`), 30_000);
    await worldTp(b, 'w1');
    await b.command('execute in minecraft:the_nether run tp @s 8.5 100 8.5 90 30', /^Teleported mw_b to 8\.5/);

    // A's first visit places it at the overworld spawn, not in the nether.
    await switching(a, 'w1', () => a.command('tp mw_b', /^Teleported mw_a to mw_b$/, 30_000));
    await assertWorld(a, 'w1');
    assert.equal((await place(a, 'mw_a')).dimension, 'the_nether');
    await assertArrived(a, 'mw_a', 'mw_b');
    const rotation = await numbers(a, 'mw_a', 'Rotation');
    assert.ok(isClose(rotation, [90, 30], 1), `mw_a faces ${rotation}`);
    console.log('PASS 1: /tp <player> crossed worlds and dimensions');

    await aside(a, '~7 ~ ~');
    await worldTp(a, 'main');
    await switching(a, 'w1', () => a.command('teleport @s MW_B', /^Teleported mw_a to mw_b$/, 30_000));
    await assertArrived(a, 'mw_a', 'mw_b');
    console.log('PASS 2: /teleport <targets> <player> crossed worlds');

    await aside(a, '~7 ~ ~');
    await worldTp(a, 'main');
    await switching(c, 'w1', () => c.bot.chat('/wtp w1'));
    await assertWorld(c, 'w1');
    console.log('PASS 9: /wtp switched worlds');

    await a.command('tp mw_c mw_b', /^Teleported mw_c to mw_b$/);
    await assertTogether(b, 'mw_c', 'mw_b');
    await a.command('tp mw_c 0 100 0', notFound);
    await aside(c, '~ ~ ~7');
    await aside(a, '~20 ~ ~');
    await switching(c, 'main', () => a.command('tp mw_c mw_a', /^Teleported mw_c to mw_a$/, 30_000));
    await assertArrived(a, 'mw_c', 'mw_a');
    console.log('PASS 3: remote targets moved within their world and to the source');

    await a.command('summon cow ~ ~ ~ {Tags:["mw"],NoAI:1b}', /^Summoned new Cow$/);
    await a.command('tp @e[type=minecraft:cow] mw_b', notPlayer);
    await a.command('tp @e[type=!minecraft:item,distance=..5] mw_b', notPlayer);
    await a.command('execute if entity @e[type=minecraft:cow,tag=mw]', /^Test passed\W+count: 1$/i);
    await Promise.all([assertWorld(a, 'main'), assertWorld(c, 'main')]);
    console.log('PASS 4: a non-player target stopped the whole command');

    await aside(a, '~20 ~ ~');
    await a.command('tp mw_a mw_c', /^Teleported mw_a to mw_c$/);
    await assertTogether(a, 'mw_a', 'mw_c');
    await a.command('tp @s @e[type=minecraft:cow,tag=mw,limit=1]', /^Teleported mw_a to Cow$/);
    await a.command('tp mw_nobody', notFound);
    await a.command('tp mw_nobody mw_b', notFound);
    console.log('PASS 5: /tp within one world stayed vanilla');

    for (const misuse of ['tp @A[limit=1] mw_b', 'tp @A[limit=1] @A', 'tp @A[limit=1]', 'tp @s @A[limit=2]', 'give @A[limit=1] minecraft:stone',
      'give @A[name="]"] minecraft:stone', 'give @A[type=minecraft:cow] minecraft:stone', 'execute as @A[limit=2] run seed',
    ]) await a.command(misuse, allWorldsOptions);
    for (const selector of ['@a', '@A']) {
      await a.command(`give ${selector}[limit=abc] minecraft:stone`, /^Expected integer$/);
      await a.command(`give ${selector}[nope=1] minecraft:stone`, /^Unknown option 'nope'$/);
    }
    for (const misuse of ['give @A minecraft:stone', 'execute as @A run seed', 'tp @A', 'tp mw_b @A', 'tp @A @A',
      'tp @A @e[type=minecraft:cow,tag=mw,limit=1]']) await a.command(misuse, allWorldsOnly);
    await a.command('tp @A 0 100 0', /^Incorrect argument for command/);
    await ctx.consoleCommand('tp @A[limit=1]', allWorldsOptions);
    await a.command('say @Alex and @A, hi', /^\[mw_a\] @Alex and @A, hi$/);
    console.log('PASS 7: @A was rejected outside /tp targets');

    // The server is never asked: clients complete /tp from the command tree and the tab list.
    assert.ok(tree, 'mw_a received no command tree');
    const teleport = child(tree, tree.nodes[tree.rootIndex]!, 'teleport');
    const all = child(tree, teleport, '@A');
    const targets = child(tree, teleport, 'targets');
    assert.equal(all.flags.command_node_type, 1, '@A is not a literal');
    for (const argument of [targets, ...[teleport, targets, all].map(node => child(tree!, node, 'destination'))]) {
      assert.equal(argument.flags.has_custom_suggestions, 0, `${argument.extraNodeData!.name} asks the server`);
    }
    for (const name of ['mw_a', 'mw_b', 'mw_c']) assert.ok(a.bot.players[name], `${name} is not in the tab list`);
    console.log('PASS 8: clients can complete @A and players in other worlds');

    await switching([a, c], 'w1', () => a.command('tp @A mw_b', /^Teleported 3 entities to mw_b$/, 60_000));
    await assertArrived(b, 'mw_a', 'mw_b');
    await assertArrived(b, 'mw_c', 'mw_b');
    console.log('PASS 6: /tp @A gathered the players of both worlds');

    await aside(a, '~7 ~ ~');
    await aside(c, '~ ~ ~7');
    await worldTp(a, 'main');
    const carpet = (await a.command('carpet', /^Carpet Mod version: |^Unknown or incomplete command/)).startsWith('Carpet');
    if (carpet) {
      // Seed the offline UUID: an uncached name can resolve to a Mojang account.
      const left = a.waitForChat(/^mw_fake left the game$/);
      (await ctx.connect('mw_fake')).close();
      await left;
      await c.command('setblock ~ ~-1 ~ minecraft:stone', /^Changed the block at /);
      await c.command('player mw_fake spawn', /^mw_fake joined the game$/, 30_000);
      await a.command('tp mw_fake mw_a', fakePlayer);
      await c.command('tp mw_fake mw_a', fakePlayer);
      await c.command('execute as mw_fake run tp mw_a', fakePlayer);
      await c.command('execute as mw_fake run world tp main', fakePlayer);
      await assertTogether(c, 'mw_fake', 'mw_c');
      await aside(a, '~20 ~ ~');
      await switching([b, c], 'main', () => c.command('tp @A mw_a', /^Teleported 3 entities to mw_a$/, 60_000));
      await assertArrived(a, 'mw_b', 'mw_a');
      await assertArrived(a, 'mw_c', 'mw_a');
      await switching(a, 'w1', () => a.command('tp mw_a mw_fake', /^Teleported mw_a to mw_fake$/, 30_000));
      await assertArrived(a, 'mw_a', 'mw_fake');
      a.bot.chat('/player mw_fake kill');
      await Promise.all([worldTp(a, 'main'), worldTp(b, 'w1')]);
      console.log('PASS 11: fake players stayed in their world and served as destinations');
    } else {
      await worldTp(c, 'main');
      console.log('SKIP 11: Carpet is not installed');
    }

    const d = ctx.playSwitch ? await connect('mw_d') : undefined;
    if (d) {
      await worldTp(d, 'w1');
      await d.command('execute in minecraft:the_nether run tp @s 30.5 100 8.5', /^Teleported mw_d to 30\.5/);
      await d.command('scoreboard objectives add mw dummy', /^Created new objective \[mw\]$/);
      await d.command('gamerule maxCommandChainLength 2147483647', /^Gamerule maxCommandChainLength is now set to: 2147483647$/);
      d.bot.chat('/function mw:base');
    }
    /** Resolves once a command from `holder` occupies the thread of its world; the result ends that. */
    async function hold({ bot, waitForChat }: BotSession): Promise<() => Promise<void>> {
      const held = waitForChat(/^holding$/, 30_000);
      bot.chat('/function mw:hold');
      await held;
      let ended = false;
      bot.on('messagestr', line => { if (line === 'released') ended = true; });
      return async () => {
        assert.ok(!ended, 'The world went on before its release');
        await drop([holds.pop()!]);
      };
    }
    /** Has A in main send a /tp and proves that it accepted its one target; a refusal or "not found" leaves 0. */
    async function assertAccepted(command: string) {
      a.bot.chat('/scoreboard players set accepted mw 0');
      a.bot.chat(`/execute store result score accepted mw run ${command}`);
      await a.command('scoreboard players get accepted mw', /^accepted has 1 \[mw\]$/);
    }
    /** Has A in main send C to B in w1 and holds C's arrival back until `during` is done. */
    const held = (during: () => Promise<unknown>) => switching(c, 'w1', async () => {
      const { socket } = c.bot._client;
      let arrived = false;
      c.bot._client.once('login', () => { arrived = true; });
      let release: () => unknown;
      if (d) {
        release = await hold(d);
        await assertAccepted('tp mw_c mw_b');
      } else {
        // C stays between worlds until its client acknowledges the protocol switch.
        socket.cork();
        release = () => socket.uncork();
        a.bot.chat('/tp mw_c mw_b');
      }
      // Each reply takes a round trip; the move starts in the next server task.
      while (!notFound.test(await a.command('data get entity mw_c Pos', /^No entity was found$|^mw_c has /)));
      await during();
      assert.ok(!arrived, 'mw_c arrived too early for this check');
      await release();
    });

    const told = Promise.all([a.waitForChat(gone, 60_000), c.waitForChat(gone, 60_000)]);
    told.catch(() => {});
    await held(async () => {
      if (!d) return worldTp(b, 'main');
      await assertAccepted('tp mw_b mw_d');
      const ended = once(b.bot, 'end');
      b.close();
      await ended;
    });
    await told;
    // By C's reply w1 has run the queued teleport of B, and by A's main has reported it.
    await assertWorld(c, 'w1');
    await assertWorld(a, 'main');
    assert.ok(!lines.includes('Teleported mw_b to mw_d'), 'A player whose connection had closed was teleported');
    if (d) b = await connect('mw_b');
    else await worldTp(b, 'w1');
    assert.ok(isAt(await place(c, 'mw_c'), savedPlace('mw_c')!, 0.01), 'mw_c left its saved position');
    console.log('PASS 10: the mover kept its saved position after the destination left');

    const teleported = 'Teleported mw_c to mw_b';
    const replies = () => lines.filter(line => line.includes(teleported));
    async function assertRepliedOnce() {
      const deadline = performance.now() + 30_000;
      while (!replies().length && performance.now() < deadline) await sleep(50);
      // A second copy would follow within a tick.
      await sleep(500);
      assert.deepEqual(replies(), [teleported]);
      await assertArrived(b, 'mw_c', 'mw_b');
    }
    async function reset() {
      await aside(c, '~ ~ ~7');
      await worldTp(c, 'main');
      lines.length = 0;
    }
    await reset();
    await held(() => worldTp(a, 'w2'));
    await assertRepliedOnce();
    await assertWorld(a, 'w2');
    await worldTp(a, 'main');
    await reset();
    await held(async () => {
      await worldTp(a, 'w2');
      await worldTp(a, 'main');
    });
    await assertRepliedOnce();
    console.log('PASS 12: a sender who switched worlds, or also came back, got one reply');
    await reset();

    if (d) {
      const before = await place(b, 'mw_b');
      await switching(b, 'main', async () => {
        // /world tp starts the move in a task of its own. B's hold makes that task wait, so the /tp is accepted before the
        // move and then queues behind its start, ahead of the task that detaches B.
        const releaseFirst = await hold(d);
        b.bot.chat('/world tp main');
        const second = hold(b);
        second.catch(() => {});
        await sleep(200);
        await releaseFirst();
        const releaseSecond = await second;
        await assertAccepted('tp mw_b mw_d');
        await releaseSecond();
      });
      await worldTp(b, 'w1');
      assert.ok(isAt(await place(b, 'mw_b'), before, 0.01), 'A player switching worlds was teleported');
      if (carpet) {
        // Unlike B's client, the shadow falls.
        await b.command('setblock ~ ~-1 ~ minecraft:stone', /^Changed the block at /);
        // The shadow takes over B's UUID after the command has accepted B.
        b.bot.on('error', () => {});
        const ended = Promise.withResolvers<void>();
        b.bot.once('end', () => ended.resolve());
        const release = await hold(d);
        b.bot.chat('/player mw_b shadow');
        // Were the /tp to overtake the shadow, B would leave w1 and fail the checks below.
        await sleep(200);
        await assertAccepted('tp mw_b mw_a');
        await release();
        await ended.promise;
        const shadow = await place(d, 'mw_b');
        assert.ok(isAt(shadow, before), `The shadow went from ${JSON.stringify(before)} to ${JSON.stringify(shadow)}`);
      }
      await sleep(500);
      assert.ok(!lines.some(line => line.includes('Teleported mw_b')), 'A target that could not move counted as arrived');
      console.log(`PASS 13: a player switching worlds${carpet ? ' and a shadow' : ''} stayed untouched`);
      console.log('NOTE: this transport gives no hold on a sender between worlds; the other one covers it');
    } else {
      const client = a.bot._client;
      const leaving = once(client, 'start_configuration', { signal: AbortSignal.timeout(30_000) });
      let crossing: Promise<void> | undefined;
      await held(async () => {
        client.prependOnceListener('start_configuration', () => { client.socket.cork(); });
        crossing = worldTp(a, 'w2');
        await leaving;
      });
      // C has landed once w1 answers; main then reports before it answers the console.
      await place(b, 'mw_c');
      await ctx.consoleCommand('seed', /Seed: /);
      await sleep(200);
      assert.deepEqual(replies(), []);
      client.socket.uncork();
      await crossing;
      await assertRepliedOnce();
      await worldTp(a, 'main');
      console.log('PASS 13: a sender between worlds got one reply after arriving');

      await reset();
      const fallback = c.waitForChat(/^World w1 is no longer running$/, 60_000);
      await held(() => switching(b, 'main', () => a.command('world delete w1', /^Deleted world w1$/, 30_000)));
      await fallback;
      await assertWorld(c, 'main');
      assert.deepEqual(replies(), [], 'A stopped destination counted as an arrival');
      console.log('PASS 14: a mover whose destination stopped fell back to main');
    }
  } finally {
    // A failed check can leave a hold active or queued, and its world could not stop.
    if (holds.length) await drop(holds).catch((error: unknown) => { console.error('Could not end the holds:', error); });
    for (const session of sessions) session.close();
  }
}
