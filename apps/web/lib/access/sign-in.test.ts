import { afterEach, expect, it, vi } from "vitest";
import { signIn } from "@/lib/access/auth";
import { signInWithKeycloak } from "./sign-in";
import { requestStepUp } from "./step-up";

vi.mock("@/lib/access/auth", () => ({ signIn: vi.fn() }));

afterEach(() => {
  vi.unstubAllEnvs();
  vi.clearAllMocks();
});

it("requests a second factor on sign-in only in integrated mode", async () => {
  vi.stubEnv("TRANSFER_INTEGRATED", "false");
  await signInWithKeycloak();
  expect(signIn).toHaveBeenLastCalledWith("keycloak", {
    redirectTo: "/balances",
  });

  vi.stubEnv("TRANSFER_INTEGRATED", "true");
  await signInWithKeycloak();
  expect(signIn).toHaveBeenLastCalledWith(
    "keycloak",
    { redirectTo: "/balances" },
    { acr_values: "2" },
  );
});

it.each([
  ["/transfers", "/transfers"],
  ["//other.example", "/wallets"],
])(
  "requests a fresh OTP for %s with a local return path",
  async (path, target) => {
    await requestStepUp(path);
    expect(signIn).toHaveBeenCalledWith(
      "keycloak",
      { redirectTo: target },
      { acr_values: "2", prompt: "login", max_age: "0" },
    );
  },
);
