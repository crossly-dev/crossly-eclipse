package net.crossly.eclipse.ui;

import org.eclipse.jface.text.AbstractReusableInformationControlCreator;
import org.eclipse.jface.text.DefaultInformationControl;
import org.eclipse.jface.text.IInformationControl;
import org.eclipse.jface.text.IInformationControlCreator;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.ITextHover;
import org.eclipse.jface.text.ITextHoverExtension;
import org.eclipse.jface.text.ITextHoverExtension2;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.Region;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.editors.text.EditorsUI;

import net.crossly.eclipse.core.FileKind;
import net.crossly.eclipse.core.Hover;
import net.crossly.eclipse.core.RecipeSchema;

/**
 * Hover docs in recipe files (Generic Editor hover provider, shown next to the JSON language server's
 * own hover): a trigger/condition/action type's title, description and config keys, or a key's docs.
 */
public class CrosslyHover implements ITextHover, ITextHoverExtension, ITextHoverExtension2 {

    private Hover.Info last;

    private Hover.Info compute(ITextViewer viewer, int offset) {
        if (viewer == null || viewer.getDocument() == null) return null;
        FileKind kind = Documents.kindOf(viewer.getDocument());
        if (kind != FileKind.RECIPE && kind != FileKind.BUNDLE) return null;
        try {
            return Hover.at(viewer.getDocument().get(), offset, RecipeSchema.bundled());
        } catch (RuntimeException e) {
            CrosslyPlugin.log(org.eclipse.core.runtime.IStatus.WARNING, "Crossly hover failed", e);
            return null;
        }
    }

    @Override
    public IRegion getHoverRegion(ITextViewer viewer, int offset) {
        last = compute(viewer, offset);
        return last == null ? null : new Region(last.start(), last.end() - last.start());
    }

    @Override
    public Object getHoverInfo2(ITextViewer viewer, IRegion region) {
        return getHoverInfo(viewer, region);
    }

    @Override
    @Deprecated
    public String getHoverInfo(ITextViewer viewer, IRegion region) {
        Hover.Info info = last;
        if (info == null || region == null || info.start() != region.getOffset()) info = compute(viewer, region == null ? 0 : region.getOffset());
        return info == null ? null : info.html();
    }

    @Override
    public IInformationControlCreator getHoverControlCreator() {
        return new AbstractReusableInformationControlCreator() {
            @Override
            protected IInformationControl doCreateInformationControl(Shell parent) {
                return new DefaultInformationControl(parent, EditorsUI.getTooltipAffordanceString());
            }
        };
    }
}
