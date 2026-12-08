import * as React from "react";
import { cn } from "cn";

function Textarea({ className, ...props }: React.ComponentProps<"textarea">) {
  return (
    <textarea
      data-slot="textarea"
      className={cn(
        "flex field-sizing-content min-h-16 w-full rounded-lg border border-input bg-transparent px-2.5 py-2 text-base transition-colors outline-none placeholder:text-muted-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:not-aria-invalid:border-ring disabled:cursor-not-allowed disabled:bg-input/50 disabled:opacity-50 aria-invalid:border-error-border aria-invalid:focus-visible:ring-0 aria-invalid:focus-visible:outline-1 aria-invalid:focus-visible:outline-error-border aria-invalid:focus-visible:outline-solid md:text-sm",
        className,
      )}
      {...props}
    />
  );
}

export { Textarea };
