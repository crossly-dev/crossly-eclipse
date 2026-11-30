package net.crossly.eclipse.ui;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.TextUtilities;
import org.eclipse.jface.text.contentassist.ICompletionProposal;
import org.eclipse.jface.text.templates.DocumentTemplateContext;
import org.eclipse.jface.text.templates.Template;
import org.eclipse.jface.text.templates.TemplateBuffer;
import org.eclipse.jface.text.templates.TemplateCompletionProcessor;
import org.eclipse.jface.text.templates.TemplateContext;
import org.eclipse.jface.text.templates.TemplateContextType;
import org.eclipse.jface.text.templates.TemplateException;
import org.eclipse.jface.text.templates.TemplateProposal;
import org.eclipse.swt.graphics.Image;

import net.crossly.eclipse.core.FileKind;

/**
 * Content assist (Ctrl+Space) for the Crossly templates in the JSON editor: crossly-recipe,
 * crossly-recipe-condition, crossly-bundle, crossly-trigger, crossly-condition and crossly-action.
 * Offered in Crossly files, and in any JSON file once the typed prefix starts with "cr".
 */
public class CrosslyTemplateProcessor extends TemplateCompletionProcessor {

    @Override
    public ICompletionProposal[] computeCompletionProposals(ITextViewer viewer, int offset) {
        IDocument document = viewer.getDocument();
        if (document == null) return new ICompletionProposal[0];
        String prefix = extractPrefix(viewer, offset);
        FileKind kind = Documents.kindOf(document);
        boolean crosslyFile = kind == FileKind.RECIPE || kind == FileKind.BUNDLE;
        boolean typingCrossly = prefix.length() >= 2 && ("crossly-".startsWith(prefix) || prefix.startsWith("crossly"));
        if (!crosslyFile && !typingCrossly) {
            return new ICompletionProposal[0];
        }
        ICompletionProposal[] all = super.computeCompletionProposals(viewer, offset);
        if (prefix.isEmpty()) return all;
        List<ICompletionProposal> kept = new ArrayList<>();
        for (ICompletionProposal p : all) {
            if (!(p instanceof TemplateProposal t) || t.getRelevance() > 0) kept.add(p);
        }
        return kept.toArray(new ICompletionProposal[0]);
    }

    /** Template names contain '-', which the default (Java identifier) prefix rule stops at. */
    @Override
    protected String extractPrefix(ITextViewer viewer, int offset) {
        IDocument document = viewer.getDocument();
        int i = Math.min(offset, document.getLength());
        try {
            while (i > 0) {
                char c = document.getChar(i - 1);
                if (Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == '.') i--;
                else break;
            }
            return document.get(i, offset - i);
        } catch (BadLocationException e) {
            return "";
        }
    }

    @Override
    protected Template[] getTemplates(String contextTypeId) {
        return CrosslyPlugin.getDefault().getTemplateStore().getTemplates(contextTypeId);
    }

    @Override
    protected TemplateContextType getContextType(ITextViewer viewer, IRegion region) {
        return CrosslyPlugin.getDefault().getContextTypeRegistry().getContextType(CrosslyPlugin.TEMPLATE_CONTEXT);
    }

    @Override
    protected Image getImage(Template template) {
        return CrosslyPlugin.getDefault().getImageRegistry().get(CrosslyPlugin.IMG_LOGO);
    }

    @Override
    protected TemplateContext createContext(ITextViewer viewer, IRegion region) {
        TemplateContextType type = getContextType(viewer, region);
        if (type == null) return null;
        return new IndentingContext(type, viewer.getDocument(), region.getOffset(), region.getLength());
    }

    /** Indents every template line after the first like the line the template is inserted on. */
    static final class IndentingContext extends DocumentTemplateContext {
        IndentingContext(TemplateContextType type, IDocument document, int offset, int length) {
            super(type, document, offset, length);
        }

        @Override
        public TemplateBuffer evaluate(Template template) throws BadLocationException, TemplateException {
            IDocument document = getDocument();
            IRegion line = document.getLineInformationOfOffset(getStart());
            String head = document.get(line.getOffset(), getStart() - line.getOffset());
            int n = 0;
            while (n < head.length() && (head.charAt(n) == ' ' || head.charAt(n) == '\t')) n++;
            String delimiter = TextUtilities.getDefaultLineDelimiter(document);
            String pattern = template.getPattern().replace("\r\n", "\n").replace("\n", delimiter + head.substring(0, n));
            Template indented = new Template(template.getName(), template.getDescription(), template.getContextTypeId(), pattern, template.isAutoInsertable());
            return super.evaluate(indented);
        }
    }
}
