import type { ModSet } from './types.ts';

export const FABRIC_API: Readonly<Record<string, string>> = {
  '1.21.11': 'aBAd8A8F', // 0.141.7+1.21.11
};

// ViaBackwards 5.12.4-SNAPSHOT matches ViaFabric's embedded ViaVersion 5.12.4-SNAPSHOT.
const via = ['Q6HJHAvx', 'Bn4NW9KW'];
const proxy = ['nR8AIdvx'];
const carpet = ['HzPcczDK', 'fsAHz9YQ', 'aQr1yD5l'];
const perf = ['Ow7wA0kG', 'J10XokJV'];

export const MOD_SETS: Readonly<Record<string, Readonly<Record<string, ModSet>>>> = {
  '1.21.11': {
    via: { modrinth: via },
    proxy: { modrinth: proxy, velocity: true },
    carpet: { modrinth: carpet },
    perf: { modrinth: perf },
    all: { modrinth: [...via, ...proxy, ...carpet, ...perf], velocity: true },
  },
};
