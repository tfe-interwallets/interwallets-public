import { useSyncExternalStore } from "react";

const compactQuery = "(width < 48rem)";

function subscribe(update: () => void) {
  const media = window.matchMedia(compactQuery);
  media.addEventListener("change", update);
  return () => media.removeEventListener("change", update);
}

export function useCompactMovements() {
  return useSyncExternalStore(
    subscribe,
    () => window.matchMedia(compactQuery).matches,
    () => false,
  );
}
