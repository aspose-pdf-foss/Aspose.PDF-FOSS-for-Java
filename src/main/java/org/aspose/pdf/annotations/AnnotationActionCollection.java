package org.aspose.pdf.annotations;

import org.aspose.pdf.PdfAction;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Represents a collection of actions associated with an annotation
 * (ISO 32000-1:2008, Section 12.6.3).
 * <p>
 * Provides access to additional actions (/AA entry) on annotations,
 * such as mouse enter/exit, page open/close, etc.
 * </p>
 */
public class AnnotationActionCollection {

    private final List<PdfAction> actions = new ArrayList<>();
    private final PdfDictionary annotation;

    /**
     * Creates an empty annotation action collection.
     */
    public AnnotationActionCollection() {
        this.annotation = null;
    }

    /**
     * Creates a collection backed by an annotation dictionary.
     *
     * @param annotation the annotation dictionary to update
     */
    public AnnotationActionCollection(PdfDictionary annotation) {
        this.annotation = annotation;
    }

    private void updateAdditionalAction(String key, PdfAction action) {
        if (annotation == null) return;
        PdfDictionary additional = annotation.getDictionary("AA");
        if (additional == null) {
            if (action == null) return;
            additional = new PdfDictionary();
            annotation.set(PdfName.of("AA"), additional);
        }
        additional.set(PdfName.of(key), action == null ? null : action.getPdfDictionary());
    }

    /**
     * Adds an action to this collection.
     *
     * @param action the action to add
     */
    public void add(PdfAction action) {
        if (action != null) {
            if (annotation != null) appendPrimaryAction(action.getPdfDictionary());
            actions.add(action);
        }
    }

    // Reading a collection must not append the parsed actions back to /A.
    void addLoaded(PdfAction action) {
        if (action != null) actions.add(action);
    }

    private void appendPrimaryAction(PdfDictionary nextAction) {
        if (nextAction == null) throw new IllegalArgumentException("Action has no PDF dictionary");
        PdfBase current = annotation.get("A");
        if (current == null) {
            annotation.set(PdfName.of("A"), nextAction);
            return;
        }
        Set<PdfDictionary> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        try {
            while (current instanceof PdfObjectReference) current = ((PdfObjectReference) current).dereference();
            while (current instanceof PdfDictionary) {
                PdfDictionary dict = (PdfDictionary) current;
                if (dict == nextAction || !seen.add(dict)) throw new IllegalArgumentException("Cyclic action chain");
                PdfBase next = dict.get("Next");
                if (next == null) {
                    dict.set(PdfName.of("Next"), nextAction);
                    return;
                }
                while (next instanceof PdfObjectReference) next = ((PdfObjectReference) next).dereference();
                if (next instanceof PdfArray) {
                    ((PdfArray) next).add(nextAction);
                    return;
                }
                current = next;
            }
            throw new IllegalStateException("Invalid annotation action chain");
        } catch (IOException e) {
            throw new IllegalStateException("Cannot resolve annotation action chain", e);
        }
    }

    /**
     * Returns the number of actions in this collection.
     *
     * @return the action count
     */
    public int size() {
        return actions.size();
    }

    /**
     * Returns the action at the specified index.
     *
     * @param index the zero-based index
     * @return the action at the given index
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    public PdfAction get(int index) {
        return actions.get(index);
    }

    /** Action triggered when cursor exits the annotation area (/AA /X). */
    private PdfAction onExit;

    /**
     * Returns the action triggered when the cursor exits the annotation area.
     *
     * @return the on-exit action, or null
     */
    public PdfAction getOnExit() {
        return onExit;
    }

    /**
     * Sets the action triggered when the cursor exits the annotation area.
     *
     * @param action the on-exit action
     */
    public void setOnExit(PdfAction action) {
        this.onExit = action;
        updateAdditionalAction("X", action);
    }

    /** Action triggered when cursor enters the annotation area (/AA /E). */
    private PdfAction onEnter;

    /** Action triggered when the mouse button is pressed on the annotation (/AA /D). */
    private PdfAction onPressMouseBtn;

    /**
     * Returns the action triggered when the cursor enters the annotation area.
     *
     * @return the on-enter action, or null
     */
    public PdfAction getOnEnter() {
        return onEnter;
    }

    /**
     * Sets the action triggered when the cursor enters the annotation area.
     *
     * @param action the on-enter action
     */
    public void setOnEnter(PdfAction action) {
        this.onEnter = action;
        updateAdditionalAction("E", action);
    }

    /**
     * Returns the action triggered when the mouse button is pressed.
     *
     * @return the on-press action, or null
     */
    public PdfAction getOnPressMouseBtn() {
        return onPressMouseBtn;
    }

    /**
     * Sets the action triggered when the mouse button is pressed.
     *
     * @param action the on-press action
     */
    public void setOnPressMouseBtn(PdfAction action) {
        this.onPressMouseBtn = action;
        updateAdditionalAction("D", action);
    }
}
