export type Theme = "light" | "night";

const KEY = "househub.theme";

/** The saved theme, or light when none is saved or storage is unavailable. */
export function loadTheme(): Theme {
  try {
    return window.localStorage.getItem(KEY) === "night" ? "night" : "light";
  } catch {
    return "light";
  }
}

export function saveTheme(theme: Theme): void {
  document.documentElement.dataset.theme = theme;
  try {
    window.localStorage.setItem(KEY, theme);
  } catch {
    // Storage can be blocked. The theme still applies for this visit.
  }
}
