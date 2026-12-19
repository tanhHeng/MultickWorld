import assert from 'node:assert/strict';
import { readFile, rm, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { playArrival, playerLoaded } from '../bot.ts';
import type { BotSession, ScenarioContext } from '../types.ts';

export const users = ['mw_zh', 'mw_en'] as const;

export default async function i18n(ctx: ScenarioContext): Promise<void> {
  const dir = resolve(ctx.logFile, '../../config/multickworld/lang');
  const english = resolve(dir, 'en_us.json');
  const malformed = resolve(dir, 'xx_yy.json');
  const original = await readFile(english);
  const zh = await ctx.connect(users[0]);
  let en: BotSession | undefined;
  try {
    // Mineflayer sends settings.locale but omits it from GameSettings in its declarations.
    const settings = { ...zh.bot.settings, locale: 'zh_cn' };
    zh.bot.setSettings(settings);
    // Neither the protocol's en_us configuration default nor Mineflayer's login resend
    // should replace the language carried by the server across a switch.
    const client = zh.bot._client;
    const write = client.write.bind(client);
    client.write = (name, params) => {
      if (name !== 'settings') write(name, params);
    };
    en = await ctx.connect(users[1]);
    await Promise.all([
      zh.waitForChat(/^已创建世界 alpha$/, 30_000),
      zh.command('world create alpha', /^正在创建世界 alpha……$/),
    ]);
    await Promise.all([
      en.waitForChat(/^● main · running · 2 online$/),
      en.waitForChat(/^● alpha · running · 0 online$/),
      en.command('world list', /^Worlds \(2\):$/),
    ]);
    await zh.command('world delete nope', /^世界 nope 不存在$/);

    for (const world of ['alpha', 'main']) {
      await Promise.all([
        ctx.playSwitch ? playArrival(zh.bot, world, 30_000) : undefined,
        en.waitForChat(new RegExp(`^mw_zh moved to world ${world}$`), 30_000),
        zh.command(`world tp ${world}`, new RegExp(`^mw_zh 进入了世界 ${world}$`), 30_000),
      ]);
      playerLoaded(zh.bot);
      console.log(await zh.command(`world tp ${world}`, new RegExp(`^你已经在世界 ${world} 中了$`)));
    }

    await writeFile(english, JSON.stringify({
      'multickworld.world.created': 'Custom: %1$s (100%%)',
      'multickworld.world.creating': '',
    }));
    await writeFile(malformed, '{');
    const before = (await readFile(ctx.logFile, 'utf8')).length;
    await en.command('reload', /^Reloading!$/);
    const deadline = performance.now() + 30_000;
    while (!(await readFile(ctx.logFile, 'utf8')).includes('Reloaded resources for world main', before)) {
      assert.ok(performance.now() < deadline, 'Timed out waiting for main to finish reloading');
      await sleep(100);
    }
    const lines: string[] = [];
    en.bot.on('messagestr', line => { lines.push(line); });
    await en.command('world create beta', /^Custom: beta \(100%\)$/, 30_000);
    assert.ok(!lines.includes('Creating world beta...'), JSON.stringify(lines));
    assert.match(await readFile(ctx.logFile, 'utf8'), /WARN.*xx_yy\.json/);
  } finally {
    zh.close();
    en?.close();
    await writeFile(english, original);
    await rm(malformed, { force: true });
  }
}
