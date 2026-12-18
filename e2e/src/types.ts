import type { Bot } from 'mineflayer';

export interface BotSession {
  readonly bot: Bot;
  /** Sends `/<command>` and resolves with the first chat line matching `expect`; rejects after `timeoutMs` (default 10 s). */
  command(command: string, expect: RegExp, timeoutMs?: number): Promise<string>;
  /** Resolves with the next chat line matching `expect`; rejects after `timeoutMs` (default 10 s). */
  waitForChat(expect: RegExp, timeoutMs?: number): Promise<string>;
  close(): void;
}

export interface ServerHandle {
  /** Sends a console command and returns the first matching output line (default timeout 10 s). */
  consoleCommand(command: string, expect: RegExp, timeoutMs?: number): Promise<string>;
  /** Settles with the backend process exit code once it exits. */
  readonly exited: Promise<number | null>;
  /** Kills the whole process tree, including the forked server JVM. */
  kill(): void;
}

export interface ScenarioContext {
  readonly consoleCommand: ServerHandle['consoleCommand'];
  readonly exited: ServerHandle['exited'];
  readonly mc: string;
  readonly playSwitch: boolean;
  readonly carpetTick: boolean;
  readonly port: number;
  /** Absolute path of the server's `logs/latest.log` for this run. */
  readonly logFile: string;
  /** Bots connect through Velocity, which in offline mode rejects a second login itself before the server sees it. */
  readonly proxy: boolean;
  /** Connects a bot; names outside the scenario's `users` list are not operators. */
  connect(username: string, beforeSpawn?: (bot: Bot) => void): Promise<BotSession>;
  /**
   * `--prod` without Velocity only: stops the server, removes MultickWorld from `mods/` and starts it again on the same run dir;
   * `save` opens another save instead, e.g. a child world on its own. Later `connect` calls reach the relaunched server.
   */
  relaunchWithoutMod(save?: SaveLocation): Promise<void>;
}

/** A save opened by vanilla's `--universe <universe> --world <world>`; `universe` is relative to the run dir. */
export interface SaveLocation {
  readonly universe: string;
  readonly world: string;
}

/** Shape of every module in `src/scenarios/`. */
export interface ScenarioModule {
  /** Offline usernames opped at level 4. Scenarios without an operator must stop the server themselves. */
  readonly users: readonly string[];
  /** `multickworld.<key>` JVM system properties for the server run, e.g. `{ idleStopSeconds: '10' }`. */
  readonly systemProperties?: Readonly<Record<string, string>>;
  /** Throws on any failed expectation. */
  default(ctx: ScenarioContext): Promise<void>;
}

/** One named compat set in `src/mods.ts`, selected with `--mods <name>` (production runs only, D25). */
export interface ModSet {
  /** Modrinth version IDs; each file is downloaded once into the cache and verified against Modrinth's sha512. */
  readonly modrinth: readonly string[];
  /** Puts a Velocity proxy (modern forwarding) in front of the server; bots connect to the proxy. */
  readonly velocity?: boolean;
}
