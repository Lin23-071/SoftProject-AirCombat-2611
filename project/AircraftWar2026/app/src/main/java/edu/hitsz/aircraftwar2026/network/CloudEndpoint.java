package edu.hitsz.aircraftwar2026.network;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** Origin only, e.g. http://10.0.2.2:8080; API paths are built centrally. */
public final class CloudEndpoint {
    public final String origin;

    private CloudEndpoint(String origin) { this.origin = origin; }

    public static CloudEndpoint parse(String value) {
        try {
            URI uri = new URI(value == null ? "" : value.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!("http".equals(scheme) || "https".equals(scheme))
                    || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getQuery() != null || uri.getFragment() != null
                    || (uri.getPath() != null && !uri.getPath().isEmpty() && !"/".equals(uri.getPath()))
                    || (uri.getPort() != -1 && (uri.getPort() < 1 || uri.getPort() > 65535))) {
                throw new IllegalArgumentException("请输入完整 HTTP / HTTPS 服务器地址，不带路径");
            }
            return new CloudEndpoint(new URI(scheme, null,
                    uri.getHost().toLowerCase(Locale.ROOT), uri.getPort(), null, null, null).toASCIIString());
        } catch (URISyntaxException error) {
            throw new IllegalArgumentException("服务器地址格式不正确", error);
        }
    }

    public String uploadUrl() { return origin + "/api/ranks"; }

    public String listUrl(String difficulty) {
        requireDifficulty(difficulty);
        return uploadUrl() + "?difficulty=" + difficulty;
    }

    public static void requireDifficulty(String difficulty) {
        if (!"easy".equals(difficulty) && !"normal".equals(difficulty) && !"hard".equals(difficulty)) {
            throw new IllegalArgumentException("无效难度");
        }
    }
}
