import type { ScenarioContext } from '../types.ts';

export const users = ['mw_smoke'];

export default async function smoke(ctx: ScenarioContext): Promise<void> {
  const session = await ctx.connect('mw_smoke');
  try {
    await session.command('time query gametime', /The time is \d+/);
  } finally {
    session.close();
  }
}
