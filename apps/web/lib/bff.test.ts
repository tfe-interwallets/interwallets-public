// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { BffError, bffFetch } from "./bff";

const fetchMock = vi.fn();

beforeEach(() => vi.stubGlobal("fetch", fetchMock));
afterEach(() => {
  vi.unstubAllGlobals();
  fetchMock.mockReset();
});

describe("bffFetch", () => {
  it("GETs the BFF path without a body and returns the JSON", async () => {
    fetchMock.mockResolvedValue(Response.json({ ok: true }));

    await expect(bffFetch("balances")).resolves.toEqual({ ok: true });

    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe("/api/bff/balances");
    expect(init).toMatchObject({
      method: "GET",
      cache: "no-store",
      redirect: "error",
      headers: {},
      body: undefined,
    });
  });

  it("sends a JSON body with extra headers", async () => {
    fetchMock.mockResolvedValue(Response.json({ id: "IW-1" }));

    await bffFetch("transfers", {
      method: "POST",
      body: { amount: 1 },
      headers: { "Idempotency-Key": "k" },
    });

    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(init.headers).toEqual({
      "Content-Type": "application/json",
      "Idempotency-Key": "k",
    });
    expect(init.body).toBe('{"amount":1}');
  });

  it("throws a BffError with the error code of the BFF", async () => {
    fetchMock.mockResolvedValue(
      Response.json({ error: "conflict" }, { status: 409 }),
    );

    const error = await bffFetch("providers/sim-a/link", {
      method: "DELETE",
    }).catch((caught: unknown) => caught);

    expect(error).toBeInstanceOf(BffError);
    expect(error).toMatchObject({
      status: 409,
      code: "conflict",
      name: "BffError",
      message: "BFF request failed with status 409.",
    });
  });

  it("throws a BffError without code when the error body is not JSON", async () => {
    fetchMock.mockResolvedValue(new Response("Bad gateway", { status: 502 }));

    await expect(bffFetch("balances")).rejects.toMatchObject({
      status: 502,
      code: undefined,
    });
  });
});
