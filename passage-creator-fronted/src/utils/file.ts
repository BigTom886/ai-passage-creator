/**
 * 文件名清洗：去掉 Windows / macOS / Linux 不合法的字符，
 * 合并连续空白并截断长度，避免下载时被浏览器或系统拒绝。
 */
export function sanitizeFileName(name: string, fallback = 'article'): string {
  const cleaned = name
    .replace(/[\\/:*?"<>|\r\n\t]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 60)
  return cleaned || fallback
}
