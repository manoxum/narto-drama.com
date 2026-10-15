import { useEffect, useState } from "react";
import QRCode from "qrcode";
import { request, message } from "../catalog/api";
import type { Ticket, Device } from "./contracts";
export function usePairing() {
  const [ticket, setTicket] = useState<Ticket | null>(null);
  const [image, setImage] = useState("");
  const [devices, setDevices] = useState<Device[]>([]);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const controller = new AbortController();
    let active = false;
    const poll = async () => {
      if (active) return;
      active = true;
      try {
        const items = await request<Device[]>("/pairing/devices", {
          signal: controller.signal,
        });
        if (!controller.signal.aborted) setDevices(items);
      } catch (e) {
        if (!controller.signal.aborted) setError(message(e));
      } finally {
        active = false;
      }
    };
    void poll();
    const timer = setInterval(() => {
      setNow(Date.now());
      void poll();
    }, 2000);
    return () => {
      clearInterval(timer);
      controller.abort();
    };
  }, []);
  useEffect(() => {
    let cancelled = false;
    setImage("");
    if (ticket)
      QRCode.toDataURL(ticket.qr, {
        width: 300,
        margin: 2,
        errorCorrectionLevel: "M",
      })
        .then((url) => {
          if (!cancelled) setImage(url);
        })
        .catch(() => {
          if (!cancelled) setError("Não foi possível gerar o QR.");
        });
    return () => {
      cancelled = true;
    };
  }, [ticket]);
  const run = async (action: () => Promise<void>) => {
    setBusy(true);
    setError("");
    try {
      await action();
    } catch (e) {
      setError(message(e));
    } finally {
      setBusy(false);
    }
  };
  return {
    ticket,
    setTicket,
    image,
    devices,
    setDevices,
    error,
    busy,
    now,
    setNow,
    run,
  };
}
