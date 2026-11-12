import type { ReactNode } from "react";

export function SettingToggle({
  label,
  checked,
  change,
  icon,
}: {
  label: string;
  checked: boolean;
  change: (checked: boolean) => void;
  icon?: ReactNode;
}) {
  return (
    <label className="flex min-h-11 cursor-pointer items-center justify-between gap-4 rounded-lg px-3 py-2 text-xs text-white/60 transition hover:bg-white/4 has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-accent">
      <span className="flex items-center gap-2">
        {icon}
        {label}
      </span>
      <span className="relative inline-flex h-5 w-9 shrink-0">
        <input
          type="checkbox"
          aria-label={label}
          checked={checked}
          onChange={(event) => change(event.target.checked)}
          className="peer absolute inset-0 z-10 m-0 size-full cursor-pointer opacity-0"
        />
        <span
          aria-hidden="true"
          className="absolute inset-0 rounded-full bg-white/12 transition peer-checked:bg-accent"
        />
        <span
          aria-hidden="true"
          className="absolute top-0.5 left-0.5 size-4 rounded-full bg-white/75 shadow transition-transform peer-checked:translate-x-4 peer-checked:bg-white"
        />
      </span>
    </label>
  );
}
