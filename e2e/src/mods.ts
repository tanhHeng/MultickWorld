import type { ModSet } from './types.ts';

export const FABRIC_API: Readonly<Record<string, string>> = {
  '1.21.1': 'xAFIszFy', // 0.116.19+1.21.1
  '1.21.11': 'aBAd8A8F', // 0.141.7+1.21.11
};

// ViaBackwards 5.12.4-SNAPSHOT matches ViaFabric's embedded ViaVersion 5.12.4-SNAPSHOT.
const via = ['Q6HJHAvx', 'Bn4NW9KW'];
const proxy = ['nR8AIdvx'];
const carpet = ['HzPcczDK', 'fsAHz9YQ', 'aQr1yD5l'];
const perf = ['Ow7wA0kG', 'J10XokJV'];

// The newest ViaFabric declaring 1.21.1 is 0.4.15+84 (embeds ViaVersion 5.0.4-SNAPSHOT); ViaBackwards 5.0.4-SNAPSHOT+330.
const via1211 = ['6DgogkJ3', 'zoVIpmI5'];
const proxy1211 = ['KqB3UA0q'];
const carpet1211 = ['f2mvlGrg', 'XyWHkJhn', '8gEVsK18'];
const perf1211 = ['N08Z8wog', 'TlEKu1KW'];

export const MOD_SETS: Readonly<Record<string, Readonly<Record<string, ModSet>>>> = {
  '1.21.1': {
    via: { modrinth: via1211 },
    proxy: { modrinth: proxy1211, velocity: true },
    carpet: { modrinth: carpet1211 },
    perf: { modrinth: perf1211 },
    all: { modrinth: [...via1211, ...proxy1211, ...carpet1211, ...perf1211], velocity: true },
  },
  '1.21.11': {
    via: { modrinth: via },
    proxy: { modrinth: proxy, velocity: true },
    carpet: { modrinth: carpet },
    perf: { modrinth: perf },
    all: { modrinth: [...via, ...proxy, ...carpet, ...perf], velocity: true },
  },
};
