package net.crossly.eclipse.core;

/** Crossly URLs and the MCP server configuration the Crossly menu offers. */
public final class Links {
    private Links() {}

    public static final String DOCS = "https://crossly.net/docs";
    public static final String NEW_TOKEN = "https://crossly.net/settings/api/tokens/new";
    public static final String REGISTER = "https://crossly.net/register";
    public static final String MCP_DOCS = "https://www.npmjs.com/package/@crossly/mcp";

    /** For GitHub Copilot for Eclipse (Preferences > GitHub Copilot > MCP), which takes VS Code's "servers" shape. */
    public static final String MCP_SERVERS_JSON = """
            {
              "servers": {
                "crossly": {
                  "type": "stdio",
                  "command": "npx",
                  "args": ["-y", "@crossly/mcp"],
                  "env": {
                    "CROSSLY_PAT": "<your Crossly API token>"
                  }
                }
              }
            }""";

    /** For every other MCP host (Claude Desktop, Cursor, Windsurf, Cline...), the "mcpServers" shape. */
    public static final String MCP_MCPSERVERS_JSON = """
            {
              "mcpServers": {
                "crossly": {
                  "command": "npx",
                  "args": ["-y", "@crossly/mcp"],
                  "env": {
                    "CROSSLY_PAT": "<your Crossly API token>"
                  }
                }
              }
            }""";

    public static final String MCP_CLI = "CROSSLY_PAT=<your Crossly API token> npx -y @crossly/mcp";
}
