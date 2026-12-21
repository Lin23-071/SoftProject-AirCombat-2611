package edu.hitsz.aircraftwar2026.cloud;

import android.content.Context;
import android.content.SharedPreferences;
import edu.hitsz.aircraftwar2026.network.CloudEndpoint;

// 职责：云榜设置：用 SharedPreferences 保存服务器源地址及自动上传开关。默认模拟器访问电脑 10.0.2.2，自动上传默认关闭。
public final class CloudSettings {
    public static final String DEFAULT_ORIGIN = "http://10.0.2.2:8080";
    // 禁止实例化；所有设置通过静态方法按应用 Context 访问。
    private CloudSettings() { }
    // 用应用 Context 获取专用偏好文件，不保存 Activity 引用。
    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences("cloud_settings", Context.MODE_PRIVATE);
    }
    // 读取服务器源地址并校验；缺失或无效时回到默认地址。
    public static CloudEndpoint endpoint(Context context) {
        try { return CloudEndpoint.parse(preferences(context).getString("origin", DEFAULT_ORIGIN)); }
        catch (IllegalArgumentException error) { return CloudEndpoint.parse(DEFAULT_ORIGIN); }
    }
    // 读取自动上传开关，未配置时默认为关闭。
    public static boolean automatic(Context context) {
        return preferences(context).getBoolean("automatic_new_scores", false);
    }
    // 保存已经验证的源地址与开关，用 apply 异步落盘。
    public static void save(Context context, CloudEndpoint endpoint, boolean automatic) {
        preferences(context).edit().putString("origin", endpoint.origin)
                .putBoolean("automatic_new_scores", automatic).apply();
    }
}
