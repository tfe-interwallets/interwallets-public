"use client";

import { useEffect, useRef } from "react";

export function BalanceHeading() {
  const heading = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    heading.current?.focus({ preventScroll: true });
  }, []);

  return (
    <h1
      ref={heading}
      tabIndex={-1}
      className="text-3xl font-semibold tracking-tight"
    >
      Saldos
    </h1>
  );
}
