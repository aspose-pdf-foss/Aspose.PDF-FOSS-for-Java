package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.atomic.AtomicInteger;
import org.aspose.pdf.operators.SetRGBColor;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OperatorMutationTest {
    @Test
    void suppressionBatchesNotificationsAndHandlesDetachedOperators() {
        OperatorCollection ops = new OperatorCollection();
        AtomicInteger updates = new AtomicInteger();
        ops.setMutationListener(updates::incrementAndGet);
        SetRGBColor color = new SetRGBColor(.1, .2, .3);
        ops.add(color);
        ops.suppressUpdate();
        color.setR(.4);
        color.setB(.8);
        assertEquals(1, updates.get());
        ops.resumeUpdate();
        assertEquals(2, updates.get());
        ops.delete(1);
        color.setG(.9);
        assertEquals(3, updates.get());
        ops.resumeUpdate(true);
        assertEquals(4, updates.get());
    }

    @Test
    void operatorChangesPersistWithoutExplicitResume() throws Exception {
        ByteArrayOutputStream first = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            document.getPages().add().getContents().add(new SetRGBColor(.1, .2, .3));
            document.save(first);
        }
        ByteArrayOutputStream second = new ByteArrayOutputStream();
        try (Document document = new Document(new ByteArrayInputStream(first.toByteArray()))) {
            ((SetRGBColor) document.getPages().get(1).getContents().get(1)).setB(.7);
            document.save(second);
        }
        try (Document document = new Document(new ByteArrayInputStream(second.toByteArray()))) {
            assertEquals(.7, ((SetRGBColor) document.getPages().get(1).getContents().get(1)).getB(), .00001);
        }
    }

    @Test
    void duplicateOperatorRetainsListenerUntilLastReferenceIsRemoved() {
        OperatorCollection ops = new OperatorCollection();
        AtomicInteger updates = new AtomicInteger();
        ops.setMutationListener(updates::incrementAndGet);
        SetRGBColor color = new SetRGBColor(.1, .2, .3);
        ops.add(color);
        ops.add(color);
        ops.delete(1);
        color.setB(.4);
        assertEquals(4, updates.get());
        ops.delete(1);
        color.setB(.5);
        assertEquals(5, updates.get());
    }

    @Test
    void sharedOperatorNotifiesEveryCollectionUntilDetached() {
        OperatorCollection first = new OperatorCollection();
        OperatorCollection second = new OperatorCollection();
        AtomicInteger firstUpdates = new AtomicInteger();
        AtomicInteger secondUpdates = new AtomicInteger();
        first.setMutationListener(firstUpdates::incrementAndGet);
        second.setMutationListener(secondUpdates::incrementAndGet);
        SetRGBColor color = new SetRGBColor(.1, .2, .3);
        first.add(color);
        second.add(color);
        color.setB(.4);
        assertEquals(2, firstUpdates.get());
        assertEquals(2, secondUpdates.get());
        first.delete(1);
        color.setB(.5);
        assertEquals(3, firstUpdates.get());
        assertEquals(3, secondUpdates.get());
    }
}
