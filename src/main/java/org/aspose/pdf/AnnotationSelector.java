package org.aspose.pdf;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.aspose.pdf.annotations.Annotation;

/** Selects annotations encountered by a page, optionally filtering by annotation type. */
public final class AnnotationSelector {
    private static final Logger LOG = Logger.getLogger(AnnotationSelector.class.getName());
    private final Class<? extends Annotation> type;
    private final List<Annotation> selected = new ArrayList<>();

    /** Creates a selector that accepts every annotation type. */
    public AnnotationSelector() {
        type = null;
    }

    /** Creates a selector that accepts annotations of the same type as the example.
     * @param annotation example annotation defining the requested type
     */
    public AnnotationSelector(Annotation annotation) {
        if (annotation == null) throw new IllegalArgumentException("Annotation must not be null");
        type = annotation.getClass();
    }

    /** Returns the selected annotations.
     * @return the selected annotation list
     */
    public List<Annotation> getSelected() {
        return selected;
    }

    /** Visits one annotation and selects it when its type matches.
     * @param annotation the annotation to examine
     */
    public void visit(Annotation annotation) {
        if (annotation == null) throw new IllegalArgumentException("Annotation must not be null");
        if (type == null || type.equals(annotation.getClass())) {
            selected.add(annotation);
            LOG.fine("Selected annotation " + annotation.getClass().getSimpleName());
        }
    }
}
