package edu.hitsz.aircraftwar2026.network;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** Origin only, e.g. http://10.0.2.2:8080; API paths are built centrally. */
// 职责：云服务器地址对象：校验并规范化 HTTP/HTTPS 源地址，再拼接 /api/ranks 接口。拒绝把账号、查询或其他路径混入源地址。
public final class CloudEndpoint {
    public final String origin;

    // 保存已经规范化的源地址；外部应通过 parse 先校验再创建。
    private CloudEndpoint(String origin) { this.origin = origin; }

    // 解析并规范化源地址，只保留合法协议、主机和端口；无效输入抛异常交给页面提示。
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

    // 生成上传接口 URL：源地址加 /api/ranks。
    public String uploadUrl() { return origin + "/api/ranks"; }

    // 校验难度并构造查询接口 URL，不接受任意查询片段。
    public String listUrl(String difficulty) {
        requireDifficulty(difficulty);
        return uploadUrl() + "?difficulty=" + difficulty;
    }

    // 统一检查 easy、normal、hard，防止页面与服务端难度口径不一致。
    public static void requireDifficulty(String difficulty) {
        if (!"easy".equals(difficulty) && !"normal".equals(difficulty) && !"hard".equals(difficulty)) {
            throw new IllegalArgumentException("无效难度");
        }
    }
}
