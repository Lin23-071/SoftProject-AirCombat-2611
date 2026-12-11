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
public final class AircraftWarApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Context applicationContext = getApplicationContext();
        ScoreDao dao = ScoreDaoFactory.create(applicationContext);
        RankingStore store = new RankingStoreAdapter(dao);
        RankingStores.installFactory(context -> store);
    }
}
