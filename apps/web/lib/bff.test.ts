// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { BffError, bffFetch } from "./bff";

const signOutMock = vi.hoisted(() => vi.fn());
vi.mock("@/lib/access/sign-out", () => ({ signOut: signOutMock }));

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

  describe("expired access token", () => {
    const unauthorized = () =>
      Response.json({ error: "authentication_required" }, { status: 401 });
    const renewed = () => Response.json({ user: { id: "u1" } });
    const failedRenewal = () =>
      Response.json({ user: { id: "u1" }, error: "RefreshAccessTokenError" });

    // The "already signing out" flag lives in the module: each test loads a fresh copy of it.
    let request: typeof bffFetch;
    beforeEach(async () => {
      vi.resetModules();
      request = (await import("./bff")).bffFetch;
      vi.stubGlobal("window", {});
    });
    afterEach(() => signOutMock.mockReset());

    it("renews the session and retries once", async () => {
      fetchMock
        .mockResolvedValueOnce(unauthorized())
        .mockResolvedValueOnce(renewed())
        .mockResolvedValueOnce(Response.json({ ok: true }));

      await expect(request("balances")).resolves.toEqual({ ok: true });

      expect(fetchMock.mock.calls.map(([url]) => url)).toEqual([
        "/api/bff/balances",
        "/api/auth/session",
        "/api/bff/balances",
      ]);
      expect(signOutMock).not.toHaveBeenCalled();
    });

    it("signs out when Keycloak could not refresh the token", async () => {
      fetchMock
        .mockResolvedValueOnce(unauthorized())
        .mockResolvedValueOnce(failedRenewal());

      await expect(request("balances")).rejects.toMatchObject({
        status: 401,
        code: "authentication_required",
      });
      await vi.waitFor(() => expect(signOutMock).toHaveBeenCalledOnce());
      expect(fetchMock).toHaveBeenCalledTimes(2);
    });

    it("signs out when the retry is still unauthorized", async () => {
      fetchMock
        .mockResolvedValueOnce(unauthorized())
        .mockResolvedValueOnce(renewed())
        .mockResolvedValueOnce(unauthorized());

      await expect(request("balances")).rejects.toMatchObject({ status: 401 });
      await vi.waitFor(() => expect(signOutMock).toHaveBeenCalledOnce());
      expect(fetchMock).toHaveBeenCalledTimes(3);
    });

    it("signs out when the renewal endpoint answers with an error", async () => {
      fetchMock
        .mockResolvedValueOnce(unauthorized())
        .mockResolvedValueOnce(new Response("", { status: 500 }));

      await expect(request("balances")).rejects.toMatchObject({ status: 401 });
      await vi.waitFor(() => expect(signOutMock).toHaveBeenCalledOnce());
      expect(fetchMock).toHaveBeenCalledTimes(2);
    });

    it("signs out when the renewal request cannot reach the server", async () => {
      fetchMock
        .mockResolvedValueOnce(unauthorized())
        .mockRejectedValueOnce(new TypeError("Failed to fetch"));

      await expect(request("balances")).rejects.toMatchObject({ status: 401 });
      await vi.waitFor(() => expect(signOutMock).toHaveBeenCalledOnce());
    });

    it("signs out when the renewal answer is not JSON", async () => {
      fetchMock
        .mockResolvedValueOnce(unauthorized())
        .mockResolvedValueOnce(new Response("<html>", { status: 200 }));

      await expect(request("balances")).rejects.toMatchObject({ status: 401 });
      await vi.waitFor(() => expect(signOutMock).toHaveBeenCalledOnce());
    });

    it("shares one renewal between concurrent requests and signs out once", async () => {
      let answerRenewal: ((response: Response) => void) | undefined;
      fetchMock.mockImplementation((url: string) =>
        url === "/api/auth/session"
          ? new Promise<Response>((resolve) => {
              answerRenewal = resolve;
            })
          : Promise.resolve(unauthorized()),
      );

      const results = Promise.allSettled([
        request("balances"),
        request("movements"),
      ]);
      await vi.waitFor(() => expect(answerRenewal).toBeDefined());
      answerRenewal?.(failedRenewal());

      const outcomes = await results;
      expect(outcomes.map((outcome) => outcome.status)).toEqual([
        "rejected",
        "rejected",
      ]);
      const renewals = fetchMock.mock.calls.filter(
        ([url]) => url === "/api/auth/session",
      );
      expect(renewals).toHaveLength(1);
      await vi.waitFor(() => expect(signOutMock).toHaveBeenCalledOnce());
    });

    it("does not try to sign out outside the browser", async () => {
      vi.stubGlobal("window", undefined);
      fetchMock
        .mockResolvedValueOnce(unauthorized())
        .mockResolvedValueOnce(failedRenewal());

      await expect(request("balances")).rejects.toMatchObject({ status: 401 });
      // Let any pending sign-out start before asserting that none did.
      await new Promise((resolve) => setTimeout(resolve, 0));
      expect(signOutMock).not.toHaveBeenCalled();
    });
  });
});
