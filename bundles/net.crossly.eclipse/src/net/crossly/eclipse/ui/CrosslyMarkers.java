package net.crossly.eclipse.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.ICoreRunnable;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;

import net.crossly.eclipse.core.FileKind;
import net.crossly.eclipse.core.Problems;
import net.crossly.eclipse.core.RecipeSchema;

/** The "did you mean" problem markers (type net.crossly.eclipse.problem) on recipe files. */
public final class CrosslyMarkers {
    public static final String TYPE = "net.crossly.eclipse.problem";
    public static final String ATTR_ORIGINAL = "net.crossly.eclipse.original";
    public static final String ATTR_REPLACEMENT = "net.crossly.eclipse.replacement";

    private CrosslyMarkers() {}

    /** Recompute the markers of the file behind {@code document} from its current text. */
    public static void update(IDocument document) {
        IFile file = Documents.fileOf(document);
        if (file == null) return;
        String text = document.get();
        FileKind kind = Documents.kindOf(document);
        List<Problems.Problem> problems = kind == null ? List.of() : Problems.find(text, kind, RecipeSchema.bundled());
        List<Map<String, Object>> wanted = new ArrayList<>();
        for (Problems.Problem p : problems) {
            Map<String, Object> a = new HashMap<>();
            a.put(IMarker.MESSAGE, p.message());
            a.put(IMarker.SEVERITY, IMarker.SEVERITY_WARNING);
            a.put(IMarker.CHAR_START, p.start());
            a.put(IMarker.CHAR_END, p.end());
            try {
                a.put(IMarker.LINE_NUMBER, document.getLineOfOffset(p.start()) + 1);
            } catch (BadLocationException e) {
                // leave the line out
            }
            a.put(IMarker.SOURCE_ID, "Crossly");
            a.put(ATTR_ORIGINAL, p.original());
            a.put(ATTR_REPLACEMENT, p.replacement());
            wanted.add(a);
        }
        schedule(file, wanted);
    }

    private static String signature(Object message, Object start, Object end) {
        return message + "@" + start + "-" + end;
    }

    private static void schedule(IFile file, List<Map<String, Object>> wanted) {
        IWorkspace workspace = ResourcesPlugin.getWorkspace();
        Job job = Job.create("Crossly diagnostics", monitor -> {
            if (!file.exists()) return;
            IMarker[] existing = file.findMarkers(TYPE, false, IResource.DEPTH_ZERO);
            Set<String> have = new HashSet<>();
            for (IMarker m : existing) {
                have.add(signature(m.getAttribute(IMarker.MESSAGE, ""), m.getAttribute(IMarker.CHAR_START, -1), m.getAttribute(IMarker.CHAR_END, -1)));
            }
            Set<String> want = new HashSet<>();
            for (Map<String, Object> a : wanted) want.add(signature(a.get(IMarker.MESSAGE), a.get(IMarker.CHAR_START), a.get(IMarker.CHAR_END)));
            if (have.equals(want) && existing.length == wanted.size()) return;
            workspace.run((ICoreRunnable) m -> {
                file.deleteMarkers(TYPE, false, IResource.DEPTH_ZERO);
                for (Map<String, Object> a : wanted) file.createMarker(TYPE, a);
            }, workspace.getRuleFactory().markerRule(file), IWorkspace.AVOID_UPDATE, monitor);
        });
        job.setRule(workspace.getRuleFactory().markerRule(file));
        job.setSystem(true);
        job.schedule();
    }

    /** Remove the markers of a file (it stopped being a Crossly file, or it was closed and deleted). */
    public static void clear(IFile file) {
        try {
            if (file.exists()) file.deleteMarkers(TYPE, false, IResource.DEPTH_ZERO);
        } catch (CoreException e) {
            CrosslyPlugin.log(IStatus.WARNING, "Could not clear Crossly markers", e);
        }
    }
}
