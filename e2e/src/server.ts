import { createHash } from 'node:crypto';
import { mkdir, readFile, rm, writeFile } from 'node:fs/promises';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';
import type { ServerHandle } from './types.ts';

const repoRoot = resolve(dirname(fileURLToPath(import.meta.url)), '../..');

function offlineUuid(name: string): string {
  const bytes = createHash('md5').update(`OfflinePlayer:${name}`, 'utf8').digest();
  bytes[6] = (bytes[6]! & 0x0f) | 0x30;
  bytes[8] = (bytes[8]! & 0x3f) | 0x80;
  const hex = bytes.toString('hex');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

/** Writes eula, offline mode, port and ops, and deletes the previous run's save so every run starts from a new world. */
export async function prepareRunDir(mc: string, port: number, ops: readonly string[]): Promise<void> {
  const runDir = resolve(repoRoot, 'versions', mc, 'run');
  await mkdir(runDir, { recursive: true });
  await rm(resolve(runDir, 'world'), { recursive: true, force: true });
  await writeFile(resolve(runDir, 'eula.txt'), 'eula=true\n');

  const propertiesPath = resolve(runDir, 'server.properties');
  let properties: string;
  try {
    properties = await readFile(propertiesPath, 'utf8');
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code !== 'ENOENT') throw error;
    properties = '';
  }
  for (const [key, value] of [['online-mode', 'false'], ['server-port', String(port)]] as const) {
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

export function startServer(mc: string, timeoutMs: number, systemProperties: Readonly<Record<string, string>>): Promise<ServerHandle> {
  const started = Promise.withResolvers<ServerHandle>();
  const exited = Promise.withResolvers<number | null>();
  const windows = process.platform === 'win32';
  const command = windows ? 'cmd.exe' : './gradlew';
  const gradleArgs = [`:${mc}:runServer`, '--console=plain', ...Object.entries(systemProperties).map(([key, value]) => `-Pmultickworld.${key}=${value}`)];
  const args = windows ? ['/d', '/s', '/c', `gradlew.bat ${gradleArgs.join(' ')}`] : gradleArgs;
  const child = spawn(command, args, { cwd: repoRoot, stdio: ['ignore', 'pipe', 'pipe'], detached: !windows });
  let output = '';
  let settled = false;
  const fail = (error: Error): void => {
    if (settled) return;
    settled = true;
    clearTimeout(timer);
    killTree(child.pid);
    started.reject(error);
  };
  const relay = (chunk: Buffer, stream: NodeJS.WriteStream): void => {
    stream.write(chunk);
    output += chunk.toString();
    const lines = output.split(/\r?\n/);
    output = lines.pop() ?? '';
    if (!settled && lines.some((line) => /Done \(/.test(line))) {
      settled = true;
      clearTimeout(timer);
      started.resolve({ exited: exited.promise, kill: () => killTree(child.pid) });
    }
  };
  child.stdout.on('data', (chunk: Buffer) => relay(chunk, process.stdout));
  child.stderr.on('data', (chunk: Buffer) => relay(chunk, process.stderr));
  const timer = setTimeout(() => fail(new Error(`Server did not start within ${timeoutMs} ms`)), timeoutMs);
  child.once('error', fail);
  child.once('exit', (code) => {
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
    process.kill(-pid, 'SIGKILL');
  }
}
