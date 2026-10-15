import { X, Smartphone, QrCode } from "lucide-react";
import { request } from "../catalog/api";
import { useDialog } from "../shell/useDialog";
import { usePairing } from "./usePairing";
import type { Ticket, Device } from "./contracts";
export function PairingDialog({
  close,
  changed,
}: {
  close: () => void;
  changed: () => Promise<void>;
}) {
  const ref = useDialog(close);
  const {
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
  } = usePairing();
  const valid = ticket && Date.parse(ticket.expires_at) > now;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm">
      <section
        ref={ref}
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby="pairing-title"
        className="max-h-[90dvh] w-full max-w-xl overflow-y-auto rounded-2xl border border-white/10 bg-cinema p-6 text-white"
      >
        <div className="flex items-start justify-between gap-4">
          <div>
            <Smartphone className="mb-3 text-accent" size={28} />
            <h2 id="pairing-title" className="text-2xl font-semibold">
              As tuas histórias, juntas.
            </h2>
          </div>
          <button
            aria-label="Fechar emparelhamento"
            onClick={close}
            className="rounded-lg p-2 text-muted hover:bg-white/10"
          >
            <X />
          </button>
        </div>
        <p className="mt-3 text-sm leading-relaxed text-muted">
          No Android, abre ⇄ Web e lê este QR. Confirma o mesmo código nos dois
          dispositivos para trocar o histórico e a tua lista.
        </p>
        <p className="mt-2 text-xs text-muted">
          Liga o telemóvel e a web à mesma rede. O APK desta instalação já
          conhece o certificado do Bindnet para usar https://narto.local.com.
        </p>
        {error ? (
          <p
            role="alert"
            className="mt-4 rounded-lg bg-accent/10 p-3 text-sm text-accent"
          >
            {error}
          </p>
        ) : null}
        {valid && image ? (
          <div className="mt-5 flex flex-col items-center gap-2">
            <img
              src={image}
              width={240}
              height={240}
              alt="QR para emparelhar o Android"
              className="rounded-xl"
            />
            <p className="text-xs text-muted">
              Expira em{" "}
              {Math.max(
                0,
                Math.ceil((Date.parse(ticket.expires_at) - now) / 1000),
              )}{" "}
              segundos · utilização única
            </p>
          </div>
        ) : ticket ? (
          <p role="status" className="mt-5 text-sm text-muted">
            {valid
              ? "A gerar QR…"
              : "QR expirado. Gera um novo para emparelhar."}
          </p>
        ) : null}
        <button
          disabled={busy}
          onClick={() =>
            void run(async () => {
              setTicket(
                await request<Ticket>("/pairing", {
                  method: "POST",
                  body: "{}",
                }),
              );
              setNow(Date.now());
            })
          }
          className="mt-5 flex w-full items-center justify-center gap-2 rounded-xl bg-accent px-4 py-3 text-sm font-semibold disabled:opacity-50"
        >
          <QrCode size={18} />
          {ticket ? "Gerar novo QR" : "Gerar QR de emparelhamento"}
        </button>
        <div className="mt-6 space-y-3">
          {devices.map((device) => (
            <article
              key={device.sid}
              className="rounded-xl border border-white/10 p-4"
            >
              <p className="text-sm font-medium">{device.name}</p>
              {device.approved_at ? (
                <p className="mt-1 text-xs text-muted">
                  Emparelhado · sincroniza pelo Android
                </p>
              ) : (
                <>
                  <p className="my-2 text-3xl font-semibold tracking-[.2em]">
                    {device.code}
                  </p>
                  <p className="text-xs text-muted">
                    Confirma apenas se este código aparece no teu Android.
                  </p>
                  <button
                    disabled={busy}
                    onClick={() =>
                      void run(async () => {
                        await request(
                          `/pairing/${encodeURIComponent(device.sid)}/approve`,
                          {
                            method: "POST",
                            body: JSON.stringify({ code: device.code }),
                          },
                        );
                        await changed();
                        setDevices(await request<Device[]>("/pairing/devices"));
                        setTicket(null);
                      })
                    }
                    className="mt-3 rounded-lg bg-accent px-4 py-2 text-sm disabled:opacity-50"
                  >
                    Confirmar código {device.code}
                  </button>
                </>
              )}
              <button
                disabled={busy}
                onClick={() =>
                  void run(async () => {
                    await request(
                      `/pairing/${encodeURIComponent(device.sid)}`,
                      { method: "DELETE", body: "{}" },
                    );
                    setDevices(await request<Device[]>("/pairing/devices"));
                  })
                }
                className="mt-3 block text-xs text-muted underline disabled:opacity-50"
              >
                {device.approved_at ? "Revogar acesso" : "Recusar dispositivo"}
              </button>
            </article>
          ))}
        </div>
        <p className="mt-5 text-xs text-muted">
          O Android funciona de forma autónoma. Ao sincronizar, a alteração mais
          recente de cada episódio e de cada item da lista prevalece.
        </p>
      </section>
    </div>
  );
}
