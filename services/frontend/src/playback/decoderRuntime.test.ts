import { afterEach, expect, it, vi } from "vitest";
import { initializeDecoder } from "./decoderRuntime";

afterEach(() => vi.useRealTimers());

it("aguarda o WASM antes de enviar os segmentos, mesmo com carregamento lento", async () => {
  let ready = () => {};
  const worker = {
    waitReady: () =>
      new Promise<void>((resolve) => {
        ready = resolve;
      }),
    processInitSegment: vi.fn(async () => {}),
  };
  const initialized = initializeDecoder(
    worker,
    new ArrayBuffer(8),
    new AbortController().signal,
  );
  await Promise.resolve();
  expect(worker.processInitSegment).not.toHaveBeenCalled();
  ready();
  await initialized;
  expect(worker.processInitSegment).toHaveBeenCalledOnce();
});

it("limita a espera de inicialização e interrompe o carregamento cancelado", async () => {
  vi.useFakeTimers();
  let ready = () => {};
  const worker = {
    waitReady: () =>
      new Promise<void>((resolve) => {
        ready = resolve;
      }),
    processInitSegment: vi.fn(async () => {}),
  };
  const controller = new AbortController();
  const loading = initializeDecoder(
    worker,
    new ArrayBuffer(8),
    controller.signal,
  );
  const rejected = expect(loading).rejects.toThrow("não iniciou");
  controller.abort();
  await rejected;
  ready();
  await Promise.resolve();
  expect(worker.processInitSegment).not.toHaveBeenCalled();
  expect(vi.getTimerCount()).toBe(0);
  const timeout = expect(
    initializeDecoder(worker, new ArrayBuffer(8), new AbortController().signal),
  ).rejects.toThrow("não iniciou");
  await vi.advanceTimersByTimeAsync(20000);
  await timeout;
  expect(vi.getTimerCount()).toBe(0);
});
