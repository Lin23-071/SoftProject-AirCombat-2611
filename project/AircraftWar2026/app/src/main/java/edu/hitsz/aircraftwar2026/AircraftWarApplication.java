package edu.hitsz.aircraftwar2026;

import android.app.Application;
import android.content.Context;

import edu.hitsz.aircraftwar2026.data.RankingStoreAdapter;
import edu.hitsz.aircraftwar2026.data.ScoreDaoFactory;
import edu.hitsz.aircraftwar2026.ranking.RankingStore;
import edu.hitsz.aircraftwar2026.ranking.RankingStores;
import edu.hitsz.dao.ScoreDao;

/**
 * 应用启动时接上真实存储。数据层用 Application Context 创建，
 * 数据库连接生命周期随应用进程，不由 Activity 或 Adapter 管理。
 *
 * @author Q（林巧）
 */
// 职责：应用进程的初始化入口：注册排行榜存储工厂，把页面的 RankingStore 端口接到 Q 的实际数据层。
public final class AircraftWarApplication extends Application {

    // 应用启动时安装排行榜工厂，将 RankingStoreAdapter 接到 ScoreDaoFactory 提供的实际存储。
    @Override
    public void onCreate() {
        super.onCreate();
        Context applicationContext = getApplicationContext();
        ScoreDao dao = ScoreDaoFactory.create(applicationContext);
        RankingStore store = new RankingStoreAdapter(dao);
        RankingStores.installFactory(context -> store);
    }
}
