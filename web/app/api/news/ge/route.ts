import { NextResponse } from "next/server";
import { crawlGE } from "../../../../lib/crawlers/ge";
import { inferMissingDates } from "../../../../lib/time";

export const runtime = "nodejs";
export const revalidate = 120;

export async function GET() {
  try {
    const items = inferMissingDates(await crawlGE());
    return NextResponse.json({ source: "GE", fetchedAt: new Date().toISOString(), count: items.length, items }, { headers: { "cache-control": "public, s-maxage=120, stale-while-revalidate=600" } });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Falha ao consultar o GE";
    return NextResponse.json({ error: message }, { status: 502 });
  }
}
