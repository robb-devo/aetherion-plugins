// Popups on the PC screen (Windows app) and noticing a new panel version.
// The Windows app shows popups in the top-left corner of the screen, over any other app; elsewhere they stay in the page.
import { useEffect } from "react";

export interface ScreenPopup {
  id?: string;
  kind?: "done" | "error" | "ask" | "info" | "update";
  title: string;
  text?: string;
  /** "reload": the popup carries a button that loads the new panel */
  action?: "reload";
  /** page to open on a click, e.g. "alerts" */
  page?: string;
  sticky?: boolean;
}
type Win = { lullvaneAI?: { notify?: (n: ScreenPopup) => void } };
const native = (window as unknown as Win).lullvaneAI?.notify;

/** true if the popup went to the screen (Windows app); the caller can fall back to an in-page toast. */
export function screenPopup(n: ScreenPopup): boolean {
  if (!native) return false;
  try {
    native(n);
    return true;
  } catch {
    return false;
  }
}

const mainScript = (html: string) => /<script[^>]+src="([^"]*\/assets\/index-[^"]+\.js)"/.exec(html)?.[1] ?? null;

/** Looks every few minutes whether the server has a newer panel. PC: a popup with "Neu laden". Phone: reloads by itself the next time the app comes back to the front. */
export function useBridgeUpdates() {
  useEffect(() => {
    if (__DEMO__) return;
    const mine = (document.querySelector('script[type="module"][src*="/assets/index-"]') as HTMLScriptElement | null)?.getAttribute("src");
    if (!mine) return;
    let told = false;
    let pending = false;
    const check = async () => {
      if (told) return;
      try {
        const r = await fetch("/", { cache: "no-store" });
        const now = r.ok ? mainScript(await r.text()) : null;
        if (!now || now === mine) return;
        told = true;
        if (!screenPopup({ id: "panel-update", kind: "update", title: "Bridge aktualisiert", text: "Eine neue Version ist da. Ein Klick lädt sie, laufende Agent-Aufgaben laufen weiter.", action: "reload", sticky: true })) pending = true;
      } catch {
        /* offline: next time */
      }
    };
    const back = () => {
      if (document.visibilityState === "visible" && pending) location.reload();
      else if (document.visibilityState === "visible") void check();
    };
    const t = setInterval(check, 3 * 60_000);
    document.addEventListener("visibilitychange", back);
    return () => {
      clearInterval(t);
      document.removeEventListener("visibilitychange", back);
    };
  }, []);
}
