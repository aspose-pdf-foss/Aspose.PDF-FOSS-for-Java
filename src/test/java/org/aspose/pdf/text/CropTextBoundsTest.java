package org.aspose.pdf.text;
import org.aspose.pdf.*;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;
class CropTextBoundsTest {
 @Test void croppingDoesNotAlterUnfilteredBoundsButPageLimitExcludesOutsideText() throws Exception {
  try(Document document=new Document()) {
   Page page=document.getPages().add();
   TextFragment partial=new TextFragment("PARTIAL");partial.setPosition(new Position(100,300));
   TextFragment outside=new TextFragment("OUTSIDE");outside.setPosition(new Position(100,100));
   TextBuilder builder=new TextBuilder(page);builder.appendText(partial);builder.appendText(outside);
   TextFragmentAbsorber before=new TextFragmentAbsorber("PARTIAL");before.visit(page);
   Rectangle expected=before.getTextFragments().get(1).getRectangle();
   page.setCropBox(new Rectangle(30,300,400,700));
   TextFragmentAbsorber after=new TextFragmentAbsorber("PARTIAL");after.visit(page);
   Rectangle actual=after.getTextFragments().get(1).getRectangle();
   assertEquals(expected.getLLX(),actual.getLLX(),0.001);assertEquals(expected.getLLY(),actual.getLLY(),0.001);
   assertEquals(expected.getURX(),actual.getURX(),0.001);assertEquals(expected.getURY(),actual.getURY(),0.001);
   TextFragmentAbsorber all=new TextFragmentAbsorber("OUTSIDE");all.visit(page);assertEquals(1,all.getTextFragments().size());
   TextSearchOptions options=new TextSearchOptions(false);options.setLimitToPageBounds(true);
   TextFragmentAbsorber limited=new TextFragmentAbsorber("OUTSIDE",options);limited.visit(page);
   assertEquals(0,limited.getTextFragments().size());
   ByteArrayOutputStream out=new ByteArrayOutputStream();document.save(out);
   try(Document reopened=new Document(new ByteArrayInputStream(out.toByteArray()))) {
    TextFragmentAbsorber check=new TextFragmentAbsorber("PARTIAL");check.visit(reopened.getPages().get(1));
    assertEquals(expected.getLLY(),check.getTextFragments().get(1).getRectangle().getLLY(),0.001);
   }
  }
 }
}
