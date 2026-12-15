import { BellRing, Bot, Brain, Clock, Compass, Cpu, Flag, Gavel, Lightbulb, ListChecks, LayoutGrid, MessagesSquare, MessageSquareQuote, ScrollText, Server, Settings, ShieldCheck, Sparkles, Terminal, Users, Wrench, type LucideIcon } from "lucide-react";
import { t } from "../lib/i18n";
import { createStore } from "../lib/store";

export interface NavItem {
  id: string;
  label: string;
  icon: LucideIcon;
  perm?: string;
  hint?: string;
}

export const NAV: { group: string; items: NavItem[] }[] = [
  {
    group: "Lullvane",
    items: [
      { id: "beta", label: "Road to Beta", icon: Compass, hint: "Where we are and what comes next" },
      { id: "befehle", label: "Commands", icon: Terminal, hint: "Every command, found fast" },
      { id: "robb", label: "Robb's List", icon: ListChecks, hint: "Your items, sorted by status" },
      { id: "feedback", label: "Feedback", icon: MessageSquareQuote, hint: "What others have said" },
      { id: "befunde", label: "Claude's Findings", icon: Wrench, hint: "What stood out during checks" },
      { id: "ideen", label: "Idea Parking Lot", icon: Lightbulb, hint: "Ideas that are waiting" },
    ],
  },
  {
    group: "AI",
    items: [
      { id: "ki", label: "AI Tasks", icon: Sparkles, hint: "Tasks run with your own Anthropic key" },
      { id: "agent", label: "Agent", icon: Bot, hint: "Claude works on your PC (repo, servers)" },
      { id: "lokal", label: "Local · Lull", icon: Brain, hint: "Your own AI on your graphics card: plugins, test servers, training" },
      { id: "claude", label: "Claude Time", icon: Clock, hint: "Your hours with Claude on this PC, and the Discord status" },
    ],
  },
  {
    group: "Network",
    items: [
      { id: "overview", label: t("Overview"), icon: LayoutGrid, hint: t("The network at a glance") },
      { id: "servers", label: t("Servers"), icon: Server, hint: t("TPS, console, controls") },
      { id: "host", label: "Hetzner", icon: Cpu, perm: "host.view", hint: t("CPU, RAM, disks, network") },
    ],
  },
  {
    group: "Community",
    items: [
      { id: "players", label: t("Players"), icon: Users, perm: "players.view", hint: t("Search, profiles, inventories") },
      { id: "activity", label: t("Chat & activity"), icon: MessagesSquare, hint: t("Live chat, commands, joins") },
      { id: "reports", label: t("Reports"), icon: Flag, hint: t("In-game /report") },
      { id: "punishments", label: t("Punishments"), icon: Gavel, perm: "players.view", hint: t("Bans and mutes") },
    ],
  },
  {
    group: "Team",
    items: [
      { id: "alerts", label: t("Alerts"), icon: BellRing, hint: t("What needs attention") },
      { id: "audit", label: t("Audit log"), icon: ScrollText, perm: "audit.view", hint: t("Who did what") },
      { id: "team", label: "Team", icon: ShieldCheck, hint: t("Accounts and roles") },
      { id: "settings", label: t("Settings"), icon: Settings, hint: t("Account, security, alerts") },
    ],
  },
];

export const ALL_NAV = NAV.flatMap((g) => g.items);
export const navLabel = (id: string) => ALL_NAV.find((n) => n.id === id)?.label ?? id;

export type GlobalSheet = null | { kind: "broadcast"; server?: string } | { kind: "punish"; type?: "ban" | "mute"; name?: string } | { kind: "more" };
export const ui = createStore<{ palette: boolean; sheet: GlobalSheet }>({ palette: false, sheet: null });
export const openSheet = (sheet: GlobalSheet) => ui.set((s) => ({ ...s, sheet }));
export const openPalette = (palette = true) => ui.set((s) => ({ ...s, palette }));
