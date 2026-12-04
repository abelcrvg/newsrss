import { crawlGenericHomepage } from "./crawlers/base";
import { crawlG1 } from "./crawlers/g1";
import { crawlGE } from "./crawlers/ge";
import { crawlTecmundo, crawlVoxel } from "./crawlers/tecmundo";
import { crawlIGN } from "./crawlers/ign";
import { crawlTheVerge } from "./crawlers/theverge";
import { crawlUOL } from "./crawlers/uol";
import { SOURCES } from "./sources";
import { inferMissingDates } from "./time";
import type { NewsItem } from "./types";

export async function crawlSource(sourceId: string): Promise<NewsItem[]> {
  const source = SOURCES.find(item => item.id === sourceId);
  if (!source) throw new Error(`Fonte desconhecida: ${sourceId}`);
  if (source.id === "ge") return crawlGE();
  if (source.id === "g1") return crawlG1();
  if (source.id === "uol") return crawlUOL();
  if (source.id === "tecmundo") return crawlTecmundo();
  if (source.id === "voxel") return crawlVoxel();
  if (source.id === "ign-brasil") return crawlIGN();
  if (source.id === "the-verge") return crawlTheVerge();
  return crawlGenericHomepage(source);
}

const CONCURRENCY = 3;

async function mapWithConcurrency<T, R>(items: T[], limit: number, worker: (item: T) => Promise<R>): Promise<R[]> {
  const results = new Array<R>(items.length);
  let nextIndex = 0;
  const runners = Array.from({ length: Math.min(limit, items.length) }, async () => {
    while (nextIndex < items.length) {
      const index = nextIndex++;
      results[index] = await worker(items[index]);
    }
  });
  await Promise.allSettled(runners);
  return results;
}

export async function crawlAll(): Promise<NewsItem[]> {
  let succeeded = 0;
  const results = await mapWithConcurrency(SOURCES, CONCURRENCY, async source => {
    try {
      const items = await crawlSource(source.id);
      // Fill missing timestamps per source so undated stories are anchored to the
      // newest dated story of that source instead of being pushed to the end.
      const dated = inferMissingDates(items);
      if (dated.length > 0) succeeded += 1;
      return dated;
    } catch {
      return [] as NewsItem[];
    }
  });
  if (succeeded === 0) throw new Error("Nenhuma fonte respondeu agora. Tente novamente em instantes.");
  return results.flat().sort((a, b) => {
    const left = a.publishedAt ? Date.parse(a.publishedAt) : 0;
    const right = b.publishedAt ? Date.parse(b.publishedAt) : 0;
    return right - left;
  });
}
