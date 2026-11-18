package com.wc.ai_passage_creator.service.impl;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Entities;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 文章导出 PDF：Markdown → XHTML → PDF（openhtmltopdf）。
 *
 * 渲染器自己拉配图会被 Pexels 之类的图源以 403 拒绝（默认 User-Agent 被拦），
 * 所以配图先用带浏览器 UA 的 HttpClient 并发下载、压缩，再内联成 data URI。
 *
 * openhtmltopdf 只能嵌入 PDF 支持的字体子集，中文必须显式注册一个中文 TTF，
 * 否则页面上只剩空白方块，所以这里通过 {@code article.pdf.font-path} 指定字体文件。
 */
@Slf4j
@Service
public class ArticlePdfService {

    /** 注册给 CSS 使用的字体族名 */
    private static final String FONT_FAMILY = "ArticleCJK";

    /** 未配置 font-path 时按顺序尝试的常见中文 TTF（TTC 字体集无法直接加载） */
    private static final List<String> DEFAULT_FONT_PATHS = List.of(
            "C:/Windows/Fonts/simhei.ttf",
            "C:/Windows/Fonts/Deng.ttf",
            "C:/Windows/Fonts/simkai.ttf",
            "/usr/share/fonts/truetype/arphic/ukai.ttf",
            "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttf");

    /** 匹配 <img src="...">：分组依次为前缀、地址、引号 */
    private static final Pattern IMG_SRC_PATTERN = Pattern.compile("(<img[^>]*?\\ssrc=\")([^\"]+)(\")");

    /** 单张配图最大体积，超过就保留原地址交给渲染器处理 */
    private static final int MAX_IMAGE_BYTES = 10 * 1024 * 1024;

    private static final Duration IMAGE_TIMEOUT = Duration.ofSeconds(20);

    /** 配图压缩后的最大宽度，避免把 940px+ 的原图塞进 PDF 撑大文件 */
    private static final int MAX_IMAGE_WIDTH = 1200;

    private static final String IMAGE_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/124.0 Safari/537.36";

    private static final String CSS = """
            @page { size: A4; margin: 18mm 16mm; }
            * { box-sizing: border-box; }
            body {
                font-family: 'ArticleCJK', sans-serif;
                -fs-pdf-font-embed: embed;
                -fs-pdf-font-encoding: Identity-H;
                font-size: 11pt;
                line-height: 1.8;
                color: #1f1f1f;
            }
            h1.article-title { font-size: 20pt; line-height: 1.4; margin: 0 0 6pt; }
            p.article-subtitle { margin: 0 0 18pt; font-size: 11pt; color: #595959; }
            h1 { font-size: 18pt; margin: 20pt 0 10pt; }
            h2 { font-size: 15pt; margin: 18pt 0 8pt; page-break-after: avoid; }
            h3 { font-size: 12.5pt; margin: 14pt 0 6pt; page-break-after: avoid; }
            p { margin: 0 0 8pt; }
            ul, ol { margin: 0 0 8pt; padding-left: 16pt; }
            li { margin: 0 0 4pt; }
            img { display: block; max-width: 100%; margin: 10pt auto; page-break-inside: avoid; }
            blockquote {
                margin: 0 0 10pt;
                padding: 2pt 0 2pt 8pt;
                border-left: 2pt solid #d9d9d9;
                color: #595959;
            }
            code { font-size: 10pt; background: #f5f5f5; }
            pre {
                margin: 0 0 10pt;
                padding: 8pt;
                background: #f6f8fa;
                word-wrap: break-word;
                page-break-inside: avoid;
            }
            table { width: 100%; margin: 0 0 10pt; border-collapse: collapse; }
            th, td { padding: 4pt 6pt; border: 0.5pt solid #e5e5e5; text-align: left; vertical-align: top; }
            """;

    private final List<Extension> extensions = List.of(TablesExtension.create());
    private final Parser markdownParser = Parser.builder().extensions(extensions).build();
    private final HtmlRenderer htmlRenderer = HtmlRenderer.builder().extensions(extensions).build();

    /** 用于并发下载配图 */
    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    /** 指定的中文字体文件，为空时按 DEFAULT_FONT_PATHS 依次尝试 */
    @Value("${article.pdf.font-path:}")
    private String fontPath;

    /** 解析后的字体文件缓存 */
    private volatile File resolvedFont;

