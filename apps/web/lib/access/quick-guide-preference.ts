const quickGuideKey = "interwallets.quick-guide.v1";

export function queueQuickGuideOnFirstSignIn() {
  try {
    if (localStorage.getItem(quickGuideKey) === null) {
      localStorage.setItem(quickGuideKey, "pending");
    }
  } catch {
    // An unavailable preference store must not interfere with signing in.
  }
}

export function consumeQuickGuideAutoStart() {
  try {
    if (localStorage.getItem(quickGuideKey) !== "pending") return false;
    localStorage.setItem(quickGuideKey, "seen");
    return true;
  } catch {
    return false;
  }
}
