package cn.liuyao.pocket;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.CustomBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.Text;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.renderer.html.UrlSanitizer;

final class MarkdownPage {
    static final String HOST = "liuyao.invalid";
    static final String CASE_HEADING = "所查卦例";
    static final String EVIDENCE_HEADING = "本次所引规则";
    static final String HEXAGRAM_HEADING = "对应卦象位置";
    static final String PICTURE_URL = "https://" + HOST + "/picture?id=";
    private static final Pattern PICTURE_PATH = Pattern.compile("典籍/[^/]+/卦象原图/\\d{4}_\\d{2}\\.png");
    private static final Pattern WIKI = Pattern.compile("!?\\[\\[([^|\\]\\n]+)(?:\\|([^\\]\\n]+))?]]");
    private static final Pattern PROTOCOL = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*:");
    private static final Pattern REPORT_FENCE = Pattern.compile("(?is)^```(?:markdown|md)[ \\t]*\\r?\\n(.*)\\r?\\n```[ \\t]*$");
    private static final Pattern RASTER = Pattern.compile("(?i)^data:image/(?:png|jpeg|gif|webp);base64,[a-z0-9+/=\\s]+$");
    private static final List<Extension> EXTENSIONS = Arrays.asList(TablesExtension.create(), StrikethroughExtension.create(),
            TaskListItemsExtension.create());
    private static final Parser PARSER = Parser.builder().extensions(EXTENSIONS).includeSourceSpans(IncludeSourceSpans.BLOCKS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().extensions(EXTENSIONS).escapeHtml(true)
            .sanitizeUrls(true).percentEncodeUrls(true).urlSanitizer(new UrlSanitizer() {
                @Override public String sanitizeLinkUrl(String url) { return url.startsWith("#") || webLink(url) ? url : ""; }
                @Override public String sanitizeImageUrl(String url) {
                    return RASTER.matcher(url).matches() || url.startsWith(PICTURE_URL) ? url : "";
                }
            }).attributeProviderFactory(context -> {
                Map<String, Integer> headings = new HashMap<>();
                return (node, tag, attributes) -> {
                    if (node instanceof Heading) {
                        String id = headingKey(textOf(node));
                        if (!id.isEmpty()) {
                            int number = headings.getOrDefault(id, 0);
                            headings.put(id, number + 1);
                            attributes.put("id", number == 0 ? id : id + "-" + number);
                        }
                    }
                };
            }).build();

    private MarkdownPage() {}

    static String renderReport(String response, Knowledge knowledge) {
        Knowledge.Note report = new Knowledge.Note("ai/report.md", "AI 解读.md", "AI 解读", "", "", reportMarkdown(response),
                java.util.Collections.emptyMap(), false);
        return render(report, knowledge);
    }

    static String reportMarkdown(String response) {
        String markdown = response.trim();
        Matcher wrapper = REPORT_FENCE.matcher(markdown);
        return wrapper.matches() ? wrapper.group(1) : markdown;
    }

    record HeadingLine(int line, int level) {}

    static List<HeadingLine> headingLines(String markdown) {
        List<HeadingLine> starts = new ArrayList<>();
        PARSER.parse(markdown).accept(new AbstractVisitor() {
            @Override public void visit(Heading heading) {
                if (!heading.getSourceSpans().isEmpty()) starts.add(new HeadingLine(heading.getSourceSpans().get(0).getLineIndex(), heading.getLevel()));
            }

        });
        return starts;
    }

    static List<String> reportSections(String markdown) {
        List<HeadingLine> starts = headingLines(markdown);
        List<String> lines = Arrays.asList(markdown.split("\\r\\n|[\\r\\n]", -1));
        List<String> sections = new ArrayList<>(starts.size());
        for (int i = 0; i < starts.size(); i++) {
            int end = i + 1 < starts.size() ? starts.get(i + 1).line() : lines.size();
            sections.add(String.join("\n", lines.subList(starts.get(i).line(), end)).trim());
        }
        return sections;
    }

    static String render(Knowledge.Note source, Knowledge knowledge) {
        return render(source, knowledge, -1);
    }

    static String render(Knowledge.Note source, Knowledge knowledge, int caseLine) {
        return render(source, knowledge, caseLine, CASE_HEADING);
    }

    static String render(Knowledge.Note source, Knowledge knowledge, int sourceLine, String markerTitle) {
        String markdown = source.body();
        if (!source.imported() && source.id().startsWith("典籍/")) {
            markdown = markdown.replaceAll("(?m)^</?details>[ \\t]*$", "")
                    .replaceAll("(?m)^<summary>([^<>]*)</summary>[ \\t]*$", "> $1");
        }
        Node document = PARSER.parse(markdown);
        document.accept(new AbstractVisitor() {
            private boolean marked;

            @Override public void visit(Paragraph paragraph) {
                mark(paragraph);
                super.visit(paragraph);
            }

            @Override public void visit(Heading heading) {
                mark(heading);
                super.visit(heading);
            }

            @Override public void visit(CustomBlock block) {
                mark(block);
                super.visit(block);
            }

            private void mark(Node block) {
                if (!marked && sourceLine >= 0 && block.getSourceSpans().stream().anyMatch(span -> span.getLineIndex() == sourceLine)) {
                    Heading marker = new Heading();
                    marker.setLevel(3);
                    marker.appendChild(new Text(markerTitle));
                    block.insertBefore(marker);
                    marked = true;
                }
            }

            @Override public void visit(Text node) {
                String text = node.getLiteral();
                Matcher match = WIKI.matcher(text);
                int end = 0;
                while (match.find()) {
                    if (end < match.start()) node.insertBefore(new Text(text.substring(end, match.start())));
                    String destination = match.group(1);
                    String caption = match.group(2) == null ? destination : match.group(2);
                    String url = localLink(source, knowledge, destination, true);
                    node.insertBefore(url == null ? new Text(caption) : namedLink(url, caption));
                    end = match.end();
                }
                if (end > 0) {
                    if (end < text.length()) node.insertBefore(new Text(text.substring(end)));
                    node.unlink();
                }
            }

            @Override public void visit(Link node) {
                String destination = node.getDestination();
                if (webLink(destination)) return;
                String url = localLink(source, knowledge, destination, false);
                if (url != null) node.setDestination(url);
                else replaceWithChildren(node);
            }

            @Override public void visit(Image node) {
                String destination = node.getDestination();
                if (RASTER.matcher(destination).matches()) return;
                if (!source.imported() && source.id().startsWith("典籍/") && !PROTOCOL.matcher(destination).find()) {
                    String path = Knowledge.relativePath(source, decode(destination));
                    if (isPicture(path)) {
                        Node parent = node.getParent();
                        String line = parent.getSourceSpans().isEmpty() ? ""
                                : "&line=" + parent.getSourceSpans().get(0).getLineIndex();
                        node.setDestination(PICTURE_URL + encode(path) + line);
                        return;
                    }
                }
                String alt = textOf(node);
                String caption = alt.isEmpty() ? "图片" : "图片 · " + alt;
                node.insertBefore(webLink(destination) ? namedLink(destination, caption) : new Text(caption));
                node.unlink();
            }
        });
        String content = RENDERER.render(document).replace("<table>", "<div class=\"table-scroll\"><table>")
                .replace("</table>", "</table></div>");
        return content;
    }

    private static Link namedLink(String url, String caption) {
        Link link = new Link(url, null);
        link.appendChild(new Text(caption));
        return link;
    }

    static boolean isPicture(String path) { return path != null && PICTURE_PATH.matcher(path).matches(); }

    private static void replaceWithChildren(Node node) {
        while (node.getFirstChild() != null) node.insertBefore(node.getFirstChild());
        node.unlink();
    }

    private static String localLink(Knowledge.Note source, Knowledge knowledge, String destination, boolean wiki) {
        if (destination.isEmpty() || PROTOCOL.matcher(destination).find() || destination.startsWith("//")) return null;
        int hash = destination.indexOf('#');
        String path = decode(hash < 0 ? destination : destination.substring(0, hash));
        String fragment = hash < 0 ? "" : decode(destination.substring(hash + 1));
        Knowledge.Note target = knowledge.findLink(source, path);
        if (target == null) return null;
        if (wiki || !fragment.matches("[\\p{L}\\p{N}_-]+")) fragment = headingKey(fragment);
        if (target.id().equals(source.id()) && !fragment.isEmpty()) return "#" + encode(fragment);
        return "https://" + HOST + "/note?id=" + encode(target.id()) + (fragment.isEmpty() ? "" : "&heading=" + encode(fragment));
    }

    static boolean webLink(String value) {
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            return ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) && uri.getHost() != null;
        } catch (IllegalArgumentException invalid) { return false; }
    }

    static String encode(String value) {
        try { return URLEncoder.encode(value, "UTF-8").replace("+", "%20"); }
        catch (UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }

    static String decode(String value) {
        try { return URLDecoder.decode(value.replace("+", "%2B"), "UTF-8"); }
        catch (IllegalArgumentException invalid) { return value; }
        catch (UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }

    private static String headingKey(String text) {
        return text.trim().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}\\s_-]", "")
                .replaceAll("\\s+", "-").replaceAll("^-+|-+$", "");
    }

    private static String textOf(Node node) {
        StringBuilder text = new StringBuilder();
        node.accept(new AbstractVisitor() {
            @Override public void visit(Text item) { text.append(item.getLiteral()); }
            @Override public void visit(Code item) { text.append(item.getLiteral()); }
        });
        return text.toString();
    }
}