    /**
     * 把文章渲染成 PDF 并写进输出流。
     *
     * @param title    主标题，可为空
     * @param subtitle 副标题，可为空
     * @param markdown 带配图的 Markdown 正文
     * @param out      响应输出流
     */
    public void renderTo(String title, String subtitle, String markdown, OutputStream out) {
        ThrowUtils.throwIf(StrUtil.isBlank(markdown), ErrorCode.OPERATION_ERROR, "正文为空，无法导出 PDF");

        long start = System.currentTimeMillis();
        String html = buildHtml(title, subtitle, markdown);
        long htmlCost = System.currentTimeMillis() - start;

        try {
            long renderStart = System.currentTimeMillis();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.useFont(resolveFont(), FONT_FAMILY);
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            log.info("文章导出 PDF 完成：预处理 {} ms，渲染输出 {} ms，总计 {} ms",
                    htmlCost, System.currentTimeMillis() - renderStart,
                    System.currentTimeMillis() - start);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("文章导出 PDF 失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "导出 PDF 失败：" + e.getMessage());
        }
    }

    private String buildHtml(String title, String subtitle, String markdown) {
        // Markdown 渲染出的 HTML 不是合法 XML，openhtmltopdf 解析前要转成 XHTML
        String bodyHtml = toXhtml(htmlRenderer.render(markdownParser.parse(markdown)));
        // 配图先并发下好再内联，避开渲染器默认 UA 被图源 403 的问题
        bodyHtml = inlineRemoteImages(bodyHtml);

        StringBuilder html = new StringBuilder(4096);
        html.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\" /><style>")
                .append(CSS)
                .append("</style></head><body>");
        if (StrUtil.isNotBlank(title)) {
            html.append("<h1 class=\"article-title\">").append(Entities.escape(title)).append("</h1>");
        }
        if (StrUtil.isNotBlank(subtitle)) {
            html.append("<p class=\"article-subtitle\">").append(Entities.escape(subtitle)).append("</p>");
        }
        html.append(bodyHtml).append("</body></html>");
        return html.toString();
    }

    private String toXhtml(String html) {
        Document document = Jsoup.parseBodyFragment(html);
        document.outputSettings()
                .syntax(Document.OutputSettings.Syntax.xml)
                .charset(StandardCharsets.UTF_8)
                .escapeMode(Entities.EscapeMode.xhtml);
        return document.body().html();
    }

    /** 把正文里的远程配图并发下载、压缩后内联成 data URI */
    private String inlineRemoteImages(String xhtml) {
        Matcher matcher = IMG_SRC_PATTERN.matcher(xhtml);
        Set<String> urls = new LinkedHashSet<>();
        while (matcher.find()) {
            String url = matcher.group(2);
            if (url.startsWith("http://") || url.startsWith("https://")) {
                urls.add(url);
            }
        }
        if (urls.isEmpty()) {
            return xhtml;
        }

        long start = System.currentTimeMillis();
        Map<String, String> dataUris = new HashMap<>();
        List<CompletableFuture<Void>> tasks = new ArrayList<>(urls.size());
        for (String src : urls) {
            // XHTML 里的地址被转义过（&amp;），下载必须用还原后的真实地址
            String url = Entities.unescape(src);
            tasks.add(httpClient
                    .sendAsync(newImageRequest(url), HttpResponse.BodyHandlers.ofByteArray())
                    .orTimeout(IMAGE_TIMEOUT.getSeconds(), TimeUnit.SECONDS)
                    .thenAccept(response -> {
                        String dataUri = toDataUri(url, response);
                        if (dataUri != null) {
                            synchronized (dataUris) {
                                dataUris.put(src, dataUri);
                            }
                        }
                    })
                    .exceptionally(e -> {
                        log.warn("配图下载失败，保留原地址：{}（{}）", url, e.getMessage());
                        return null;
                    }));
        }
        CompletableFuture.allOf(tasks.toArray(new CompletableFuture[0])).join();
        log.info("配图预处理：共 {} 张，内联 {} 张，耗时 {} ms",
                urls.size(), dataUris.size(), System.currentTimeMillis() - start);

        if (dataUris.isEmpty()) {
            return xhtml;
        }

        Matcher replacer = IMG_SRC_PATTERN.matcher(xhtml);
        StringBuilder builder = new StringBuilder(xhtml.length());
        while (replacer.find()) {
            String src = replacer.group(2);
            String dataUri = dataUris.get(src);
            replacer.appendReplacement(builder, Matcher.quoteReplacement(
                    replacer.group(1) + (dataUri == null ? src : dataUri) + replacer.group(3)));
        }
        replacer.appendTail(builder);
        return builder.toString();
    }

