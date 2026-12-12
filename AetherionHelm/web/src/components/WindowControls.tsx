import { useEffect, useState } from "react";

/** The Windows app has no Windows title bar: this is the page's own (minimise, maximise, close). Elsewhere it is nothing. */
interface WinApi {
  minimize(): void;
  toggleMaximize(): void;
  close(): void;
  state(): Promise<{ max: boolean; full: boolean } | null>;
  onState(fn: (s: { max: boolean; full: boolean }) => void): () => void;
}
export const winApi = (window as unknown as { lullvaneWin?: WinApi }).lullvaneWin;
if (winApi) document.documentElement.classList.add("frameless");

const Glyph = ({ d }: { d: string }) => (
  <svg width="10" height="10" viewBox="0 0 10 10" fill="none" stroke="currentColor" strokeWidth="1" aria-hidden>
    <path d={d} />
  </svg>
);

/** strip: a drag area along the top for screens without the top bar (start, sign-in) */
export function WindowControls({ strip }: { strip?: boolean }) {
  const [max, setMax] = useState(false);
  useEffect(() => {
    if (!winApi) return;
    winApi.state().then((s) => s && setMax(s.max), () => undefined);
    return winApi.onState((s) => setMax(s.max));
  }, []);
  if (!winApi) return null;
  return (
    <>
      {strip && <div className="drag-strip" />}
    <div className="winctl" data-win-controls>
      <button type="button" onClick={() => winApi.minimize()} aria-label="Minimieren" title="Minimieren">
        <Glyph d="M0.5 5h9" />
      </button>
      <button type="button" onClick={() => winApi.toggleMaximize()} aria-label={max ? "Verkleinern" : "Maximieren"} title={max ? "Verkleinern" : "Maximieren"}>
        {max ? <Glyph d="M2.5 2.5V0.5h7v7h-2M0.5 2.5h7v7h-7z" /> : <Glyph d="M0.5 0.5h9v9h-9z" />}
      </button>
      <button type="button" className="close" onClick={() => winApi.close()} aria-label="Schließen" title="Schließen">
        <Glyph d="M0.5 0.5l9 9M9.5 0.5l-9 9" />
      </button>
    </div>
    </>
  );
}
