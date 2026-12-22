import assert from 'node:assert/strict';
import { createBot, type Bot } from 'mineflayer';
import type { BotSession } from './types.ts';

/** Ends the client's loading screen after a play login; servers before 1.21.4 have no such packet. */
export function playerLoaded(bot: Bot): void {
  if (bot.registry.version['>=']('1.21.4')) bot._client.write('player_loaded', {});
}

export async function playArrival(bot: Bot, destination: string, timeoutMs: number, oldId = bot.entity.id): Promise<void> {
  const client = bot._client;
  const socket = client.socket;
  const step = `${bot.username} switching to ${destination}`;
  const arrived = Promise.withResolvers<void>();
  let expected = 'login';
  let newId: number | undefined;
  // One socket read can contain the entire sequence. Ignore source position corrections before Login.
  const packet = (data: { entityId: number }, meta: { name: string }) => {
    if (meta.name === 'login') {
      if (newId !== undefined) arrived.reject(new Error(`${step}: repeated login`));
      newId = data.entityId;
      expected = 'respawn';
    } else if (meta.name === 'respawn' && expected === 'respawn') {
      expected = 'position';
    } else if (meta.name === 'position' && expected === 'position') {
      arrived.resolve();
    }
  };
  const disconnected = () => arrived.reject(new Error(`${step}: disconnected before ${expected}`));
  const timeout = setTimeout(() => arrived.reject(new Error(`${step}: missing ${expected}`)), timeoutMs);
  client.on('packet', packet);
  bot.once('end', disconnected);
  bot.once('kicked', disconnected);
  try {
    await arrived.promise;
    assert.equal(client.socket, socket, step);
    assert.equal(client.ended, false, step);
    assert.notEqual(newId, oldId, `${step}: entity ID did not change`);
    assert.equal(bot.entity.id, newId, step);
  } finally {
    clearTimeout(timeout);
    client.removeListener('packet', packet);
    bot.removeListener('end', disconnected);
    bot.removeListener('kicked', disconnected);
  }
}

export function connect(options: { port: number; username: string; version: string }, beforeSpawn?: (bot: Bot) => void): Promise<BotSession> {
  // minecraft-data misdecodes protocol 766 recipes. The reload check only needs packet arrival.
  const customPackets = options.version === '1.20.5' || options.version === '1.20.6'
    ? { '1.20': { play: { toClient: { types: { packet_declare_recipes: 'restBuffer' } } } } }
    : undefined;
  const bot = createBot({ host: 'localhost', ...options, auth: 'offline', customPackets });
  beforeSpawn?.(bot);
  const ready = Promise.withResolvers<BotSession>();
  let spawned = false;
  bot.once('spawn', () => {
    spawned = true;
    ready.resolve({
      bot,
      command: (command, expect, timeoutMs = 10_000) => waitForChat(expect, timeoutMs, command),
      waitForChat: (expect, timeoutMs = 10_000) => waitForChat(expect, timeoutMs),
      close: () => {
        // end() on a closed socket leaves minecraft-protocol's 30 s timer running, which keeps the process alive.
        if (!bot._client.ended) bot.end();
      },
    });
  });
  const fail = (error: Error): void => { if (!spawned) ready.reject(error); };
  bot.once('error', fail);
  bot.once('kicked', (reason) => fail(new Error(`Bot kicked before spawn: ${String(reason)}`)));
  bot.once('end', () => fail(new Error('Bot ended before spawn')));
  return ready.promise;

  function waitForChat(expect: RegExp, timeoutMs: number, command?: string): Promise<string> {
    const matched = Promise.withResolvers<string>();
    const timeout = setTimeout(() => {
      bot.removeListener('messagestr', listener);
      matched.reject(new Error(`Timed out waiting for ${expect}${command === undefined ? '' : ` after command ${command}`}`));
    }, timeoutMs);
    const listener = (message: string): void => {
      if (!expect.test(message)) return;
      clearTimeout(timeout);
      bot.removeListener('messagestr', listener);
      matched.resolve(message);
    };
    bot.on('messagestr', listener);
    if (command !== undefined) bot.chat(`/${command}`);
    return matched.promise;
  }
}
