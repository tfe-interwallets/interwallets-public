"use client";

import { useEffect, useRef } from "react";

export function PageHeading({ children }: { children: string }) {
  const heading = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    heading.current?.focus({ preventScroll: true });
  }, [children]);

  return (
    <h1
      ref={heading}
      tabIndex={-1}
      className="text-[29px] leading-[1.3] font-semibold tracking-[-0.7px] outline-none md:text-4xl md:leading-[1.3] md:tracking-[-1.4px] lg:text-[38px] min-[90rem]:text-[43px]"
    >
      {children}
    </h1>
  );
}
