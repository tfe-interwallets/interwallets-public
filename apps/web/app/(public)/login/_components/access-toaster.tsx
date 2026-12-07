"use client";

import { X } from "lucide-react";

import { Toaster } from "@/components/ui/sonner";

export function AccessToaster() {
  return (
    <Toaster
      className="relative! mx-auto! mt-7! h-(--front-toast-height) min-h-20 w-full! max-w-89 max-[23rem]:mt-6! md:mt-8!"
      position="bottom-left"
      offset={0}
      mobileOffset={0}
      duration={Infinity}
      closeButton
      containerAriaLabel="Avisos de acceso"
      icons={{
        close: <X aria-hidden className="size-4" />,
      }}
      toastOptions={{
        unstyled: true,
        closeButtonAriaLabel: "Cerrar aviso",
        classNames: {
          toast:
            "flex min-h-20 w-full items-center gap-2.5 rounded-lg bg-destructive-surface px-3 py-2.5 font-sans text-error-text shadow-[0_2px_6px_rgb(21_21_21/0.06)] max-[23rem]:gap-1.5 max-[23rem]:px-2",
          icon: "grid size-8 shrink-0 place-items-center rounded-full bg-destructive text-destructive-foreground max-[23rem]:size-6",
          content: "flex min-w-0 flex-1 flex-col gap-1",
          title: "text-base leading-5 font-semibold",
          description: "text-sm leading-5",
          closeButton:
            "order-last grid size-11 shrink-0 cursor-pointer place-items-center rounded-full text-error-text hover:bg-destructive/10 focus-visible:outline-2 focus-visible:outline-ring",
        },
      }}
    />
  );
}
