import { createHash } from 'node:crypto';
import { EventEmitter } from 'node:events';
import { mkdir, readFile, rm, writeFile } from 'node:fs/promises';
import { spawn } from 'node:child_process';
import { resolve } from 'node:path';
import { stripVTControlCharacters } from 'node:util';
import type { ServerHandle } from './types.ts';

function offlineUuid(name: string): string {
  const bytes = createHash('md5').update(`OfflinePlayer:${name}`, 'utf8').digest();
  bytes[6] = (bytes[6]! & 0x0f) | 0x30;
  bytes[8] = (bytes[8]! & 0x3f) | 0x80;
  const hex = bytes.toString('hex');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

/**
 * Writes eula, offline mode, port, world settings and ops, and deletes the previous run's save and admin lists so every run starts fresh.
 * Child worlds copy the world type and difficulty of `main`. Without `terrain` it is superflat, which generates much faster;
 * peaceful keeps slimes, which spawn all over superflat worlds, from killing bots.
 */
export async function prepareRunDir(runDir: string, port: number, ops: readonly string[], terrain: boolean): Promise<void> {
  await mkdir(runDir, { recursive: true });
  await Promise.all(['world', 'banned-players.json', 'banned-ips.json', 'whitelist.json']
    .map((name) => rm(resolve(runDir, name), { recursive: true, force: true })));
  await writeFile(resolve(runDir, 'eula.txt'), 'eula=true\n');

  const propertiesPath = resolve(runDir, 'server.properties');
  let properties: string;
  try {
    properties = await readFile(propertiesPath, 'utf8');
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code !== 'ENOENT') throw error;
    properties = '';
  }
  for (const [key, value] of [
    ['online-mode', 'false'], ['server-port', String(port)],
    ['level-type', terrain ? 'normal' : 'flat'], ['generate-structures', String(terrain)], ['difficulty', 'peaceful'],
  ] as const) {
    const expression = new RegExp(`^${key}=.*$`, 'm');
    properties = expression.test(properties)
      ? properties.replace(expression, `${key}=${value}`)
      : `${properties}${properties && !properties.endsWith('\n') ? '\n' : ''}${key}=${value}\n`;
  }
  await writeFile(propertiesPath, properties);
  await writeFile(resolve(runDir, 'ops.json'), `${JSON.stringify(ops.map((name) => ({
    uuid: offlineUuid(name), name, level: 4, bypassesPlayerLimit: false,
  })), null, 2)}\n`);
}

export function startServer(command: string, args: readonly string[], cwd: string, timeoutMs: number, ready: RegExp): Promise<ServerHandle> {
  const started = Promise.withResolvers<ServerHandle>();
  const exited = Promise.withResolvers<number | null>();
  const windows = process.platform === 'win32';
  // Reaches the server JVM through Gradle too. The JVM otherwise allows a quarter of the RAM, too much for parallel runs.
  const env = { ...process.env, JAVA_TOOL_OPTIONS: '-Xmx2G' };
  const child = spawn(command, args, { cwd, env, detached: !windows });
  const replies = new EventEmitter();
  const failCommands = (error: Error) => { replies.emit('failed', error); };
  child.stdin.on('error', failCommands);
  const consoleCommand = async (command: string, expect: RegExp, timeoutMs = 10_000): Promise<string> => {
    if (!child.stdin.writable) throw new Error(`Server stdin closed before console command ${command}`);
    const reply = Promise.withResolvers<string>();
    const match = (line: string) => { if (expect.test(line)) reply.resolve(line); };
    const timeout = setTimeout(() => reply.reject(new Error(`Timed out waiting for ${expect} after console command ${command}`)), timeoutMs);
    replies.on('line', match);
    replies.on('failed', reply.reject);
    try {
      child.stdin.write(`${command}\n`, error => { if (error) failCommands(error); });
      return await reply.promise;
    } finally {
      clearTimeout(timeout);
      replies.off('line', match);
      replies.off('failed', reply.reject);
    }
  };
  let settled = false;
  const kill = (): void => {
    if (child.exitCode === null && child.signalCode === null) killTree(child.pid);
  };
  const fail = (error: Error): void => {
    if (settled) return;
    settled = true;
    clearTimeout(timer);
    kill();
    void exited.promise.then(() => started.reject(error));
  };
  const relay = (stream: NodeJS.WriteStream): ((chunk: Buffer) => void) => {
    let output = '';
    return (chunk) => {
      stream.write(chunk);
      output += chunk.toString();
      const lines = output.split(/\r?\n/);
      output = lines.pop() ?? '';
      if (settled) {
        if (!replies.listenerCount('line')) return;
        for (const line of lines) replies.emit('line', stripVTControlCharacters(line));
      } else if (lines.some((line) => ready.test(line))) {
        settled = true;
        clearTimeout(timer);
        started.resolve({ consoleCommand, exited: exited.promise, kill });
      }
    };
  };
  child.stdout.on('data', relay(process.stdout));
  child.stderr.on('data', relay(process.stderr));
  const timer = setTimeout(() => fail(new Error(`Server did not start within ${timeoutMs} ms`)), timeoutMs);
  child.once('error', fail);
  child.once('close', (code) => {
    failCommands(new Error(`Server exited with code ${code} before replying to a console command`));
    exited.resolve(code);
    fail(new Error(`Server exited before startup with code ${code}`));
  });
  return started.promise;
}

function killTree(pid: number | undefined): void {
  if (pid === undefined) return;
  if (process.platform === 'win32') {
    spawn('taskkill', ['/pid', String(pid), '/T', '/F'], { stdio: 'ignore' });
  } else {
    try {
      process.kill(-pid, 'SIGKILL');
    } catch (error) {
      if ((error as NodeJS.ErrnoException).code !== 'ESRCH') throw error;
    }
  }
}
