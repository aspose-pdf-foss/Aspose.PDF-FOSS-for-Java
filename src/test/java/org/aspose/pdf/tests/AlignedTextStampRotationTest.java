package org.aspose.pdf.tests;
import org.aspose.pdf.*;
import org.aspose.pdf.operators.ConcatenateMatrix;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;
class AlignedTextStampRotationTest {
 @Test void rightTopAlignmentUsesDisplayedCropBoxAfterReopening() throws Exception {
  for (int angle : new int[]{90,180,270}) {
   byte[] saved;
   try(Document doc=new Document();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
    Page page=doc.getPages().add();page.setCropBox(new Rectangle(30,40,400,700));page.setRotation(angle);
    TextStamp stamp=new TextStamp("stamp");stamp.setWidth(100);stamp.setHeight(20);
    stamp.setHorizontalAlignment(HorizontalAlignment.Right);stamp.setVerticalAlignment(VerticalAlignment.Top);
    page.addStamp(stamp);doc.save(out);saved=out.toByteArray();
   }
   try(Document doc=new Document(new ByteArrayInputStream(saved))) {
    Matrix m=null;
    for(Operator op:doc.getPages().get(1).getContents()) if(op instanceof ConcatenateMatrix) m=((ConcatenateMatrix)op).getMatrix();
    assertNotNull(m);
    if(angle==90) {assertEquals(50,m.getE(),0.001);assertEquals(600,m.getF(),0.001);assertEquals(1,m.getB(),0.001);assertEquals(-1,m.getC(),0.001);}
    if(angle==180){assertEquals(130,m.getE(),0.001);assertEquals(60,m.getF(),0.001);assertEquals(-1,m.getA(),0.001);assertEquals(-1,m.getD(),0.001);}
    if(angle==270){assertEquals(380,m.getE(),0.001);assertEquals(140,m.getF(),0.001);assertEquals(-1,m.getB(),0.001);assertEquals(1,m.getC(),0.001);}
   }
  }
 }
}
