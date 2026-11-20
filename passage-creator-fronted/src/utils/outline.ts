import type { ArticleOutlineItem } from '@/types/article'

/**
 * 把流式大纲的 Markdown 解析成结构化大纲。
 *
 * 约定格式：
 * ```
 * ## 一、章节标题
 * - 要点一
 * - 要点二
 * ```
 * 流式过程中文本可能只到一半，因此每个 token 到达时解析结果都会重新计算，
 * 已闭合的章节会立即出现。
 */
export function parseOutlineMarkdown(markdown: string): ArticleOutlineItem[] {
  const items: ArticleOutlineItem[] = []
  let current: ArticleOutlineItem | null = null

  for (const rawLine of markdown.split('\n')) {
    const line = rawLine.trim()
    if (!line || line.startsWith('```')) {
      continue
    }

    if (line.startsWith('#')) {
      const title = line.replace(/^#+/, '').trim()
      if (!title) {
        continue
      }
      current = { section: items.length + 1, title, points: [] }
      items.push(current)
      continue
    }

    if (current && (line.startsWith('- ') || line.startsWith('* ') || line.startsWith('· '))) {
      const point = line.slice(2).trim()
      if (point) {
        current.points.push(point)
      }
    }
  }

  return items
}
