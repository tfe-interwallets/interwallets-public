import { expect, it, vi } from "vitest";
import { refreshTransferData } from "./transfer-refresh";
import type { TransferResult } from "./types";
import { bffFetch } from "@/lib/bff";

vi.mock("@/lib/bff", () => ({ bffFetch: vi.fn() }));

it("preservesCompletedOnPartialRead", async () => {
  const result: TransferResult = {
    transfer: {
      account: "a",
      destination: "b",
      cents: 100,
      currency: "ARS",
      id: "t",
      occurredAt: "now",
      status: "completed",
    },
    snapshot: { history: [] },
  };
  vi.mocked(bffFetch)
    .mockResolvedValueOnce({
      providers: [{ status: "unavailable", accounts: [] }],
    })
    .mockRejectedValueOnce(new Error("offline"));
  const read = await refreshTransferData(result, new AbortController().signal);
  expect(read.result.transfer.status).toBe("completed");
  expect(read.partial).toBe(true);
  expect(read.movements).toBeNull();
  expect(bffFetch).toHaveBeenCalledTimes(2);
  const controller = new AbortController();
  controller.abort();
  await expect(
    refreshTransferData(result, controller.signal),
  ).rejects.toThrow();
});
