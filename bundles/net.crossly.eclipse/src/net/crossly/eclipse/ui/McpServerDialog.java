package net.crossly.eclipse.ui;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import net.crossly.eclipse.core.Links;

/**
 * Shows the MCP server config for Crossly ({@code npx -y @crossly/mcp} with CROSSLY_PAT) and copies it.
 * Eclipse has no built-in MCP host; GitHub Copilot for Eclipse is one (Preferences > GitHub Copilot > MCP)
 * and has no public API for registering a server, so the user pastes it.
 */
public class McpServerDialog extends Dialog {
    private static final int COPY_COPILOT = IDialogConstants.CLIENT_ID + 1;
    private static final int COPY_OTHER = IDialogConstants.CLIENT_ID + 2;
    private static final int COPY_CLI = IDialogConstants.CLIENT_ID + 3;

    public McpServerDialog(Shell parent) {
        super(parent);
    }

    @Override
    protected void configureShell(Shell shell) {
        super.configureShell(shell);
        shell.setText("Add Crossly MCP Server");
    }

    @Override
    protected boolean isResizable() {
        return true;
    }

    @Override
    protected Control createDialogArea(Composite parent) {
        Composite area = (Composite) super.createDialogArea(parent);
        ((GridLayout) area.getLayout()).verticalSpacing = 10;

        Link steps = new Link(area, SWT.WRAP);
        steps.setText("The Crossly MCP server lets an AI assistant manage your Crossly listings, orders and automations.\n\n"
                + "1. <a href=\"" + Links.NEW_TOKEN + "\">Create a Crossly API token</a>.\n"
                + "2. GitHub Copilot for Eclipse: open Preferences > GitHub Copilot > MCP, add the \"crossly\" entry below "
                + "to the server configuration and put your token in place of the placeholder.\n"
                + "   Other MCP hosts (Claude Desktop, Cursor, Windsurf, Cline...) take the \"mcpServers\" form.\n"
                + "3. Node.js 20 or later must be on the PATH (npx). On Windows, if the server does not start, use \"npx.cmd\".\n\n"
                + "<a href=\"" + Links.MCP_DOCS + "\">@crossly/mcp documentation</a>");
        steps.addListener(SWT.Selection, e -> Handlers.open(getShell(), e.text));
        GridDataFactory.fillDefaults().grab(true, false).hint(620, SWT.DEFAULT).applyTo(steps);

        Text json = new Text(area, SWT.MULTI | SWT.READ_ONLY | SWT.BORDER | SWT.V_SCROLL | SWT.H_SCROLL);
        json.setFont(JFaceResources.getTextFont());
        json.setText(Links.MCP_SERVERS_JSON);
        GridDataFactory.fillDefaults().grab(true, true).hint(620, 230).applyTo(json);
        return area;
    }

    @Override
    protected void createButtonsForButtonBar(Composite parent) {
        createButton(parent, COPY_COPILOT, "Copy JSON", true);
        createButton(parent, COPY_OTHER, "Copy mcpServers JSON", false);
        createButton(parent, COPY_CLI, "Copy Command", false);
        createButton(parent, IDialogConstants.CLOSE_ID, IDialogConstants.CLOSE_LABEL, false);
    }

    @Override
    protected void buttonPressed(int buttonId) {
        switch (buttonId) {
            case COPY_COPILOT -> copy(Links.MCP_SERVERS_JSON);
            case COPY_OTHER -> copy(Links.MCP_MCPSERVERS_JSON);
            case COPY_CLI -> copy(Links.MCP_CLI);
            case IDialogConstants.CLOSE_ID -> close();
            default -> super.buttonPressed(buttonId);
        }
    }

    private void copy(String text) {
        Clipboard clipboard = new Clipboard(getShell().getDisplay());
        try {
            clipboard.setContents(new Object[] {text}, new Transfer[] {TextTransfer.getInstance()});
        } finally {
            clipboard.dispose();
        }
        Button b = getButton(IDialogConstants.CLOSE_ID);
        if (b != null) b.setFocus();
    }
}
