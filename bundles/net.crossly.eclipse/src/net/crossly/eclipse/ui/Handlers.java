package net.crossly.eclipse.ui;

import java.net.URI;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;

import net.crossly.eclipse.core.Links;

/** The commands of the Crossly menu. */
public final class Handlers {
    private Handlers() {}

    /** Opens a URL in the system browser (falls back to showing it when no browser is available). */
    static void open(Shell shell, String url) {
        try {
            PlatformUI.getWorkbench().getBrowserSupport().getExternalBrowser().openURL(URI.create(url).toURL());
        } catch (PartInitException | java.net.MalformedURLException e) {
            CrosslyPlugin.log(IStatus.WARNING, "Could not open " + url, e);
            MessageDialog.openInformation(shell, "Crossly", "Open " + url + " in your browser.");
        }
    }

    /** Crossly > Open Crossly Docs */
    public static class OpenDocs extends AbstractHandler {
        @Override
        public Object execute(ExecutionEvent event) throws ExecutionException {
            open(HandlerUtil.getActiveShell(event), Links.DOCS);
            return null;
        }
    }

    /** Crossly > Create API Token */
    public static class CreateApiToken extends AbstractHandler {
        @Override
        public Object execute(ExecutionEvent event) throws ExecutionException {
            open(HandlerUtil.getActiveShell(event), Links.NEW_TOKEN);
            return null;
        }
    }

    /** Crossly > Add Crossly MCP Server... */
    public static class AddMcpServer extends AbstractHandler {
        @Override
        public Object execute(ExecutionEvent event) throws ExecutionException {
            new McpServerDialog(HandlerUtil.getActiveShell(event)).open();
            return null;
        }
    }
}
