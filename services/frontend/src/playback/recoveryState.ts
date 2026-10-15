export function recoveryState(sid = "") {
  return { sid, attempts: 0, decoderAttempts: 0, position: 0, playing: true };
}
