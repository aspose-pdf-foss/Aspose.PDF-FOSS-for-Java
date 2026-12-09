# Changelog

All notable changes to `org.aspose:aspose-pdf-foss` are documented in this file.

Entries are generated from a verified diff against the previous published version's
knowledge model (`/knowledge-diff pdf java`), not from raw commit history — every
Added/Changed/Removed line traces to a real API symbol or claim. GitHub's own
auto-generated release notes on each [Release](https://github.com/aspose-pdf-foss/Aspose.PDF-FOSS-for-Java/releases)
are a convenience summary only; this file is the authoritative record.
The 26.12 entry below summarizes changes from the project commit history.

## 26.8.0 — 2026-08-21

### Added

A new Structured Document Model (SDM) subsystem for PDF-to-HTML and PDF-to-DOCX
round-trip conversion. 122 new public classes, organized around:

- **Core document model**: `SdmDocument`, `SdmNode`, `SdmBlock`, `SdmInline`,
  `SdmMetadata`, `SdmNodeType`, `SdmIds`
- **HTML conversion**: `HtmlSdmReader`, `SdmHtmlWriter`, `HtmlReadOptions`,
  `HtmlWriterOptions`, `HtmlReadReport`, `HtmlOutputMode`, `HtmlPageLayoutOption`,
  `HtmlMarkupGenerationModes`, `HtmlMediaType`, `HtmlImageEncoder`,
  `StructuralHtmlPipeline`
- **DOCX conversion**: `DocxSdmReader`, `SdmDocxWriter`, `DocFormat`,
  `DocLoadOptions`, `DocSaveOptions`, `StructuralDocxPipeline`
- **PDF-side SDM**: `PdfSdmReader`, `PdfSdmWriter`, `SdmPdfLayout`
- **Flow and layout engine**: `FlowCompactor`, `FlowClass`, `FlowClassifier`,
  `FlowOperations`, `ColumnDetector`, `ColumnMerger`, `ColumnReflow`,
  `ColumnSpec`, `ColumnStructure`, `CrossPageFlow`, `TextRunSplitter`,
  `ReadingOrderNormalizer`, `LayoutReport`, `PagePlan`, `PageSetup`
- **Content enrichment (post-processing)**: `FillBackgroundEnricher`,
  `FixedLayoutPageEnricher`, `HeuristicSdmEnricher`, `HorizontalRuleEnricher`,
  `ImagePlacementEnricher`, `LinkAnnotationEnricher`, `RedactionHighlightEnricher`,
  `RunSpacingNormalizer`, `RunningHeaderFooterEnricher`, `TaggedSdmEnricher`,
  `VectorGraphicsEnricher`
- **Document structure primitives**: `Paragraph`, `Run`, `LineBreak`, `Container`,
  `Figure`, `Footnote`, `FootnoteRef`, `Quote`, `CodeBlock`, `ListBlock`,
  `ListItem`, `TableCell`, `TableRow`, `TocBlock`, `TocEntry`, `ThematicBreak`,
  `InlineImage`, `InlineOpaque`, `LinkInline`, `BlockStyle`, `FontColor`,
  `FurnitureLine`, `WidgetFieldInfo`
- **Supporting types**: `Align`, `Direction`, `VertAlign`, `WidthType`,
  `RecognitionMode`, `LoadFormat`, `LoadOptions`, `SaveOptions`, `MergeOptions`,
  `MergeResult`, `CompactionOptions`, `CompactionResult`, `Options`,
  `Resource`, `ResourceRef`, `ResourceTable`, `ObjectRef`, `SourceRef`,
  `ContentRange`, `Primitive`, `Opaque`, and additional PGM/image/font-related
  types (`PgmBox`, `PgmBoxKind`, `PgmModel`, `PgmPage`, `PgmRect`,
  `ImageBoxData`, `ImageMode`, `VectorBoxData`, `TextBoxData`, `AnnotBoxData`,
  `CellValue`, `CidOrderingUnicode`, `CmykPrintLut`, `RgbPrintShift`,
  `AntialiasingProcessingType`, `FontSavingModes`, `PartsEmbeddingModes`,
  `RasterImagesSavingModes`, `LettersPositioningMethods`,
  `StructureFixes`, `TtfGlyphStripper`, `UnsupportedPageOperation`,
  `WeakIdentityHashMap`, `CryptFilter`, `DocFormat`)

Approximately 1,645 additional fine-grained capability claims accompany these
classes (parsing edge cases, format-specific behaviors, round-trip fidelity
guarantees). Full detail is grounded in `knowledge/pdf/java/merged/` at
[aspose.org](https://github.com/Aspose/aspose.org) commit `3324fc12`, not
reproduced here as individual lines.

### Changed

65 existing public classes were modified as part of this release. The
evidence-grounding tooling used to produce this changelog does not yet
distinguish purely additive modifications (e.g. a new method) from
signature-breaking ones within this category — no class was reclassified as
`API_REMOVED`, `API_SIGNATURE_CHANGED`, or `API_RENAMED` (semantic_diff.py's
dedicated breaking-change types), which is evidence against a breaking change,
but the 65 modified classes below have not been individually, manually
verified for binary/source compatibility. If you depend on any of them,
review your usage before upgrading:

`AESCipher`, `ASCII85Filter`, `AbsorbedTable`, `ArithmeticDecoder`,
`BlendComposite`, `CFFFontLoader`, `CFFParser`, `CIDFont`, `CaretAnnotation`,
`CircleAnnotation`, `CircularValue`, `Config`, `ContentStreamBuilder`,
`CssContext`, `Document`, `FileAttachmentAnnotation`, `FontFixes`,
`FontRepository`, `FormField`, `FreeTextAnnotation`, `GraphicsState`,
`Heading`, `HighlightAnnotation`, `HtmlLoadOptions`, `HtmlSaveOptions`,
`InkAnnotation`, `LineAnnotation`, `MarkupAnnotation`, `Page`,
`PageLabels`, `PageNumberStamp`, `PdfFormatConversionOptions`,
`PdfPageEditor`, `PdfPageRenderer`, `PdfSaveOptions`, `PolylineAnnotation`,
`RedactionAnnotation`, `Result`, `SignatureCustomAppearance`,
`SignatureField`, `SplitPlan`, `SquareAnnotation`, `SquigglyAnnotation`,
`Stamp`, `StampAnnotation`, `StrikeOutAnnotation`, `Table`, `TableAbsorber`,
`TextAnnotation`, `TextBuilder`, `TextFragment`, `TextLayoutHelper`,
`TextStamp`, `TextState`, `TransparencyRules`, `Traverse`, `TrueTypeFont`,
`TrueTypeReader`, `Type0FontBuilder`, `UnderlineAnnotation`,
`WatermarkAnnotation`, `XImage`, `XImageCollection`, `XRefParser`,
`XfaMeasurement`

Notably, `HtmlLoadOptions`/`HtmlSaveOptions` were modified in this batch —
likely integration points for the new SDM-based HTML conversion pipeline
above, though this is an inference from the class names, not independently
confirmed against the actual diffed methods. Full itemized list with
evidence paths: `reports/refresh_review/pdf/java/semantic_changes.json` in
the [aspose.org](https://github.com/Aspose/aspose.org) repository.

### Removed

Two internal capability claims were removed (not API classes — no public
class, method, or field was removed in this release):
- `CLM-pdf-ebddd631`
- `CLM-pdf-db5bc8`

### Compatibility

No API removals or signature changes were detected by the available tooling.
See the **Changed** section above for the scope and limits of that
determination.


## [26.9]

Release 26.9 focuses on document conversion: it adds two-way PDF ↔ XLSX and
PDF ↔ Markdown routes, plus a "live" interactive-forms mode for XLSX import.
All routes are built on the shared structural pipeline (SDM) and introduce no
new external dependencies.

### Added

#### PDF → XLSX (Excel export)
- New save format `SaveFormat.Xlsx` (alias `SaveFormat.Excel`) and
  `ExcelSaveOptions`.
- Cell value typing (`CellValueTyper`): numbers, dates, booleans, currency and
  percentages are written as native typed cells rather than text.
- Source styling is carried over: font family and size, text color, cell fill,
  borders, row heights, column widths, alignment.
- Merged cells are detected and preserved end-to-end (`mergeCells`).

#### XLSX → PDF (Excel import)
- New load format `LoadFormat.Xlsx` and `ExcelLoadOptions`.
- Parses strings, styles, merges, fills, fonts, number formats and drawings;
  each sheet is mapped to a separate PDF table.
- Correct rowspan/colspan handling during page layout.

#### Live XLSX → PDF (interactive forms)
- Opt-in mode `ExcelLoadOptions.setInteractiveForms(true)`:
  - sheet cells are converted into AcroForm fields;
  - Excel formulas are translated into PDF JavaScript (calculate actions) — a
    new `ExcelFormulaTranslator` with an extended function set and a graceful
    fallback to the static value when a function is unsupported;
  - field policy: numeric cells are editable, formula cells are read-only with
    recalculation, label cells are static (unless referenced).
  - Recalculation runs in form-capable viewers (Acrobat, Foxit).

#### PDF → Markdown (export)
- New save format `SaveFormat.Markdown` and `MarkdownSaveOptions`.
- Exports GFM: tables, lists, emphasis (bold/italic/strikethrough), code,
  links, images, footnotes and YAML front-matter.

#### Markdown → PDF (import)
- New load format `LoadFormat.Markdown` and `MarkdownLoadOptions`.
- Hand-written, zero-dependency CommonMark/GFM subset parser → SDM → page
  layout.

### Fixed
- Inline styles (bold/italic/strike/code/link) on a single line now render as
  one correct block instead of being fragmented per word or forced to a single
  font across the whole line.
- Eliminated double-printing of list markers and false detection of a list as
  a table.
- Fixed merged-cell carry-over and rowspan shifting in the DOCX/HTML/XLSX → PDF
  routes.


### Maven Coordinates

```xml
<dependency>
    <groupId>org.aspose</groupId>
    <artifactId>aspose-pdf-foss</artifactId>
    <version>26.9.0</version>
</dependency>
```


## [26.11]

Maintenance release: a text-extraction correctness fix on the core
`TextFragmentAbsorber` / `TextAbsorber` path. No new external dependencies.

### Fixed
- `TextFragmentAbsorber.getText()` in empty-phrase ("extract everything") mode
  now returns the same positional, formatting-mode-aware text as `TextAbsorber`
  unless a spatial filter is configured (a `TextSearchOptions` search rectangle,
  `limitToPageBounds`, or exclude rectangles). Previously it always returned a
  compact fragment-join that ignored the `TextExtractionOptions` formatting mode,
  so `TextAbsorber` and `TextFragmentAbsorber` could report different text for the
  same page. Phrase-search callers are unaffected — they continue to receive the
  inherited positional output.

### Maven Coordinates

```xml
<dependency>
    <groupId>org.aspose</groupId>
    <artifactId>aspose-pdf-foss</artifactId>
    <version>26.11.0</version>
</dependency>
```


## [26.12]

Release 26.12 improves text handling, HTML conversion, PDF editing and security.

### Added

- XML form import and export, and support for selecting multiple list items.
- More options for PDF editing, including page operations, bookmarks,
  annotations and stream-based operations.

### Changed

- Improved text extraction, search and replacement, including better support
  for Arabic and Hebrew.
- Improved HTML-to-PDF layout, CSS and font support, and PDF-to-HTML export
  of selected pages, links and right-to-left text.
- Improved transparency rendering and TIFF color preservation.
- Expanded compatibility with the Aspose.PDF API.

### Fixed

- Text replacement now better preserves surrounding content.
- Fixed signature verification for modified PDFs and improved redaction of
  sensitive text and image content.
- Fixed issues with saving a document repeatedly to the same file.

### Maven Coordinates

```xml
<dependency>
    <groupId>org.aspose</groupId>
    <artifactId>aspose-pdf-foss</artifactId>
    <version>26.12.0</version>
</dependency>
```
