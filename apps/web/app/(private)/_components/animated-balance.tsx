"use client";

import { animate } from "motion";
import { useEffect, useRef } from "react";
import { formatBalance } from "@/lib/balances/demo-balances";
import { formatMoney } from "@/lib/money";

function formatAmount(cents: number, currency: string | undefined) {
  return currency ? formatMoney(cents, currency) : formatBalance(cents);
}

/**
 * Integración 3: `currency` formats the amount with its ISO code (US$, EUR…). Without it, the legacy ARS format is
 * kept (Transferencias still shows demo data in pesos).
 */
export function AnimatedBalance({
  cents,
  currency,
}: {
  cents: number;
  currency?: string;
}) {
  const text = useRef<HTMLSpanElement>(null);
  const current = useRef(0);

  useEffect(() => {
    const node = text.current;
    if (!node) return;

    const preference = window.matchMedia("(prefers-reduced-motion: reduce)");

    const display = (value: number) => {
      current.current = Math.round(value);
      node.textContent = formatAmount(current.current, currency);
    };

    if (preference.matches || current.current === cents) {
      display(cents);
      return;
    }

    const animation = animate(current.current, cents, {
      duration: 0.28,
      ease: [0.23, 1, 0.32, 1],
      onUpdate: display,
    });

    function handlePreferenceChange() {
      if (preference.matches) {
        animation.stop();
        display(cents);
      }
    }

    preference.addEventListener("change", handlePreferenceChange);
    return () => {
      preference.removeEventListener("change", handlePreferenceChange);
      animation.stop();
    };
  }, [cents, currency]);

  return (
    <span className="inline-grid whitespace-nowrap">
      <span className="col-start-1 row-start-1 opacity-0 select-none motion-reduce:opacity-100 motion-reduce:select-text">
        {formatAmount(cents, currency)}
      </span>
      <span
        ref={text}
        aria-hidden="true"
        className="col-start-1 row-start-1 motion-reduce:hidden"
      >
        {formatAmount(0, currency)}
      </span>
    </span>
  );
}
