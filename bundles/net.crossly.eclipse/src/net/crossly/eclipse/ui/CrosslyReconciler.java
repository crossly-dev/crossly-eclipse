package net.crossly.eclipse.ui;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.reconciler.DirtyRegion;
import org.eclipse.jface.text.reconciler.IReconcilingStrategy;
import org.eclipse.jface.text.reconciler.IReconcilingStrategyExtension;
import org.eclipse.jface.text.reconciler.MonoReconciler;

/**
 * Generic Editor reconciler for JSON files: when the editor opens a recipe or bundle, and half a second
 * after each edit, it refreshes the "did you mean" markers (with their quick fixes).
 */
public class CrosslyReconciler extends MonoReconciler {

    public CrosslyReconciler() {
        super(new Strategy(), false);
        setDelay(500);
    }

    static final class Strategy implements IReconcilingStrategy, IReconcilingStrategyExtension {
        private IDocument document;

        @Override
        public void setDocument(IDocument document) {
            this.document = document;
        }

        @Override
        public void reconcile(DirtyRegion dirtyRegion, IRegion subRegion) {
            run();
        }

        @Override
        public void reconcile(IRegion partition) {
            run();
        }

        @Override
        public void setProgressMonitor(IProgressMonitor monitor) {
            // not cancellable: a recipe file is small
        }

        @Override
        public void initialReconcile() {
            run();
        }

        private void run() {
            IDocument d = document;
            if (d == null) return;
            try {
                CrosslyMarkers.update(d);
            } catch (RuntimeException e) {
                CrosslyPlugin.log(IStatus.WARNING, "Crossly diagnostics failed", e);
            }
        }
    }
}
