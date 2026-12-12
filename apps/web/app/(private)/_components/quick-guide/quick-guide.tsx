"use client";

import { driver, type DriveStep } from "driver.js";
import { useEffect, useRef, useState } from "react";
import { createPortal, flushSync } from "react-dom";
// [MOCK-DEMO-INACTIVO] Integración 1 — legacy fixtures of Saldos, Movimientos and Billeteras (Sauce/Junco/Ceibo):
// import { exampleBalances } from "@/lib/balances/demo-balances";
// import { exampleMovements } from "@/lib/movements/demo-movements";
// import { emptyMovementFilters } from "@/lib/movements/movement-filters";
// import { demoSyncTime, walletProviders } from "@/lib/wallets/demo-wallets";
import { exampleBalanceSnapshot } from "@/lib/balances/example-balances";
import { movementWallets } from "@/lib/movements/demo-movements";
import { exampleMovementView } from "@/lib/movements/example-movements";
import { exampleTransferHistory } from "@/lib/transfers/demo-transfers";
import { walletBalances } from "@/lib/wallets/demo-wallets";
import {
  exampleLinkProvider,
  exampleWalletView,
} from "@/lib/wallets/example-wallets";
import { BalancesView } from "../../balances/_components/balances-view";
import { MovementDetail } from "../../movements/_components/movement-detail";
import { MovementsView } from "../../movements/_components/movements-view";
import { TransfersView } from "../../transfers/_components/transfers-view";
import { WalletDialog } from "../../wallets/_components/wallet-dialog";
import { WalletsView } from "../../wallets/_components/wallets-view";
import { PrivateHeader } from "../private-header";
import "driver.js/dist/driver.css";
import "../../movements/movements-layout.css";
import "../../transfers/transfers-layout.css";
import "./quick-guide.css";

// The quick guide is an illustrative tour: it keeps rendering static fixtures, never API data. Saldos, Movimientos
// and Billeteras use the contract v2 (Integración 3); Transferencias keeps its legacy demo data.
// [MOCK-DEMO-INACTIVO] Integración 1 — former fixtures:
// const walletExample = { connections: [], unavailable: [], syncedAt: demoSyncTime, balances: {} };
// const movementExample = { consultedAt: "2026-12-01T19:00:00-03:00", movements: exampleMovements };
// const junco = walletProviders.find(({ id }) => id === "junco")!;
const transferExample = {
  balances: walletBalances,
  history: exampleTransferHistory,
};
const pendingTransfer = exampleTransferHistory[0];
const noAction = () => {};
const noFocus = () => null;

const steps = [
  {
    path: "/balances",
    target: '[data-guide-target="navigation"]',
    title: "El menú principal",
    description:
      "Desde acá podés ir a Billeteras, Saldos, Movimientos y Transferencias.",
  },
  {
    path: "/wallets",
    target: '[data-guide-target="link"]',
    title: "Vinculá una billetera",
    description:
      "En Billeteras, elegí Vincular y seleccioná el proveedor que querés conectar.",
  },
  {
    path: "/wallets",
    target: '[data-guide-target="consent"]',
    title: "Revisá el permiso",
    description:
      "Leé qué acceso solicita Interwallets. Al elegir Autorizar se vinculan las cuentas que informa el proveedor.",
  },
  {
    path: "/balances",
    target: '[data-guide-target="balances"]',
    title: "Consultá tus saldos",
    description:
      "Los totales se agrupan por moneda y tipo de saldo. En el desglose podés ver cuánto aporta cada cuenta.",
  },
  {
    path: "/movements",
    target: "[data-movements-toolbar]",
    title: "Encontrá un movimiento",
    description:
      "Usá la búsqueda o los filtros para acotar la lista. Abrí una operación para consultar su detalle.",
  },
  {
    path: "/transfers",
    target: `[data-transfer-reference="${pendingTransfer.id}"]`,
    title: "Abrí un envío",
    description:
      "En Transferencias, entrá en Historial y elegí el envío que querés consultar.",
  },
  {
    path: "/transfers",
    target: '[data-guide-target="status"]',
    title: "Leé el estado del envío",
    description:
      "Puede estar completado, rechazado o pendiente de verificación. Si sigue pendiente, usá Consultar estado.",
  },
] as const;

