import { ExternalLink } from "lucide-react";
import { useApi } from "../lib/api";
import { Banner, Button, PageHead } from "../components/ui";

/** Live map (BlueMap) of the survival server. The address comes from the panel server ("mapUrl" in helm.json). */
export function Karte() {
  const { data, error } = useApi<{ url: string }>("/api/map");
  const url = data?.url ?? "";
  return (
    <div className="page">
      <PageHead
        title="Karte"
        sub="Live-Karte vom Überlebensserver: Welt, Spieler und Orte"
        actions={
          url ? (
            <Button variant="tinted" icon={<ExternalLink />} onClick={() => window.open(url, "_blank", "noopener")}>
              In neuem Tab öffnen
            </Button>
          ) : undefined
        }
      />
      {error && <Banner tone="red">{error.message}</Banner>}
      {data && !url && <Banner tone="orange">Es ist noch keine Karte eingerichtet (mapUrl in helm.json).</Banner>}
      {url && (
        <iframe
          title="Livekarte"
          src={url}
          referrerPolicy="no-referrer"
          style={{ width: "100%", height: "calc(100vh - 190px)", minHeight: 420, border: 0, borderRadius: 18, background: "rgba(0,0,0,.25)" }}
          allow="fullscreen"
        />
      )}
    </div>
  );
}
