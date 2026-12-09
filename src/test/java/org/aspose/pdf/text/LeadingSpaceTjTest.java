package org.aspose.pdf.text;
import org.aspose.pdf.*;
import org.aspose.pdf.engine.pdfobjects.*;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
class LeadingSpaceTjTest {
 @Test void individuallyPositionedDigitsStayInOneFragment() throws Exception {
  try(Document document=new Document()) {
   Page page=document.getPages().add();PdfDictionary font=new PdfDictionary();font.set("Type",PdfName.of("Font"));font.set("Subtype",PdfName.of("Type1"));font.set("BaseFont",PdfName.of("Courier"));font.set("Encoding",PdfName.of("WinAnsiEncoding"));
   PdfDictionary fonts=new PdfDictionary();fonts.set("F1",font);PdfDictionary resources=new PdfDictionary();resources.set("Font",fonts);page.getPdfDictionary().set("Resources",resources);
   page.appendToContentStream("BT /F1 12 Tf 50 700 Td [( ) -500 (4) -500 (9) -500 (1)] TJ ET".getBytes(StandardCharsets.US_ASCII));
   TextFragmentAbsorber all=new TextFragmentAbsorber();all.visit(page);
   assertEquals(1,all.getTextFragments().size());assertEquals(" 4 9 1",all.getTextFragments().get(1).getText());
  }
 }
 @Test void leadingSpaceAndFollowingTextShareFragmentButColumnsStaySeparate() throws Exception {
  byte[] source;
  try(Document document=new Document();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
   Page page=document.getPages().add();PdfDictionary font=new PdfDictionary();font.set("Type",PdfName.of("Font"));font.set("Subtype",PdfName.of("Type1"));font.set("BaseFont",PdfName.of("Courier"));font.set("Encoding",PdfName.of("WinAnsiEncoding"));
   PdfDictionary fonts=new PdfDictionary();fonts.set("F1",font);PdfDictionary resources=new PdfDictionary();resources.set("Font",fonts);page.getPdfDictionary().set("Resources",resources);
   page.appendToContentStream("BT /F1 12 Tf 50 700 Td [( ) -2750 (Word)] TJ 0 -30 Td [(LEFT) -2750 (RIGHT)] TJ ET".getBytes(StandardCharsets.US_ASCII));
   document.save(out);source=out.toByteArray();
  }
  try(Document document=new Document(new ByteArrayInputStream(source))) {
   Page page=document.getPages().get(1);TextFragmentAbsorber all=new TextFragmentAbsorber();all.visit(page);
   assertEquals(3,all.getTextFragments().size());assertEquals(" Word",all.getTextFragments().get(1).getText());
   assertEquals("LEFT ",all.getTextFragments().get(2).getText());assertEquals("RIGHT",all.getTextFragments().get(3).getText());
   assertEquals(50,all.getTextFragments().get(1).getRectangle().getLLX(),0.01);
   assertTrue(all.getTextFragments().get(1).getRectangle().getWidth()>50);
   TextFragmentAbsorber word=new TextFragmentAbsorber("Word");word.visit(page);assertEquals(1,word.getTextFragments().size());word.getTextFragments().get(1).setText("Term");
   ByteArrayOutputStream out=new ByteArrayOutputStream();document.save(out);
   try(Document reopened=new Document(new ByteArrayInputStream(out.toByteArray()))) {
    TextFragmentAbsorber check=new TextFragmentAbsorber("Term");check.visit(reopened.getPages().get(1));assertEquals(1,check.getTextFragments().size());
    check=new TextFragmentAbsorber("Word");check.visit(reopened.getPages().get(1));assertEquals(0,check.getTextFragments().size());
    check=new TextFragmentAbsorber("RIGHT");check.visit(reopened.getPages().get(1));assertEquals(1,check.getTextFragments().size());
   }
  }
 }
}
