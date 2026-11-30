package net.crossly.eclipse.ui;

import org.eclipse.core.filebuffers.FileBuffers;
import org.eclipse.core.filebuffers.ITextFileBuffer;
import org.eclipse.core.filebuffers.ITextFileBufferManager;
import org.eclipse.core.filebuffers.LocationKind;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.Position;
import org.eclipse.jface.text.source.IAnnotationModel;
import org.eclipse.swt.graphics.Image;
import org.eclipse.ui.IMarkerResolution;
import org.eclipse.ui.IMarkerResolution2;
import org.eclipse.ui.IMarkerResolutionGenerator2;
import org.eclipse.ui.texteditor.AbstractMarkerAnnotationModel;

import net.crossly.eclipse.core.Json;

/**
 * Quick fix for a "did you mean" marker: replace the mistyped type or key with the suggestion. Offered
 * by Ctrl+1 in the editor and by Quick Fix in the Problems view.
 */
public class CrosslyMarkerResolutions implements IMarkerResolutionGenerator2 {

    @Override
    public boolean hasResolutions(IMarker marker) {
        return marker.getAttribute(CrosslyMarkers.ATTR_REPLACEMENT, null) != null && marker.getResource() instanceof IFile;
    }

    @Override
    public IMarkerResolution[] getResolutions(IMarker marker) {
        if (!hasResolutions(marker)) return new IMarkerResolution[0];
        return new IMarkerResolution[] {new Replace(marker.getAttribute(CrosslyMarkers.ATTR_ORIGINAL, ""), marker.getAttribute(CrosslyMarkers.ATTR_REPLACEMENT, ""))};
    }

    static final class Replace implements IMarkerResolution2 {
        private final String original;
        private final String replacement;

        Replace(String original, String replacement) {
            this.original = original;
            this.replacement = replacement;
        }

        @Override
        public String getLabel() {
            return "Change to \"" + replacement + "\"";
        }

        @Override
        public String getDescription() {
            return "Replace \"" + original + "\" with the Crossly name \"" + replacement + "\".";
        }

        @Override
        public Image getImage() {
            return CrosslyPlugin.getDefault().getImageRegistry().get(CrosslyPlugin.IMG_LOGO);
        }

        @Override
        public void run(IMarker marker) {
            IFile file = (IFile) marker.getResource();
            IPath path = file.getFullPath();
            ITextFileBufferManager manager = FileBuffers.getTextFileBufferManager();
            try {
                manager.connect(path, LocationKind.IFILE, null);
                try {
                    ITextFileBuffer buffer = manager.getTextFileBuffer(path, LocationKind.IFILE);
                    IDocument document = buffer.getDocument();
                    String from = Json.quote(original);
                    int start = marker.getAttribute(IMarker.CHAR_START, -1);
                    int end = marker.getAttribute(IMarker.CHAR_END, -1);
                    // An open editor tracks the marker's position through edits made since it was created.
                    IAnnotationModel model = buffer.getAnnotationModel();
                    if (model instanceof AbstractMarkerAnnotationModel markers) {
                        Position p = markers.getMarkerPosition(marker);
                        if (p != null && !p.isDeleted()) {
                            start = p.getOffset();
                            end = p.getOffset() + p.getLength();
                        }
                    }
                    String text = document.get();
                    if (start < 0 || end > text.length() || end - start != from.length() || !text.startsWith(from, start)) {
                        start = nearest(text, from, Math.max(0, start));
                        if (start < 0) return; // the typo is gone already
                    }
                    boolean wasDirty = buffer.isDirty();
                    document.replace(start, from.length(), Json.quote(replacement));
                    // No editor holds the file: save it, as a refactoring would.
                    if (!wasDirty && !buffer.isShared()) buffer.commit(null, true);
                    marker.delete();
                } finally {
                    manager.disconnect(path, LocationKind.IFILE, null);
                }
            } catch (CoreException | BadLocationException e) {
                CrosslyPlugin.log(IStatus.ERROR, "Crossly quick fix failed", e);
            }
        }

        private static int nearest(String text, String needle, int around) {
            int before = text.lastIndexOf(needle, around);
            int after = text.indexOf(needle, around);
            if (before < 0) return after;
            if (after < 0) return before;
            return around - before <= after - around ? before : after;
        }
    }
}
