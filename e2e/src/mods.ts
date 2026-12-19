import type { ModSet } from './types.ts';

export const FABRIC_API: Readonly<Record<string, string>> = {
  '1.17.1': '8JmQ2bVs', // 0.41.3+1.17: 0.42+ loads Style before TIS mixins when FabricProxy is installed
  '1.18.2': 'qk28POfr', // 0.77.0+1.18.2
  '1.19.4': 'nyAmoHlr', // 0.87.2+1.19.4
  '1.20.1': 'yrEIcolH', // 0.92.13+1.20.1
  '1.20.4': 'BPX6fK06', // 0.97.3+1.20.4
  '1.20.5': 'GCdY4I8I', // 0.97.8+1.20.5
  '1.20.6': 'ocg4hG3t', // 0.100.8+1.20.6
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

// ViaFabric 0.4.22+204 embeds ViaVersion 5.13.1-SNAPSHOT; ViaBackwards 5.13.0 is the nearest lower published build.
const via1206 = ['xTJUqEnN', 'jY013QYE'];
const proxy1206 = ['pKclvAHk']; // v2.8.0 lists only 1.20.5 on Modrinth but declares >=1.20.5 in the jar
const carpet1206 = ['iImwtlTX', 'dbaaMsUu', 'K5R1RGk8']; // 1.4.141, v1.85.1-mc1.20.6, 1.4.141
const perf1206 = ['5a3sPIH2', 'M2wFeOMo']; // mc1.20.6-0.12.5, v0.8.882-mc1.20.6-fabric

// The newest ViaFabric declaring 1.20.4 is 0.4.17+102 (embeds ViaVersion 5.2.2-SNAPSHOT); ViaBackwards 5.2.2-SNAPSHOT+391.
const via1204 = ['YVYkific', 'j6iOCThY'];
const proxy1204 = ['Mxw3Cbsk'];
const carpet1204 = ['yYzR60Xd', '5JtgG50N', 'APnGg1O6'];
const perf1204 = ['nMhjKWVE', 'tPcwywUA'];

// ViaFabric 0.4.18+109 embeds ViaVersion 5.3.2.
const via1201 = ['2JihKmGc', 'cuDXYAU7'];
const proxy1201 = ['XJmDAnj5'];
const carpet1201 = ['K0Wj117C', 'tvGRwezn', 'gPJoJ3mr'];
const perf1201 = ['iEcXOkz4', '5X9KHmGM'];

const proxy1194 = ['HuwRuGXe'];
const carpet1194 = ['p5SN7luf', 'QBopSNOh', 'JCNo7QLB'];
const perf1194 = ['14hWYkog', 'C0FQYmNf'];

const proxy1182 = ['e0gPnw32'];
const carpet1182 = ['Gt4ohwGH', 'qJrXnJXF', 'BtniZiNY'];
const perf1182 = ['ALnv7Npy', 'sXd8Pooa'];

const proxy1171 = ['IAcT8aZH'];
const carpet1171 = ['LXR8CUeL', 'TMndmKvt', '72bj9aHc'];
const perf1171 = ['FHFKMKeu', 'xB6Xi4KG'];

export const MOD_SETS: Readonly<Record<string, Readonly<Record<string, ModSet>>>> = {
  '1.17.1': {
    via: { modrinth: via },
    proxy: { modrinth: proxy1171, velocity: true },
    carpet: { modrinth: carpet1171 },
    perf: { modrinth: perf1171 },
    luckperms: { modrinth: ['wEWhExS3'] }, // 5.3.84
    worldedit: { modrinth: ['BUQ1remq'] }, // 7.2.7
    all: { modrinth: [...via, ...proxy1171, ...carpet1171, ...perf1171], velocity: true },
  },
  '1.18.2': {
    via: { modrinth: via },
    proxy: { modrinth: proxy1182, velocity: true },
    carpet: { modrinth: carpet1182 },
    perf: { modrinth: perf1182 },
    luckperms: { modrinth: ['NbRSaDd7'] }, // 5.3.86
    worldedit: { modrinth: ['1e0moJAJ'] }, // 7.2.10
    all: { modrinth: [...via, ...proxy1182, ...carpet1182, ...perf1182], velocity: true },
  },
  '1.19.4': {
    via: { modrinth: via },
    proxy: { modrinth: proxy1194, velocity: true },
    carpet: { modrinth: carpet1194 },
    perf: { modrinth: perf1194 },
    luckperms: { modrinth: ['Ws97yOyp'] }, // 5.4.66
    worldedit: { modrinth: ['MaJdQbX5'] }, // 7.2.14
    all: { modrinth: [...via, ...proxy1194, ...carpet1194, ...perf1194], velocity: true },
  },
  '1.20.1': {
    via: { modrinth: via1201 },
    proxy: { modrinth: proxy1201, velocity: true },
    carpet: { modrinth: carpet1201 },
    perf: { modrinth: perf1201 },
    luckperms: { modrinth: ['7PNj6nCm'] }, // 5.4.102
    worldedit: { modrinth: ['Wrlqaul6'] }, // 7.2.15
    all: { modrinth: [...via1201, ...proxy1201, ...carpet1201, ...perf1201], velocity: true },
  },
  '1.20.4': {
    via: { modrinth: via1204 },
    proxy: { modrinth: proxy1204, velocity: true },
    carpet: { modrinth: carpet1204 },
    perf: { modrinth: perf1204 },
    luckperms: { modrinth: ['42RCP8I8'] }, // 5.4.113
    worldedit: { modrinth: ['ZOhVauWn'] }, // 7.3.0
    all: { modrinth: [...via1204, ...proxy1204, ...carpet1204, ...perf1204], velocity: true },
  },
  '1.20.5': {
    // Carpet Extra requires Carpet 1.4.141, which is unavailable on 1.20.5.
    carpet: { modrinth: ['xjxZEiKl', 'dbaaMsUu'] }, // 1.4.140, v1.85.1-mc1.20.6
  },
  '1.20.6': {
    via: { modrinth: via1206 },
    proxy: { modrinth: proxy1206, velocity: true },
    carpet: { modrinth: carpet1206 },
    perf: { modrinth: perf1206 },
    luckperms: { modrinth: ['BrZOYzp6'] }, // 5.4.125
    worldedit: { modrinth: ['RfIqhcpm'] }, // 7.3.3
    all: { modrinth: [...via1206, ...proxy1206, ...carpet1206, ...perf1206], velocity: true },
  },
  '1.21.1': {
    via: { modrinth: via1211 },
    proxy: { modrinth: proxy1211, velocity: true },
    carpet: { modrinth: carpet1211 },
    perf: { modrinth: perf1211 },
    luckperms: { modrinth: ['l47d4ZWk'] }, // 5.4.140
    worldedit: { modrinth: ['WTAFvuRx'] }, // 7.3.8
    all: { modrinth: [...via1211, ...proxy1211, ...carpet1211, ...perf1211], velocity: true },
  },
  '1.21.11': {
    via: { modrinth: via },
    proxy: { modrinth: proxy, velocity: true },
    carpet: { modrinth: carpet },
    perf: { modrinth: perf },
    luckperms: { modrinth: ['CzCJJMuo'] }, // 5.5.21
    worldedit: { modrinth: ['oY3E2pzA'] }, // 7.4.2
    all: { modrinth: [...via, ...proxy, ...carpet, ...perf], velocity: true },
  },
};
