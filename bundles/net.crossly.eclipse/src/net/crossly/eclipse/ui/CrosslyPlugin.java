package net.crossly.eclipse.ui;

import java.io.IOException;

import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.jface.resource.ImageRegistry;
import org.eclipse.jface.text.templates.ContextTypeRegistry;
import org.eclipse.jface.text.templates.persistence.TemplateStore;
import org.eclipse.ui.editors.text.templates.ContributionContextTypeRegistry;
import org.eclipse.ui.editors.text.templates.ContributionTemplateStore;
import org.eclipse.ui.plugin.AbstractUIPlugin;
import org.osgi.framework.BundleContext;

/** The plugin: owns the editor template store (templates/crossly-templates.xml, editable in Preferences). */
public class CrosslyPlugin extends AbstractUIPlugin {
    public static final String ID = "net.crossly.eclipse";
    public static final String TEMPLATE_REGISTRY = "net.crossly.eclipse.templates";
    public static final String TEMPLATE_CONTEXT = "net.crossly.eclipse.templates.json";
    public static final String IMG_LOGO = "logo";

    private static CrosslyPlugin plugin;

    private ContributionContextTypeRegistry contextTypes;
    private TemplateStore templates;

    @Override
    public void start(BundleContext context) throws Exception {
        super.start(context);
        plugin = this;
    }

    @Override
    public void stop(BundleContext context) throws Exception {
        plugin = null;
        super.stop(context);
    }

    public static CrosslyPlugin getDefault() {
        return plugin;
    }

    @Override
    protected void initializeImageRegistry(ImageRegistry reg) {
        reg.put(IMG_LOGO, ImageDescriptor.createFromURL(getBundle().getEntry("icons/crossly16.png")));
    }

    public synchronized ContextTypeRegistry getContextTypeRegistry() {
        if (contextTypes == null) {
            contextTypes = new ContributionContextTypeRegistry(TEMPLATE_REGISTRY);
            if (contextTypes.getContextType(TEMPLATE_CONTEXT) == null) contextTypes.addContextType(new CrosslyContextType());
        }
        return contextTypes;
    }

    public synchronized TemplateStore getTemplateStore() {
        if (templates == null) {
            templates = new ContributionTemplateStore(getContextTypeRegistry(), getPreferenceStore(), "net.crossly.eclipse.templates.custom");
            try {
                templates.load();
            } catch (IOException e) {
                log(IStatus.ERROR, "Could not load the Crossly templates", e);
            }
        }
        return templates;
    }

    public static void log(int severity, String message, Throwable t) {
        ILog.of(CrosslyPlugin.class).log(new Status(severity, ID, message, t));
    }
}
