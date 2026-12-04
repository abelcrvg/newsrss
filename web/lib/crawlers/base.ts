import * as cheerio from "cheerio";
import type { NewsItem } from "../types";
import { absoluteUrl, cleanText, fetchHtml } from "../http";
import type { SourceConfig } from "../sources";
import { inferPublishedAt } from "../time";

const BAD_IMAGE = /(escudo|badge|crest|club-logo|team-logo|avatar|author|icon|logo|sprite|tracking|pixel|placeholder|banner|ads?)/i;
const NON_ARTICLE_PATH = /\/(busca|buscar|search|tag|tags|categoria|categorias|category|autor|autores|author|authors|coluna|colunas|column|columns|video|videos|podcast|podcasts|foto|fotos|galeria|galerias|newsletter|about|sobre|contato|contact|login|entrar|cadastro|register|privacy|privacidade|termos|termos-de-uso|cookies?|preferences|preferencias|ferramentas|tools|info|editorialguidelines|account|conta|signup|sign-up|subscribe|assine)(\/|$)/i;
const GENERIC_TITLE = /^(home|início|inicio|notícias|noticias|últimas notícias|ultimas noticias|vídeos|videos|fotos|podcasts|esportes|entretenimento|tecnologia|busca|buscar|pesquisa|mais lidas|mais lidos|ao vivo)$/i;
const JUNK_TITLE = /^(do not share or sell my info|set preferred source|read about our approach to external linking\.?|sign up to be the first.+|share or sell my info|simulador de investimentos|comparador de .+|carteira de acompanhamento|carro por assinatura)$/i;

export async function crawlGenericHomepage(source: SourceConfig): Promise<NewsItem[]> {
  const html = await fetchHtml(source.url);
  const $ = cheerio.load(html);
  const found = new Map<string, NewsItem>();

  $("article a[href], a[href]").each((_, el) => {
    if (found.size >= 100) return;
    const link = $(el);
    const url = absoluteUrl(link.attr("href") || "", source.url);
    if (!url || !sameHost(url, source.url) || !looksLikeArticle(url)) return;

    const root = link.closest("article, [class*='feed-post'], [class*='feed-item'], [class*='card'], [class*='story'], [class*='article'], [class*='headline'], [class*='tile']");
    const card = root.length ? root : link;
    // Prefer the longest meaningful leaf inside the link: card anchors often glue
    // a kicker ("Analysis", "Full report") to the headline without a space. Fall
    // back to the raw anchor text and only then to the card heading.
    const leafTitle = longestMeaningfulLeaf($, link);
    const linkTitle = cleanText(link.text());
    const headingTitle = cleanText(card.find("h1 a, h2 a, h3 a, h4 a").last().text())
      || cleanText(card.find("h1,h2,h3,h4").first().text());
    const title = leafTitle || (isUsableTitle(linkTitle) ? linkTitle : headingTitle);
    if (!isUsableTitle(title)) return;

    const subtitle = cleanText(card.find("p").first().text());
    const image = pickImage($, card, source.url);
    const item: NewsItem = {
      id: `${source.id}-${Buffer.from(url).toString("base64url")}`,
      source: source.name,
      category: source.category,
      title,
      subtitle: subtitle && subtitle !== title ? subtitle : undefined,
      url,
      image,
      // Read the date from the card itself (plus its URL) so the homepage's own
      // metadata is not incorrectly applied to every story on the page.
      publishedAt: inferPublishedAt(card.html() || "", url, source)
    };

    const existing = found.get(url);
    // The same URL is often linked twice: a wrapper around the whole card and
    // the headline itself. When the headline is a cleaner prefix/suffix of the
    // wrapper text, prefer it.
    const cleanerTitle = !!existing && title.length >= 20 && title.length < existing.title.length
      && (existing.title.startsWith(title) || existing.title.endsWith(title));
    if (!existing || (!existing.image && image) || cleanerTitle || title.length > existing.title.length + 12) {
      found.set(url, item);
    }
  });

  return Array.from(found.values());
}

function sameHost(a: string, b: string) {
  try {
    const left = new URL(a).hostname.replace(/^www\./, "");
    const right = new URL(b).hostname.replace(/^www\./, "");
    return left === right;
  } catch {
    return false;
  }
}

function looksLikeArticle(url: string) {
  try {
    const parsed = new URL(url);
    const path = parsed.pathname.toLowerCase().replace(/\/$/, "");
    if (!path || path === "/" || path.length < 8 || NON_ARTICLE_PATH.test(path)) return false;

    const segments = path.split("/").filter(Boolean);
    if (segments.length < 2) return false;

    const last = segments.at(-1) || "";
    const hasArticleMarker = /(^|\/)(noticia|news|article|materia|story|stories)(\/|$)/i.test(path);
    const hasSlug = /[a-z]/i.test(last) && last.length >= 12 && last.includes("-");
    return hasArticleMarker || hasSlug;
  } catch {
    return false;
  }
}

function longestMeaningfulLeaf($: cheerio.CheerioAPI, scope: cheerio.Cheerio<any>) {
  const leaves = scope.find("*").toArray()
    .filter(element => $(element).children().length === 0)
    .map(element => cleanText($(element).text()))
    .filter(text => isUsableTitle(text));
  return leaves.sort((a, b) => b.length - a.length)[0];
}

function isUsableTitle(title: string) {
  if (title.length < 20 || title.length > 240 || GENERIC_TITLE.test(title) || JUNK_TITLE.test(title)) return false;
  return /[a-záàâãéêíóôõúç]/i.test(title);
}

function pickImage($: cheerio.CheerioAPI, root: cheerio.Cheerio<any>, base: string) {
  const candidates: string[] = [];
  root.find("img, source").each((_, el) => {
    const node = $(el);
    const value = node.attr("src") || node.attr("data-src") || node.attr("data-original") || pickSrcset(node.attr("srcset"));
    if (!value || BAD_IMAGE.test(value)) return;
    const absolute = absoluteUrl(value, base);
    if (absolute && !candidates.includes(absolute)) candidates.push(absolute);
  });
  return candidates[0];
}

function pickSrcset(value?: string) {
  if (!value) return undefined;
  return value
    .split(",")
    .map(part => part.trim().split(/\s+/)[0])
    .filter(Boolean)
    .at(-1);
}
