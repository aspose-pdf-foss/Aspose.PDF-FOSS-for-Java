package org.aspose.pdf.sdm.html;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.aspose.pdf.Color;
import org.aspose.pdf.html.CssContext;
import org.aspose.pdf.html.CssStyleParser;
import org.aspose.pdf.html.HtmlTagParser;
import org.aspose.pdf.sdm.BlockStyle;
import org.aspose.pdf.sdm.CodeBlock;
import org.aspose.pdf.sdm.Container;
import org.aspose.pdf.sdm.Figure;
import org.aspose.pdf.sdm.Heading;
import org.aspose.pdf.sdm.InlineImage;
import org.aspose.pdf.sdm.LineBreak;
import org.aspose.pdf.sdm.LinkInline;
import org.aspose.pdf.sdm.ListBlock;
import org.aspose.pdf.sdm.ListItem;
import org.aspose.pdf.sdm.Opaque;
import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Quote;
import org.aspose.pdf.sdm.Resource;
import org.aspose.pdf.sdm.ResourceRef;
import org.aspose.pdf.sdm.Run;
import org.aspose.pdf.sdm.SdmBlock;
import org.aspose.pdf.sdm.SdmDocument;
import org.aspose.pdf.sdm.SdmIds;
import org.aspose.pdf.sdm.SdmInline;
import org.aspose.pdf.sdm.SourceRef;
import org.aspose.pdf.sdm.Table;
import org.aspose.pdf.sdm.TableCell;
import org.aspose.pdf.sdm.TableRow;
import org.aspose.pdf.sdm.TextStyle;
import org.aspose.pdf.sdm.ThematicBreak;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * IR Stage 4, PART 1 — the <b>HTML &rarr; SDM reader</b>: the inverse of the
 * Stage-3 {@link SdmHtmlWriter}. It parses HTML with the zero-dep
 * {@link HtmlTagParser}, resolves the CSS cascade HERE (per IR spec §10.3) via
 * {@link CssStyleParser}/{@link CssContext} — user-agent emphasis, {@code <style>}
 * rules by specificity, inline {@code style}, and inheritance — and emits SDM
 * nodes carrying the FINAL computed {@link TextStyle}/{@link BlockStyle} (the SDM
 * carries no cascade; writers read final values).
 *
 * <p>The supported CSS is a documented subset (font family/size/weight/style,
 * text-decoration, color/background, text-align, margins, text-indent,
 * line-height); anything else is recorded on the {@link HtmlReadReport} rather
 * than silently ignored. Unknown elements degrade to {@link Opaque}.</p>
 */
public final class HtmlSdmReader {

    /** Base-14 default the CssContext seeds; used to detect explicit overrides. */
    private static final String DEFAULT_FAMILY = "Helvetica";
    private static final double DEFAULT_SIZE = 12.0;
    private static final java.util.regex.Pattern HTML_WHITESPACE =
            java.util.regex.Pattern.compile("[\\t\\n\\f\\r ]+");
    private static final java.util.regex.Pattern DYNAMIC_PSEUDO = java.util.regex.Pattern.compile(
            ":(?:hover|active|focus|focus-visible|focus-within|visited|target)(?![\\w-])",
            java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern PSEUDO_ELEMENT = java.util.regex.Pattern.compile(
            "::[a-z-]+|:(?:before|after|first-line|first-letter)(?![\\w-])",
            java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern ATTRIBUTE_SELECTOR_HEAD = java.util.regex.Pattern.compile(
            "^([^\\s~|^$*!=]+)\\s*(~=|\\|=|\\^=|\\$=|\\*=|=)");

    private java.util.UUID nsDoc;
    private long seq;
    private HtmlReadReport report;
    private final List<CssRule> styleRules = new ArrayList<>();
    private final List<CssRule> beforeRules = new ArrayList<>();
    private final List<CssRule> afterRules = new ArrayList<>();
    private final java.util.Map<Element, String> formOwners = new java.util.IdentityHashMap<>();
    /** Base for resolving relative {@code <img>}/{@code <link>} references (may be null). */
    private String baseUri;
    private org.aspose.pdf.LoadOptions.ResourceLoadingStrategy resourceLoader;
    private final java.util.Map<String, LoadedResource> stylesheets = new java.util.HashMap<>();
    /** Whether {@code http:}/{@code https:} resources may be fetched (default false). */
    private boolean allowNetwork;
    private org.aspose.pdf.HtmlMediaType mediaType = org.aspose.pdf.HtmlMediaType.Print;
    private double mediaWidth = 612, mediaHeight = 792;
    private org.aspose.pdf.sdm.ResourceTable documentResources;

    /**
     * Reads HTML into an SDM document.
     *
     * @param html    the HTML source
     * @param baseUri the base URI (may be null)
     * @param options read options (may be null)
     * @return the SDM document (never null)
     */
    public SdmDocument read(String html, String baseUri, HtmlReadOptions options) {
        if (html == null) {
            throw new IllegalArgumentException("html must not be null");
        }
        this.nsDoc = SdmIds.uuidV5(SdmIds.NS_PRODUCT, "html:" + (baseUri == null ? "" : baseUri));
        this.seq = 0;
        this.report = new HtmlReadReport();
        this.styleRules.clear();
        this.beforeRules.clear();
        this.afterRules.clear();
        this.formOwners.clear();
        this.baseUri = baseUri;
        this.resourceLoader = options != null ? options.getResourceLoader() : null;
        this.stylesheets.clear();
        this.allowNetwork = options != null && options.isAllowNetwork();
        this.mediaType = options != null ? options.getMediaType() : org.aspose.pdf.HtmlMediaType.Print;
        this.mediaWidth = options != null ? options.getMediaWidth() : 612;
        this.mediaHeight = options != null ? options.getMediaHeight() : 792;

        org.w3c.dom.Document dom;
        try {
            dom = HtmlTagParser.parse(html);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("HTML parse failed: " + e.getMessage(), e);
        }
        SdmDocument sdm = new SdmDocument();
        sdm.setNsDoc(nsDoc);
        documentResources = sdm.getResources();

        Element root = dom.getDocumentElement();
        Element head = firstChild(root, "head");
        Element body = firstChild(root, "body");
        if (body == null) {
            body = root; // tolerate fragment
        }
        // Author stylesheets participate in the cascade in document order.
        collectStylesheets(root);
        if (head != null) {
            Element title = firstChild(head, "title");
            if (title != null) {
                sdm.getMetadata().setTitle(textContent(title).trim());
            }
            // Round-trip the source page geometry (<meta name="page-size" content="W H">).
            NodeList metas = head.getElementsByTagName("meta");
            for (int i = 0; i < metas.getLength(); i++) {
                Element m = (Element) metas.item(i);
                if ("page-size".equalsIgnoreCase(m.getAttribute("name"))) {
                    String[] wh = m.getAttribute("content").trim().split("\\s+");
                    if (wh.length == 2) {
                        sdm.getMetadata().getCustom().put("page-width", wh[0]);
                        sdm.getMetadata().getCustom().put("page-height", wh[1]);
                    }
                }
            }
        }
        if (options != null && options.isCollectPageRules()) {
            collectPageRules(root, sdm, options.getMediaType());
        }
        // display:none removes the complete box subtree, including controls.
        if (isDisplayNone(body)) {
            return sdm;
        }
        String lang = root.getAttribute("lang");
        if (lang != null && !lang.isEmpty()) {
            sdm.getMetadata().setLang(lang);
        }

        // Our own PDF->HTML fixed-layout export is a stack of <div class="page">
        // boxes, each holding absolutely positioned <span> text over a full-page
        // <img class="v"> vector underlay. That is NOT reflowable content — walk
        // it back into fixed pages so the PDF->HTML->PDF round-trip reproduces the
        // source verbatim instead of collapsing every positioned run into flow.
        java.util.List<Element> fixedPages = fixedLayoutPageDivs(body);
        if (fixedPages != null) {
            buildFixedLayout(fixedPages, sdm);
            return sdm;
        }

        CssContext htmlCtx = resolveStyle(root, new CssContext());
        CssContext rootCtx = body == root ? htmlCtx : resolveStyle(body, htmlCtx);
        // CSS backgrounds propagate from the root, or from body when the root
        // has a transparent background, to the page canvas (CSS 2.2, 14.2).
        if ("html".equalsIgnoreCase(root.getTagName())) {
            Color canvas = htmlCtx.getBackgroundColor();
            if (canvas == null && body != root) canvas = rootCtx.getBackgroundColor();
            if (canvas != null) {
                sdm.getMetadata().getCustom().put("html-canvas-background", Integer.toString(colorToInt(canvas)));
            }
        }
        walkBlocks(body, rootCtx, sdm.getChildren(), sdm);
        return sdm;
    }

    // ---- Fixed-layout (PDF->HTML export) round-trip -------------------------

    /**
     * Detects our own fixed-layout HTML export: the {@code body} is a sequence of
     * {@code <div class="page">} boxes whose content is absolutely positioned. Any
     * one page carrying a {@code <span>} with a {@code left:}/{@code top:} inline
     * style (or a full-page {@code <img class="v">} underlay) is the signature.
     * Returns the ordered page divs, or {@code null} for ordinary reflow HTML.
     */
    private java.util.List<Element> fixedLayoutPageDivs(Element body) {
        java.util.List<Element> pages = new java.util.ArrayList<>();
        NodeList kids = body.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element el = (Element) n;
            if ("div".equalsIgnoreCase(el.getTagName()) && (hasClassToken(el, "page")
                    || "1".equals(el.getAttribute("data-aspose-fixed-page")))
                    && styleLenPt(el, "width") != null && styleLenPt(el, "height") != null) {
                pages.add(el);
            } else {
                return null; // a non-page top-level block -> not our fixed export
            }
        }
        if (pages.isEmpty()) {
            return null;
        }
        // Confirm positioned content lives inside (guards against a coincidental
        // class="page" wrapper around ordinary flow markup).
        for (Element p : pages) {
            if (hasPositionedContent(p)) {
                return pages;
            }
        }
        return null;
    }

    /** Whether {@code el} has a descendant span/img carrying an absolute position. */
    private static boolean hasPositionedContent(Element el) {
        NodeList spans = el.getElementsByTagName("span");
        for (int i = 0; i < spans.getLength(); i++) {
            String s = ((Element) spans.item(i)).getAttribute("style");
            if (s != null && s.contains("left:") && s.contains("top:")) {
                return true;
            }
        }
        return el.getElementsByTagName("img").getLength() > 0;
    }

    /**
     * Rebuilds the fixed-layout pages into the SDM: one page group per
     * {@code <div class="page">}, a full-page image underlay painted out of flow,
     * and each positioned {@code <span>} as a framed paragraph placed at its exact
     * page coordinate ({@code frame-x-pt}/{@code frame-y-pt}, honoured by
     * {@code SdmPdfLayout}). Coordinates are px == pt (the writer emits at scale 1),
     * so they are read raw, not through the CSS 96dpi px->pt conversion.
     */
    private void buildFixedLayout(java.util.List<Element> pageDivs, SdmDocument sdm) {
        for (int pi = 0; pi < pageDivs.size(); pi++) {
            Element pageDiv = pageDivs.get(pi);
            double dispW = rawPt(pageDiv, "width", 612);
            double dispH = rawPt(pageDiv, "height", 792);
            // A /Rotate page: the writer wraps the positioned layers in a
            // rotation <div> and keeps their UNROTATED coordinates (the underlay
            // is pre-rasterised in the displayed orientation). We rebuild the PDF
            // page the way the source did — unrotated content + a page /Rotate —
            // so the text lands in its unrotated coordinate space and the viewer
            // turns the whole page. The underlay is un-rotated back to match.
            int rot = pageRotation(pageDiv);
            boolean swap = rot == 90 || rot == 270;
            double pageW = swap ? dispH : dispW;
            double pageH = swap ? dispW : dispH;
            if (pi == 0) {
                // First page seeds the document geometry (renderHtmlViaSdm reads
                // page-width/height + zero margins from the metadata).
                java.util.Map<String, String> c = sdm.getMetadata().getCustom();
                c.put("page-width", fmtNum(pageW));
                c.put("page-height", fmtNum(pageH));
                c.put("margin-left", "0");
                c.put("margin-right", "0");
                c.put("margin-top", "0");
                c.put("margin-bottom", "0");
                c.put("fixed-layout", "1");
            }
            java.util.List<SdmBlock> blocks = new java.util.ArrayList<>();
            collectFixed(pageDiv, blocks, sdm, pageW, pageH, rot);
            if (blocks.isEmpty()) {
                // A genuinely blank source page: keep it as an empty placeholder so
                // the page COUNT is preserved — dropping it would slide every later
                // page one position and wreck a page-by-page fidelity comparison.
                org.aspose.pdf.sdm.Paragraph blank = new org.aspose.pdf.sdm.Paragraph();
                assignId(blank);
                blocks.add(blank);
            }
            SdmBlock first = blocks.get(0);
            first.getAttributes().put("page-w-pt", pageW);
            first.getAttributes().put("page-h-pt", pageH);
            if (rot != 0) {
                first.getAttributes().put("page-rotate", rot);
            }
            if (pi > 0) {
                first.getAttributes().put("force-new-page", Boolean.TRUE);
            }
            sdm.getChildren().addAll(blocks);
        }
    }

    /** Depth-first collect of positioned spans (framed text) and imgs (out-of-flow
     *  backdrops) inside a fixed-layout page, in document order. */
    private void collectFixed(Element el, java.util.List<SdmBlock> out,
                              SdmDocument sdm, double pageW, double pageH, int rot) {
        NodeList kids = el.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element c = (Element) n;
            String tag = c.getTagName().toLowerCase(Locale.ROOT);
            if ("span".equals(tag)) {
                SdmBlock p = fixedTextBlock(c, pageW);
                if (p != null) {
                    out.add(p);
                }
            } else if ("img".equals(tag)) {
                SdmBlock fig = fixedImageBlock(c, sdm, pageW, pageH, rot);
                if (fig != null) {
                    out.add(fig);
                }
            } else if ("input".equals(tag) || "textarea".equals(tag) || "select".equals(tag)) {
                // A form control on a fixed-layout page: its box border is baked
                // into the vector underlay, but its VALUE is HTML text a browser
                // paints inside the box. Reproduce that value as positioned text so
                // our render shows the field content instead of an empty box (an
                // interactive AcroForm field is not needed for a faithful raster).
                SdmBlock p = framedText(c, fieldValueText(c, tag), pageW);
                if (p != null) {
                    // A PDF viewer clips a field's value to its box: a single-line
                    // <input> shows only the leading run that fits, a <textarea>
                    // only the top lines. Carry the box height so the layout drops
                    // overflow instead of wrapping the value down over the labels
                    // below it (corpus 39156: a Title value "…that goes over the
                    // box width" wrapped onto "Employee email address:", and the
                    // background-info field's line2..line7 ran off the page).
                    Double h = rawPtOrNull(c, "height");
                    if (h != null && h > 1) {
                        p.getAttributes().put("frame-h-pt", h);
                    }
                    out.add(p);
                }
            } else {
                // rotation wrapper / nested container: recurse
                collectFixed(c, out, sdm, pageW, pageH, rot);
            }
        }
    }

