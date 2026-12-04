export const USER_AGENT = "NewsRSS/2.0 (+https://github.com/abelcrvg/newsrss)";

const DEFAULT_TIMEOUT_MS = 15_000;

export async function fetchHtml(url: string, timeoutMs = DEFAULT_TIMEOUT_MS) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const response = await fetch(url, {
      headers: {
        "user-agent": USER_AGENT,
        accept: "text/html,application/xhtml+xml"
      },
      signal: controller.signal,
      next: { revalidate: 120 }
    });
    if (!response.ok) throw new Error(`Fonte respondeu HTTP ${response.status}`);
    return await response.text();
  } finally {
    clearTimeout(timer);
  }
}

export function absoluteUrl(value: string, base: string) {
  try { return new URL(value, base).toString(); } catch { return ""; }
}

export function cleanText(value?: string) {
  return value?.replace(/\s+/g, " ").trim() || "";
}
