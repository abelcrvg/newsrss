import type { NewsCategory } from "./types";

export type SourceConfig = {
  id: string;
  name: string;
  url: string;
  category: NewsCategory;
};

/**
 * Web feed catalog. IDs, names and categories mirror the Android `SourceRegistry`
 * for the outlets supported by both clients; the web build intentionally keeps a
 * smaller subset because it crawls homepages at build/ISR time.
 */
export const SOURCES: SourceConfig[] = [
  { id: "ge", name: "ge", url: "https://ge.globo.com/", category: "football" },
  { id: "g1", name: "G1", url: "https://g1.globo.com/", category: "news" },
  { id: "uol", name: "UOL", url: "https://www.uol.com.br/", category: "news" },
  { id: "cnn-brasil", name: "CNN Brasil", url: "https://www.cnnbrasil.com.br/", category: "news" },
  { id: "infomoney", name: "InfoMoney", url: "https://www.infomoney.com.br/", category: "news" },
  { id: "tecmundo", name: "TecMundo", url: "https://www.tecmundo.com.br/", category: "technology" },
  { id: "canaltech", name: "Canaltech", url: "https://canaltech.com.br/", category: "technology" },
  { id: "tecnoblog", name: "Tecnoblog", url: "https://tecnoblog.net/", category: "technology" },
  { id: "olhar-digital", name: "Olhar Digital", url: "https://olhardigital.com.br/", category: "technology" },
  { id: "voxel", name: "Voxel", url: "https://www.tecmundo.com.br/voxel/", category: "games" },
  { id: "ign-brasil", name: "IGN Brasil", url: "https://br.ign.com/", category: "games" },
  { id: "the-verge", name: "The Verge", url: "https://www.theverge.com/", category: "english" },
  { id: "bbc-news", name: "BBC News", url: "https://www.bbc.com/news", category: "english" },
  { id: "guardian", name: "The Guardian", url: "https://www.theguardian.com/", category: "english" }
];
