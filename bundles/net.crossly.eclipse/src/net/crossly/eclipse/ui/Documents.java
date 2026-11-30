package net.crossly.eclipse.ui;

import org.eclipse.core.filebuffers.FileBuffers;
import org.eclipse.core.filebuffers.ITextFileBuffer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IPath;
import org.eclipse.jface.text.IDocument;

import net.crossly.eclipse.core.FileKind;

/** Which file an editor document belongs to, and whether it is a Crossly file. */
final class Documents {
    private Documents() {}

    /** The location of the document's file buffer (a workspace path or a file system path), or null. */
    static IPath locationOf(IDocument document) {
        if (document == null) return null;
        ITextFileBuffer buffer = FileBuffers.getTextFileBufferManager().getTextFileBuffer(document);
        return buffer == null ? null : buffer.getLocation();
    }

    /** The workspace file behind the document, or null (an external file, a compare editor...). */
    static IFile fileOf(IDocument document) {
        IPath location = locationOf(document);
        if (location == null || location.segmentCount() < 2) return null;
        IFile file = ResourcesPlugin.getWorkspace().getRoot().getFile(location);
        return file.exists() ? file : null;
    }

    /** The Crossly kind of the document, by file name, path or $schema; null when it is not one. */
    static FileKind kindOf(IDocument document) {
        IPath location = locationOf(document);
        if (location == null) return null;
        IFile file = fileOf(document);
        if (file != null) {
            FileKind k = kindOf(file);
            if (k != null) return k;
        }
        return FileKind.of(location.lastSegment(), location.toString(), document.get());
    }

    /** Kind of a workspace file, by name and file system path (no content). */
    static FileKind kindOf(IFile file) {
        String path = file.getLocation() != null ? file.getLocation().toString() : file.getFullPath().toString();
        FileKind k = FileKind.of(file.getName(), path);
        return k != null ? k : FileKind.of(file.getName(), file.getFullPath().toString());
    }
}
