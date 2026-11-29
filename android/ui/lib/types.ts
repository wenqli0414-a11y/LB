export const categories = ['全部', '大模型', 'AI 编程', '研究', '开源'] as const;
export type Category = Exclude<typeof categories[number], '全部'>;
export type Article = {
  id: string; title: string; summary: string; whyItMatters: string;
  category: Category; source: string; url: string; publishedAt: string;
  dateNote?: string; originalLanguage?: boolean;
};
export type Highlight = { title: string; body: string; articleIds: string[] };
export type Report = {
  id: string; weekStart: string; weekEnd: string; title: string; intro: string;
  highlights: Highlight[]; takeaways: string[]; articleIds: string[]; generatedAt: string;
};
export type Feed = {
  articles: Article[]; reports: Report[]; bookmarks: string[];
  updatedAt: string | null; schedule: { enabled: boolean; label: string };
  userId: string | null;
};
export const sources = [
  { name: 'OpenAI', url: 'https://openai.com/news/', feed: 'https://openai.com/news/rss.xml' },
  { name: 'Google AI', url: 'https://blog.google/innovation-and-ai/', feed: 'https://blog.google/technology/ai/rss/' },
  { name: 'Hugging Face', url: 'https://huggingface.co/blog', feed: 'https://huggingface.co/blog/feed.xml' },
  { name: 'Anthropic', url: 'https://www.anthropic.com/news', feed: null },
  { name: 'Microsoft Research', url: 'https://www.microsoft.com/en-us/research/blog/', feed: 'https://www.microsoft.com/en-us/research/feed/' },
];
export function shortDate(date: string) {
  return new Date(`${date.slice(0, 10)}T12:00:00+08:00`).toLocaleDateString('zh-CN', { month: 'long', day: 'numeric', timeZone: 'Asia/Shanghai' });
}
