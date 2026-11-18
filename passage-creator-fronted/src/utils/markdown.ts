import MarkdownIt from 'markdown-it'

/**
 * 全局共享的 Markdown 渲染器。
 *
 * html: false 禁止 Markdown 源码里的原始 HTML，避免 XSS；
 * markdown-it 默认会拦截 javascript: 链接。
 */
const markdown = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
})

export function renderMarkdown(content?: string): string {
  return content ? markdown.render(content) : ''
}
