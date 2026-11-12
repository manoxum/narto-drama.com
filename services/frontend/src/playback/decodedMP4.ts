import { createFile } from "mp4box";
import {
  TranscodeWorkerClient,
  setLogLevel,
  hevcMimeToH264Codec,
} from "@hevcjs/core";
import { decoderWorker, initializeDecoder } from "./decoderRuntime";
import { appendMedia } from "./appendMedia";

export function decodedMP4(
  video: HTMLVideoElement,
  url: string,
  signal: AbortSignal,
  fail: (network: boolean) => void,
) {
  const controller = new AbortController();
  const cancel = () => controller.abort();
  signal.addEventListener("abort", cancel, { once: true });
  const media = new MediaSource();
  const objectURL = URL.createObjectURL(media);
  const file = createFile(true);
  const tracks = new Map<
    number,
    {
      ready: Promise<SourceBuffer>;
      chain: Promise<void>;
      worker?: TranscodeWorkerClient;
    }
  >();
  const workers = new Set<TranscodeWorkerClient>();
  let pending = 0;
  let initialized: Promise<void> | undefined;
  setLogLevel("silent");
  const append = async (
    buffer: SourceBuffer,
    bytes: Uint8Array | ArrayBuffer,
  ) =>
    appendMedia(
      buffer,
      bytes instanceof ArrayBuffer ? bytes : new Uint8Array(bytes).buffer,
      controller.signal,
    );
  const report = (network = false) => {
    if (!controller.signal.aborted) {
      fail(network);
      file.stop();
      for (const worker of workers) worker.destroy();
      cancel();
    }
  };
  const deadline = setTimeout(() => report(true), 5 * 60 * 1000);
  file.onError = () => report();
  file.onReady = (info) => {
    if (!info.videoTracks.length) return report();
    for (const track of info.tracks.filter(
      (t) => t.type === "video" || t.type === "audio",
    )) {
      file.setSegmentOptions(track.id, null, {
        nbSamples: 30,
        rapAlignement: true,
      });
    }
    const inits = file.initializeSegmentation("per-track");
    initialized = Promise.all(
      inits.map((init) => {
        const track = info.tracks.find((t) => t.id === init.id)!;
        const hevc = /^(hvc1|hev1)/i.test(track.codec);
        const worker = hevc ? decoderWorker() : undefined;
        if (worker) workers.add(worker);
        return (async () => {
          if (worker)
            await initializeDecoder(worker, init.buffer, controller.signal);
          controller.signal.throwIfAborted();
          return {
            id: init.id,
            type: track.type,
            worker,
            codec: worker
              ? hevcMimeToH264Codec(track.codec)
              : track.codec === "mp4a"
                ? "mp4a.40.2"
                : track.codec,
            bytes: worker ? undefined : init.buffer,
          };
        })();
      }),
    ).then(async (prepared) => {
      // Register every track before any init segment can publish metadata.
      for (const track of prepared) {
        const buffer = media.addSourceBuffer(
          `${track.type}/mp4; codecs="${track.codec}"`,
        );
        tracks.set(track.id, {
          ready: Promise.resolve(buffer),
          chain: Promise.resolve(),
          worker: track.worker,
        });
      }
      await Promise.all(
        prepared.map(async (track) =>
          track.bytes
            ? append(await tracks.get(track.id)!.ready, track.bytes)
            : Promise.resolve(),
        ),
      );
      media.duration = info.duration / info.timescale;
      file.start();
    });
    void initialized.catch(() => report());
  };
  file.onSegment = (id, _user, data, nextSample) => {
    const track = tracks.get(id);
    if (!track || controller.signal.aborted) return;
    pending++;
    track.chain = track.chain
      .then(async () => {
        const buffer = await track.ready;
        if (track.worker) {
          await track.worker.processMediaSegmentStreaming(
            new Uint8Array(data),
            async (chunk, init) => {
              if (init) await append(buffer, init);
              await append(buffer, chunk);
            },
          );
        } else await append(buffer, data);
      })
      .catch(() => report())
      .finally(() => {
        pending--;
      });
    file.releaseUsedSamples(id, nextSample);
  };
  const feed = async () => {
    const response = await fetch(url, {
      signal: controller.signal,
      credentials: "omit",
    });
    if (!response.ok || !response.body)
      throw new Error("Não foi possível carregar este vídeo.");
    const reader = response.body.getReader();
    let offset = 0;
    while (!controller.signal.aborted) {
      while (pending > 8 && !controller.signal.aborted)
        await new Promise((resolve) => setTimeout(resolve, 40));
      controller.signal.throwIfAborted();
      const { value, done } = await reader.read();
      if (done) break;
      if (offset + value.byteLength > 200 * 1024 * 1024)
        throw new Error("Vídeo excede o limite de descodificação.");
      const data = Object.assign(new Uint8Array(value).buffer, {
        fileStart: offset,
      });
      offset += value.byteLength;
      file.appendBuffer(data);
      if (initialized) await initialized;
    }
    file.flush();
    await Promise.all([...tracks.values()].map((t) => t.chain));
    if (!controller.signal.aborted && media.readyState === "open")
      media.endOfStream();
  };
  media.addEventListener(
    "sourceopen",
    () => {
      void feed().catch(() => report(true));
    },
    { once: true },
  );
  video.crossOrigin = "anonymous";
  video.src = objectURL;
  video.load();
  return () => {
    cancel();
    clearTimeout(deadline);
    signal.removeEventListener("abort", cancel);
    file.stop();
    for (const worker of workers) worker.destroy();
    URL.revokeObjectURL(objectURL);
  };
}
