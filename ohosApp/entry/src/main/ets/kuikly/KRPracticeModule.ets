import { BusinessError } from '@kit.BasicServicesKit';
import { fileIo } from '@kit.CoreFileKit';
import { util } from '@kit.ArkTS';
import { KRAny, KuiklyRenderBaseModule, KuiklyRenderCallback } from '@kuikly-open/render';

const LIMIT: number = 128 * 1024;
const NO_SUCH_FILE: number = 13900002;

interface Request {
  op: string;
  request: string;
  slot: string;
  a: string;
  b: string;
  value: string;
}

async function readSlot(path: string): Promise<string> {
  let stat: fileIo.Stat;
  try {
    stat = await fileIo.lstat(path);
  } catch (error) {
    if ((error as BusinessError).code === NO_SUCH_FILE) return '-';
    throw new Error('Slot not readable');
  }
  if (!stat.isFile() || stat.size > LIMIT) throw new Error('Invalid slot');
  if (stat.size === 0) return '+';
  const input = await fileIo.open(path, fileIo.OpenMode.READ_ONLY | fileIo.OpenMode.NOFOLLOW);
  try {
    const data = new ArrayBuffer(stat.size);
    const length = await fileIo.read(input.fd, data);
    if (length !== stat.size) throw new Error('Short read');
    const encoded = await new util.Base64Helper().encodeToString(new Uint8Array(data));
    return '+' + encoded;
  } finally {
    await fileIo.close(input);
  }
}

async function writeSlot(path: string, token: string): Promise<void> {
  if (!token.startsWith('+') || token.length > 1 + Math.ceil(LIMIT / 3) * 4) {
    throw new Error('Invalid size');
  }
  const codec = new util.Base64Helper();
  const encoded = token.substring(1);
  const data = await codec.decode(encoded);
  if (data.byteLength === 0 || data.byteLength > LIMIT || await codec.encodeToString(data) !== encoded) {
    throw new Error('Invalid data');
  }
  // Only the inactive copy may be truncated. Never open the other copy for writing.
  const output = await fileIo.open(path, fileIo.OpenMode.WRITE_ONLY | fileIo.OpenMode.CREATE |
    fileIo.OpenMode.TRUNC | fileIo.OpenMode.NOFOLLOW);
  try {
    const length = await fileIo.write(output.fd, data.buffer.slice(data.byteOffset, data.byteOffset + data.byteLength));
    if (length !== data.byteLength) throw new Error('Short write');
    await fileIo.fsync(output.fd);
  } finally {
    await fileIo.close(output);
  }
}

async function transact(directory: string, raw: string): Promise<Record<string, string>> {
  if (!directory || !(await fileIo.stat(directory)).isDirectory()) throw new Error('No private directory');
  const args = JSON.parse(raw) as Request;
  if (typeof args.request !== 'string') throw new Error('Missing request');
  const a = directory + '/practice-a';
  const b = directory + '/practice-b';
  const first = await readSlot(a);
  const second = await readSlot(b);
  if (args.op === 'write') {
    if (args.slot !== '0' && args.slot !== '1') throw new Error('Invalid slot');
    if (first === args.a && second === args.b) {
      const targetA = args.slot === '0';
      await writeSlot(targetA ? a : b, args.value);
      const x = await readSlot(a);
      const y = await readSlot(b);
      if (x !== (targetA ? args.value : first) || y !== (targetA ? second : args.value)) {
        throw new Error('Readback mismatch');
      }
      return { 'request': args.request, 'a': x, 'b': y };
    }
  } else if (args.op !== 'read') {
    throw new Error('Invalid operation');
  }
  return { 'request': args.request, 'a': first, 'b': second };
}

export class KRPracticeModule extends KuiklyRenderBaseModule {
  private static tail: Promise<void> = Promise.resolve();
  private readonly directory: string;
  private disposed: boolean = false;

  constructor(directory: string) {
    super();
    this.directory = directory;
  }

  syncMode(): boolean {
    return false;
  }

  call(method: string, params: KRAny, callback: KuiklyRenderCallback | null): KRAny {
    if (!callback || this.disposed) return null;
    const done = callback;
    KRPracticeModule.tail = KRPracticeModule.tail.then(async (): Promise<void> => {
      let reply: Record<string, string> = {};
      try {
        if (method === 'transact' && typeof params === 'string') {
          reply = await transact(this.directory, params);
        }
      } catch {
        // Never send the record or a platform error back as diagnostic text.
      }
      if (!this.disposed) done(reply);
    }).catch(() => {
      // A detached caller must not poison the queue for the next page.
    });
    return null;
  }

  onDestroy(): void {
    this.disposed = true;
    super.onDestroy();
  }
}