    /** The /Rotate of a fixed-layout page: the {@code rotate(Ndeg)} of the wrapper
     *  div the writer emits around the positioned layers (0 when none). */
    private static int pageRotation(Element pageDiv) {
        NodeList kids = pageDiv.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            String style = ((Element) n).getAttribute("style");
            if (style != null && style.contains("rotate(")) {
                int p = style.indexOf("rotate(");
                int q = style.indexOf("deg", p);
                if (q > p) {
                    try {
                        int deg = (int) Math.round(
                                Double.parseDouble(style.substring(p + 7, q).trim()));
                        return ((deg % 360) + 360) % 360;
                    } catch (NumberFormatException ignore) {
                        // unparseable transform -> treat as unrotated
                    }
                }
            }
        }
        return 0;
    }

    /** A positioned {@code <span>} -> a framed single-run paragraph. */
    private SdmBlock fixedTextBlock(Element span, double pageW) {
        return framedText(span, span.getTextContent(), pageW);
    }

    /** The display VALUE of a fixed-layout form control, or null when it carries
     *  no paintable text (checkbox/radio/button/hidden/password glyphs live in
     *  the vector underlay, not as text). */
    private static String fieldValueText(Element el, String tag) {
        if ("textarea".equals(tag)) {
            return el.getTextContent();
        }
        if ("select".equals(tag)) {
            NodeList opts = el.getElementsByTagName("option");
            Element first = null;
            for (int i = 0; i < opts.getLength(); i++) {
                Element o = (Element) opts.item(i);
                if (first == null) {
                    first = o;
                }
                if (o.hasAttribute("selected")) {
                    return o.getTextContent();
                }
            }
            return first != null ? first.getTextContent() : null;
        }
        // input: only text-like types show their value as glyphs.
        String type = el.getAttribute("type");
        if (type == null || type.isEmpty()) {
            type = "text";
        }
        switch (type.toLowerCase(Locale.ROOT)) {
            case "text": case "email": case "number": case "tel": case "url":
            case "search": case "date": case "time":
                return el.getAttribute("value");
            default: // checkbox/radio/button/submit/hidden/password/image/file...
                return null;
        }
    }

    /** A positioned element -> a framed single-run paragraph carrying {@code text}
     *  at the element's {@code left}/{@code top} with its font styling. Shared by
     *  positioned {@code <span>}s and the value text of fixed-layout form fields. */
    private SdmBlock framedText(Element span, String text, double pageW) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        Double left = rawPtOrNull(span, "left");
        Double top = rawPtOrNull(span, "top");
        if (left == null || top == null) {
            return null;
        }
        double fontSize = rawPt(span, "font-size", 12);
        org.aspose.pdf.sdm.TextStyle ts = new org.aspose.pdf.sdm.TextStyle();
        ts.setFontSize(fontSize);
        String family = styleRaw(span, "font-family");
        if (family != null && !family.isEmpty()) {
            ts.setFontFamily(family);
        }
        String weight = styleRaw(span, "font-weight");
        if (weight != null && weight.toLowerCase(Locale.ROOT).contains("bold")) {
            ts.setBold(true);
        }
        String fstyle = styleRaw(span, "font-style");
        if (fstyle != null && (fstyle.contains("italic") || fstyle.contains("oblique"))) {
            ts.setItalic(true);
        }
        Integer color = parseCssColor(styleRaw(span, "color"));
        if (color != null) {
            ts.setColor(color);
        }
        org.aspose.pdf.sdm.Paragraph p = new org.aspose.pdf.sdm.Paragraph();
        p.getInline().add(new org.aspose.pdf.sdm.Run(text, ts));
        p.getAttributes().put("frame-x-pt", left);
        p.getAttributes().put("frame-y-pt", top);
        // An element that declares its own width (a form field's box) wraps its
        // value inside that width, matching how a browser paints the control.
        // Positioned label spans carry no width, so they get a generous frame and
        // are never re-wrapped by a font-metric mismatch (the source already fit
        // them on one line).
        Double declaredW = rawPtOrNull(span, "width");
        double frameW = declaredW != null && declaredW > 1
                ? declaredW : Math.max(1, pageW - left);
        p.getAttributes().put("frame-w-pt", frameW);
        assignId(p);
        return p;
    }

    /** A positioned {@code <img>} (vector underlay {@code .v} or raster {@code .i})
     *  -> an out-of-flow, full-opacity backdrop figure at its page coordinate. */
    private SdmBlock fixedImageBlock(Element img, SdmDocument sdm,
                                     double pageW, double pageH, int rot) {
        ResourceRef ref = putImage(img, sdm);
        if (ref == null) {
            return null;
        }
        boolean underlay = hasClassToken(img, "v") || "1".equals(img.getAttribute("data-aspose-vector-underlay"));
        // The underlay is rasterised in the DISPLAYED orientation; the page we
        // build is unrotated (a /Rotate is set instead), so turn the underlay
        // back by -rot to match, letting the page rotation redisplay it.
        if (underlay && rot != 0) {
            Resource res = sdm.getResources().get(ref);
            if (res != null && res.getBytes() != null && res.getBytes().length > 0) {
                byte[] turned = rotateImageBytes(res.getBytes(), (360 - rot) % 360);
                if (turned != null) {
                    sdm.getResources().put(ref.getId(),
                            new Resource(Resource.Kind.IMAGE, turned, "image/png"));
                }
            }
        }
        Figure fig = new Figure(ref);
        double left = underlay ? 0 : rawPt(img, "left", 0);
        double top = underlay ? 0 : rawPt(img, "top", 0);
        double w = underlay ? pageW : rawPt(img, "width", pageW);
        double h = underlay ? pageH : rawPt(img, "height", pageH);
        fig.getAttributes().put("background", Boolean.TRUE);
        fig.getAttributes().put("pos-page-anchored", Boolean.TRUE);
        fig.getAttributes().put("pos-x-pt", left);
        fig.getAttributes().put("pos-y-pt", top);
        fig.getAttributes().put("display-width", w);
        fig.getAttributes().put("display-height", h);
        fig.getAttributes().put("background-opacity", 1.0);
        assignId(fig);
        return fig;
    }

    /** Reads a style length as raw points (px treated as pt, per the scale-1 export). */
    private static double rawPt(Element el, String prop, double def) {
        Double v = rawPtOrNull(el, prop);
        return v != null ? v : def;
    }

    private static Double rawPtOrNull(Element el, String prop) {
        String raw = styleRaw(el, prop);
        if (raw == null) {
            return null;
        }
        raw = raw.trim().toLowerCase(Locale.ROOT);
        if (raw.endsWith("px")) raw = raw.substring(0, raw.length() - 2);
        else if (raw.endsWith("pt")) raw = raw.substring(0, raw.length() - 2);
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Raw inline-style property value (uninterpreted), or null. */
    private static String styleRaw(Element el, String prop) {
        String style = el.getAttribute("style");
        if (style == null) {
            return null;
        }
        for (String d : style.split(";")) {
            int c = d.indexOf(':');
            if (c > 0 && d.substring(0, c).trim().equalsIgnoreCase(prop)) {
                return d.substring(c + 1).trim();
            }
        }
        return null;
    }

    /** Parses {@code rgb(r,g,b)} or {@code #rrggbb} to 0xAARRGGBB, or null. */
    private static Integer parseCssColor(String v) {
        if (v == null) {
            return null;
        }
        v = v.trim().toLowerCase(Locale.ROOT);
        try {
            if (v.startsWith("rgb")) {
                int lp = v.indexOf('('), rp = v.indexOf(')');
                if (lp < 0 || rp < 0) return null;
                String[] parts = v.substring(lp + 1, rp).split(",");
                if (parts.length < 3) return null;
                int r = Integer.parseInt(parts[0].trim());
                int g = Integer.parseInt(parts[1].trim());
                int b = Integer.parseInt(parts[2].trim());
                return 0xFF000000 | (r << 16) | (g << 8) | b;
            }
            if (v.startsWith("#") && v.length() == 7) {
                return 0xFF000000 | Integer.parseInt(v.substring(1), 16);
            }
        } catch (RuntimeException ignore) {
            // malformed colour -> default (black) at the layout layer
        }
        return null;
    }

    /** Formats a number without a trailing {@code .0} for metadata strings. */
    private static String fmtNum(double v) {
        if (v == Math.floor(v)) {
            return Long.toString((long) v);
        }
        return Double.toString(v);
    }

    /** Rotates a raster image clockwise by {@code deg} (0/90/180/270) and re-encodes
     *  it as PNG. Returns null on any failure (caller keeps the original bytes). */
    private static byte[] rotateImageBytes(byte[] png, int deg) {
        if (deg == 0) {
            return png;
        }
        try {
            java.awt.image.BufferedImage src =
                    javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
            if (src == null) {
                return null;
            }
            int w = src.getWidth(), h = src.getHeight();
            boolean swap = deg == 90 || deg == 270;
            java.awt.image.BufferedImage dst = new java.awt.image.BufferedImage(
                    swap ? h : w, swap ? w : h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = dst.createGraphics();
            java.awt.geom.AffineTransform at = new java.awt.geom.AffineTransform();
            switch (deg) {
                case 90:  at.translate(h, 0); at.rotate(Math.PI / 2); break;
                case 180: at.translate(w, h); at.rotate(Math.PI);     break;
                case 270: at.translate(0, w); at.rotate(3 * Math.PI / 2); break;
                default:  break;
            }
            g.drawImage(src, at, null);
            g.dispose();
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(dst, "png", out);
            return out.toByteArray();
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    /** @return the report from the most recent {@link #read} (fonts/CSS/opaque). */
    public HtmlReadReport getReport() {
        return report;
    }

    // ---- CSS ---------------------------------------------------------------

    /** Collects @page declarations in document order, independently of selector rules. */
    private void collectPageRules(Element root, SdmDocument sdm, org.aspose.pdf.HtmlMediaType media) {
        java.util.Map<String, PageDeclaration> general = new java.util.LinkedHashMap<>();
        java.util.Map<String, PageDeclaration> first = new java.util.LinkedHashMap<>();
        collectPageRulesFromNode(root, general, first, media);
        java.util.Map<String, String> out = sdm.getMetadata().getCustom();
        for (java.util.Map.Entry<String, PageDeclaration> e : general.entrySet())
            out.put("css-page-" + e.getKey(), e.getValue().value);
        for (java.util.Map.Entry<String, PageDeclaration> e : first.entrySet()) {
            if (!"margin-top".equals(e.getKey()) && !"margin-bottom".equals(e.getKey())) {
                report.addUnsupportedCss("@page :first " + e.getKey());
                continue;
            }
            PageDeclaration base = general.get(e.getKey());
            if (base == null || !base.important || e.getValue().important)
                out.put("css-page-first-" + e.getKey(), e.getValue().value);
        }
    }

    private void collectPageRulesFromNode(Node node, java.util.Map<String, PageDeclaration> general,
            java.util.Map<String, PageDeclaration> first, org.aspose.pdf.HtmlMediaType media) {
        if (node instanceof Element) {
            Element element = (Element) node;
            String tag = element.getTagName().toLowerCase(Locale.ROOT);
            if ("style".equals(tag)) {
                if (matchesStylesheetMedia(element.getAttribute("media"), media))
                    parsePageRules(textContent(element), general, first, media,
                            dependsOnPageSize(element.getAttribute("media")));
                return;
            }
            if ("link".equals(tag) && isActiveStylesheetLink(element)
                    && matchesStylesheetMedia(element.getAttribute("media"), media)) {
                LoadedResource sheet = fetchStylesheet(element.getAttribute("href"));
                if (sheet != null) parsePageRules(sheet.asText(), general, first, media,
                        dependsOnPageSize(element.getAttribute("media")));
            }
        }
        NodeList children = node.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) collectPageRulesFromNode(children.item(i), general, first, media);
    }

    private void parsePageRules(String css, java.util.Map<String, PageDeclaration> general,
            java.util.Map<String, PageDeclaration> first, org.aspose.pdf.HtmlMediaType media, boolean sizeConditional) {
        if (css == null) return;
        css = stripCssComments(css);
        for (int i = 0; i < css.length();) {
            int open = css.indexOf('{', i); if (open < 0) break;
            int close = matchBrace(css, open); if (close < 0) break;
            String head = css.substring(i, open).trim().toLowerCase(Locale.ROOT);
            String body = css.substring(open + 1, close);
            if (head.startsWith("@media") && (head.length() == 6
                    || Character.isWhitespace(head.charAt(6)) || head.charAt(6) == '(')) {
                if (matchesBlockMedia(head.substring(6), media, true))
                    parsePageRules(body, general, first, media, sizeConditional || dependsOnPageSize(head.substring(6)));
            } else if (head.startsWith("@page") && (head.length() == 5 || Character.isWhitespace(head.charAt(5)) || head.charAt(5) == ':')) {
                String selector = head.substring(5).trim();
                if (selector.isEmpty() || ":first".equals(selector)) {
                    parsePageDeclarations(body, selector.isEmpty() ? general : first, sizeConditional);
                } else {
                    report.addUnsupportedCss("@page " + selector);
                }
            }
            i = close + 1;
        }
    }

    /** Paged Media section 7.1 prevents paper-size-dependent page size declarations. */
    private static boolean dependsOnPageSize(String query) {
        return query != null && java.util.regex.Pattern.compile(
                "(?i)\\b(?:min-|max-)?(?:device-)?(?:width|height|aspect-ratio|orientation)\\b")
                .matcher(query).find();
    }

    /** Evaluates a media list against the initial output viewport in points. */
    private boolean matchesStylesheetMedia(String expression, org.aspose.pdf.HtmlMediaType media) {
        return matchesMedia(expression, media, true);
    }

    private boolean matchesMedia(String expression, org.aspose.pdf.HtmlMediaType media, boolean emptyMatches) {
        if (expression == null || expression.trim().isEmpty()) return emptyMatches;
        boolean matched = false;
        for (String item : splitMediaQueries(expression)) {
            Boolean value = evaluateMediaQuery(item.trim().toLowerCase(Locale.ROOT), media);
            if (value == null) report.addUnsupportedCss("media condition: " + item.trim());
            else if (value) matched = true;
        }
        return matched;
    }

    private boolean matchesBlockMedia(String expression, org.aspose.pdf.HtmlMediaType media, boolean pageRules) {
        return matchesMedia(expression, media, false);
    }

    /** Supports media types and conjunctions of CSS Media Queries level 3 features. */
    private Boolean evaluateMediaQuery(String query, org.aspose.pdf.HtmlMediaType media) {
        java.util.regex.Matcher prefix = java.util.regex.Pattern.compile(
                "^(?:(not|only)\\s+)?(?:(all|print|screen)(?=\\s|$))?").matcher(query);
        if (!prefix.find()) return null;
        String modifier = prefix.group(1), type = prefix.group(2);
        if ("only".equals(modifier) && type == null) return null;
        String rest = query.substring(prefix.end()).trim();
        boolean result = type == null || type.equals("all")
                || (type.equals("print") && media == org.aspose.pdf.HtmlMediaType.Print)
                || (type.equals("screen") && media == org.aspose.pdf.HtmlMediaType.Screen);
        boolean hasFeature = false;
        while (!rest.isEmpty()) {
            if (type != null || hasFeature) {
                java.util.regex.Matcher and = java.util.regex.Pattern.compile("^and\\s*").matcher(rest);
                if (!and.find()) return null;
                rest = rest.substring(and.end()).trim();
            }
            if (!rest.startsWith("(")) return null;
            int end = rest.indexOf(')');
            if (end < 0) return null;
            Boolean feature = evaluateMediaFeature(rest.substring(1, end).trim());
            if (feature == null) return null;
            result &= feature;
            hasFeature = true;
            rest = rest.substring(end + 1).trim();
        }
        if (type == null && !hasFeature) return null;
        return "not".equals(modifier) ? !result : result;
    }

    private Boolean evaluateMediaFeature(String feature) {
        int colon = feature.indexOf(':');
        if (colon < 0 || colon != feature.lastIndexOf(':')) return null;
        String name = feature.substring(0, colon).trim(), value = feature.substring(colon + 1).trim();
        if (name.equals("orientation")) {
            if (!value.equals("portrait") && !value.equals("landscape")) return null;
            return value.equals(mediaHeight >= mediaWidth ? "portrait" : "landscape");
        }
        boolean min = name.startsWith("min-"), max = name.startsWith("max-");
        String base = min || max ? name.substring(4) : name;
        double actual, expected;
        if (base.equals("width") || base.equals("height")) {
            actual = base.equals("width") ? mediaWidth : mediaHeight;
            expected = mediaLength(value);
        } else if (base.equals("aspect-ratio")) {
            java.util.regex.Matcher ratio = java.util.regex.Pattern.compile("^(\\d+)\\s*/\\s*(\\d+)$").matcher(value);
            if (!ratio.matches()) return null;
            double numerator = Double.parseDouble(ratio.group(1)), denominator = Double.parseDouble(ratio.group(2));
            if (denominator == 0) return null;
            actual = mediaWidth / mediaHeight;
            expected = numerator / denominator;
        } else return null;
        if (!Double.isFinite(expected) || expected < 0) return null;
        double delta = actual - expected;
        return min ? delta >= -1e-7 : max ? delta <= 1e-7 : Math.abs(delta) <= 1e-7;
    }

    /** Absolute CSS lengths use 96px per inch; em/rem use the initial 16px font size. */
    private static double mediaLength(String value) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^([+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+))(px|pt|pc|in|cm|mm|q|em|rem)?$").matcher(value);
        if (!m.matches()) return Double.NaN;
        double n = Double.parseDouble(m.group(1));
        String unit = m.group(2);
        if (unit == null) return n == 0 ? 0 : Double.NaN;
        switch (unit) {
            case "px": return n * .75;
            case "pt": return n;
            case "pc": return n * 12;
            case "in": return n * 72;
            case "cm": return n * 72 / 2.54;
            case "mm": return n * 72 / 25.4;
            case "q": return n * 72 / 101.6;
            case "em": case "rem": return n * 12;
            default: return Double.NaN;
        }
    }

    /** A comma inside a feature or string is not a media-list separator. */
    private static List<String> splitMediaQueries(String expression) {
        List<String> items = new ArrayList<>();
        int depth = 0, start = 0;
        char quote = 0;
        boolean escaped = false;
        for (int i = 0; i < expression.length(); i++) {
            char c = expression.charAt(i);
            if (escaped) { escaped = false; continue; }
            if (c == '\\') { escaped = true; continue; }
            if (quote != 0) { if (c == quote) quote = 0; continue; }
            if (c == '\'' || c == '"') quote = c;
            else if (c == '(') depth++;
            else if (c == ')' && depth > 0) depth--;
            else if (c == ',' && depth == 0) {
                items.add(expression.substring(start, i));
                start = i + 1;
            }
        }
        items.add(expression.substring(start));
        return items;
    }

    /** HTML rel is a set of ASCII-whitespace-separated tokens. */
    private static boolean isActiveStylesheetLink(Element element) {
        if (element.hasAttribute("disabled")) return false;
        boolean stylesheet = false;
        for (String token : element.getAttribute("rel").split("[\\t\\n\\f\\r ]+")) {
            if ("alternate".equalsIgnoreCase(token)) return false;
            if ("stylesheet".equalsIgnoreCase(token)) stylesheet = true;
        }
        return stylesheet;
    }

    private void parsePageDeclarations(String body, java.util.Map<String, PageDeclaration> declarations,
            boolean sizeConditional) {
        for (String raw : body.split(";")) {
            int colon = raw.indexOf(':'); if (colon < 0) continue;
            String key = raw.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            if (sizeConditional && "size".equals(key)) continue;
            String value = raw.substring(colon + 1).trim();
            boolean important = value.toLowerCase(Locale.ROOT).matches("(?s).*!\\s*important\\s*$");
            if (important) value = value.replaceFirst("(?i)!\\s*important\\s*$", "").trim();
            if ("margin".equals(key)) {
                String[] parts = value.split("\\s+");
                if (parts.length < 1 || parts.length > 4) continue;
                String top = parts[0], right = parts.length > 1 ? parts[1] : top;
                String bottom = parts.length > 2 ? parts[2] : top, left = parts.length > 3 ? parts[3] : right;
                putPageDeclaration(declarations, "margin-top", top, important);
                putPageDeclaration(declarations, "margin-right", right, important);
                putPageDeclaration(declarations, "margin-bottom", bottom, important);
                putPageDeclaration(declarations, "margin-left", left, important);
            } else if ("size".equals(key) || "margin-top".equals(key) || "margin-right".equals(key)
                    || "margin-bottom".equals(key) || "margin-left".equals(key)) {
                putPageDeclaration(declarations, key, value, important);
            } else if (!key.isEmpty()) {
                report.addUnsupportedCss("@page " + key);
            }
        }
    }

    private static void putPageDeclaration(java.util.Map<String, PageDeclaration> declarations,
            String key, String value, boolean important) {
        PageDeclaration old = declarations.get(key);
        if (old == null || important || !old.important) declarations.put(key, new PageDeclaration(value, important));
    }

    private static final class PageDeclaration {
        final String value; final boolean important;
        PageDeclaration(String value, boolean important) { this.value = value; this.important = important; }
    }

    /** Walks once in document order; imports expand at the position of their sheet. */
    private void collectStylesheets(Node node) {
        if (node instanceof Element) {
            Element element = (Element) node;
            String tag = element.getTagName();
            if ("style".equalsIgnoreCase(tag)) {
                if (matchesStylesheetMedia(element.getAttribute("media"), mediaType))
                    parseStylesheet(textContent(element));
                return;
            }
            if ("link".equalsIgnoreCase(tag) && isActiveStylesheetLink(element)
                    && matchesStylesheetMedia(element.getAttribute("media"), mediaType)) {
                String href = element.getAttribute("href");
                if (!href.isEmpty()) {
                    LoadedResource css = fetchStylesheet(href);
                    if (css != null && css.bytes.length > 0) parseStylesheet(css.asText(), href);
                    else report.addExternalStylesheet(href);
                }
            }
        }
        NodeList children = node.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) collectStylesheets(children.item(i));
    }

    /** Stylesheet parser: {@code selector[,selector] { decls }}, brace-aware so
     *  it unwraps {@code @media} blocks (screen-only skipped, print/all applied)
     *  processes supported top-level {@code @import} rules and skips other at-rules
     *  (including {@code @page}); simple TrueType {@code @font-face} rules are loaded.
     *  Comments stripped; each selector
     *  kept with its specificity. */
    private void parseStylesheet(String css) {
        parseStylesheet(css, null);
    }

    private void parseStylesheet(String css, String source) {
        if (css == null) {
            return;
        }
        css = stripCssComments(css);
        java.util.Set<String> active = new java.util.HashSet<>();
        if (source != null) active.add(source);
        parseRules(css, source, active, true);
    }

    /** Parses a run of rules, recursing into {@code @media}/{@code @supports} bodies. */
    private void parseRules(String css, String source, java.util.Set<String> active, boolean allowImports) {
        int i = 0;
        int n = css.length();
        boolean importsAllowed = allowImports;
        while (i < n) {
            while (i < n && Character.isWhitespace(css.charAt(i))) {
                i++;
            }
            int boundary = ruleBoundary(css, i);
            if (boundary < 0) {
                break;
            }
            if (css.charAt(boundary) == ';') {
                String statement = css.substring(i, boundary).trim();
                if (statement.matches("(?is)^@import(?:\\s|\\().*")) {
                    if (importsAllowed) parseImport(statement, source, active);
                    else report.addUnsupportedCss("late or nested @import");
                } else if (!statement.matches("(?is)^@charset\\s+.*")) {
                    importsAllowed = false;
                }
                i = boundary + 1;
                continue;
            }
            importsAllowed = false;
            int brace = boundary;
            int close = matchBrace(css, brace);
            if (close < 0) {
                break;
            }
            String head = css.substring(i, brace).trim();
            String body = css.substring(brace + 1, close);
            if (head.startsWith("@")) {
                String at = head.toLowerCase(Locale.ROOT);
                if (at.startsWith("@media") && (at.length() == 6
                        || Character.isWhitespace(at.charAt(6)) || at.charAt(6) == '(')) {
                    if (matchesBlockMedia(at.substring(6), mediaType, false)) {
                        parseRules(body, source, active, false);
                    }
                } else if (at.startsWith("@supports") && at.length() > 9
                        && (Character.isWhitespace(at.charAt(9)) || at.charAt(9) == '(')) {
                    Boolean supported = new SupportsCondition(head.substring(9)).evaluate();
                    if (Boolean.TRUE.equals(supported)) parseRules(body, source, active, false);
                    else if (supported == null) report.addUnsupportedCss(head);
                } else if ("@font-face".equals(at)) {
                    parseFontFace(body, source);
                }
                // Other unsupported blocks, including @page, are handled elsewhere or skipped.
            } else {
                String decls = body.trim();
                for (String sel : splitSelectors(head)) {
                    sel = sel.trim();
                    if (!sel.isEmpty()) {
                        CssRule rule = new CssRule(sel, decls, specificity(sel));
                        styleRules.add(rule);
                        if (sel.matches("(?is).*::?before\\s*$")) beforeRules.add(rule);
                        else if (sel.matches("(?is).*::?after\\s*$")) afterRules.add(rule);
                    }
                }
            }
            i = close + 1;
        }
    }

    /** Evaluates a conservative subset of CSS conditional declarations. */
    private static final class SupportsCondition {
        private static final java.util.Set<String> PARTIAL_PROPERTIES = new java.util.HashSet<>(java.util.Arrays.asList(
                "width", "height", "min-height", "position", "left", "top", "bottom", "float",
                "padding", "padding-top", "padding-right", "padding-bottom", "padding-left",
                "border", "border-width", "border-style", "border-color", "border-top", "border-right",
                "border-bottom", "border-left", "border-top-width", "border-right-width",
                "border-bottom-width", "border-left-width", "border-radius", "list-style", "list-style-type",
                "break-before", "break-after", "break-inside", "page-break-before", "page-break-after",
                "page-break-inside", "content"));
        private final String input;
        private final int nesting;
        private int pos;

        SupportsCondition(String input) { this(input, 0); }
        private SupportsCondition(String input, int nesting) { this.input = input; this.nesting = nesting; }

        Boolean evaluate() {
            if (nesting > 64) return null;
            Boolean value = parseCondition();
            skipWhitespace();
            return pos == input.length() ? value : null;
        }

        private Boolean parseCondition() {
            if (keyword("not")) {
                Boolean nested = parseInParens();
                return nested == null ? null : !nested;
            }
            Boolean value = parseInParens();
            String operator = null;
            while (true) {
                String next = keyword("and") ? "and" : keyword("or") ? "or" : null;
                if (next == null) return value;
                if (operator != null && !operator.equals(next)) return null;
                operator = next;
                Boolean right = parseInParens();
                value = value == null || right == null ? null
                        : "and".equals(operator) ? value && right : value || right;
            }
        }

        private Boolean parseInParens() {
            skipWhitespace();
            if (pos >= input.length() || input.charAt(pos) != '(') return null;
            int start = ++pos, depth = 1;
            char quote = 0;
            while (pos < input.length() && depth > 0) {
                char c = input.charAt(pos++);
                if (c == '\\' && pos < input.length()) pos++;
                else if (quote != 0) { if (c == quote) quote = 0; }
                else if (c == '\'' || c == '"') quote = c;
                else if (c == '(') depth++;
                else if (c == ')') depth--;
            }
            if (depth != 0 || quote != 0) return null;
            String content = input.substring(start, pos - 1).trim();
            int colon = topLevelColon(content);
            if (colon >= 0) return supportsDeclaration(content.substring(0, colon), content.substring(colon + 1));
            return new SupportsCondition(content, nesting + 1).evaluate();
        }

        private boolean keyword(String word) {
            skipWhitespace();
            int end = pos + word.length();
            if (end > input.length() || !input.regionMatches(true, pos, word, 0, word.length())
                    || (end < input.length() && (Character.isLetterOrDigit(input.charAt(end))
                    || input.charAt(end) == '-' || input.charAt(end) == '_'))) return false;
            pos = end;
            return true;
        }

        private void skipWhitespace() {
            while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) pos++;
        }

        private static int topLevelColon(String value) {
            int depth = 0; char quote = 0;
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c == '\\' && i + 1 < value.length()) i++;
                else if (quote != 0) { if (c == quote) quote = 0; }
                else if (c == '\'' || c == '"') quote = c;
                else if (c == '(') depth++;
                else if (c == ')') depth--;
                else if (c == ':' && depth == 0) return i;
            }
            return -1;
        }

        private static Boolean supportsDeclaration(String property, String value) {
            String name = property.trim().toLowerCase(Locale.ROOT);
            String v = value.trim();
            if (!name.matches("-?[a-z][a-z0-9-]*") || v.isEmpty() || v.indexOf(';') >= 0) return null;
            if ("color".equals(name)) {
                // Alpha compositing is not implemented by the CSS color path.
                if (v.regionMatches(true, 0, "rgba(", 0, 5)) return false;
                return "initial".equalsIgnoreCase(v) || "inherit".equalsIgnoreCase(v)
                        || "unset".equalsIgnoreCase(v) || "currentcolor".equalsIgnoreCase(v)
                        || CssStyleParser.parseColor(v) != null;
            }
            if ("display".equals(name)) {
                if ("none".equalsIgnoreCase(v)) return true;
                if ("block".equalsIgnoreCase(v) || "inline".equalsIgnoreCase(v)
                        || "inline-block".equalsIgnoreCase(v) || "table".equalsIgnoreCase(v)
                        || "contents".equalsIgnoreCase(v)) return null;
                return false;
            }
            if ("font-weight".equals(name)) {
                if ("normal".equalsIgnoreCase(v) || "bold".equalsIgnoreCase(v)) return true;
                if (v.matches("[1-9]00") || "bolder".equalsIgnoreCase(v) || "lighter".equalsIgnoreCase(v)) return null;
                return false;
            }
            if ("font-style".equals(name)) {
                if ("normal".equalsIgnoreCase(v) || "italic".equalsIgnoreCase(v)) return true;
                if ("oblique".equalsIgnoreCase(v)) return null;
                return false;
            }
            // Known partially implemented properties cannot safely be negated.
            return SUPPORTED_CSS.contains(name) || PARTIAL_PROPERTIES.contains(name) ? null : false;
        }
    }

    /** Loads the first usable URL in a simple normal TrueType face's source list. */
    private void parseFontFace(String body, String source) {
        String family = null, src = null, weight = null, style = null;
        for (String declaration : splitCssDeclarations(body)) {
            int colon = declaration.indexOf(':');
            if (colon < 0) continue;
            String key = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = declaration.substring(colon + 1).trim();
            if ("font-family".equals(key)) family = unquote(value);
            else if ("src".equals(key)) src = value;
            else if ("font-weight".equals(key)) weight = value;
            else if ("font-style".equals(key)) style = value;
        }
        if (family == null || family.isEmpty() || src == null
                || (weight != null && !"normal".equalsIgnoreCase(weight) && !"400".equals(weight))
                || (style != null && !"normal".equalsIgnoreCase(style))) return;
        if (documentResources == null) return;
        java.util.regex.Matcher url = java.util.regex.Pattern.compile(
                "(?is)\\s*url\\(\\s*(?:\"([^\"]+)\"|'([^']+)'|([^\\s)'\"(]+))\\s*\\)"
                + "(?:\\s+format\\(\\s*(?:\"([^\"]+)\"|'([^']+)'|([a-z0-9-]+))\\s*\\))?\\s*")
                .matcher(src);
        List<String[]> sources = new ArrayList<>();
        int position = 0;
        // Validate the complete supported syntax before fetching any resource.
        while (position < src.length()) {
            url.region(position, src.length());
            if (!url.lookingAt()) return;
            String href = url.group(1) != null ? url.group(1) : url.group(2) != null ? url.group(2) : url.group(3);
            String format = url.group(4) != null ? url.group(4) : url.group(5) != null ? url.group(5) : url.group(6);
            sources.add(new String[] { href, format });
            position = url.end();
            if (position == src.length()) break;
            if (src.charAt(position++) != ',' || position == src.length()) return;
        }
        for (String[] candidate : sources) {
            if (candidate[1] != null && !"truetype".equalsIgnoreCase(candidate[1])) continue;
            LoadedResource loaded = fetchResource(resolveImportReference(source, candidate[0]));
            if (loaded == null || loaded.bytes == null || loaded.bytes.length < 12) continue;
            byte[] bytes = loaded.bytes;
            boolean trueType = (bytes[0] == 0 && bytes[1] == 1 && bytes[2] == 0 && bytes[3] == 0)
                    || (bytes[0] == 't' && bytes[1] == 'r' && bytes[2] == 'u' && bytes[3] == 'e');
            if (!trueType) continue; // WOFF, WOFF2 and CFF are not yet supported here.
            Resource font = new Resource(Resource.Kind.FONT, bytes, loaded.mime);
            font.getMeta().put("css-family", family);
            documentResources.put("css-font:" + family.toLowerCase(Locale.ROOT), font);
            break;
        }
    }

    /** Finds a rule's top-level opening brace or statement terminator. */
    private static int ruleBoundary(String css, int start) {
        char quote = 0;
        int parentheses = 0, brackets = 0;
        for (int i = start; i < css.length(); i++) {
            char c = css.charAt(i);
            if (c == '\\' && i + 1 < css.length()) { i++; continue; }
            if (quote != 0) { if (c == quote) quote = 0; continue; }
            if (c == '\'' || c == '"') quote = c;
            else if (c == '(') parentheses++;
            else if (c == ')' && parentheses > 0) parentheses--;
            else if (c == '[') brackets++;
            else if (c == ']' && brackets > 0) brackets--;
            else if (parentheses == 0 && brackets == 0 && (c == ';' || c == '{')) return i;
        }
        return -1;
    }

    /** Resolves a supported CSS import before processing the importing sheet's rules. */
    private void parseImport(String statement, String source, java.util.Set<String> active) {
        java.util.regex.Matcher match = java.util.regex.Pattern.compile(
                "(?is)^@import\\s+(?:url\\(\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s)'\"(]+))\\s*\\)|\"([^\"]*)\"|'([^']*)')\\s*(.*?)\\s*$")
                .matcher(statement);
        if (!match.matches()) { report.addUnsupportedCss(statement); return; }
        String href = null;
        for (int group = 1; group <= 5; group++) if (match.group(group) != null) { href = match.group(group); break; }
        String media = match.group(6).trim();
        // Do not fetch conditional forms whose semantics we cannot evaluate.
        if (!matchesMedia(media, mediaType, true)) return;
        String resolved = resolveImportReference(source, href);
        if (active.contains(resolved) || active.size() >= 32) {
            report.addUnsupportedCss("@import cycle or depth limit: " + resolved);
            return;
        }
        LoadedResource imported = fetchStylesheet(resolved);
        if (imported == null) { report.addExternalStylesheet(resolved); return; }
        active.add(resolved);
        try {
            parseRules(stripCssComments(imported.asText()), resolved, active, true);
        } finally {
            active.remove(resolved);
        }
    }

    /** Replaces comments outside strings with whitespace without altering quoted content. */
    private static String stripCssComments(String css) {
        StringBuilder result = new StringBuilder(css.length());
        char quote = 0;
        for (int i = 0; i < css.length(); i++) {
            char c = css.charAt(i);
            if (c == '\\' && i + 1 < css.length()) {
                result.append(c).append(css.charAt(++i));
            } else if (quote != 0) {
                result.append(c);
                if (c == quote) quote = 0;
            } else if (c == '\'' || c == '"') {
                quote = c;
                result.append(c);
            } else if (c == '/' && i + 1 < css.length() && css.charAt(i + 1) == '*') {
                int end = css.indexOf("*/", i + 2);
                result.append(' ');
                if (end < 0) break;
                i = end + 1;
            } else result.append(c);
        }
        return result.toString();
    }

    private static String resolveImportReference(String source, String href) {
        if (source == null || source.isEmpty()) return href;
        try {
            java.net.URI ref = java.net.URI.create(href);
            java.net.URI parent = java.net.URI.create(source.replace('\\', '/'));
            if (ref.isAbsolute() || (href.startsWith("/") && !parent.isAbsolute())) return href;
            return parent.resolve(ref).normalize().toString();
        } catch (IllegalArgumentException e) {
            java.nio.file.Path parent = java.nio.file.Paths.get(source).getParent();
            return parent == null ? href : parent.resolve(href).normalize().toString();
        }
    }

    /** Index of the {@code '}'} that closes the block opened at {@code open}. */
    private static int matchBrace(String s, int open) {
        int depth = 0; char quote = 0;
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == '\\' && i + 1 < s.length()) i++;
                else if (c == quote) quote = 0;
            } else if (c == '\'' || c == '"') {
                quote = c;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** Splits a selector list on commas that are not inside {@code []} or {@code ()}. */
    private static List<String> splitSelectors(String s) {
        List<String> out = new ArrayList<>();
        int depthB = 0;
        int depthP = 0;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '[') depthB++;
            else if (c == ']') depthB = Math.max(0, depthB - 1);
            else if (c == '(') depthP++;
            else if (c == ')') depthP = Math.max(0, depthP - 1);
            else if (c == ',' && depthB == 0 && depthP == 0) {
                out.add(s.substring(start, i));
                start = i + 1;
            }
        }
        out.add(s.substring(start));
        return out;
    }

    private static int specificity(String sel) {
        int spec = 0; boolean expectType = true;
        for (int i = 0; i < sel.length();) {
            char c = sel.charAt(i);
            if (Character.isWhitespace(c) || c == '>' || c == '+' || c == '~') { expectType = true; i++; }
            else if (c == '#' || c == '.') {
                spec += c == '#' ? 100 : 10; i++;
                while (i < sel.length() && (Character.isLetterOrDigit(sel.charAt(i)) || sel.charAt(i) == '-' || sel.charAt(i) == '_')) i++;
                expectType = false;
            } else if (c == '[') {
                spec += 10; int end = attributeSelectorEnd(sel, i); i = end < 0 ? sel.length() : end + 1; expectType = false;
            } else if (c == ':') {
                boolean pseudoElement = i + 1 < sel.length() && sel.charAt(i + 1) == ':';
                i += pseudoElement ? 2 : 1;
                int start = i;
                while (i < sel.length() && (Character.isLetterOrDigit(sel.charAt(i)) || sel.charAt(i) == '-')) i++;
                String name = sel.substring(start, i).toLowerCase(Locale.ROOT);
                if ("before".equals(name) || "after".equals(name) || "first-line".equals(name) || "first-letter".equals(name)) pseudoElement = true;
                if (i < sel.length() && sel.charAt(i) == '(') {
                    int end = sel.indexOf(')', i + 1);
                    if (end < 0) return spec;
                    if ("not".equals(name)) spec += specificity(sel.substring(i + 1, end));
                    else spec += pseudoElement ? 1 : 10;
                    i = end + 1;
                } else spec += pseudoElement ? 1 : 10;
                expectType = false;
            } else if (c == '*') { i++; expectType = false; }
            else {
                if (expectType) spec++;
                while (i < sel.length() && (Character.isLetterOrDigit(sel.charAt(i)) || sel.charAt(i) == '-' || sel.charAt(i) == '_')) i++;
                if (i < sel.length() && !(Character.isLetterOrDigit(sel.charAt(i)) || ".#[*: >+~".indexOf(sel.charAt(i)) >= 0)) i++;
                expectType = false;
            }
        }
        return spec;
    }

    /** Matches descendant, child, adjacent-sibling and general-sibling selectors. */
    private boolean selectorMatches(String sel, Element el) {
        // Pseudo-elements are separate generated boxes; their declarations must
        // never be cascaded onto the originating element itself.
        if (PSEUDO_ELEMENT.matcher(sel).find()) return false;
        List<String> compounds = new ArrayList<>();
        List<Character> combinators = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        int depth = 0; char quote = 0; char pending = 0;
        for (int i = 0; i < sel.length(); i++) {
            char c = sel.charAt(i);
            if (quote != 0) {
                token.append(c);
                if (c == quote && (i == 0 || sel.charAt(i - 1) != '\\')) quote = 0;
            } else if (c == '\'' || c == '"') {
                quote = c; token.append(c);
            } else if (c == '[' || c == '(') {
                depth++; token.append(c);
            } else if (c == ']' || c == ')') {
                depth--; token.append(c);
            } else if (depth == 0 && (Character.isWhitespace(c) || c == '>' || c == '+' || c == '~')) {
                if (token.length() > 0) {
                    if (!compounds.isEmpty()) combinators.add(pending == 0 ? ' ' : pending);
                    compounds.add(token.toString()); token.setLength(0); pending = ' ';
                }
                if (!Character.isWhitespace(c)) pending = c;
            } else token.append(c);
        }
        if (quote != 0 || depth != 0) return false;
        if (token.length() > 0) {
            if (!compounds.isEmpty()) combinators.add(pending == 0 ? ' ' : pending);
            compounds.add(token.toString());
        }
        return !compounds.isEmpty() && matchSelectorFrom(compounds, combinators, compounds.size() - 1, el);
    }

    private boolean matchSelectorFrom(List<String> compounds, List<Character> combinators, int index, Element el) {
        if (!compoundMatches(compounds.get(index), el)) return false;
        if (index == 0) return true;
        char relation = combinators.get(index - 1);
        Node node = relation == '+' || relation == '~' ? el.getPreviousSibling() : el.getParentNode();
        while (node != null) {
            if (node instanceof Element) {
                if (matchSelectorFrom(compounds, combinators, index - 1, (Element) node)) return true;
                if (relation == '>' || relation == '+') return false;
            }
            node = relation == '+' || relation == '~' ? node.getPreviousSibling() : node.getParentNode();
        }
        return false;
    }

    /** Matches one compound selector ({@code tag.class#id[attr]:pseudo}) against
     *  a single element. Supported structural pseudo-classes are evaluated;
     *  attribute selectors ({@code [a]}, {@code [a=v]}, {@code [a~=v]}) are honoured. */
    private boolean compoundMatches(String comp, Element el) {
        String tag = el.getTagName().toLowerCase(Locale.ROOT);
        String id = el.getAttribute("id");
        List<String> classes = new ArrayList<>();
        String classAttr = el.getAttribute("class");
        if (classAttr != null) {
            for (String c : classAttr.trim().split("\\s+")) {
                if (!c.isEmpty()) {
                    classes.add(c);
                }
            }
        }
        int i = 0;
        int n = comp.length();
        while (i < n) {
            char c = comp.charAt(i);
            if (c == '*') {
                i++;
            } else if (c == '.') {
                int j = tokenEnd(comp, i + 1);
                if (!classes.contains(comp.substring(i + 1, j))) {
                    return false;
                }
                i = j;
            } else if (c == '#') {
                int j = tokenEnd(comp, i + 1);
                if (!comp.substring(i + 1, j).equals(id)) {
                    return false;
                }
                i = j;
            } else if (c == '[') {
                int cl = attributeSelectorEnd(comp, i);
                if (cl < 0) {
                    return false;
                }
                if (!attrMatches(comp.substring(i + 1, cl), el)) {
                    return false;
                }
                i = cl + 1;
            } else if (c == ':') {
                // pseudo-class/element — skip its name (ignored / treated as matching)
                int j = i + 1;
                while (j < n && (Character.isLetterOrDigit(comp.charAt(j)) || comp.charAt(j) == '-')) j++;
                String pseudo = comp.substring(i + 1, j).toLowerCase(Locale.ROOT);
                String argument = null;
                if (j < n && comp.charAt(j) == '(') {
                    int end = comp.indexOf(')', j + 1);
                    if (end < 0) return false;
                    argument = comp.substring(j + 1, end).trim(); j = end + 1;
                }
                if (!matchesPseudoClass(pseudo, argument, el)) return false;
                i = j;
            } else {
                int j = tokenEnd(comp, i);
                if (!comp.substring(i, j).toLowerCase(Locale.ROOT).equals(tag)) {
                    return false;
                }
                i = j;
            }
        }
        return true;
    }

    /** Finds a closing bracket outside quoted attribute values. */
    private static int attributeSelectorEnd(String selector, int start) {
        char quote = 0;
        for (int i = start + 1; i < selector.length(); i++) {
            char c = selector.charAt(i);
            if (c == '\\' && i + 1 < selector.length()) i++;
            else if (quote != 0) { if (c == quote) quote = 0; }
            else if (c == '\'' || c == '"') quote = c;
            else if (c == ']') return i;
        }
        return -1;
    }

    private boolean matchesPseudoClass(String name, String argument, Element el) {
        int index = 0, count = 0, typeIndex = 0, typeCount = 0;
        Node parent = el.getParentNode();
        if (parent != null) {
            for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
                if (!(n instanceof Element)) continue;
                count++;
                if (((Element) n).getTagName().equalsIgnoreCase(el.getTagName())) typeCount++;
                if (n == el) { index = count; typeIndex = typeCount; }
            }
        }
        switch (name) {
            case "root": return parent != null && parent.getNodeType() == Node.DOCUMENT_NODE;
            case "first-child": return index == 1;
            case "last-child": return index > 0 && index == count;
            case "only-child": return index == 1 && count == 1;
            case "first-of-type": return typeIndex == 1;
            case "last-of-type": return typeIndex > 0 && typeIndex == typeCount;
            case "only-of-type": return typeIndex == 1 && typeCount == 1;
            case "nth-child": return nthMatches(argument, index);
            case "nth-last-child": return nthMatches(argument, count - index + 1);
            case "nth-of-type": return nthMatches(argument, typeIndex);
            case "nth-last-of-type": return nthMatches(argument, typeCount - typeIndex + 1);
            case "not": return argument != null && !selectorMatches(argument, el);
            case "lang": return matchesLanguage(el, argument);
            case "empty":
                for (Node n = el.getFirstChild(); n != null; n = n.getNextSibling()) {
                    if (n instanceof Element || (n.getNodeType() == Node.TEXT_NODE && !n.getNodeValue().isEmpty())) return false;
                }
                return true;
            default: return false;
        }
    }

    /** Matches a basic language range against the nearest explicit element language. */
    private static boolean matchesLanguage(Element element, String range) {
        // CSS 2.2 §5.11.4: basic ranges match the same language or a hyphenated
        // sublanguage, using ASCII case-insensitive comparison. CSS escapes,
        // XML language namespaces, extended ranges and external language metadata
        // are not handled by this HTML path.
        if (range == null || !range.matches("[A-Za-z][A-Za-z0-9]*(?:-[A-Za-z0-9]+)*")) return false;
        String language = null;
        for (Node node = element; node instanceof Element; node = node.getParentNode()) {
            Element current = (Element) node;
            if (current.hasAttribute("lang")) { language = current.getAttribute("lang"); break; }
            // The compatibility HTML parser uses a case-preserving XML DOM;
            // HTML attribute names themselves are ASCII case-insensitive.
            org.w3c.dom.NamedNodeMap attributes = current.getAttributes();
            for (int i = 0; i < attributes.getLength(); i++) {
                Node attr = attributes.item(i);
                if ("lang".equals(asciiLowerCase(attr.getNodeName()))) {
                    language = attr.getNodeValue();
                    break;
                }
            }
            if (language != null) break;
        }
        if (language == null || language.isEmpty()) return false;
        String actual = asciiLowerCase(language);
        String wanted = asciiLowerCase(range);
        return actual.equals(wanted) || actual.startsWith(wanted + "-");
    }

    private static boolean nthMatches(String expression, int index) {
        if (expression == null || index < 1) return false;
        String s = expression.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        if ("odd".equals(s)) return index % 2 == 1;
        if ("even".equals(s)) return index % 2 == 0;
        try {
            int n = s.indexOf('n');
            if (n < 0) return index == Integer.parseInt(s);
            String aPart = s.substring(0, n), bPart = s.substring(n + 1);
            int a = aPart.isEmpty() || "+".equals(aPart) ? 1 : "-".equals(aPart) ? -1 : Integer.parseInt(aPart);
            int b = bPart.isEmpty() ? 0 : Integer.parseInt(bPart);
            return a == 0 ? index == b : (index - b) % a == 0 && (index - b) / a >= 0;
        } catch (NumberFormatException ex) { return false; }
    }

    /** Next index at or after {@code from} that starts a new simple-selector token. */
    private static int tokenEnd(String s, int from) {
        int j = from;
        while (j < s.length() && ".#[:*".indexOf(s.charAt(j)) < 0) {
            j++;
        }
        return j;
    }

    /** Matches an attribute selector body (inside {@code []}) against {@code el}. */
    private static boolean attrMatches(String expr, Element el) {
        expr = expr.trim();
        java.util.regex.Matcher header = ATTRIBUTE_SELECTOR_HEAD.matcher(expr);
        if (!header.find()) return !expr.isEmpty() && el.hasAttribute(expr);
        String name = header.group(1), op = header.group(2);
        if (!el.hasAttribute(name)) return false;
        String rest = expr.substring(header.end()).trim();
        if (rest.isEmpty()) return false;
        int end = 0;
        String val;
        if (rest.charAt(0) == '\'' || rest.charAt(0) == '"') {
            char quote = rest.charAt(0);
            end = 1;
            while (end < rest.length() && rest.charAt(end) != quote) {
                if (rest.charAt(end) == '\\' && end + 1 < rest.length()) end++;
                end++;
            }
            if (end >= rest.length()) return false;
            val = rest.substring(1, end++);
        } else {
            while (end < rest.length() && !Character.isWhitespace(rest.charAt(end))) end++;
            val = rest.substring(0, end);
        }
        String modifier = rest.substring(end);
        if (!modifier.isEmpty() && !Character.isWhitespace(modifier.charAt(0))) return false;
        modifier = modifier.trim();
        boolean insensitive = "i".equals(modifier) || "I".equals(modifier);
        boolean sensitive = "s".equals(modifier) || "S".equals(modifier);
        if (!modifier.isEmpty() && !insensitive && !sensitive) return false;
        String actual = el.getAttribute(name);
        // The i flag is ASCII-insensitive; s overrides HTML's default for lang.
        if (insensitive || (modifier.isEmpty() && "lang".equalsIgnoreCase(name))) {
            actual = asciiLowerCase(actual);
            val = asciiLowerCase(val);
        }
        switch (op) {
            case "=": return actual.equals(val);
            case "~=": return !val.isEmpty() && java.util.Arrays.asList(actual.trim().split("\\s+")).contains(val);
            case "|=": return actual.equals(val) || actual.startsWith(val + "-");
            case "^=": return !val.isEmpty() && actual.startsWith(val);
            case "$=": return !val.isEmpty() && actual.endsWith(val);
            case "*=": return !val.isEmpty() && actual.contains(val);
            default: return false;
        }
    }

    private static String asciiLowerCase(String value) {
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            result.append(c >= 'A' && c <= 'Z' ? (char) (c + ('a' - 'A')) : c);
        }
        return result.toString();
    }

    private static String unquote(String s) {
        if (s.length() >= 2 && (s.charAt(0) == '"' || s.charAt(0) == '\'')
                && s.charAt(s.length() - 1) == s.charAt(0)) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    /** Resolves the effective CssContext for an element: inherit → matched
     *  {@code <style>} rules (ascending specificity) → inline style. */
    private CssContext resolveStyle(Element el, CssContext parent) {
        CssContext ctx = parent.inherit();
        List<CssRule> matched = new ArrayList<>();
        for (CssRule r : styleRules) {
            if (selectorMatches(r.selector, el)) {
                matched.add(r);
            }
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        ColorCascade color = new ColorCascade(parent.getColor());
        for (CssRule r : matched) {
            applyDecls(ctx, r.declarations, parent.getFontSize());
            color.accept(r.declarations);
        }
        String inline = el.getAttribute("style");
        if (inline != null && !inline.isEmpty()) {
            applyDecls(ctx, inline, parent.getFontSize());
            color.accept(inline);
        }
        ctx.setColor(color.value);
        return ctx;
    }

    /** Resolves the supported color values across author declarations. */
    private static final class ColorCascade {
        final Color inherited;
        Color value;
        boolean important;

        ColorCascade(Color inherited) {
            this.inherited = inherited;
            this.value = inherited;
        }

        void accept(String declarations) {
            if (declarations == null) return;
            for (String declaration : splitCssDeclarations(stripCssComments(declarations))) {
                int colon = declaration.indexOf(':');
                if (colon < 0 || !"color".equalsIgnoreCase(declaration.substring(0, colon).trim())) continue;
                String text = declaration.substring(colon + 1).trim();
                boolean force = text.matches("(?is).*!\\s*important\\s*$");
                if (force) text = text.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
                Color candidate;
                if ("initial".equalsIgnoreCase(text)) candidate = Color.BLACK;
                else if ("inherit".equalsIgnoreCase(text) || "unset".equalsIgnoreCase(text)
                        || "currentcolor".equalsIgnoreCase(text)) candidate = inherited;
                else candidate = CssStyleParser.parseColor(text);
                // Invalid and unsupported values do not override an earlier declaration.
                if (candidate != null && (force || !important)) {
                    value = candidate;
                    important = force;
                }
            }
        }
    }

    /** Resolves the supported non-inherited table-cell white-space values. */
    private boolean cellNoWrap(Element el) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) {
                matched.add(rule);
            }
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        boolean[] state = {el.hasAttribute("nowrap"), false};
        for (CssRule rule : matched) updateCellWhiteSpace(state, rule.declarations);
        updateCellWhiteSpace(state, el.getAttribute("style"));
        return state[0];
    }

    private static void updateCellWhiteSpace(boolean[] state, String declarations) {
        if (declarations == null) return;
        for (String declaration : splitCssDeclarations(stripCssComments(declarations))) {
            int colon = declaration.indexOf(':');
            if (colon < 0 || !"white-space".equalsIgnoreCase(declaration.substring(0, colon).trim())) continue;
            String value = declaration.substring(colon + 1).trim();
            boolean important = value.matches("(?is).*!\\s*important\\s*$");
            if (important) value = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
            boolean nowrap = "nowrap".equalsIgnoreCase(value);
            if (!nowrap && !"normal".equalsIgnoreCase(value) && !"initial".equalsIgnoreCase(value)) continue;
            if (important || !state[1]) {
                state[0] = nowrap;
                state[1] = important;
            }
        }
    }

    /** Resolves a non-inherited property through the same stylesheet order as text styles. */
    private String cascadedProperty(Element el, String property) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (selectorMatches(rule.selector, el)) matched.add(rule);
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        String value = null;
        for (CssRule rule : matched) {
            String found = declarationValue(rule.declarations, property);
            if (found != null) value = found;
        }
        String inline = declarationValue(el.getAttribute("style"), property);
        return inline != null ? inline : value;
    }

    /** Resolves the physical left component of a CSS box shorthand or longhand. */
    private double cascadedLeftLength(Element el, String kind, double fontSize) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) {
                matched.add(rule);
            }
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        double[] state = {0, 0}; // value and whether an !important declaration won
        for (CssRule rule : matched) updateLeftLength(state, rule.declarations, kind, fontSize);
        updateLeftLength(state, el.getAttribute("style"), kind, fontSize);
        return state[0];
    }

    private static void updateLeftLength(double[] state, String declarations, String kind, double fontSize) {
        if (declarations == null) return;
        for (String declaration : declarations.split(";")) {
            int colon = declaration.indexOf(':');
            if (colon < 0) continue;
            String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            boolean shorthand = property.equals(kind) || (kind.equals("border") && property.equals("border-width"));
            boolean left = property.equals(kind + "-left") || (kind.equals("border") && property.equals("border-left-width"));
            if (!shorthand && !left) continue;
            String value = declaration.substring(colon + 1).trim();
            boolean important = value.toLowerCase(Locale.ROOT).matches(".*!\\s*important\\s*$");
            if (!important && state[1] != 0) continue;
            value = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
            String[] parts = value.split("\\s+");
            String component;
            if (kind.equals("border") && !property.equals("border-width")) {
                if (value.matches("(?i).*(?:^|\\s)(?:none|hidden)(?:\\s|$).*")) component = "0";
                else component = parts[0];
            } else {
                component = shorthand && parts.length >= 4 ? parts[3]
                        : shorthand && parts.length >= 2 ? parts[1] : parts[0];
            }
            Double parsed = cssLengthPt(component, fontSize);
            if (parsed != null) {
                state[0] = parsed;
                state[1] = important ? 1 : 0;
            }
        }
    }

    /** Resolves the vertical padding components in author cascade order. */
    private double[] verticalPadding(Element el, double fontSize) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) matched.add(rule);
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        double[] state = new double[5];
        for (CssRule rule : matched) updateVerticalPadding(state, rule.declarations, fontSize);
        updateVerticalPadding(state, el.getAttribute("style"), fontSize);
        return state;
    }

    /** Resolves horizontal padding for the limited fixed-height box path. */
    private double[] horizontalPadding(Element el, double fontSize) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) matched.add(rule);
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        double[] state = new double[5]; // left, right, importance flags, unresolved value
        for (CssRule rule : matched) updateHorizontalPadding(state, rule.declarations, fontSize);
        updateHorizontalPadding(state, el.getAttribute("style"), fontSize);
        return state;
    }

    private static void updateHorizontalPadding(double[] state, String declarations, double fontSize) {
        if (declarations == null) return;
        for (String declaration : splitCssDeclarations(stripCssComments(declarations))) {
            int colon = declaration.indexOf(':');
            if (colon < 0) continue;
            String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            if (!"padding".equals(property) && !"padding-left".equals(property)
                    && !"padding-right".equals(property)) continue;
            String value = declaration.substring(colon + 1).trim();
            boolean important = value.matches("(?is).*!\\s*important\\s*$");
            String[] parts = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim().split("\\s+");
            if (parts.length > 4 || (!"padding".equals(property) && parts.length != 1)) {
                state[4] = 1; continue;
            }
            Double[] lengths = new Double[parts.length];
            boolean valid = true;
            for (int i = 0; i < parts.length; i++) {
                lengths[i] = cssLengthPt(parts[i], fontSize);
                if (lengths[i] == null || !Double.isFinite(lengths[i]) || lengths[i] < 0) valid = false;
            }
            if (!valid) { state[4] = 1; continue; }
            double right = lengths[parts.length >= 2 ? 1 : 0];
            double left = lengths[parts.length >= 4 ? 3 : parts.length >= 2 ? 1 : 0];
            if (!"padding-right".equals(property) && (important || state[2] == 0)) {
                state[0] = left; state[2] = important ? 1 : 0;
            }
            if (!"padding-left".equals(property) && (important || state[3] == 0)) {
                state[1] = right; state[3] = important ? 1 : 0;
            }
        }
    }

    private static void updateVerticalPadding(double[] state, String declarations, double fontSize) {
        if (declarations == null) return;
        for (String declaration : splitCssDeclarations(declarations)) {
            int colon = declaration.indexOf(':');
            if (colon < 0) continue;
            String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            if (!"padding".equals(property) && !"padding-top".equals(property)
                    && !"padding-bottom".equals(property)) continue;
            String value = declaration.substring(colon + 1).trim();
            boolean important = value.matches("(?is).*!\\s*important\\s*$");
            String[] parts = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim().split("\\s+");
            if (parts.length > 4 || (!"padding".equals(property) && parts.length != 1)) {
                state[4] = 1; continue;
            }
            Double top = cssLengthPt(parts[0], fontSize);
            Double bottom = cssLengthPt(parts.length >= 3 ? parts[2] : parts[0], fontSize);
            if (top == null || bottom == null || !Double.isFinite(top) || !Double.isFinite(bottom)
                    || top < 0 || bottom < 0) { state[4] = 1; continue; }
            if (!"padding-bottom".equals(property) && (important || state[2] == 0)) {
                state[0] = top; state[2] = important ? 1 : 0;
            }
            if (!"padding-top".equals(property) && (important || state[3] == 0)) {
                state[1] = bottom; state[3] = important ? 1 : 0;
            }
        }
    }


    private static Double cssLengthPt(String value, double fontSize) {
        if (value == null) return null;
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.endsWith("em")) {
            try { return Double.parseDouble(v.substring(0, v.length() - 2).trim()) * fontSize; }
            catch (NumberFormatException e) { return null; }
        }
        if (v.endsWith("%") || "auto".equals(v)) return null;
        return parseLenPt(v);
    }

    private static String declarationValue(String declarations, String property) {
        if (declarations == null) return null;
        String value = null;
        for (String declaration : splitCssDeclarations(declarations)) {
            int colon = declaration.indexOf(':');
            if (colon > 0 && declaration.substring(0, colon).trim().equalsIgnoreCase(property)) {
                value = declaration.substring(colon + 1).trim();
            }
        }
        return value;
    }

    /** Resolves supported page break values and their legacy aliases as one property. */
    private boolean forcedPageBreak(Element element, boolean before) {
        String modern = before ? "break-before" : "break-after";
        String legacy = before ? "page-break-before" : "page-break-after";
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, element)) matched.add(rule);
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        List<String> sources = new ArrayList<>();
        for (CssRule rule : matched) sources.add(rule.declarations);
        sources.add(element.getAttribute("style"));
        boolean forced = false, important = false;
        for (String source : sources) {
            if (source == null) continue;
            for (String declaration : splitCssDeclarations(stripCssComments(source))) {
                int colon = declaration.indexOf(':');
                if (colon < 0) continue;
                String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                if (!property.equals(modern) && !property.equals(legacy)) continue;
                String value = declaration.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
                boolean force = value.matches("(?s).*!\\s*important\\s*$");
                if (force) value = value.replaceFirst("\\s*!\\s*important\\s*$", "").trim();
                Boolean next = null;
                if (value.equals("auto") || value.equals("initial") || value.equals("unset") || value.equals("avoid")
                        || (property.equals(modern) && value.equals("avoid-page"))) next = false;
                else if ((property.equals(legacy) && value.equals("always"))
                        || (property.equals(modern) && value.equals("page"))) next = true;
                // Unsupported values cannot be safely treated as auto or a page break.
                if (next != null && (!important || force)) {
                    forced = next;
                    important = force;
                }
            }
        }
        return forced;
    }

    /** Resolves the supported page-avoidance values and the legacy alias together. */
    private boolean avoidPageBreakInside(Element element) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, element)) matched.add(rule);
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        List<String> sources = new ArrayList<>();
        for (CssRule rule : matched) sources.add(rule.declarations);
        sources.add(element.getAttribute("style"));
        boolean avoid = false, important = false;
        for (String source : sources) {
            if (source == null) continue;
            for (String declaration : splitCssDeclarations(stripCssComments(source))) {
                int colon = declaration.indexOf(':');
                if (colon < 0) continue;
                String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                if (!property.equals("break-inside") && !property.equals("page-break-inside")) continue;
                String value = declaration.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
                boolean force = value.matches("(?s).*!\\s*important\\s*$");
                if (force) value = value.replaceFirst("\\s*!\\s*important\\s*$", "").trim();
                Boolean next = null;
                if (value.equals("auto") || value.equals("initial") || value.equals("unset")) next = false;
                else if (value.equals("avoid") || (property.equals("break-inside") && value.equals("avoid-page"))) next = true;
                if (next != null && (!important || force)) {
                    avoid = next;
                    important = force;
                }
            }
        }
        return avoid;
    }

    /** Resolves box-sizing in author order, including important declarations. */
    private String cascadedBoxSizing(Element el) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) if (selectorMatches(rule.selector, el)) matched.add(rule);
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        List<String> declarations = new ArrayList<>();
        for (CssRule rule : matched) declarations.add(rule.declarations);
        declarations.add(el.getAttribute("style"));
        String value = null;
        boolean important = false;
        for (String source : declarations) {
            if (source == null) continue;
            for (String declaration : splitCssDeclarations(stripCssComments(source))) {
                int colon = declaration.indexOf(':');
                if (colon < 0 || !"box-sizing".equalsIgnoreCase(declaration.substring(0, colon).trim())) continue;
                String candidate = declaration.substring(colon + 1).trim();
                boolean force = candidate.matches("(?is).*!\\s*important\\s*$");
                if (force) candidate = candidate.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
                if (!candidate.equalsIgnoreCase("content-box") && !candidate.equalsIgnoreCase("border-box")
                        && !candidate.equalsIgnoreCase("initial") && !candidate.equalsIgnoreCase("unset")
                        && !candidate.equalsIgnoreCase("inherit") && !candidate.equalsIgnoreCase("revert")
                        && !candidate.equalsIgnoreCase("revert-layer")) continue;
                if (!important || force) {
                    value = candidate;
                    important = force;
                }
            }
        }
        return value;
    }

    /** Splits declarations without treating semicolons inside strings or functions as separators. */
    private static List<String> splitCssDeclarations(String declarations) {
        List<String> result = new ArrayList<>();
        int start = 0, depth = 0; char quote = 0;
        for (int i = 0; i < declarations.length(); i++) {
            char c = declarations.charAt(i);
            if (quote != 0) {
                if (c == '\\' && i + 1 < declarations.length()) i++;
                else if (c == quote) quote = 0;
            } else if (c == '\'' || c == '"') quote = c;
            else if (c == '(') depth++;
            else if (c == ')') depth = Math.max(0, depth - 1);
            else if (c == ';' && depth == 0) { result.add(declarations.substring(start, i)); start = i + 1; }
        }
        result.add(declarations.substring(start));
        return result;
    }

    /** Resolves display separately: interactive pseudo-states are not active in a static PDF. */
    private boolean isDisplayNone(Element el) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) {
                matched.add(rule);
            }
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        String[] state = new String[] {null, "false"};
        for (CssRule rule : matched) updateDisplay(state, rule.declarations);
        updateDisplay(state, el.getAttribute("style"));
        return "none".equalsIgnoreCase(state[0]);
    }

    /** Later declarations win within the same importance level. */
    private static void updateDisplay(String[] state, String declarations) {
        if (declarations == null) return;
        for (String declaration : declarations.split(";")) {
            int colon = declaration.indexOf(':');
            if (colon < 0 || !"display".equalsIgnoreCase(declaration.substring(0, colon).trim())) continue;
            String value = declaration.substring(colon + 1).trim();
            boolean important = value.toLowerCase(Locale.ROOT).matches(".*!\\s*important\\s*$");
            if (important) value = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
            if (important || !"true".equals(state[1])) {
                state[0] = value;
                state[1] = Boolean.toString(important);
            }
        }
    }

    /** True when a {@code <div>} should lay its direct children out as parallel
     *  columns: an explicit flex/table {@code display}, or the well-known EDGAR/
     *  iShares {@code sideBySide} wrapper (whose {@code display:table} rule keys
     *  off an ancestor class that is absent, so it must be recognised by name). */
    private static boolean isColumnParent(Element el, String display) {
        if (display != null) {
            String d = display.trim().toLowerCase(Locale.ROOT);
            if (d.equals("flex") || d.equals("inline-flex") || d.equals("table")) {
                return true;
            }
        }
        return hasClassToken(el, "sideBySide");
    }

    /** Resolves the supported flex-direction values in author cascade order. */
    private String flexDirection(Element el) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) {
                matched.add(rule);
            }
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        String[] state = {"row", "false"};
        for (CssRule rule : matched) updateFlexDirection(state, rule.declarations);
        updateFlexDirection(state, el.getAttribute("style"));
        return state[0];
    }

    private static void updateFlexDirection(String[] state, String declarations) {
        if (declarations == null) return;
        for (String declaration : splitCssDeclarations(stripCssComments(declarations))) {
            int colon = declaration.indexOf(':');
            if (colon < 0 || !"flex-direction".equalsIgnoreCase(declaration.substring(0, colon).trim())) continue;
            String value = declaration.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
            boolean important = value.matches("(?s).*!\\s*important\\s*$");
            value = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
            if ("initial".equals(value) || "unset".equals(value)) value = "row";
            // Retain unsupported CSS-wide and reverse values as unresolved, so
            // they cannot accidentally activate the supported column path.
            if (!"row".equals(value) && !"column".equals(value)
                    && !"row-reverse".equals(value) && !"column-reverse".equals(value)
                    && !"inherit".equals(value) && !"revert".equals(value)
                    && !"revert-layer".equals(value)) continue;
            if (important || !"true".equals(state[1])) {
                state[0] = value;
                state[1] = Boolean.toString(important);
            }
        }
    }

    /** Resolves the horizontal gap of the existing simple flex-row layout. */
    private Double flexColumnGap(Element el, double fontSize) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) matched.add(rule);
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        double[] state = {Double.NaN, 0};
        for (CssRule rule : matched) updateFlexColumnGap(state, rule.declarations, fontSize);
        updateFlexColumnGap(state, el.getAttribute("style"), fontSize);
        return Double.isFinite(state[0]) ? state[0] : null;
    }

    private static void updateFlexColumnGap(double[] state, String declarations, double fontSize) {
        if (declarations == null) return;
        for (String declaration : splitCssDeclarations(stripCssComments(declarations))) {
            int colon = declaration.indexOf(':');
            if (colon < 0) continue;
            String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            if (!"gap".equals(property) && !"column-gap".equals(property)) continue;
            String value = declaration.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
            boolean important = value.matches("(?s).*!\\s*important\\s*$");
            if (!important && state[1] != 0) continue;
            String[] parts = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim().split("\\s+");
            if (parts.length > ("gap".equals(property) ? 2 : 1)) continue;
            Double first = flexGapValue(parts[0], fontSize);
            Double second = parts.length == 2 ? flexGapValue(parts[1], fontSize) : first;
            if (first == null || second == null) continue;
            // A CSS-wide keyword must stand alone, not form part of a pair.
            if (parts.length == 2 && (parts[0].matches("initial|unset|inherit|revert|revert-layer")
                    || parts[1].matches("initial|unset|inherit|revert|revert-layer"))) continue;
            state[0] = second;
            state[1] = important ? 1 : 0;
        }
    }

    /** Returns NaN for valid but unresolved values and null for invalid syntax. */
    private static Double flexGapValue(String value, double fontSize) {
        if ("normal".equals(value) || "initial".equals(value) || "unset".equals(value)) return 0.0;
        if (value.matches("inherit|revert|revert-layer")) return Double.NaN;
        if (value.matches("\\+?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:%|rem|vw|vh|vmin|vmax)")) return Double.NaN;
        if (!value.matches("\\+?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:px|pt|em|in|cm|mm)?")) return null;
        if (!value.matches(".*(?:px|pt|em|in|cm|mm)$") && Double.parseDouble(value) != 0) return null;
        Double length = cssLengthPt(value, fontSize);
        return length != null && Double.isFinite(length) && length >= 0 ? length : null;
    }

    /** Resolve flex shorthand and longhands together in author cascade order. */
    private String[] flexItemValues(Element el) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) {
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) matched.add(rule);
        }
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        String[] values = {"0", "1", "auto"};
        boolean[] important = new boolean[3];
        for (CssRule rule : matched) updateFlexItemValues(values, important, rule.declarations);
        updateFlexItemValues(values, important, el.getAttribute("style"));
        return values;
    }

    private static void updateFlexItemValues(String[] values, boolean[] priorities, String declarations) {
        if (declarations == null) return;
        for (String declaration : splitCssDeclarations(stripCssComments(declarations))) {
            int colon = declaration.indexOf(':');
            if (colon < 0) continue;
            String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            int index = "flex-grow".equals(property) ? 0 : "flex-shrink".equals(property) ? 1
                    : "flex-basis".equals(property) ? 2 : -1;
            if (index < 0 && !"flex".equals(property)) continue;
            String value = declaration.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
            boolean important = value.matches("(?s).*!\\s*important\\s*$");
            value = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
            if (index >= 0) {
                if (important || !priorities[index]) { values[index] = value; priorities[index] = important; }
            } else {
                String[] expanded = parseSimpleFlexShorthand(value);
                // Unknown syntax conservatively disables the specialized path.
                if (expanded == null) expanded = new String[] {"?", "?", "?"};
                for (int i = 0; i < values.length; i++) {
                    if (important || !priorities[i]) { values[i] = expanded[i]; priorities[i] = important; }
                }
            }
        }
    }

    /** Expands the supported number/absolute-basis subset of the flex shorthand. */
    private static String[] parseSimpleFlexShorthand(String value) {
        if ("none".equals(value)) return new String[] {"0", "0", "auto"};
        if ("auto".equals(value)) return new String[] {"1", "1", "auto"};
        if ("initial".equals(value) || "unset".equals(value)) return new String[] {"0", "1", "auto"};
        String[] parts = value.split("\\s+");
        if (parts.length < 1 || parts.length > 3) return null;
        String number = "\\+?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)";
        String length = number + "(?:px|pt|in|cm|mm)";
        String[] result = {"1", "1", "0"};
        if (parts.length == 1 && parts[0].matches(length)) { result[2] = parts[0]; return result; }
        if (!parts[0].matches(number)) return null;
        result[0] = parts[0];
        if (parts.length >= 2) {
            if (parts[1].matches(number)) result[1] = parts[1];
            else if (parts.length == 2 && (parts[1].matches(length) || "0%".equals(parts[1])))
                result[2] = "0%".equals(parts[1]) ? "0" : parts[1];
            else return null;
        }
        if (parts.length == 3) {
            if (!(parts[2].matches(length) || parts[2].matches("\\+?0+(?:\\.0*)?(?:%)?"))) return null;
            result[2] = parts[2].endsWith("%") ? "0" : parts[2];
        }
        return result;
    }

    /** Capture definite bases for a conservative subset of flex row items. */
    private void captureSimpleFlexBases(Element el, Container container, double fontSize) {
        for (String name : new String[] {"flex-flow", "flex-wrap", "justify-content", "align-items", "direction"})
            if (cascadedProperty(el, name) != null) return;
        Double gap = flexColumnGap(el, fontSize);
        if (gap == null && (cascadedProperty(el, "gap") != null || cascadedProperty(el, "column-gap") != null)) return;
        NodeList nodes = el.getChildNodes();
        List<Element> items = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node.getNodeType() == Node.TEXT_NODE && !node.getNodeValue().trim().isEmpty()) return;
            if (node.getNodeType() != Node.ELEMENT_NODE) continue;
            Element item = (Element) node;
            if (!"div".equalsIgnoreCase(item.getTagName()) || isDisplayNone(item)) return;
            items.add(item);
        }
        if (items.size() < 2 || items.size() != container.getChildren().size()) return;
        double[] bases = new double[items.size()], grow = new double[items.size()], shrink = new double[items.size()];
        boolean[] zeroMinimum = new boolean[items.size()];
        int[] order = new int[items.size()];
        for (int i = 0; i < items.size(); i++) {
            Element item = items.get(i);
            for (String name : new String[] {"width", "max-width", "margin", "margin-left", "margin-right",
                    "padding", "padding-left", "padding-right", "border", "border-left", "border-right",
                    "position", "box-sizing"})
                if (cascadedProperty(item, name) != null) return;
            String[] flexValues = flexItemValues(item);
            String basis = flexValues[2];
            if (!basis.matches("\\+?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:px|pt|in|cm|mm)?")) return;
            if (!basis.matches(".*(?:px|pt|in|cm|mm)$") && !basis.matches("\\+?0+(?:\\.0*)?")) return;
            Double length = cssLengthPt(basis, fontSize);
            if (length == null || !Double.isFinite(length) || length < 0) return;
            try {
                bases[i] = length;
                grow[i] = Double.parseDouble(flexValues[0]);
                shrink[i] = Double.parseDouble(flexValues[1]);
                if (!Double.isFinite(grow[i]) || !Double.isFinite(shrink[i]) || grow[i] < 0 || shrink[i] < 0) return;
            } catch (NumberFormatException ex) { return; }
            String min = cascadedProperty(item, "min-width");
            if (min != null && !min.trim().matches("(?i)\\+?0+(?:\\.0*)?(?:px|pt|em)?")) return;
            zeroMinimum[i] = min != null;
            if (bases[i] == 0 && !zeroMinimum[i]) return;
            String orderValue = simpleCascadedProperty(item, "order");
            if (orderValue != null && !"initial".equalsIgnoreCase(orderValue)
                    && !"unset".equalsIgnoreCase(orderValue)) {
                if (!orderValue.matches("[+-]?[0-9]+")) return;
                try { order[i] = Integer.parseInt(orderValue); }
                catch (NumberFormatException ex) { return; }
            }
        }
        container.getAttributes().put("html-flex-bases", bases);
        container.getAttributes().put("html-flex-grow", grow);
        container.getAttributes().put("html-flex-shrink", shrink);
        container.getAttributes().put("html-flex-min-zero", zeroMinimum);
        container.getAttributes().put("html-flex-order", order);
        container.getAttributes().put("html-flex-column-gap-pt", gap == null ? 0.0 : gap);
    }

    /** Captures a single simple grid row with definite or fractional tracks. */
    private void captureSimpleGrid(Element el, Container container, double fontSize) {
        for (String name : new String[] {"grid", "grid-template", "grid-template-rows", "grid-auto-flow",
                "justify-content", "align-content", "justify-items", "align-items", "direction"})
            if (cascadedProperty(el, name) != null) return;
        String tracks = simpleCascadedProperty(el, "grid-template-columns");
        if (tracks == null) return;
        Double gap = flexColumnGap(el, fontSize);
        if (gap == null && (cascadedProperty(el, "gap") != null || cascadedProperty(el, "column-gap") != null)) return;
        NodeList nodes = el.getChildNodes();
        List<Element> items = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node.getNodeType() == Node.TEXT_NODE && !node.getNodeValue().trim().isEmpty()) return;
            if (node.getNodeType() != Node.ELEMENT_NODE) continue;
            Element item = (Element) node;
            if (!"div".equalsIgnoreCase(item.getTagName()) || isDisplayNone(item)) return;
            for (String name : new String[] {"grid-column", "grid-row", "grid-area", "grid-column-start",
                    "grid-column-end", "grid-row-start", "grid-row-end", "order", "position",
                    "width", "margin", "margin-left", "margin-right", "justify-self", "align-self"})
                if (cascadedProperty(item, name) != null) return;
            items.add(item);
        }
        String[] parts = tracks.trim().toLowerCase(Locale.ROOT).split("\\s+");
        if (items.size() < 2 || items.size() != container.getChildren().size() || parts.length != items.size()) return;
        double[] fixed = new double[parts.length], fractions = new double[parts.length];
        String number = "\\+?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)";
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].matches(number + "fr")) {
                try { fractions[i] = Double.parseDouble(parts[i].substring(0, parts[i].length() - 2)); }
                catch (NumberFormatException e) { return; }
                if (!Double.isFinite(fractions[i]) || fractions[i] < 0) return;
            } else {
                if (!parts[i].matches(number + "(?:px|pt|in|cm|mm)")
                        && !parts[i].matches("\\+?0+(?:\\.0*)?")) return;
                Double width = cssLengthPt(parts[i], fontSize);
                if (width == null || !Double.isFinite(width) || width < 0) return;
                fixed[i] = width;
            }
        }
        container.getAttributes().put("html-grid-fixed-tracks", fixed);
        container.getAttributes().put("html-grid-fr-tracks", fractions);
        container.getAttributes().put("html-flex-column-gap-pt", gap == null ? 0.0 : gap);
        container.getAttributes().put("column-layout", Boolean.TRUE);
    }

    private String simpleCascadedProperty(Element el, String property) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules)
            if (!DYNAMIC_PSEUDO.matcher(rule.selector).find() && selectorMatches(rule.selector, el)) matched.add(rule);
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        String[] state = {null, "false"};
        for (CssRule rule : matched) updateSimpleCascadedProperty(state, rule.declarations, property);
        updateSimpleCascadedProperty(state, el.getAttribute("style"), property);
        return state[0];
    }

    private static void updateSimpleCascadedProperty(String[] state, String declarations, String property) {
        if (declarations == null) return;
        for (String declaration : splitCssDeclarations(stripCssComments(declarations))) {
            int colon = declaration.indexOf(':');
            if (colon < 0 || !property.equalsIgnoreCase(declaration.substring(0, colon).trim())) continue;
            String value = declaration.substring(colon + 1).trim();
            boolean important = value.matches("(?is).*!\\s*important\\s*$");
            if (important || !"true".equals(state[1])) {
                state[0] = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
                state[1] = Boolean.toString(important);
            }
        }
    }

    /** Captures two plain blocks separated by an explicit column break. */
    private void captureSimpleMulticol(Element el, Container container, double fontSize) {
        if (!"2".equals(simpleCascadedProperty(el, "column-count"))) return;
        for (String name : new String[] {"columns", "column-width", "column-fill", "column-rule", "height",
                "max-height", "direction", "writing-mode"})
            if (cascadedProperty(el, name) != null) return;
        Double gap = flexColumnGap(el, fontSize);
        if (gap == null && (cascadedProperty(el, "gap") != null || cascadedProperty(el, "column-gap") != null)) return;
        // The multicol default for column-gap:normal is one em; explicit normal
        // is left to the fallback until it can be distinguished from zero.
        String rawGap = simpleCascadedProperty(el, "column-gap");
        String rawShorthand = simpleCascadedProperty(el, "gap");
        if ((rawGap != null && rawGap.toLowerCase(Locale.ROOT).contains("normal"))
                || (rawShorthand != null && rawShorthand.toLowerCase(Locale.ROOT).contains("normal"))) return;
        NodeList nodes = el.getChildNodes();
        List<Element> items = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node.getNodeType() == Node.TEXT_NODE && !node.getNodeValue().trim().isEmpty()) return;
            if (node.getNodeType() != Node.ELEMENT_NODE) continue;
            Element item = (Element) node;
            if (!"div".equalsIgnoreCase(item.getTagName()) || isDisplayNone(item)) return;
            NodeList content = item.getChildNodes();
            if (content.getLength() != 1 || content.item(0).getNodeType() != Node.TEXT_NODE
                    || content.item(0).getNodeValue().trim().isEmpty()) return;
            for (String name : new String[] {"margin", "margin-top", "margin-bottom", "padding", "border", "height",
                    "position", "float", "column-span", "break-after", "page-break-after"})
                if (cascadedProperty(item, name) != null) return;
            items.add(item);
        }
        if (items.size() != 2 || container.getChildren().size() != 2
                || simpleCascadedProperty(items.get(0), "break-before") != null
                || !"column".equalsIgnoreCase(simpleCascadedProperty(items.get(1), "break-before"))) return;
        container.getAttributes().put("html-multicol-simple", Boolean.TRUE);
        container.getAttributes().put("html-flex-column-gap-pt", gap == null ? fontSize : gap);
    }

    /** True when {@code el}'s {@code class} attribute contains {@code token}. */
    private static boolean hasClassToken(Element el, String token) {
        String cls = el.getAttribute("class");
        if (cls == null || cls.isEmpty()) {
            return false;
        }
        for (String t : cls.trim().split("\\s+")) {
            if (t.equalsIgnoreCase(token)) {
                return true;
            }
        }
        return false;
    }

    private void applyDecls(CssContext ctx, String decls, double parentFontSize) {
        CssStyleParser.applyInlineStyle(ctx, decls, parentFontSize);
        if (report != null && decls != null) {
            for (String d : decls.split(";")) {
                int c = d.indexOf(':');
                if (c > 0) {
                    String prop = d.substring(0, c).trim().toLowerCase(Locale.ROOT);
                    if (!SUPPORTED_CSS.contains(prop) && !prop.isEmpty()) {
                        report.addUnsupportedCss(prop);
                    }
                }
            }
        }
    }

    private static final java.util.Set<String> SUPPORTED_CSS = new java.util.HashSet<>(java.util.Arrays.asList(
            "font-family", "font-size", "font-weight", "font-style", "font",
            "text-decoration", "color", "background-color", "background",
            "text-align", "margin", "margin-top", "margin-bottom", "margin-left",
            "margin-right", "text-indent", "line-height", "direction"));

    // ---- Block walking -----------------------------------------------------

    private void walkBlocks(Element parent, CssContext ctx, List<SdmBlock> out, SdmDocument sdm) {
        List<SdmInline> pendingInline = null; // accumulates loose inline/text into a Paragraph
        List<SdmInline> before = generatedContent(parent, ctx, "before");
        // Collapsible generated whitespace at the beginning of a block does
        // not create a line box (common in clearfix ::before/::after rules).
        if (hasVisibleInline(before)) pendingInline = new ArrayList<>(before);
        NodeList kids = parent.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() == Node.TEXT_NODE) {
                String t = n.getNodeValue();
                if (t != null && !t.trim().isEmpty()) {
                    // Collapsed HTML whitespace at a block boundary is not
                    // painted; retain it between text and inline elements.
                    if (pendingInline == null) t = t.replaceFirst("^[\\t\\n\\f\\r ]+", "");
                    if (!hasFollowingInline(n)) t = t.replaceFirst("[\\t\\n\\f\\r ]+$", "");
                    if (pendingInline == null) {
                        pendingInline = new ArrayList<>();
                    }
                    addRun(pendingInline, t, ctx);
                }
                continue;
            }
            if (n.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element el = (Element) n;
            String tag = el.getTagName().toLowerCase(Locale.ROOT);
            // Metadata and styles are consumed separately and have no flow box,
            // including when a fragment parser has placed them inside body.
            if ("link".equals(tag) || "meta".equals(tag) || "style".equals(tag)
                    || "title".equals(tag) || "script".equals(tag) || "base".equals(tag)) {
                continue;
            }
            if (isDisplayNone(el)) {
                continue;
            }
            // An anchor consisting only of an image and occupying its own line
            // can be represented as a Figure without losing inline text flow.
            // Mixed text/image anchors still follow the inline path below.
            Element linkedImage = "a".equals(tag) ? standaloneLinkedImage(el) : null;
            if (linkedImage != null && !isDisplayNone(linkedImage)) {
                if (pendingInline != null && !pendingInline.isEmpty()) {
                    Paragraph p = new Paragraph();
                    p.getInline().addAll(pendingInline);
                    assignId(p);
                    out.add(p);
                }
                pendingInline = null;
                SdmBlock image = buildBlock(linkedImage, "img", resolveStyle(el, ctx), sdm);
                if (image != null) {
                    String href = el.getAttribute("href");
                    if (href != null && !href.isEmpty()) image.getAttributes().put("html-link-href", href);
                    out.add(image);
                }
                continue;
            }
            // An inline wrapper (e.g. <span class="value">) that itself contains
            // block-level content (a <div>/<ul>) is NOT really inline — a browser
            // breaks the inline box around the block. Unwrap it: flush pending
            // inline, then recurse walkBlocks THROUGH it so the nested list/divs
            // become real blocks instead of being flattened onto one line.
            // Block labels outside tables can be represented as flow boxes;
            // other inline elements need more complete inline/block splitting.
            boolean blockDisplay = ("label".equals(tag) || isCustomTextElement(tag)) && !insideTableCell(el)
                    && "block".equalsIgnoreCase(cascadedProperty(el, "display"));
            boolean inlineTag = isInlineTag(tag);
            boolean unknownCandidate = !inlineTag && isUnknownFlowWrapper(tag);
            boolean containsBlocks = (inlineTag || unknownCandidate) && containsBlockLevel(el);
            boolean unknownWrapper = unknownCandidate && containsBlocks;
            if (inlineTag && !blockDisplay && !containsBlocks) {
                if (pendingInline == null) {
                    pendingInline = new ArrayList<>();
                }
                collectInline(el, ctx, pendingInline);
                continue;
            }
            if ((inlineTag || unknownWrapper) && !blockDisplay) {
                if (unknownWrapper) report.addUnsupportedElement(tag);
                if (pendingInline != null && !pendingInline.isEmpty()) {
                    Paragraph p = new Paragraph();
                    p.getInline().addAll(pendingInline);
                    assignId(p);
                    out.add(p);
                }
                pendingInline = null;
                int firstChildBlock = out.size();
                walkBlocks(el, resolveStyle(el, ctx), out, sdm);
                // A block nested in an inline wrapper participates in page
                // flow; preserve an explicit break on that wrapper as well.
                String pageBreak = styleRaw(el, "page-break-before");
                if (firstChildBlock < out.size() && "always".equalsIgnoreCase(pageBreak)) {
                    out.get(firstChildBlock).getAttributes().put("page-break-before", Boolean.TRUE);
                }
                continue;
            }
            // a block element flushes any pending loose inline into a Paragraph first
            if (pendingInline != null && !pendingInline.isEmpty()) {
                Paragraph p = new Paragraph();
                p.getInline().addAll(pendingInline);
                assignId(p);
                out.add(p);
            }
            pendingInline = null;
            SdmBlock block = buildBlock(el, blockDisplay ? "div" : tag, ctx, sdm);
            if (block != null) {
                String position = cascadedProperty(el, "position");
                if ((block instanceof Container || block instanceof Paragraph || block instanceof Opaque)
                        && ("relative".equalsIgnoreCase(position) || "absolute".equalsIgnoreCase(position))) {
                    block.getAttributes().put("html-position", position.toLowerCase(Locale.ROOT));
                    double fontSize = resolveStyle(el, ctx).getFontSize();
                    Double left = cssLengthPt(cascadedProperty(el, "left"), fontSize);
                    Double top = cssLengthPt(cascadedProperty(el, "top"), fontSize);
                    Double width = cssLengthPt(cascadedProperty(el, "width"), fontSize);
                    if (left != null) block.getAttributes().put("html-position-left", left);
                    if (top != null) block.getAttributes().put("html-position-top", top);
                    if (width != null && width > 0) block.getAttributes().put("html-position-width", width);
                }
                if (el.hasAttribute("id") && !el.getAttribute("id").isEmpty()) {
                    block.getAttributes().put("html-anchor", el.getAttribute("id"));
                }
                if (forcedPageBreak(el, true)) {
                    block.getAttributes().put("page-break-before", Boolean.TRUE);
                }
                if (forcedPageBreak(el, false)) {
                    block.getAttributes().put("page-break-after", Boolean.TRUE);
                }
                if (block instanceof Paragraph && avoidPageBreakInside(el)) {
                    block.getAttributes().put("html-avoid-page-break-inside", Boolean.TRUE);
                }
                // Fixed boxes repeat on each printed page, outside normal flow.
                // Restrict to direct body children until nested containing blocks
                // can be represented in SDM without losing their positioning.
                if ("body".equalsIgnoreCase(parent.getTagName())
                        && "fixed".equalsIgnoreCase(cascadedProperty(el, "position"))) {
                    String top = cascadedProperty(el, "top");
                    String bottom = cascadedProperty(el, "bottom");
                    if (top != null || bottom != null) {
                        block.getAttributes().put("html-fixed-edge", top != null ? "top" : "bottom");
                        block.getAttributes().put("html-fixed-offset", CssStyleParser.parseDimension(
                                top != null ? top : bottom, 0));
                    }
                }
                out.add(block);
            }
        }
        List<SdmInline> after = generatedContent(parent, ctx, "after");
        if (hasVisibleInline(after)) {
            if (pendingInline == null) pendingInline = new ArrayList<>();
            pendingInline.addAll(after);
        }
        if (pendingInline != null && !pendingInline.isEmpty()) {
            Paragraph p = new Paragraph();
            p.getInline().addAll(pendingInline);
            assignId(p);
            out.add(p);
        }
    }

    /** Captures a uniform solid border where no per-side rule changes it. */
    private void captureUniformBorder(Element el, CssContext ctx, Container container) {
        String raw = cascadedProperty(el, "border");
        if (raw == null) return;
        // This renderer does not yet size authored-width containers or curve
        // corners. Avoid drawing a misleading full-width rectangular outline.
        String width = cascadedProperty(el, "width");
        if (width != null && !"auto".equalsIgnoreCase(width.trim())) return;
        for (String radius : new String[] {"border-radius", "border-top-left-radius",
                "border-top-right-radius", "border-bottom-left-radius", "border-bottom-right-radius"}) {
            if (cascadedProperty(el, radius) != null) return;
        }
        for (String side : new String[] {"top", "right", "bottom", "left"}) {
            for (String suffix : new String[] {"", "-width", "-style", "-color"}) {
                if (cascadedProperty(el, "border-" + side + suffix) != null) return;
            }
        }
        for (String part : new String[] {"border-width", "border-style", "border-color"}) {
            if (cascadedProperty(el, part) != null) return;
        }
        Double borderWidth = null;
        Color color = null;
        boolean solid = false;
        for (String token : raw.replaceAll("(?i)\\s*!\\s*important\\s*$", "").trim().split("\\s+")) {
            if ("solid".equalsIgnoreCase(token)) solid = true;
            else {
                Double length = cssLengthPt(token, ctx.getFontSize());
                if (length != null) borderWidth = length;
                else {
                    Color candidate = CssStyleParser.parseColor(token);
                    if (candidate != null) color = candidate;
                    else return;
                }
            }
        }
        if (solid && borderWidth != null && borderWidth > 0) {
            container.getAttributes().put("html-border-width", borderWidth);
            container.getAttributes().put("html-border-color", colorToInt(color != null ? color : ctx.getColor()));
            double[] margin = uniformBorderMargins(el, ctx.getFontSize());
            container.getAttributes().put("html-box-margin-top", margin[0]);
            container.getAttributes().put("html-box-margin-right", margin[1]);
            container.getAttributes().put("html-box-margin-bottom", margin[2]);
            container.getAttributes().put("html-box-margin-left", margin[3]);
            if (!simpleBoxMarginsResolvable(el, ctx.getFontSize()))
                container.getAttributes().put("html-box-margin-unresolved", Boolean.TRUE);
        }
    }

    /** The fixed-box path handles only definite nonnegative margins. */
    private boolean simpleBoxMarginsResolvable(Element el, double fontSize) {
        List<String> sources = new ArrayList<>();
        for (CssRule rule : styleRules) if (selectorMatches(rule.selector, el)) sources.add(rule.declarations);
        sources.add(el.getAttribute("style"));
        for (String source : sources) {
            if (source == null) continue;
            for (String declaration : splitCssDeclarations(stripCssComments(source))) {
                int colon = declaration.indexOf(':');
                if (colon < 0) continue;
                String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                if (!property.equals("margin") && !property.equals("margin-top") && !property.equals("margin-right")
                        && !property.equals("margin-bottom") && !property.equals("margin-left")) continue;
                String value = declaration.substring(colon + 1).replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
                String[] parts = value.split("\\s+");
                if (parts.length > 4 || (!property.equals("margin") && parts.length != 1)) return false;
                for (String part : parts) {
                    Double length = cssLengthPt(part, fontSize);
                    if (length == null || !Double.isFinite(length) || length < 0) return false;
                }
            }
        }
        return true;
    }

    /** Resolves nonnegative physical margins for the supported border boxes. */
    private double[] uniformBorderMargins(Element el, double fontSize) {
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : styleRules) if (selectorMatches(rule.selector, el)) matched.add(rule);
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        double[] values = new double[4]; boolean[] important = new boolean[4];
        for (CssRule rule : matched) updateBoxMargins(rule.declarations, fontSize, values, important);
        updateBoxMargins(el.getAttribute("style"), fontSize, values, important);
        return values;
    }

    private static void updateBoxMargins(String declarations, double fontSize, double[] values, boolean[] important) {
        if (declarations == null) return;
        String[] names = {"margin-top", "margin-right", "margin-bottom", "margin-left"};
        for (String declaration : splitCssDeclarations(declarations)) {
            int colon = declaration.indexOf(':'); if (colon < 0) continue;
            String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = declaration.substring(colon + 1).trim();
            boolean force = value.matches("(?is).*!\\s*important\\s*$");
            String[] parts = value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim().split("\\s+");
            if (parts.length > 4) continue;
            if ("margin".equals(property)) {
                String[] components = {parts[0], parts.length > 1 ? parts[1] : parts[0],
                        parts.length > 2 ? parts[2] : parts[0], parts.length > 3 ? parts[3] : (parts.length > 1 ? parts[1] : parts[0])};
                for (int i = 0; i < 4; i++) updateMargin(components[i], fontSize, values, important, i, force);
            } else {
                for (int i = 0; i < 4; i++) if (names[i].equals(property)) updateMargin(value, fontSize, values, important, i, force);
            }
        }
    }

    private static void updateMargin(String value, double fontSize, double[] values, boolean[] important, int i, boolean force) {
        Double length = cssLengthPt(value.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim(), fontSize);
        if (length != null && Double.isFinite(length) && length >= 0 && (force || !important[i])) {
            values[i] = length; important[i] = force;
        }
    }

    /** True when the element is inside a table cell using cell-specific layout. */
    private static boolean insideTableCell(Element element) {
        for (Node node = element.getParentNode(); node instanceof Element; node = node.getParentNode()) {
            String tag = ((Element) node).getTagName();
            if ("td".equalsIgnoreCase(tag) || "th".equalsIgnoreCase(tag)) return true;
        }
        return false;
    }


    private static boolean hasVisibleInline(List<SdmInline> inlines) {
        for (SdmInline inline : inlines) {
            if (inline instanceof Run && !((Run) inline).getText().trim().isEmpty()) return true;
            if (!(inline instanceof Run)) return true;
        }
        return false;
    }

    private static boolean hasFollowingInline(Node node) {
        for (Node next = node.getNextSibling(); next != null; next = next.getNextSibling()) {
            if (next.getNodeType() == Node.TEXT_NODE) {
                if (!next.getNodeValue().trim().isEmpty()) return true;
            } else if (next instanceof Element) {
                return isInlineTag(((Element) next).getTagName().toLowerCase(Locale.ROOT));
            }
        }
        return false;
    }

    /** Returns a sole image when the anchor is separated from surrounding inline text. */
    private static Element standaloneLinkedImage(Element anchor) {
        Element image = null;
        NodeList children = anchor.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.TEXT_NODE && child.getNodeValue().trim().isEmpty()) continue;
            if (child.getNodeType() != Node.ELEMENT_NODE || image != null
                    || !"img".equalsIgnoreCase(((Element) child).getTagName())) return null;
            image = (Element) child;
        }
        if (image == null || !isLineBoundary(anchor.getPreviousSibling(), false)
                || !isLineBoundary(anchor.getNextSibling(), true)) return null;
        return image;
    }

    /** Tests neighbouring content without consuming it from the DOM. */
    private static boolean isLineBoundary(Node node, boolean forward) {
        while (node != null && node.getNodeType() == Node.TEXT_NODE && node.getNodeValue().trim().isEmpty()) {
            node = forward ? node.getNextSibling() : node.getPreviousSibling();
        }
        if (node == null) return true;
        if (node.getNodeType() != Node.ELEMENT_NODE) return false;
        String tag = ((Element) node).getTagName().toLowerCase(Locale.ROOT);
        return "br".equals(tag) || isBlockLevelTag(tag);
    }

    private SdmBlock buildBlock(Element el, String tag, CssContext parentCtx, SdmDocument sdm) {
        CssContext ctx = resolveStyle(el, parentCtx);
        switch (tag) {
            case "h1": case "h2": case "h3": case "h4": case "h5": case "h6": {
                Heading h = new Heading(tag.charAt(1) - '0');
                collectInlineChildren(el, ctx, h.getInline());
                return applyBlockStyle(h, ctx, parentCtx);
            }
            case "p": {
                // Form controls must remain distinct blocks: flattening a paragraph
                // to text loses its widgets, including controls nested in labels.
                if (containsFormControl(el)) {
                    Container c = new Container("Div");
                    walkBlocks(el, ctx, c.getChildren(), sdm);
                    assignId(c);
                    return c;
                }
                // An image-only paragraph is a flow block, not an empty text
                // paragraph. Preserve it as a figure so layout paints it and
                // reserves its height, including for data-URI images.
                NodeList images = el.getElementsByTagName("img");
                if (images.getLength() == 1 && textContent(el).trim().isEmpty()) {
                    return buildBlock((Element) images.item(0), "img", ctx, sdm);
                }
                Paragraph p = new Paragraph();
                collectInlineChildren(el, ctx, p.getInline());
                return applyBlockStyle(p, ctx, parentCtx);
            }
            case "ul": case "ol": {
                boolean ordered = tag.equals("ol");
                Integer start = null;
                String s = el.getAttribute("start");
                if (ordered && s != null && !s.isEmpty()) {
                    try { start = Integer.parseInt(s.trim()); } catch (NumberFormatException ignored) { }
                }
                // A common CSS-generated list uses `counter-set: item N` on
                // the ol and increments `item` in each li's ::before marker.
                // Preserve that initial value when mapping it to SDM's list
                // numbering; nested lists without a counter-set start at 1.
                boolean generatedNumbers = ordered && hasItemCounterMarkers(el);
                if (generatedNumbers) {
                    java.util.regex.Matcher counter = java.util.regex.Pattern.compile(
                            "(?:^|;)\\s*counter-set\\s*:\\s*item\\s+([+-]?\\d+)\\s*(?:;|$)",
                            java.util.regex.Pattern.CASE_INSENSITIVE).matcher(el.getAttribute("style"));
                    if (counter.find()) {
                        try { start = Math.addExact(Integer.parseInt(counter.group(1)), 1); }
                        catch (ArithmeticException | NumberFormatException ignored) { }
                    }
                }
                ListBlock lb = new ListBlock(ordered, start);
                NodeList kids = el.getChildNodes();
                for (int i = 0; i < kids.getLength(); i++) {
                    Node k = kids.item(i);
                    if (k.getNodeType() == Node.ELEMENT_NODE) {
                        Element nested = (Element) k;
                        String nestedTag = nested.getTagName().toLowerCase(Locale.ROOT);
                        if (("ul".equals(nestedTag) || "ol".equals(nestedTag)) && !isDisplayNone(nested)) {
                            // Preserve malformed but common nested lists that are
                            // direct children of a list, without inventing a marker.
                            ListItem host;
                            if (lb.getItems().isEmpty()) {
                                host = new ListItem();
                                host.getAttributes().put("html-list-marker-none", Boolean.TRUE);
                                host.getAttributes().put("html-list-synthetic", Boolean.TRUE);
                                assignId(host);
                                lb.getItems().add(host);
                            } else host = lb.getItems().get(lb.getItems().size() - 1);
                            SdmBlock nestedList = buildBlock(nested, nestedTag, ctx, sdm);
                            if (nestedList != null) host.getChildren().add(nestedList);
                            continue;
                        }
                    }
                    if (k.getNodeType() == Node.ELEMENT_NODE
                            && ((Element) k).getTagName().equalsIgnoreCase("li")
                            && !isDisplayNone((Element) k)) {
                        ListItem li = new ListItem();
                        Element item = (Element) k;
                        String listStyle = cascadedProperty(item, "list-style-type");
                        if (listStyle == null) listStyle = cascadedProperty(item, "list-style");
                        if (listStyle == null) listStyle = cascadedProperty(el, "list-style-type");
                        if (listStyle == null) listStyle = cascadedProperty(el, "list-style");
                        // Counter-generated numbering currently falls back to the
                        // native list marker until CSS counters are implemented.
                        if ("none".equalsIgnoreCase(listStyle) && !generatedNumbers) {
                            li.getAttributes().put("html-list-marker-none", Boolean.TRUE);
                        }
                        walkBlocks((Element) k, resolveStyle((Element) k, ctx), li.getChildren(), sdm);
                        assignId(li);
                        lb.getItems().add(li);
                    }
                }
                assignId(lb);
                return lb;
            }
            case "table":
                return buildTable(el, ctx, sdm);
            case "blockquote": {
                Quote q = new Quote();
                walkBlocks(el, ctx, q.getChildren(), sdm);
                assignId(q);
                return q;
            }
            case "pre": case "code": {
                CodeBlock cb = new CodeBlock(textContent(el), languageOf(el));
                assignId(cb);
                return cb;
            }
            case "hr": {
                ThematicBreak tb = new ThematicBreak();
                // A styled rule (e.g. hr.blue_rule) carries a background colour —
                // paint it as a coloured bar instead of a plain grey line.
                Color hrBg = ctx.getBackgroundColor();
                if (hrBg != null) {
                    BlockStyle bs = new BlockStyle();
                    bs.setBackground(colorToInt(hrBg));
                    tb.setStyle(bs);
                }
                assignId(tb);
                return tb;
            }
            case "figure":
                return buildFigure(el, ctx, sdm);
            case "img": {
                ResourceRef ref = putImage(el, sdm);
                if (ref == null) {
                    return opaque(el);
                }
                String alt = el.getAttribute("alt");
                Resource resource = sdm.getResources().get(ref);
                String cssWidth = cascadedProperty(el, "width");
                boolean autoHeight = !el.hasAttribute("height") && cascadedProperty(el, "height") == null;
                boolean autoOrPercentWidth = !el.hasAttribute("width") && (cssWidth == null
                        || cssWidth.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim().endsWith("%"));
                // A missing image without a definite height cannot derive one
                // from percentage width; render its alternative text in flow.
                if (alt != null && !alt.isEmpty() && resource != null
                        && (resource.getBytes() == null || resource.getBytes().length == 0)
                        && autoHeight && autoOrPercentWidth) {
                    Paragraph fallback = new Paragraph();
                    addRun(fallback.getInline(), alt, ctx);
                    return applyBlockStyle(fallback, ctx, parentCtx);
                }
                Figure fig = new Figure(ref);
                if (alt != null && !alt.isEmpty()) {
                    fig.setAlt(alt);
                }
                // Round-trip the on-page footprint the writer recorded inline; without
                // it the layout falls back to the raster's intrinsic pixels.
                Double dw = styleLenPt(el, "width");
                Double dh = styleLenPt(el, "height");
                if (resource != null && (resource.getBytes() == null || resource.getBytes().length == 0)) {
                    if (dw == null) dw = cssLengthPt(cascadedProperty(el, "width"), ctx.getFontSize());
                    if (dh == null) dh = cssLengthPt(cascadedProperty(el, "height"), ctx.getFontSize());
                }
                if (dw == null && el.hasAttribute("width")) {
                    double w = CssStyleParser.parseDimension(el.getAttribute("width"), DEFAULT_SIZE);
                    if (w > 0) dw = w;
                }
                if (dh == null && el.hasAttribute("height")) {
                    double h = CssStyleParser.parseDimension(el.getAttribute("height"), DEFAULT_SIZE);
                    if (h > 0) dh = h;
                }
                if (dw != null && dw > 0) fig.getAttributes().put("display-width", dw);
                if (dh != null && dh > 0) fig.getAttributes().put("display-height", dh);
                double left = cascadedLeftLength(el, "margin", ctx.getFontSize());
                String position = cascadedProperty(el, "position");
                if ("absolute".equalsIgnoreCase(position) || "relative".equalsIgnoreCase(position)) {
                    Double offset = cssLengthPt(cascadedProperty(el, "left"), ctx.getFontSize());
                    if (offset != null) left += offset;
                }
                if (left != 0) fig.getAttributes().put("html-image-left-offset", left);
                // A watermark/page-frame backdrop is emitted as a bare, absolutely
                // positioned <img class="bg"> (z-index behind text). Flag it so the
                // layout paints it out of flow instead of consuming a whole page.
                if (isBackgroundImg(el)) {
                    fig.getAttributes().put("background", Boolean.TRUE);
                }
                assignId(fig);
                return fig;
            }
            case "div": case "section": case "article": case "header":
            case "footer": case "main": case "aside": case "nav": case "page": {
                Container c = new Container(tag.equals("section") ? "Sect" : "Div");
                Double authoredHeight = cssLengthPt(cascadedProperty(el, "height"), ctx.getFontSize());
                if (authoredHeight != null && Double.isFinite(authoredHeight) && authoredHeight > 0) {
                    c.getAttributes().put("html-height", authoredHeight);
                    String width = cascadedProperty(el, "width");
                    if (el.getParentNode() instanceof Element
                            && "body".equalsIgnoreCase(((Element) el.getParentNode()).getTagName())
                            && (width == null || "auto".equalsIgnoreCase(width.trim()))) {
                        c.getAttributes().put("html-normal-height", Boolean.TRUE);
                    }
                }
                Double minHeight = cssLengthPt(cascadedProperty(el, "min-height"), ctx.getFontSize());
                if (minHeight != null && Double.isFinite(minHeight) && minHeight > 0) {
                    c.getAttributes().put("html-min-height", minHeight);
                }
                String disp = ctx.getDisplay();
                if (disp != null && !disp.isEmpty()) {
                    c.getAttributes().put("display", disp);
                }
                // Side-by-side column layout: a fl/table container, or the
                // well-known "sideBySide" EDGAR/iShares wrapper, lays its direct
                // child <div>s out as parallel columns (see SdmPdfLayout).
                boolean flex = "flex".equalsIgnoreCase(disp) || "inline-flex".equalsIgnoreCase(disp);
                // The flex-flow shorthand is not resolved here; keep its legacy
                // behavior rather than applying a possibly overridden longhand.
                boolean verticalFlex = flex && cascadedProperty(el, "flex-flow") == null
                        && "column".equals(flexDirection(el));
                if (isColumnParent(el, disp) && !verticalFlex) {
                    c.getAttributes().put("column-layout", Boolean.TRUE);
                    if (flex && cascadedProperty(el, "flex-flow") == null && "row".equals(flexDirection(el))) {
                        Double gap = flexColumnGap(el, ctx.getFontSize());
                        if (gap != null) c.getAttributes().put("html-flex-column-gap-pt", gap);
                    }
                    if (hasClassToken(el, "withRules")) {
                        c.getAttributes().put("column-rules", Boolean.TRUE);
                    }
                }
                // A CSS float on a narrow (<100%) block is laid out as a column
                // with following content flowing beside it (see SdmPdfLayout).
                String flt = ctx.getCssFloat();
                if (("left".equals(flt) || "right".equals(flt))
                        && ctx.getWidthPercent() > 0 && ctx.getWidthPercent() < 100) {
                    c.getAttributes().put("float", flt);
                    c.getAttributes().put("float-width-pct", ctx.getWidthPercent());
                }
                walkBlocks(el, ctx, c.getChildren(), sdm);
                if (flex && !verticalFlex && "row".equals(flexDirection(el)))
                    captureSimpleFlexBases(el, c, ctx.getFontSize());
                if ("grid".equalsIgnoreCase(disp)) captureSimpleGrid(el, c, ctx.getFontSize());
                if (disp == null || "block".equalsIgnoreCase(disp)) captureSimpleMulticol(el, c, ctx.getFontSize());
                // Carry only the box style we actually render for a div: its
                // background and bottom border (the dotted "border-bottom" rule).
                // Margins are NOT transferred — without a full box model, folding
                // every nested wrapper div's margin into block spacing injects
                // large spurious vertical gaps (EDGAR wraps content many divs deep).
                applyContainerStyle(c, ctx);
                double[] padding = verticalPadding(el, ctx.getFontSize());
                if (padding[0] > 0) c.getAttributes().put("html-padding-top", padding[0]);
                if (padding[1] > 0) c.getAttributes().put("html-padding-bottom", padding[1]);
                if (padding[4] != 0) c.getAttributes().put("html-padding-unresolved", Boolean.TRUE);
                double[] horizontal = horizontalPadding(el, ctx.getFontSize());
                if (horizontal[0] > 0) c.getAttributes().put("html-padding-left", horizontal[0]);
                if (horizontal[1] > 0) c.getAttributes().put("html-padding-right", horizontal[1]);
                if (horizontal[4] != 0) c.getAttributes().put("html-padding-unresolved", Boolean.TRUE);
                String boxSizing = cascadedBoxSizing(el);
                if ("border-box".equalsIgnoreCase(boxSizing))
                    c.getAttributes().put("html-box-sizing-border-box", Boolean.TRUE);
                else if ("inherit".equalsIgnoreCase(boxSizing) || "revert".equalsIgnoreCase(boxSizing)
                        || "revert-layer".equalsIgnoreCase(boxSizing))
                    c.getAttributes().put("html-box-sizing-unsupported", Boolean.TRUE);
                if (ctx.getBackgroundColor() != null) c.getAttributes().put("html-box-background", Boolean.TRUE);
                // Carry the uniform solid border separately from the background so
                // page fragments can paint their outer edges without extra seams.
                captureUniformBorder(el, ctx, c);

                // A full-width empty float inside an explicitly sized table
                // cell paints a fixed-height background without advancing the
                // normal-flow cursor. This covers only the zero-inset subset.
                if (insideTableCell(el) && c.getChildren().isEmpty()
                        && authoredHeight != null && authoredHeight > 0
                        && "left".equals(flt) && ctx.getWidthPercent() == 100
                        && "100%".equals(cascadedProperty(el, "width"))
                        && ctx.getBackgroundColor() != null
                        && padding[0] == 0 && padding[1] == 0 && padding[4] == 0
                        && horizontal[0] == 0 && horizontal[1] == 0 && horizontal[4] == 0
                        && !c.getAttributes().containsKey("html-border-width")
                        && simpleBoxMarginsResolvable(el, ctx.getFontSize())
                        && java.util.Arrays.stream(uniformBorderMargins(el, ctx.getFontSize())).allMatch(v -> v == 0)
                        && noFloatOffsets(el) && fixedCellAncestorsMatch(el, authoredHeight, ctx.getFontSize())) {
                    c.getAttributes().put("html-normal-height", Boolean.TRUE);
                    c.getAttributes().put("html-empty-full-width-float", Boolean.TRUE);
                }

                // Collapse positive top margins through a chain of simple first
                // child blocks; display:contents contributes no box or margin.
                if (el.getParentNode() instanceof Element
                        && "body".equalsIgnoreCase(((Element) el.getParentNode()).getTagName())
                        && !c.getAttributes().containsKey("html-border-width")) {
                    double collapsed = collapsedSimpleTopMargin(el, ctx.getFontSize());
                    if (collapsed > 0) c.getAttributes().put("html-box-margin-top", collapsed);
                }

                double border = cascadedLeftLength(el, "border", ctx.getFontSize());
                double inset = cascadedLeftLength(el, "padding", ctx.getFontSize()) + border;
                if (inset > 0) c.getAttributes().put("html-content-left-inset", inset);
                assignId(c);
                return c;
            }
            case "html": case "body": case "form": case "td": case "th": case "tr": {
                // Transparent wrapper (EDGAR/legacy cells embed a nested
                // <html> fragment; standalone table-cell fragments also occur).
                Container c = new Container("Div");
                walkBlocks(el, ctx, c.getChildren(), sdm);
                assignId(c);
                return c;
            }
            case "input": case "select": case "textarea": case "button":
                if ("input".equals(tag) && "hidden".equalsIgnoreCase(el.getAttribute("type"))) {
                    return null;
                }
                return buildFormField(el, tag);
            case "style": case "script": case "head": case "title":
                return null; // non-rendered
            default:
                report.addUnsupportedElement(tag);
                return opaque(el);
        }
    }

    private boolean noFloatOffsets(Element el) {
        String position = cascadedProperty(el, "position");
        if (position != null && !"static".equalsIgnoreCase(position) && !"relative".equalsIgnoreCase(position)) return false;
        for (String side : new String[] {"top", "right", "bottom", "left"})
            if (cascadedProperty(el, side) != null) return false;
        return true;
    }

    private boolean fixedCellAncestorsMatch(Element el, double height, double fontSize) {
        if (!(el.getParentNode() instanceof Element)) return false;
        Element parent = (Element) el.getParentNode();
        if (!"div".equalsIgnoreCase(parent.getTagName())) return false;
        if (!"100%".equals(cascadedProperty(parent, "width"))) return false;
        for (String property : new String[] {"padding", "padding-left", "padding-right", "border", "border-left",
                "border-right", "margin", "margin-left", "margin-right", "min-width", "max-width"})
            if (cascadedProperty(parent, property) != null) return false;
        Double parentHeight = cssLengthPt(cascadedProperty(parent, "height"), fontSize);
        if (parentHeight == null || Math.abs(parentHeight - height) > 0.01) return false;
        if (!(parent.getParentNode() instanceof Element)) return false;
        Element cell = (Element) parent.getParentNode();
        if (!"td".equalsIgnoreCase(cell.getTagName()) && !"th".equalsIgnoreCase(cell.getTagName())) return false;
        Double cellHeight = cssLengthPt(cascadedProperty(cell, "height"), fontSize);
        return cellHeight != null && Math.abs(cellHeight - height) < 0.01;
    }

    private double collapsedSimpleTopMargin(Element element, double fontSize) {
        double max = 0;
        Element current = element;
        while (current != null) {
            String display = cascadedProperty(current, "display");
            boolean contents = "contents".equalsIgnoreCase(display);
            if (!contents) {
                if (cascadedProperty(current, "border") != null
                        || cascadedProperty(current, "padding") != null
                        || cascadedProperty(current, "padding-top") != null
                        || cascadedProperty(current, "height") != null
                        || cascadedProperty(current, "min-height") != null
                        || cascadedProperty(current, "position") != null
                        || cascadedProperty(current, "float") != null
                        || (display != null && !"block".equalsIgnoreCase(display))) break;
                max = Math.max(max, uniformBorderMargins(current, fontSize)[0]);
            }
            Element first = null;
            NodeList nodes = current.getChildNodes();
            for (int i = 0; i < nodes.getLength(); i++) {
                Node node = nodes.item(i);
                if (node.getNodeType() == Node.TEXT_NODE && !node.getNodeValue().trim().isEmpty()) break;
                if (node instanceof Element) { first = (Element) node; break; }
            }
            if (first == null || !"div".equalsIgnoreCase(first.getTagName())) break;
            current = first;
        }
        return max;
    }

    private boolean hasItemCounterMarkers(Element list) {
        Element item = null;
        NodeList children = list.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element && "li".equalsIgnoreCase(((Element) child).getTagName())) {
                item = (Element) child;
                break;
            }
        }
        if (item == null) return false;
        boolean content = false;
        boolean increment = false;
        for (CssRule rule : styleRules) {
            String selector = rule.selector.replaceFirst("(?i)::?before\\s*$", "");
            if (selector.equals(rule.selector) || !selectorMatches(selector, item)) continue;
            String declarations = rule.declarations.toLowerCase(Locale.ROOT);
            content |= declarations.matches("(?s).*\\bcounters?\\s*\\(\\s*item\\s*[,)].*");
            increment |= declarations.matches("(?s).*\\bcounter-increment\\s*:\\s*item(?:\\s|;|$).*");
        }
        return content && increment;
    }

    private SdmBlock buildTable(Element el, CssContext ctx, SdmDocument sdm) {
        Table t = new Table();
        t.getAttributes().put("html-table", Boolean.TRUE);
        if (ctx.getBackgroundColor() == null && el.hasAttribute("bgcolor")) {
            ctx.setBackgroundColor(CssStyleParser.parseColor(el.getAttribute("bgcolor")));
        }
        Element caption = firstDirectChild(el, "caption");
        if (caption != null) {
            t.setCaption(textContent(caption).trim());
        }
        Element colgroup = firstDirectChild(el, "colgroup");
        if (colgroup != null) {
            NodeList cols = colgroup.getElementsByTagName("col");
            for (int i = 0; i < cols.getLength(); i++) {
                Element col = (Element) cols.item(i);
                String w = col.getAttribute("width");
                if (w == null || w.isEmpty()) {
                    w = styleWidth(col);
                }
                t.getColumns().add(columnSpec(w));
            }
        }
        addRows(el, "thead", TableRow.Kind.HEADER, t, ctx, sdm);
        addRows(el, "tbody", TableRow.Kind.BODY, t, ctx, sdm);
        // rows directly under <table> (no tbody)
        collectDirectRows(el, t, ctx, sdm);
        addRows(el, "tfoot", TableRow.Kind.FOOTER, t, ctx, sdm);
        // Preserve the supported definite bottom margin in block flow. General
        // margin collapse, percentages and negative values remain unresolved.
        if (simpleBoxMarginsResolvable(el, ctx.getFontSize())) {
            double bottom = uniformBorderMargins(el, ctx.getFontSize())[2];
            if (bottom > 0) {
                BlockStyle style = new BlockStyle();
                style.setSpaceAfter(bottom);
                t.setStyle(style);
            }
        }
        assignId(t);
        return t;
    }

    private void addRows(Element table, String section, TableRow.Kind kind,
                         Table t, CssContext ctx, SdmDocument sdm) {
        Element sec = firstDirectChild(table, section);
        if (sec == null || isDisplayNone(sec)) {
            return;
        }
        NodeList trs = sec.getChildNodes();
        for (int i = 0; i < trs.getLength(); i++) {
            Node n = trs.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE
                    && ((Element) n).getTagName().equalsIgnoreCase("tr")
                    && !isDisplayNone((Element) n)) {
                t.getRows().add(buildRow((Element) n, kind, ctx, sdm));
            }
        }
    }

    private void collectDirectRows(Element table, Table t, CssContext ctx, SdmDocument sdm) {
        NodeList kids = table.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE
                    && ((Element) n).getTagName().equalsIgnoreCase("tr")
                    && !isDisplayNone((Element) n)) {
                t.getRows().add(buildRow((Element) n, TableRow.Kind.BODY, ctx, sdm));
            }
        }
    }

    private TableRow buildRow(Element tr, TableRow.Kind kind, CssContext ctx, SdmDocument sdm) {
        TableRow row = new TableRow(kind);
        // Resolve the row's own style: a CSS background on <tr> (e.g. the zebra
        // "tr.greenbg { background:#e1e9e1 }") shows through its cells in the
        // browser. Cells inherit from the row (its text props cascade down), and
        // the row background is propagated to cells that have none of their own.
        CssContext rowCtx = resolveStyle(tr, ctx);
        Color rowBg = rowCtx.getBackgroundColor();
        if (rowBg == null && tr.hasAttribute("bgcolor")) {
            rowBg = CssStyleParser.parseColor(tr.getAttribute("bgcolor"));
        }
        if (rowBg == null) rowBg = ctx.getBackgroundColor();
        NodeList cells = tr.getChildNodes();
        for (int i = 0; i < cells.getLength(); i++) {
            Node n = cells.item(i);
            if (n.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element ce = (Element) n;
            String ctag = ce.getTagName().toLowerCase(Locale.ROOT);
            if (!ctag.equals("td") && !ctag.equals("th")) {
                continue;
            }
            TableCell cell = new TableCell();
            cell.setKind(ctag.equals("th") ? TableCell.Kind.TH : TableCell.Kind.TD);
            cell.setRowSpan(spanAttr(ce, "rowspan"));
            cell.setColSpan(spanAttr(ce, "colspan"));
            CssContext cellCtx = resolveStyle(ce, rowCtx);
            if (isDisplayNone(ce)) continue;
            if (cellCtx.getBackgroundColor() == null && ce.hasAttribute("bgcolor")) {
                cellCtx.setBackgroundColor(CssStyleParser.parseColor(ce.getAttribute("bgcolor")));
            }
            walkBlocks(ce, cellCtx, cell.getChildren(), sdm);
            Double cellHeight = cssLengthPt(cascadedProperty(ce, "height"), cellCtx.getFontSize());
            if (cellHeight == null && ce.hasAttribute("height")) {
                String value = ce.getAttribute("height").trim();
                if (value.matches("\\d+(?:\\.\\d+)?")) cellHeight = Double.parseDouble(value) * .75;
            }
            if (cellHeight != null && Double.isFinite(cellHeight) && cellHeight >= 0) {
                cell.getAttributes().put("html-height-pt", cellHeight);
            }
            // Carry the cell's background (and alignment) so the layout can paint
            // header tints (e.g. the green iShares/EDGAR column headers).
            applyCellStyle(cell, cellCtx);
            // Inherit the row's background where the cell declares none, so a
            // zebra-striped <tr class="greenbg"> paints across the whole row.
            if (rowBg != null) {
                BlockStyle cs = cell.getStyle();
                if (cs == null) {
                    cs = new BlockStyle();
                    cell.setStyle(cs);
                }
                if (cs.getBackground() == 0) {
                    cs.setBackground(colorToInt(rowBg));
                }
            }
            // Per-cell width and supported white-space declarations control
            // both the minimum column width and wrapping of flat cell text.
            captureCellWidth(cell, ce, cellCtx);
            if (cellNoWrap(ce)) {
                cell.getAttributes().put("nowrap", Boolean.TRUE);
            }
            assignId(cell);
            row.getCells().add(cell);
        }
        assignId(row);
        return row;
    }

    private SdmBlock buildFigure(Element el, CssContext ctx, SdmDocument sdm) {
        Element img = firstChild(el, "img");
        ResourceRef ref = img == null ? null : putImage(img, sdm);
        if (ref == null) {
            return opaque(el);
        }
        Figure fig = new Figure(ref);
        if (img != null) {
            String alt = img.getAttribute("alt");
            if (alt != null && !alt.isEmpty()) {
                fig.setAlt(alt);
            }
            // Round-trip the on-page footprint the writer recorded as an inline
            // style (width/height in pt). Without this the layout falls back to
            // the raster's intrinsic PIXEL dimensions, which are unrelated to the
            // document size and can explode a figure across hundreds of pages.
            Double dw = styleLenPt(img, "width");
            Double dh = styleLenPt(img, "height");
            if (dw != null && dw > 0) fig.getAttributes().put("display-width", dw);
            if (dh != null && dh > 0) fig.getAttributes().put("display-height", dh);
        }
        Element cap = firstChild(el, "figcaption");
        if (cap != null) {
            walkBlocks(cap, resolveStyle(cap, ctx), fig.getCaption(), sdm);
        }
        assignId(fig);
        return fig;
    }

    // ---- Inline walking ----------------------------------------------------

    private void collectInlineChildren(Element el, CssContext ctx, List<SdmInline> out) {
        out.addAll(generatedContent(el, ctx, "before"));
        NodeList kids = el.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() == Node.TEXT_NODE) {
                String t = n.getNodeValue();
                if (t != null && !t.isEmpty()) {
                    addRun(out, t, ctx);
                }
            } else if (n.getNodeType() == Node.ELEMENT_NODE) {
                collectInline((Element) n, ctx, out);
            }
        }
        out.addAll(generatedContent(el, ctx, "after"));
    }

    /** Builds generated text for matching ::before/::after rules. */
    private List<SdmInline> generatedContent(Element element, CssContext parent, String pseudo) {
        List<CssRule> candidates = "before".equals(pseudo) ? beforeRules : afterRules;
        if (candidates.isEmpty()) return java.util.Collections.emptyList();
        List<CssRule> matched = new ArrayList<>();
        for (CssRule rule : candidates) {
            int index = rule.selector.lastIndexOf(':');
            if (index > 0 && rule.selector.charAt(index - 1) == ':') index--;
            String selector = rule.selector.substring(0, index).trim();
            if (!selector.isEmpty() && selectorMatches(selector, element)) matched.add(rule);
        }
        if (matched.isEmpty()) return java.util.Collections.emptyList();
        matched.sort((a, b) -> Integer.compare(a.specificity, b.specificity));
        String content = null;
        String position = null, left = null, top = null;
        boolean important = false;
        CssContext ctx = parent.inherit();
        for (CssRule rule : matched) {
            CssStyleParser.applyInlineStyle(ctx, rule.declarations);
            String candidatePosition = declarationValue(rule.declarations, "position");
            String candidateLeft = declarationValue(rule.declarations, "left");
            String candidateTop = declarationValue(rule.declarations, "top");
            if (candidatePosition != null) position = candidatePosition;
            if (candidateLeft != null) left = candidateLeft;
            if (candidateTop != null) top = candidateTop;
            String candidate = declarationValue(rule.declarations, "content");
            if (candidate != null) {
                boolean nextImportant = candidate.matches("(?is).*!\\s*important\\s*$");
                if (!important || nextImportant) {
                    content = candidate.replaceFirst("(?i)\\s*!\\s*important\\s*$", "").trim();
                    important = nextImportant;
                }
            }
        }
        if (content == null || "none".equalsIgnoreCase(content) || "normal".equalsIgnoreCase(content)
                || "none".equalsIgnoreCase(ctx.getDisplay())) return java.util.Collections.emptyList();
        String text = parseGeneratedText(content, element);
        if (text == null || text.isEmpty()) return java.util.Collections.emptyList();
        List<SdmInline> result = new ArrayList<>();
        addRun(result, text, ctx);
        if (!result.isEmpty()) result.get(0).getAttributes().put("html-generated", Boolean.TRUE);
        if (!result.isEmpty() && ("absolute".equalsIgnoreCase(position) || "relative".equalsIgnoreCase(position))) {
            SdmInline run = result.get(0);
            if ("absolute".equalsIgnoreCase(position)) run.getAttributes().put("html-inline-absolute", Boolean.TRUE);
            Double dx = cssLengthPt(left, ctx.getFontSize()), dy = cssLengthPt(top, ctx.getFontSize());
            if (dx != null && dx != 0) run.getAttributes().put("html-inline-relative-left", dx);
            if (dy != null && dy != 0) run.getAttributes().put("html-inline-relative-top", dy);
        }
        return result;
    }

    private static String parseGeneratedText(String content, Element element) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "\\s*(?:\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"|'((?:\\\\.|[^'\\\\])*)'|attr\\(\\s*([\\w:-]+)\\s*\\))",
                java.util.regex.Pattern.CASE_INSENSITIVE).matcher(content);
        StringBuilder result = new StringBuilder();
        int end = 0;
        while (m.find()) {
            if (!content.substring(end, m.start()).trim().isEmpty()) return null;
            String part = m.group(1) != null ? m.group(1) : m.group(2);
            if (part != null) result.append(unescapeCssString(part));
            else result.append(element.getAttribute(m.group(3)));
            end = m.end();
        }
        return end > 0 && content.substring(end).trim().isEmpty() ? result.toString() : null;
    }

    private static String unescapeCssString(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 >= value.length()) { result.append(c); continue; }
            int start = i + 1, end = start;
            while (end < value.length() && end - start < 6 && Character.digit(value.charAt(end), 16) >= 0) end++;
            if (end > start) {
                int cp = Integer.parseInt(value.substring(start, end), 16);
                result.appendCodePoint(Character.isValidCodePoint(cp) && cp != 0 ? cp : 0xfffd);
                i = end - 1;
                if (end < value.length() && Character.isWhitespace(value.charAt(end))) i++;
            } else {
                char escaped = value.charAt(++i);
                if (escaped != '\n' && escaped != '\r' && escaped != '\f') result.append(escaped);
            }
        }
        return result.toString();
    }

    private void collectInline(Element el, CssContext ctx, List<SdmInline> out) {
        String tag = el.getTagName().toLowerCase(Locale.ROOT);
        CssContext childCtx = resolveStyle(el, ctx);
        if (isDisplayNone(el)) return;
        switch (tag) {
            case "b": case "strong": childCtx.setBold(true); collectPositionedInlineChildren(el, childCtx, out); return;
            case "i": case "em": childCtx.setItalic(true); collectPositionedInlineChildren(el, childCtx, out); return;
            case "u": case "ins": childCtx.setUnderline(true); collectPositionedInlineChildren(el, childCtx, out); return;
            case "span": case "font": case "content": collectPositionedInlineChildren(el, childCtx, out); return;
            case "br": out.add(new LineBreak()); return;
            case "a": {
                LinkInline link = new LinkInline(el.getAttribute("href"));
                String anchor = el.hasAttribute("id") ? el.getAttribute("id") : el.getAttribute("name");
                if (!anchor.isEmpty()) link.getAttributes().put("html-anchor", anchor);
                if (el.hasAttribute("title")) link.getAttributes().put("html-title", el.getAttribute("title"));
                double margin = cascadedLeftLength(el, "margin", childCtx.getFontSize());
                if (margin != 0) link.getAttributes().put("html-inline-margin-left", margin);
                if ("relative".equalsIgnoreCase(cascadedProperty(el, "position"))) {
                    Double left = cssLengthPt(cascadedProperty(el, "left"), childCtx.getFontSize());
                    Double top = cssLengthPt(cascadedProperty(el, "top"), childCtx.getFontSize());
                    if (left != null && left != 0) link.getAttributes().put("html-inline-relative-left", left);
                    if (top != null && top != 0) link.getAttributes().put("html-inline-relative-top", top);
                }
                collectInlineChildren(el, childCtx, link.getChildren());
                assignId(link);
                out.add(link);
                return;
            }
            case "img": {
                // note: needs the SdmDocument for the resource table; carried via field-less
                // path is not available here, so degrade to alt text run when no doc context.
                String alt = el.getAttribute("alt");
                if (alt != null && !alt.isEmpty()) {
                    addRun(out, alt, childCtx);
                }
                return;
            }
            case "s": case "strike": case "del": {
                // strike toggles the strikethrough text-style flag
                collectStrike(el, childCtx, out);
                return;
            }
            default:
                if (isCustomTextElement(tag)) {
                    collectPositionedInlineChildren(el, childCtx, out);
                    return;
                }
                report.addUnsupportedElement(tag);
                collectInlineChildren(el, childCtx, out);
        }
    }

    private void collectPositionedInlineChildren(Element element, CssContext ctx, List<SdmInline> out) {
        int start = out.size();
        collectInlineChildren(element, ctx, out);
        if (start == out.size()) return;
        double margin = cascadedLeftLength(element, "margin", ctx.getFontSize());
        if (margin != 0) addInlineOffset(out.get(start), "html-inline-margin-left", margin);
        if ("relative".equalsIgnoreCase(cascadedProperty(element, "position"))) {
            Double left = cssLengthPt(cascadedProperty(element, "left"), ctx.getFontSize());
            Double top = cssLengthPt(cascadedProperty(element, "top"), ctx.getFontSize());
            for (int i = start; i < out.size(); i++) {
                if (left != null && left != 0) addInlineOffset(out.get(i), "html-inline-relative-left", left);
                if (top != null && top != 0) addInlineOffset(out.get(i), "html-inline-relative-top", top);
            }
        }
    }

    private static void addInlineOffset(SdmInline inline, String key, double offset) {
        Object old = inline.getAttributes().get(key);
        inline.getAttributes().put(key, offset + (old instanceof Number ? ((Number) old).doubleValue() : 0));
    }

    private void collectStrike(Element el, CssContext ctx, List<SdmInline> out) {
        List<SdmInline> tmp = new ArrayList<>();
        collectInlineChildren(el, ctx, tmp);
        for (SdmInline in : tmp) {
            if (in instanceof Run) {
                TextStyle st = ((Run) in).getStyle();
                if (st == null) {
                    st = new TextStyle();
                    ((Run) in).setStyle(st);
                }
                st.setStrikethrough(true);
            }
            out.add(in);
        }
    }

    private void addRun(List<SdmInline> out, String text, CssContext ctx) {
        // Effectively-invisible text (e.g. EDGAR's 0.001pt "@[ ]@" change markers
        // wrapped in tiny-font spans) is dropped — it is not meant to be read.
        if (ctx.getFontSize() > 0 && ctx.getFontSize() < 1.0 && text.trim().length() <= 4) {
            return;
        }
        // Normal HTML text collapses source whitespace; <pre> is handled
        // separately as a CodeBlock, where whitespace must be retained.
        Run r = new Run(HTML_WHITESPACE.matcher(text).replaceAll(" "), textStyle(ctx));
        assignId(r);
        out.add(r);
    }

    // ---- Style projection (computed CssContext -> explicit SDM style) -------

    /** Builds a TextStyle carrying only the deltas from the document default,
     *  so plain text produces an empty style (clean round-trip). */
    private TextStyle textStyle(CssContext ctx) {
        TextStyle st = new TextStyle();
        boolean any = false;
        if (ctx.isBold()) { st.setBold(true); any = true; }
        if (ctx.isItalic()) { st.setItalic(true); any = true; }
        if (ctx.isUnderline()) { st.setUnderline(true); any = true; }
        String fam = ctx.getFontFamily();
        if (fam != null && !fam.isEmpty() && !fam.equals(DEFAULT_FAMILY)) {
            st.setFontFamily(fam); any = true;
        }
        if (ctx.getFontSize() > 0 && Math.abs(ctx.getFontSize() - DEFAULT_SIZE) > 1e-6) {
            st.setFontSize(ctx.getFontSize()); any = true;
        }
        Color color = ctx.getColor();
        if (color != null && !isBlack(color)) {
            st.setColor(colorToInt(color)); any = true;
        }
        Color bg = ctx.getBackgroundColor();
        if (bg != null) {
            st.setBackground(colorToInt(bg)); any = true;
        }
        return any ? st : null;
    }

    /** Records a cell's authored width (HTML {@code width} attribute, percent or
     *  pixels, else the CSS width) as a {@code width-pct}/{@code width-pt} attribute
     *  the layout uses to size table columns. */
    private void captureCellWidth(TableCell cell, Element ce, CssContext cellCtx) {
        String wAttr = ce.getAttribute("width");
        if (wAttr != null && !wAttr.trim().isEmpty()) {
            wAttr = wAttr.trim();
            if (wAttr.endsWith("%")) {
                try {
                    double p = Double.parseDouble(wAttr.substring(0, wAttr.length() - 1).trim());
                    if (p > 0) { cell.getAttributes().put("width-pct", p); return; }
                } catch (NumberFormatException ignored) { }
            } else {
                double pt = CssStyleParser.parseDimension(wAttr, DEFAULT_SIZE);
                if (pt > 0) { cell.getAttributes().put("width-pt", pt); return; }
            }
        }
        if (cellCtx.getWidthPercent() > 0) {
            cell.getAttributes().put("width-pct", cellCtx.getWidthPercent());
        } else if (cellCtx.getWidth() > 0) {
            cell.getAttributes().put("width-pt", cellCtx.getWidth());
        }
    }

    /** Applies a table cell's background and alignment (from its resolved CSS). */
    private void applyCellStyle(TableCell cell, CssContext ctx) {
        BlockStyle bs = new BlockStyle();
        boolean any = false;
        Color bg = ctx.getBackgroundColor();
        if (bg != null) { bs.setBackground(colorToInt(bg)); any = true; }
        String align = ctx.getTextAlign();
        if (align != null) {
            switch (align.toLowerCase(Locale.ROOT)) {
                case "center": bs.setAlign(BlockStyle.Align.CENTER); any = true; break;
                case "right": bs.setAlign(BlockStyle.Align.RIGHT); any = true; break;
                default: break;
            }
        }
        if (any) {
            cell.setStyle(bs);
        }
    }

    /** Transfers only the renderable box style (background + bottom border) onto
     *  a container, WITHOUT margins — see the div case for why margins are unsafe. */
    private void applyContainerStyle(SdmBlock block, CssContext ctx) {
        BlockStyle bs = new BlockStyle();
        boolean any = false;
        Color bg = ctx.getBackgroundColor();
        if (bg != null) { bs.setBackground(colorToInt(bg)); any = true; }
        String bbStyle = ctx.getBorderBottomStyle();
        if (ctx.getBorderBottomWidth() > 0 && bbStyle != null
                && !"none".equals(bbStyle) && !"hidden".equals(bbStyle)) {
            bs.setBorderBottomWidth(ctx.getBorderBottomWidth());
            bs.setBorderBottomStyle(bbStyle);
            Color bbc = ctx.getBorderBottomColor();
            bs.setBorderBottomColor(bbc != null ? colorToInt(bbc) : 0xFF000000);
            any = true;
        }
        if (any) {
            block.setStyle(bs);
        }
    }

    private SdmBlock applyBlockStyle(SdmBlock block, CssContext ctx, CssContext parent) {
        BlockStyle bs = new BlockStyle();
        boolean any = false;
        String align = ctx.getTextAlign();
        if (align != null) {
            switch (align.toLowerCase(Locale.ROOT)) {
                case "center": bs.setAlign(BlockStyle.Align.CENTER); any = true; break;
                case "right": bs.setAlign(BlockStyle.Align.RIGHT); any = true; break;
                case "justify": bs.setAlign(BlockStyle.Align.JUSTIFY); any = true; break;
                default: break;
            }
        }
        if (ctx.getMarginTop() > 0) { bs.setSpaceBefore(ctx.getMarginTop()); any = true; }
        if (ctx.getMarginBottom() > 0) { bs.setSpaceAfter(ctx.getMarginBottom()); any = true; }
        if (ctx.getMarginLeft() > 0) { bs.setIndentStart(ctx.getMarginLeft()); any = true; }
        if (ctx.getMarginRight() > 0) { bs.setIndentEnd(ctx.getMarginRight()); any = true; }
        Color bg = ctx.getBackgroundColor();
        if (bg != null) { bs.setBackground(colorToInt(bg)); any = true; }
        // Bottom border (e.g. the dotted "border-bottom: 1px dotted #6C8CD9"
        // rule under a heading div). A width without a visible style renders
        // nothing in CSS, so require an explicit non-none/hidden style.
        String bbStyle = ctx.getBorderBottomStyle();
        if (ctx.getBorderBottomWidth() > 0 && bbStyle != null
                && !"none".equals(bbStyle) && !"hidden".equals(bbStyle)) {
            bs.setBorderBottomWidth(ctx.getBorderBottomWidth());
            bs.setBorderBottomStyle(bbStyle);
            Color bbc = ctx.getBorderBottomColor();
            bs.setBorderBottomColor(bbc != null ? colorToInt(bbc) : 0xFF000000);
            any = true;
        }
        if (any) {
            block.setStyle(bs);
        }
        assignId(block);
        return block;
    }

    /**
     * Rebuilds a {@link org.aspose.pdf.sdm.FormField} from an HTML form control
     * ({@code input}/{@code select}/{@code textarea}/{@code button}) — the
     * inverse of the writer's {@code emitFormField}.
     */
    private SdmBlock buildFormField(Element el, String tag) {
        String type = el.getAttribute("type").toLowerCase(Locale.ROOT);
        String dataKind = el.getAttribute("data-field-kind");
        org.aspose.pdf.sdm.FormField.Kind kind;
        boolean multiline = false;
        switch (tag) {
            case "textarea":
                kind = org.aspose.pdf.sdm.FormField.Kind.TEXT;
                multiline = true;
                break;
            case "select":
                kind = "listbox".equals(dataKind)
                        ? org.aspose.pdf.sdm.FormField.Kind.LISTBOX
                        : org.aspose.pdf.sdm.FormField.Kind.COMBOBOX;
                break;
            case "button":
                kind = org.aspose.pdf.sdm.FormField.Kind.BUTTON;
                break;
            default: // input
                if ("checkbox".equals(type)) {
                    kind = org.aspose.pdf.sdm.FormField.Kind.CHECKBOX;
                } else if ("radio".equals(type)) {
                    kind = org.aspose.pdf.sdm.FormField.Kind.RADIO;
                } else if ("button".equals(type) || "submit".equals(type) || "reset".equals(type)) {
                    kind = org.aspose.pdf.sdm.FormField.Kind.BUTTON;
                } else if ("signature".equals(dataKind)) {
                    kind = org.aspose.pdf.sdm.FormField.Kind.SIGNATURE;
                } else {
                    kind = org.aspose.pdf.sdm.FormField.Kind.TEXT;
                }
        }
        org.aspose.pdf.sdm.FormField f =
                new org.aspose.pdf.sdm.FormField(kind, htmlSource(el));
        if (kind == org.aspose.pdf.sdm.FormField.Kind.RADIO) {
            Element owner = formOwner(el);
            if (owner != null) {
                f.getAttributes().put("html-form-owner", formOwners.computeIfAbsent(owner,
                        ignored -> "form-" + (formOwners.size() + 1)));
            }
        }
        f.setMultiline(multiline);
        String name = el.getAttribute("name");
        if (name != null && !name.isEmpty()) {
            f.setName(name);
        }
        switch (kind) {
            case CHECKBOX:
            case RADIO: {
                String v = el.getAttribute("value");
                if (v != null && !v.isEmpty()) {
                    f.setExportValue(v);
                }
                f.setChecked(el.hasAttribute("checked"));
                break;
            }
            case COMBOBOX:
            case LISTBOX: {
                NodeList kids = el.getChildNodes();
                for (int i = 0; i < kids.getLength(); i++) {
                    Node k = kids.item(i);
                    if (k.getNodeType() == Node.ELEMENT_NODE
                            && ((Element) k).getTagName().equalsIgnoreCase("option")) {
                        Element opt = (Element) k;
                        String text = textContent(opt);
                        f.getOptions().add(text);
                        if (opt.hasAttribute("selected")) {
                            f.setValue(text);
                        }
                    }
                }
                break;
            }
            case BUTTON: {
                String caption = "button".equals(tag) ? textContent(el) : el.getAttribute("value");
                if (caption != null && !caption.isEmpty()) {
                    f.setValue(caption);
                }
                break;
            }
            default: { // TEXT / SIGNATURE
                String v = "textarea".equals(tag) ? textContent(el) : el.getAttribute("value");
                if (v != null && !v.isEmpty()) {
                    f.setValue(v);
                }
                String ml = el.getAttribute("maxlength");
                if (ml != null && !ml.isEmpty()) {
                    try {
                        f.setMaxLen(Integer.parseInt(ml.trim()));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        // Disabled HTML controls must not become editable PDF widgets.
        f.setReadOnly(el.hasAttribute("readonly") || el.hasAttribute("disabled")
                || "true".equals(el.getAttribute("data-readonly")));
        Double dw = styleLenPt(el, "width");
        Double dh = styleLenPt(el, "height");
        if (dw != null && dw > 0) {
            f.getAttributes().put("display-width", dw);
        }
        if (dh != null && dh > 0) {
            f.getAttributes().put("display-height", dh);
        }
        assignId(f);
        return f;
    }

    private static Element formOwner(Element control) {
        String formId = control.getAttribute("form");
        if (!formId.isEmpty()) {
            NodeList forms = control.getOwnerDocument().getElementsByTagName("form");
            for (int i = 0; i < forms.getLength(); i++) {
                Element form = (Element) forms.item(i);
                if (formId.equals(form.getAttribute("id"))) return form;
            }
            return null;
        }
        for (Node node = control.getParentNode(); node instanceof Element; node = node.getParentNode()) {
            Element parent = (Element) node;
            if ("form".equalsIgnoreCase(parent.getTagName())) return parent;
        }
        return null;
    }

    private Opaque opaque(Element el) {
        Opaque o = new Opaque(htmlSource(el));
        o.setRenderHint("html:" + el.getTagName().toLowerCase(Locale.ROOT));
        assignId(o);
        return o;
    }

    // ---- Resources ---------------------------------------------------------

    /**
     * True when an {@code <img>} is a decorative backdrop rather than flow
     * content: it carries the writer's {@code bg} class or an absolute/negative
     * z-index positioning in its inline style.
     */
    private static boolean isBackgroundImg(Element img) {
        String cls = img.getAttribute("class");
        if (cls != null) {
            for (String c : cls.trim().split("\\s+")) {
                if (c.equalsIgnoreCase("bg")) {
                    return true;
                }
            }
        }
        String style = img.getAttribute("style");
        if (style != null) {
            String s = style.toLowerCase(Locale.ROOT);
            if (s.contains("position:absolute") || s.contains("z-index:-")) {
                return true;
            }
        }
        return false;
    }

    private ResourceRef putImage(Element img, SdmDocument sdm) {
        String src = img.getAttribute("src");
        if (src == null || src.isEmpty()) {
            return null;
        }
        byte[] bytes = null;
        String mime = null;
        if (src.startsWith("data:")) {
            int comma = src.indexOf(',');
            if (comma > 0) {
                String meta = src.substring(5, comma);
                if (meta.contains(";base64")) {
                    try {
                        bytes = java.util.Base64.getDecoder().decode(src.substring(comma + 1));
                    } catch (IllegalArgumentException ignored) { }
                }
                int semi = meta.indexOf(';');
                mime = semi >= 0 ? meta.substring(0, semi) : meta;
            }
        }
        if (bytes == null) {
            // external/relative reference — resolve against baseUri (disk/file:/URL)
            LoadedResource loaded = fetchResource(src);
            bytes = loaded != null ? loaded.bytes : null;
            if (bytes != null && bytes.length > 0) {
                mime = loaded.mime != null && !loaded.mime.isEmpty() ? loaded.mime : guessImageMime(src);
            } else {
                // unresolved — keep the ref so the node survives; record for the report
                report.addExternalImage(src);
                bytes = new byte[0];
                mime = "image/unknown";
            }
        }
        String id = "img-" + (sdm.getResources().size() + 1);
        Resource res = new Resource(Resource.Kind.IMAGE, bytes, mime);
        res.getMeta().put("src", src);
        return sdm.getResources().put(id, res);
    }

    /**
     * Loads the bytes of an external resource referenced by {@code src}, resolving
     * relative references against {@link #baseUri}. Handles absolute/relative
     * filesystem paths, {@code file:} URIs, and — only when {@link #allowNetwork}
     * is set — {@code http:}/{@code https:} URLs. {@code data:} URIs are decoded by
     * the caller. Returns null on any failure, so a broken reference degrades to a
     * placeholder rather than aborting the whole read.
     */
    private LoadedResource fetchStylesheet(String src) {
        if (stylesheets.containsKey(src)) return stylesheets.get(src);
        LoadedResource result = fetchResource(src);
        stylesheets.put(src, result);
        return result;
    }

    private static final class LoadedResource {
        final byte[] bytes;
        final java.nio.charset.Charset encoding;
        final String mime;

        LoadedResource(byte[] bytes, java.nio.charset.Charset encoding, String mime) {
            this.bytes = bytes;
            this.encoding = encoding;
            this.mime = mime;
        }

        String asText() {
            // CSS Syntax: a byte-order mark takes precedence over a transport
            // encoding, which in turn takes precedence over @charset.
            java.nio.charset.Charset charset = null;
            int offset = 0;
            if (bytes.length >= 3 && (bytes[0] & 255) == 0xef
                    && (bytes[1] & 255) == 0xbb && (bytes[2] & 255) == 0xbf) {
                charset = java.nio.charset.StandardCharsets.UTF_8;
                offset = 3;
            } else if (bytes.length >= 2 && (bytes[0] & 255) == 0xfe && (bytes[1] & 255) == 0xff) {
                charset = java.nio.charset.StandardCharsets.UTF_16BE;
                offset = 2;
            } else if (bytes.length >= 2 && (bytes[0] & 255) == 0xff && (bytes[1] & 255) == 0xfe) {
                charset = java.nio.charset.StandardCharsets.UTF_16LE;
                offset = 2;
            }
            if (charset == null) charset = encoding;
            if (charset == null) {
                // Recognize a deliberately limited set of CSS encoding labels.
                // The declaration must occur at byte zero with the exact syntax.
                int limit = Math.min(bytes.length, 128);
                String prefix = new String(bytes, 0, limit, java.nio.charset.StandardCharsets.ISO_8859_1);
                java.util.regex.Matcher declaration = java.util.regex.Pattern.compile(
                        "^@charset \"([^\"]+)\";").matcher(prefix);
                if (declaration.find()) {
                    String label = declaration.group(1).trim().toLowerCase(Locale.ROOT);
                    if ("utf-8".equals(label)) charset = java.nio.charset.StandardCharsets.UTF_8;
                    else if ("windows-1252".equals(label) || "iso-8859-1".equals(label))
                        charset = java.nio.charset.Charset.forName("windows-1252");
                }
            }
            return new String(bytes, offset, bytes.length - offset,
                    charset == null ? java.nio.charset.StandardCharsets.UTF_8 : charset);
        }
    }

    private LoadedResource fetchResource(String src) {
        if (src == null || src.isEmpty() || src.startsWith("data:")) {
            return null;
        }
        if (resourceLoader != null) {
            org.aspose.pdf.LoadOptions.ResourceLoadingResult loaded = resourceLoader.invoke(src);
            if (loaded == null) throw new IllegalStateException("Custom resource loader returned null for " + src);
            if (!loaded.isLoadingCancelled()) {
                if (loaded.getExceptionOfLoadingIfAny() != null) return null;
                return new LoadedResource(loaded.getData(), loaded.getEncodingIfKnown(), loaded.getMIMETypeIfKnown());
            }
        }
        try {
            String lower = src.toLowerCase(Locale.ROOT);
            if (lower.startsWith("http://") || lower.startsWith("https://")) {
                return allowNetwork ? new LoadedResource(readUrl(new java.net.URL(src)), null, null) : null;
            }
            if (lower.startsWith("file:")) {
                return new LoadedResource(java.nio.file.Files.readAllBytes(
                        java.nio.file.Paths.get(java.net.URI.create(src))), null, null);
            }
            // Relative reference against an http(s) base.
            if (baseUri != null) {
                String bl = baseUri.toLowerCase(Locale.ROOT);
                if (bl.startsWith("http://") || bl.startsWith("https://")) {
                    return allowNetwork
                            ? new LoadedResource(readUrl(new java.net.URL(new java.net.URL(baseUri), src)), null, null)
                            : null;
                }
            }
            // Filesystem path (absolute, or relative to the base directory).
            java.io.File f = resolveFile(src);
            if (f != null && f.isFile()) {
                return new LoadedResource(java.nio.file.Files.readAllBytes(f.toPath()), null, null);
            }
        } catch (Exception ignored) {
            // unresolved — the caller records the reference on the report
        }
        return null;
    }

    /** Resolves {@code src} to a filesystem file: absolute as-is, otherwise relative
     *  to {@link #baseUri} (treated as a directory, or the parent of a base file). */
    private java.io.File resolveFile(String src) {
        java.io.File direct = new java.io.File(src);
        if (direct.isAbsolute() || baseUri == null || baseUri.isEmpty()) {
            return direct;
        }
        String base = baseUri;
        if (base.toLowerCase(Locale.ROOT).startsWith("file:")) {
            try {
                base = new java.io.File(java.net.URI.create(base)).getPath();
            } catch (Exception ignored) { /* keep the raw string */ }
        }
        java.io.File bf = new java.io.File(base);
        java.io.File dir = bf.isFile() ? bf.getParentFile() : bf;
        if (dir == null) {
            dir = bf;
        }
        return new java.io.File(dir, src);
    }

    private static byte[] readUrl(java.net.URL url) throws java.io.IOException {
        java.net.URLConnection c = url.openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        try (java.io.InputStream in = c.getInputStream()) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        }
    }

    /** Guesses an image MIME type from the reference's file extension. */
    private static String guessImageMime(String src) {
        String s = src.toLowerCase(Locale.ROOT);
        int cut = s.length();
        int q = s.indexOf('?');
        if (q >= 0) cut = Math.min(cut, q);
        int h = s.indexOf('#');
        if (h >= 0) cut = Math.min(cut, h);
        s = s.substring(0, cut);
        if (s.endsWith(".png")) return "image/png";
        if (s.endsWith(".jpg") || s.endsWith(".jpeg")) return "image/jpeg";
        if (s.endsWith(".gif")) return "image/gif";
        if (s.endsWith(".bmp")) return "image/bmp";
        if (s.endsWith(".tif") || s.endsWith(".tiff")) return "image/tiff";
        if (s.endsWith(".webp")) return "image/webp";
        if (s.endsWith(".svg")) return "image/svg+xml";
        return "image/unknown";
    }

    // ---- helpers -----------------------------------------------------------

    private void assignId(org.aspose.pdf.sdm.SdmNode node) {
        node.setId(SdmIds.sessionNodeId(nsDoc, "html", seq++));
    }

    private SourceRef htmlSource(Element el) {
        return new HtmlSourceRef(el.getTagName().toLowerCase(Locale.ROOT) + "[" + seq + "]");
    }

    /** True when {@code el} has a descendant element that is block-level (a list,
     *  div/section, table, paragraph, heading, list item). Such content nested
     *  inside an inline wrapper must be promoted to real blocks (see walkBlocks). */
    private static boolean containsBlockLevel(Element el) {
        NodeList kids = el.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element c = (Element) n;
            String tag = c.getTagName().toLowerCase(Locale.ROOT);
            if (isBlockLevelTag(tag) || containsBlockLevel(c)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBlockLevelTag(String tag) {
        switch (tag) {
            case "div": case "section": case "article": case "header":
            case "footer": case "main": case "aside": case "nav":
            case "page":
            case "ul": case "ol": case "li": case "table": case "tr":
            case "td": case "th": case "thead": case "tbody": case "tfoot":
            case "p": case "h1": case "h2": case "h3": case "h4": case "h5":
            case "h6": case "blockquote": case "pre": case "hr": case "figure":
            case "input": case "select": case "textarea": case "button":
                return true;
            default:
                return false;
        }
    }

    private static boolean containsFormControl(Element el) {
        return el.getElementsByTagName("input").getLength() > 0
                || el.getElementsByTagName("select").getLength() > 0
                || el.getElementsByTagName("textarea").getLength() > 0
                || el.getElementsByTagName("button").getLength() > 0;
    }

    private static boolean isInlineTag(String tag) {
        switch (tag) {
            case "b": case "strong": case "i": case "em": case "u": case "ins":
            case "s": case "strike": case "del": case "span": case "font":
            case "a": case "br": case "sub": case "sup": case "small": case "code":
            // Inline text containers (HTML default display:inline). Without
            // these a <label> wrapping text (PDFNET_39120: the whole body is
            // <div><label><wild-card>text) fell to buildBlock→opaque and its
            // text was dropped → blank page. collectInline's default arm then
            // recurses through any unknown custom element (e.g. <wild-card>).
            case "label": case "abbr": case "cite": case "q": case "mark": case "content":
            case "time": case "output": case "samp": case "kbd": case "var":
            case "bdi": case "bdo": case "wbr":
                return true;
            default:
                return isCustomTextElement(tag);
        }
    }

    /** Unknown text wrappers can contain flow boxes; replaced and structural elements retain their own paths. */
    private static boolean isUnknownFlowWrapper(String tag) {
        if (isInlineTag(tag) || isBlockLevelTag(tag)) return false;
        switch (tag) {
            case "html": case "body": case "form": case "img": case "svg": case "math":
            case "iframe": case "object": case "embed": case "canvas": case "video": case "audio":
            case "picture": case "source": case "track": case "template": case "noscript":
            case "script": case "style": case "head": case "title": case "link": case "meta": case "base":
                return false;
            default:
                return tag.matches("[a-z][a-z0-9._-]*");
        }
    }

    /** Plain custom elements participate in inline flow unless styled as blocks. */
    private static boolean isCustomTextElement(String tag) {
        return "content".equals(tag) || tag.matches("[a-z][a-z0-9._-]*-[a-z0-9._-]+");
    }

    private static int spanAttr(Element el, String name) {
        String v = el.getAttribute(name);
        if (v != null && !v.isEmpty()) {
            try { return Math.max(1, Integer.parseInt(v.trim())); } catch (NumberFormatException ignored) { }
        }
        return 1;
    }

    private static String languageOf(Element el) {
        String cls = el.getAttribute("class");
        if (cls != null && cls.startsWith("language-")) {
            return cls.substring("language-".length());
        }
        Element code = firstChild(el, "code");
        if (code != null) {
            String c = code.getAttribute("class");
            if (c != null && c.startsWith("language-")) {
                return c.substring("language-".length());
            }
        }
        return null;
    }

    private org.aspose.pdf.sdm.ColumnSpec columnSpec(String w) {
        if (w == null || w.isEmpty()) {
            return new org.aspose.pdf.sdm.ColumnSpec();
        }
        w = w.trim();
        try {
            if (w.endsWith("%")) {
                double pct = Double.parseDouble(w.substring(0, w.length() - 1).trim());
                return new org.aspose.pdf.sdm.ColumnSpec(
                        org.aspose.pdf.sdm.ColumnSpec.WidthType.PERCENT, pct,
                        org.aspose.pdf.sdm.ColumnSpec.Align.LEFT);
            }
            double pts = CssStyleParser.parseDimension(w, DEFAULT_SIZE);
            return new org.aspose.pdf.sdm.ColumnSpec(
                    org.aspose.pdf.sdm.ColumnSpec.WidthType.POINTS, pts,
                    org.aspose.pdf.sdm.ColumnSpec.Align.LEFT);
        } catch (RuntimeException e) {
            return new org.aspose.pdf.sdm.ColumnSpec();
        }
    }

    /** Reads a CSS length declaration from an element's inline {@code style} and
     *  converts it to points, or {@code null} when absent/unparseable. */
    private static Double styleLenPt(Element el, String prop) {
        String style = el.getAttribute("style");
        if (style == null) {
            return null;
        }
        for (String d : style.split(";")) {
            int c = d.indexOf(':');
            if (c > 0 && d.substring(0, c).trim().equalsIgnoreCase(prop)) {
                return parseLenPt(d.substring(c + 1).trim());
            }
        }
        return null;
    }

    /** Parses a CSS length ({@code pt}/{@code px}/{@code in}/{@code cm}/{@code mm},
     *  default {@code pt}) to points. */
    private static Double parseLenPt(String v) {
        if (v == null) {
            return null;
        }
        v = v.trim().toLowerCase(Locale.ROOT);
        double mult = 1.0;
        if (v.endsWith("pt")) { v = v.substring(0, v.length() - 2); }
        else if (v.endsWith("px")) { v = v.substring(0, v.length() - 2); mult = 0.75; }
        else if (v.endsWith("in")) { v = v.substring(0, v.length() - 2); mult = 72.0; }
        else if (v.endsWith("cm")) { v = v.substring(0, v.length() - 2); mult = 28.3465; }
        else if (v.endsWith("mm")) { v = v.substring(0, v.length() - 2); mult = 2.83465; }
        try {
            return Double.parseDouble(v.trim()) * mult;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String styleWidth(Element el) {
        String style = el.getAttribute("style");
        if (style == null) {
            return null;
        }
        for (String d : style.split(";")) {
            int c = d.indexOf(':');
            if (c > 0 && d.substring(0, c).trim().equalsIgnoreCase("width")) {
                return d.substring(c + 1).trim();
            }
        }
        return null;
    }

    private static Element firstChild(Element parent, String tag) {
        Element direct = firstDirectChild(parent, tag);
        if (direct != null || parent == null) return direct;
        // fall back to descendant search (e.g. body under html)
        NodeList all = parent.getElementsByTagName(tag);
        return all.getLength() > 0 ? (Element) all.item(0) : null;
    }

    /** Finds a direct element child, excluding sections of nested tables. */
    private static Element firstDirectChild(Element parent, String tag) {
        if (parent == null) {
            return null;
        }
        NodeList kids = parent.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE
                    && ((Element) n).getTagName().equalsIgnoreCase(tag)) {
                return (Element) n;
            }
        }
        return null;
    }

    private static String textContent(Element el) {
        return el.getTextContent() == null ? "" : el.getTextContent();
    }

    private static boolean isBlack(Color c) {
        return c.getR() == 0 && c.getG() == 0 && c.getB() == 0;
    }

    private static int colorToInt(Color c) {
        int r = clamp255(c.getR());
        int g = clamp255(c.getG());
        int b = clamp255(c.getB());
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int clamp255(double v) {
        int i = (int) Math.round(v * 255.0);
        return Math.max(0, Math.min(255, i));
    }

    /** A parsed CSS rule: one simple selector, its declaration block, specificity. */
    private static final class CssRule {
        final String selector;
        final String declarations;
        final int specificity;

        CssRule(String selector, String declarations, int specificity) {
            this.selector = selector;
            this.declarations = declarations;
            this.specificity = specificity;
        }
    }

    /** HTML provenance locator for {@link Opaque}/{@link org.aspose.pdf.sdm.InlineOpaque}. */
    private static final class HtmlSourceRef extends SourceRef {
        private final String locator;

        HtmlSourceRef(String locator) {
            super("html");
            this.locator = locator;
        }

        @Override
        public String canonical() {
            return "html:" + locator;
        }
    }
}
