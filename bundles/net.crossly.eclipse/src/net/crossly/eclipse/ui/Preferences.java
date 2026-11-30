package net.crossly.eclipse.ui;

import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Link;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.texteditor.templates.TemplatePreferencePage;

import net.crossly.eclipse.core.Links;

/** Preferences > Crossly, and Preferences > Crossly > Templates. */
public final class Preferences {
    private Preferences() {}

    /** Preferences > Crossly: what the plugin does, with links. */
    public static class Root extends PreferencePage implements IWorkbenchPreferencePage {
        @Override
        public void init(IWorkbench workbench) {
            noDefaultAndApplyButton();
        }

        @Override
        protected Control createContents(Composite parent) {
            Composite c = new Composite(parent, SWT.NONE);
            c.setLayout(new GridLayout(1, false));
            Link text = new Link(c, SWT.WRAP);
            text.setText("Crossly checks automation recipes (*.crossly-recipe.json, crossly-recipes/recipes/**), recipe bundles "
                    + "(*.crossly-recipes.json) and workflow files (*.crossly-workflow.json) in the JSON editor against the "
                    + "bundled schemas, suggests the right name for a mistyped type or key, shows docs on hover, and offers "
                    + "templates (crossly-recipe, crossly-trigger...) on Ctrl+Space.\n\n"
                    + "<a href=\"" + Links.DOCS + "\">Crossly docs</a>    <a href=\"" + Links.NEW_TOKEN + "\">Create an API token</a>    "
                    + "<a href=\"" + Links.REGISTER + "\">New to Crossly? Create a free account</a>");
            text.addListener(SWT.Selection, e -> Handlers.open(getShell(), e.text));
            GridDataFactory.fillDefaults().grab(true, false).hint(400, SWT.DEFAULT).applyTo(text);
            return c;
        }
    }

    /** Preferences > Crossly > Templates: view, edit, add or restore the Crossly editor templates. */
    public static class Templates extends TemplatePreferencePage implements IWorkbenchPreferencePage {
        public Templates() {
            CrosslyPlugin plugin = CrosslyPlugin.getDefault();
            setPreferenceStore(plugin.getPreferenceStore());
            setTemplateStore(plugin.getTemplateStore());
            setContextTypeRegistry(plugin.getContextTypeRegistry());
        }

        @Override
        protected boolean isShowFormatterSetting() {
            return false;
        }
    }
}