export default function QuickGuide({ onClose }: { onClose: () => void }) {
  const [index, setIndex] = useState(0);
  const scene = useRef<HTMLDivElement>(null);
  const path = steps[index].path;

  useEffect(() => {
    const stage = scene.current;
    const shell = document.getElementById("private-shell");
    if (!stage || !shell) return;

    const findTarget = (selector: string) =>
      Array.from(stage.querySelectorAll<HTMLElement>(selector)).find(
        (element) => element.offsetWidth > 0 && element.offsetHeight > 0,
      );
    const compact = window.matchMedia("(width < 48rem)");
    const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)");
    function placement(
      step: number,
    ): Pick<NonNullable<DriveStep["popover"]>, "side" | "align"> {
      if (step === 6)
        return { side: compact.matches ? "top" : "left", align: "center" };
      if (step === 2 && compact.matches)
        return { side: "top", align: "center" };
      return {
        side: "bottom",
        align: step >= 3 && !compact.matches ? "start" : "center",
      };
    }
    const tourSteps: DriveStep[] = steps.map(
      ({ target, title, description }, step) => ({
        element: () => findTarget(target) ?? stage,
        popover: {
          title,
          description,
          ...placement(step),
        },
      }),
    );

    const tour = driver({
      steps: tourSteps,
      animate: !reducedMotion.matches,
      overlayColor: "#151515",
      overlayOpacity: 0.41,
      stagePadding: 6,
      stageRadius: 10,
      popoverOffset: 10,
      overlayClickBehavior: "none",
      disableActiveInteraction: true,
      popoverClass: "quick-guide-popover",
      showProgress: true,
      progressText: "Guía rápida · {{current}} de {{total}}",
      nextBtnText: "Siguiente",
      prevBtnText: "Atrás",
      doneBtnText: "Finalizar",
      closeBtnLabel: "Cerrar guía",
      onNextClick: () => showStep(1),
      onPrevClick: () => showStep(-1),
      onPopoverRender: (
        { wrapper, title, description, progress, closeButton },
        { state },
      ) => {
        const progressRow = document.createElement("div");
        progressRow.className = "quick-guide-progress-row";
        progress.id = "quick-guide-progress";
        progressRow.append(progress, closeButton);
        wrapper.insertBefore(progressRow, title);
        wrapper.setAttribute("aria-labelledby", `${progress.id} ${title.id}`);
        wrapper.setAttribute("aria-describedby", description.id);
        wrapper.setAttribute("aria-modal", "true");
        wrapper.toggleAttribute(
          "data-guide-final",
          state.activeIndex === steps.length - 1,
        );
      },
      onDestroyed: () => {
        if (!disposing) onClose();
      },
    });
    let disposing = false;
    const scrollExample = (step: number) => {
      stage.scrollTop = 0;
      if (placement(step).side !== "bottom") return;
      const target = findTarget(steps[step].target);
      if (target) {
        // Leave space for the popover below a tall highlight on short screens.
        const popoverSpace = 268;
        stage.scrollTop = Math.max(
          0,
          target.getBoundingClientRect().bottom +
            popoverSpace -
            stage.clientHeight,
        );
      }
    };

    function showStep(direction: -1 | 1) {
      const next = (tour.getActiveIndex() ?? 0) + direction;
      if (next < 0) return;
      if (next === steps.length) {
        tour.destroy();
        return;
      }
      flushSync(() => setIndex(next));
      scrollExample(next);
      tour.moveTo(next);
    }

    function updatePlacement() {
      tourSteps.forEach(({ popover }, step) => {
        if (popover) Object.assign(popover, placement(step));
      });
      scrollExample(tour.getActiveIndex() ?? 0);
      tour.refresh();
    }

    function updateMotion() {
      tour.setConfig({ ...tour.getConfig(), animate: !reducedMotion.matches });
    }

    function closeOnEscape(event: KeyboardEvent) {
      if (event.key !== "Escape" || !tour.isActive()) return;
      // A dialog under the tour must keep its state when Escape closes the guide.
      event.preventDefault();
      event.stopImmediatePropagation();
      tour.destroy();
    }

    const fullscreenScroll = document.documentElement.style.overflow;
    const previousInert = shell.inert;
    shell.inert = true;
    document.documentElement.style.overflow = "hidden";
    tour.drive();
    reducedMotion.addEventListener("change", updateMotion);
    window.addEventListener("resize", updatePlacement);
    window.addEventListener("keydown", closeOnEscape, true);

    return () => {
      disposing = true;
      reducedMotion.removeEventListener("change", updateMotion);
      window.removeEventListener("resize", updatePlacement);
      window.removeEventListener("keydown", closeOnEscape, true);
      tour.destroy();
      document.documentElement.style.overflow = fullscreenScroll;
      shell.inert = previousInert;
    };
  }, [onClose]);

  return createPortal(
    <div
      ref={scene}
      data-quick-guide-scene
      aria-hidden="true"
      inert
      className="fixed inset-0 z-[100] overflow-y-auto overscroll-contain bg-background"
    >
      <div className="mx-auto flex min-h-svh w-[calc(100%-2rem)] max-w-296 flex-col py-4 md:w-[calc(100%-4rem)] md:pt-6 lg:w-7/8 min-[90rem]:pt-7">
        <PrivateHeader notificationRead={false} examplePath={path} />
        <div className="mt-5 mb-6 flex-1 md:mt-6 lg:mt-7.25 min-[90rem]:mt-8">
          {path === "/balances" && (
            <BalancesView example={exampleBalanceSnapshot} />
          )}
          {path === "/wallets" && (
            <WalletsView
              // [ESCENARIO-DESACTIVADO] Integración 1 — props removed from WalletsView:
              // scenario="empty"
              // expanded={false}
              example={exampleWalletView}
            />
          )}
          {path === "/movements" && (
            <MovementsView
              // [ESCENARIO-DESACTIVADO] Integración 1 — prop removed from MovementsView:
              // scenario="complete"
              // [MOCK-DEMO-INACTIVO] antes: initialFilters={emptyMovementFilters}
              example={exampleMovementView}
            />
          )}
          {path === "/transfers" && (
            <TransfersView
              // [ESCENARIO-DESACTIVADO] Integración 1 — props removed from TransfersView:
              // scenario="complete"
              // outcome="completed"
              // verification="completed"
              initialTab="history"
              example={transferExample}
            />
          )}
        </div>
        <footer className="flex min-h-5 items-center justify-between gap-3 text-xs font-medium text-muted-foreground">
          <span>© 2026 Interwallets</span>
          <span>Datos simulados</span>
        </footer>
      </div>
      {index === 2 && (
        <WalletDialog
          compact={false}
          panel={{
            kind: "link",
            provider: exampleLinkProvider,
            fromChooser: true,
          }}
          open
          busy={false}
          snapshot={exampleWalletView}
          preview
          onClose={noAction}
          onChange={noAction}
          onConfirm={noAction}
          finalFocus={noFocus}
        />
      )}
      {index === 6 && (
        <MovementDetail
          movement={pendingTransfer}
          catalog={movementWallets}
          showAccount
          open
          onOpenChange={noAction}
          finalFocus={noFocus}
          preview
          ownTransfer={{
            note: "Junco todavía no confirmó la recepción. Podés consultar el estado con la misma referencia.",
            checking: false,
            onCheck: noAction,
          }}
        />
      )}
    </div>,
    document.body,
  );
}
