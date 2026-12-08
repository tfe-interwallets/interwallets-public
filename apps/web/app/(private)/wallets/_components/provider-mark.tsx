import { providers, type ProviderId } from "../types";

export function ProviderMark({ provider }: { provider: ProviderId }) {
  const item = providers.find((entry) => entry.id === provider)!;
  const colors: Record<ProviderId, string> = {
    sauce: "bg-success text-success-foreground",
    junco: "bg-warning text-warning-foreground",
    ceibo: "bg-destructive-surface text-destructive",
  };

  return (
    <span
      aria-hidden="true"
      className={`grid size-10 shrink-0 place-items-center rounded-xl text-base font-semibold ${colors[provider]}`}
    >
      {item.initials}
    </span>
  );
}
