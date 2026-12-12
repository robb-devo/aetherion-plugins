import { go } from "../lib/router";
import { tap } from "../lib/native";

/**
 * Title of the two chat pages. On the PC it is just the page's name; on the phone both names stand side by side and a
 * tap switches between KI-Aufgaben and the PC agent (both live behind the one "KI" tab).
 */
export function ChatTitle({ page }: { page: "ki" | "agent" }) {
  const item = (id: "ki" | "agent", label: string) => (
    <button
      type="button"
      className={page === id ? "on" : ""}
      aria-current={page === id ? "page" : undefined}
      onClick={() => {
        if (page === id) return;
        tap("light");
        go(id);
      }}
    >
      {label}
    </button>
  );
  return (
    <span className="chat-title">
      {item("ki", "KI-Aufgaben")}
      {item("agent", "Agent")}
    </span>
  );
}
