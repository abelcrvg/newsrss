import type { SourceConfig } from "./sources";

/** Tries to recover a publication timestamp from common HTML/URL signals. */
export function inferPublishedAt(html: string, url: string, source: SourceConfig): string | undefined {
  const candidates: string[] = [];

  const metaPattern = /<meta[^>]+(?:property|name)\s*=\s*["'](article:published_time|pubdate|date|datePublished|parsely-pub-date|og:article:published_time|dc.date|dcterms.date)["'][^>]+content\s*=\s*["']([^"']+)["']/gi;
  const metaPatternReversed = /<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["'](article:published_time|pubdate|date|datePublished|parsely-pub-date|og:article:published_time|dc.date|dcterms.date)["']/gi;
  for (const match of html.matchAll(metaPattern)) candidates.push(match[2]);
  for (const match of html.matchAll(metaPatternReversed)) candidates.push(match[1]);

  const timeTag = /<time[^>]+(?:datetime|pubdate)\s*=\s*["']([^"']+)["']/gi;
  for (const match of html.matchAll(timeTag)) candidates.push(match[1]);

  const jsonLd = /<script[^>]+type\s*=\s*["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi;
  for (const match of html.matchAll(jsonLd)) {
    try {
      const parsed = JSON.parse(match[1]);
      const nodes: unknown[] = [];
      const visit = (value: unknown) => {
        if (!value || typeof value !== "object") return;
        if (Array.isArray(value)) value.forEach(visit);
        else {
          nodes.push(value);
          if ("@graph" in value && Array.isArray((value as { "@graph": unknown })["@graph"])) {
            (value as { "@graph": unknown[] })["@graph"].forEach(visit);
          }
        }
      };
      visit(parsed);
      for (const node of nodes) {
        const record = node as Record<string, unknown>;
        const raw = record.datePublished ?? record.dateCreated ?? record.uploadDate;
        if (typeof raw === "string") candidates.push(raw);
      }
    } catch {
      // Ignore malformed JSON-LD.
    }
  }

  const pathUrl = new URL(url);
  // Numeric paths: /2026/12/04/, /2026-12-04/ and BBC-style /article/20261204-...
  const dateInPath = pathUrl.pathname.match(/\/(20\d{2})[-/]?(\d{1,2})[-/]?(\d{1,2})(?:\/|-|$)/)
    || pathUrl.pathname.match(/\/article\/(20\d{2})(\d{2})(\d{2})/);
  if (dateInPath) candidates.push(`${dateInPath[1]}-${dateInPath[2].padStart(2, "0")}-${dateInPath[3].padStart(2, "0")}T12:00:00Z`);

  // Guardian-style paths: /2026/dec/04/story-slug
  const monthNames = ["jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"];
  const namedMonth = pathUrl.pathname.match(/\/(20\d{2})\/(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\/(\d{1,2})(?:\/|$)/i);
  if (namedMonth) {
    const month = String(monthNames.indexOf(namedMonth[2].toLowerCase()) + 1).padStart(2, "0");
    candidates.push(`${namedMonth[1]}-${month}-${namedMonth[3].padStart(2, "0")}T12:00:00Z`);
  }

  const dateText = html.match(/\b(\d{1,2})[\/-](\d{1,2})[\/-](20\d{2})\b/);
  if (dateText) candidates.push(`${dateText[3]}-${dateText[2].padStart(2, "0")}-${dateText[1].padStart(2, "0")}T12:00:00Z`);

  for (const candidate of candidates) {
    const timestamp = Date.parse(candidate);
    if (!Number.isNaN(timestamp)) return new Date(timestamp).toISOString();
  }

  const relative = relativeTimestamp(html);
  if (relative !== undefined) return new Date(relative).toISOString();

  return undefined;
}

/** Parses "22 mins ago" / "há 2 horas" / "ontem" labels found on listing cards. */
function relativeTimestamp(html: string): number | undefined {
  const now = Date.now();
  const unitMs = (token: string) => {
    const value = token.toLowerCase();
    if (value.startsWith("min")) return 60_000;
    if (value === "h" || value.startsWith("hr") || value.startsWith("hour") || value.startsWith("hora")) return 3_600_000;
    return 86_400_000;
  };

  const english = html.match(/\b(\d+)\s*(mins?|minutes?|hrs?|hours?|days?|d)\s+ago\b/i);
  if (english) return now - Number(english[1]) * unitMs(english[2]);

  const portuguese = html.match(/\bhá\s+(\d+)\s*(minutos?|horas?|dias?)\b/i);
  if (portuguese) return now - Number(portuguese[1]) * unitMs(portuguese[2]);

  if (/\bontem\b/i.test(html)) return now - 86_400_000;
  return undefined;
}

const FALLBACK_STEP_MS = 60_000;

/**
 * Assigns a synthetic publication time to stories whose source does not expose a
 * date. They are anchored just below the newest dated story in the same batch (or
 * to "now" when the whole batch is undated) instead of being sorted to the end,
 * which could hide important news.
 */
export function inferMissingDates<T extends { publishedAt?: string }>(items: T[], now = Date.now()): T[] {
  const parsed = items.map(item => (item.publishedAt ? Date.parse(item.publishedAt) : NaN));
  const dates = parsed.filter(value => !Number.isNaN(value));
  if (dates.length === items.length) return items;

  const anchor = dates.length ? Math.max(...dates) : now;
  let offset = 0;
  return items.map((item, index) => {
    if (!Number.isNaN(parsed[index])) return item;
    offset += 1;
    return { ...item, publishedAt: new Date(anchor - offset * FALLBACK_STEP_MS).toISOString() };
  });
}
