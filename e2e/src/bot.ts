import { createBot, type Bot } from 'mineflayer';
import type { BotSession } from './types.ts';

/** Ends the client's loading screen after a play login; servers before 1.21.4 have no such packet. */
export function playerLoaded(bot: Bot): void {
  if (bot.registry.version['>=']('1.21.4')) bot._client.write('player_loaded', {});
}

export function connect(options: { port: number; username: string; version: string }): Promise<BotSession> {
  const bot = createBot({ host: 'localhost', port: options.port, username: options.username, version: options.version, auth: 'offline' });
  const ready = Promise.withResolvers<BotSession>();
  let spawned = false;
  bot.once('spawn', () => {
    spawned = true;
    ready.resolve({
      bot,
      command: (command, expect, timeoutMs = 10_000) => waitForChat(expect, timeoutMs, command),
      waitForChat: (expect, timeoutMs = 10_000) => waitForChat(expect, timeoutMs),
      close: () => bot.end(),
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