    private HttpRequest newImageRequest(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(IMAGE_TIMEOUT)
                .header("User-Agent", IMAGE_USER_AGENT)
                // 只接受 JPEG / PNG / GIF：PDFBox 不认 AVIF、WebP，
                // 一旦图源返回这些格式，图片会在 PDF 里静默丢失
                .header("Accept", "image/jpeg,image/png,image/gif;q=0.8")
                .GET()
                .build();
    }

    private String toDataUri(String url, HttpResponse<byte[]> response) {
        if (response.statusCode() != 200) {
            log.warn("配图下载失败，状态码 {}：{}", response.statusCode(), url);
            return null;
        }
        byte[] body = response.body();
        if (body == null || body.length == 0) {
            return null;
        }
        if (body.length > MAX_IMAGE_BYTES) {
            log.warn("配图超过 {} MB，保留原地址：{}", MAX_IMAGE_BYTES / 1024 / 1024, url);
            return null;
        }

        String headerMime = response.headers().firstValue("Content-Type")
                .map(value -> value.split(";")[0].trim().toLowerCase())
                .orElse("");
        if (!headerMime.isEmpty() && !headerMime.startsWith("image/")) {
            // 图源返回了错误页/防盗链页面，不能再当成图片内联
            log.warn("配图响应不是图片（{}），跳过：{}", headerMime, url);
            return null;
        }

        // 原图直接塞进 PDF 会被存成未压缩位图（几张图就能到 10MB 以上），先降采样并转 JPEG
        byte[] compressed = compressToJpeg(body);
        if (compressed != null) {
            return toDataUriString("image/jpeg", compressed);
        }

        // 解不出来的格式（avif / webp 等）PDFBox 也无法渲染，内联进去只会让图片静默消失
        String mime = headerMime.isEmpty() ? guessImageMime(url) : headerMime;
        if (!mime.equals("image/jpeg") && !mime.equals("image/png") && !mime.equals("image/gif")) {
            log.warn("配图格式 {} 无法嵌入 PDF，跳过：{}", mime, url);
            return null;
        }
        return toDataUriString(mime, body);
    }

    private String toDataUriString(String mime, byte[] bytes) {
        return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    /** 降采样并转成 JPEG；无法解码（如 webp）时返回 null，由调用方原样内联 */
    private byte[] compressToJpeg(byte[] raw) {
        try (ByteArrayInputStream in = new ByteArrayInputStream(raw)) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                return null;
            }
            BufferedImage canvas = image;
            if (image.getWidth() > MAX_IMAGE_WIDTH) {
                int width = MAX_IMAGE_WIDTH;
                int height = Math.max(1, Math.round(image.getHeight() * (width / (float) image.getWidth())));
                canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = canvas.createGraphics();
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                        RenderingHints.VALUE_RENDER_QUALITY);
                graphics.drawImage(image, 0, 0, width, height, Color.WHITE, null);
                graphics.dispose();
            } else if (image.getType() != BufferedImage.TYPE_INT_RGB) {
                // JPEG 不支持透明通道，铺白底避免透明区域变黑
                canvas = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = canvas.createGraphics();
                graphics.drawImage(image, 0, 0, Color.WHITE, null);
                graphics.dispose();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(canvas, "jpg", out)) {
                return null;
            }
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            log.debug("配图压缩失败，改为原样内联", e);
            return null;
        }
    }

    private String guessImageMime(String url) {
        String lower = url.toLowerCase();
        if (lower.contains(".png")) {
            return "image/png";
        }
        if (lower.contains(".webp")) {
            return "image/webp";
        }
        if (lower.contains(".gif")) {
            return "image/gif";
        }
        return "image/jpeg";
    }

    /** 取第一个可读的字体文件，结果缓存，避免每篇文章重复探活 */
    private File resolveFont() {
        File cached = resolvedFont;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (resolvedFont != null) {
                return resolvedFont;
            }
            List<String> candidates = new ArrayList<>();
            if (StrUtil.isNotBlank(fontPath)) {
                candidates.add(fontPath.trim());
            }
            candidates.addAll(DEFAULT_FONT_PATHS);

            for (String candidate : candidates) {
                File file = new File(candidate);
                if (file.isFile() && file.canRead()) {
                    log.info("文章导出 PDF 使用字体：{}", file.getAbsolutePath());
                    resolvedFont = file;
                    return file;
                }
            }
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                    "未找到可用的中文字体，请通过 article.pdf.font-path 配置一个中文 TTF 字体文件");
        }
    }
}
