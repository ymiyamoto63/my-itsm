package com.example.backend.platform.identity.domain;

public enum ApiTokenScope {
    EVERY_API,
    MCP_TOOLS;

    public static final String MCP_PATH = "/api/mcp";

    public boolean allows(String path) {
        return this == EVERY_API || path.equals(MCP_PATH);
    }
}
