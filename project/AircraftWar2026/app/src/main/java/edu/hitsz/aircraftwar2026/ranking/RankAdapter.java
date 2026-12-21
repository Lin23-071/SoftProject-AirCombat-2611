package edu.hitsz.aircraftwar2026.ranking;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import edu.hitsz.aircraftwar2026.R;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

// 职责：ListView 的行适配器：接收并排序成绩，getView 复用 convertView，Holder 缓存控件；本地榜可显示删除和上传，云榜可隐藏操作区。它不负责执行数据库或网络请求。
public final class RankAdapter extends BaseAdapter {
    // 删除回调端口：把选中记录交给页面确认与删除，适配器只管事件绑定。
    public interface OnDeleteListener { void onDelete(RankRecord record); }
    // 职责：本地行的上传端口：提供按钮文字、可用性与上传动作，云榜不接此端口时隐藏按钮。
    public interface UploadActions {
        // 页面实现真正的上传协调，行适配器只转交选中的成绩对象。
        void upload(RankRecord record);
        // 返回当前状态使用的字符串资源 ID，例如上传中、已上传或重试。
        int label(RankRecord record);
        // 返回按钮是否可点，防止同一条成绩重复发出并发上传。
        boolean enabled(RankRecord record);
    }
    private final LayoutInflater inflater;
    private final OnDeleteListener listener;
    private final UploadActions uploadActions;
    private final List<RankRecord> records = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    private boolean busy;
    // 接收行布局加载器、删除回调和可选上传端口；传 null 的操作不会显示对应按钮。
    public RankAdapter(Context context, OnDeleteListener listener) {
        this(context, listener, null);
    }
    // 接收行布局加载器、删除回调和可选上传端口；传 null 的操作不会显示对应按钮。
    public RankAdapter(Context context, OnDeleteListener listener, UploadActions uploadActions) {
        inflater = LayoutInflater.from(context);
        this.listener = listener;
        this.uploadActions = uploadActions;
    }
    // 替换为一份独立列表，按 RankRecord.ORDER 排序并通知 ListView 重绘。
    public void replaceRecords(List<RankRecord> values) {
        records.clear();
        records.addAll(values);
        records.sort(RankRecord.ORDER);
        notifyDataSetChanged();
    }
    // 统一切换忙碌状态并刷新行操作，查询或删除中不允许重复点击。
    public void setBusy(boolean value) { busy = value; notifyDataSetChanged(); }
    // 告诉 ListView 当前需要显示多少行。
    @Override public int getCount() { return records.size(); }
    // 按当前位置返回绑定的成绩对象。
    @Override public RankRecord getItem(int position) { return records.get(position); }
    // 返回适配器使用的行 ID；业务删除和上传仍使用记录自身 recordId。
    @Override public long getItemId(int position) { return position; }
    // convertView 为空时加载行 XML 并缓存 Holder，否则复用；每次都重新绑定文字、样式和按钮，避免旧行内容残留。
    @Override public View getView(int position, View convertView, ViewGroup parent) {
        Holder holder;
        // 第一阶段：建立或取回行布局与 Holder。只有新建行才需要查找子控件。
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_rank, parent, false);
            holder = new Holder(convertView);
            convertView.setTag(holder);
        } else holder = (Holder) convertView.getTag();
        // 第二阶段：无论行是不是复用，都必须用当前成绩重新绑定内容和样式。
        RankRecord record = getItem(position);
        holder.position.setText(String.valueOf(position + 1));
        holder.name.setText(record.getPlayerName());
        holder.date.setText(dateFormat.format(new Date(record.getPlayedAt())));
        holder.score.setText(String.valueOf(record.getScore()));
        convertView.setBackgroundColor(ContextCompat.getColor(parent.getContext(), position == 0
                ? R.color.rank_first_background : android.R.color.transparent));
        // 第三阶段：按接入的操作端口决定显示删除、上传还是只读，避免云榜误出现本地操作。
        holder.actions.setVisibility(listener != null || uploadActions != null ? View.VISIBLE : View.GONE);
        holder.delete.setVisibility(listener == null ? View.GONE : View.VISIBLE);
        holder.delete.setEnabled(!busy && listener != null);
        holder.delete.setContentDescription(parent.getContext().getString(
                R.string.rank_delete_description, record.getPlayerName(), record.getScore()));
        holder.delete.setOnClickListener(listener == null ? null : new DeleteClickListener(record));
        holder.upload.setVisibility(uploadActions == null ? View.GONE : View.VISIBLE);
        if (uploadActions != null) {
            holder.upload.setText(uploadActions.label(record));
            holder.upload.setEnabled(!busy && uploadActions.enabled(record));
            holder.upload.setOnClickListener(new UploadClickListener(record));
        } else {
            holder.upload.setOnClickListener(null);
        }
        return convertView;
    }
    // 职责：上传行监听：绑定具体成绩对象，点击后委托上传端口，避免按复用行的位置误传。
    private class UploadClickListener implements View.OnClickListener {
        private final RankRecord record;
        // 保存成绩对象而不是 position，列表重排或视图复用后仍操作原选中记录。
        UploadClickListener(RankRecord record) { this.record = record; }
        // 上传行监听：绑定具体成绩对象，点击后委托上传端口，避免按复用行的位置误传。
        @Override public void onClick(View view) {
            if (!busy && uploadActions.enabled(record)) uploadActions.upload(record);
        }
    }
    // 职责：删除行监听：绑定具体成绩对象并交给页面确认，不在 Adapter 中直接删除数据库。
    private class DeleteClickListener implements View.OnClickListener {
        private final RankRecord record;
        // 同样按记录身份回调，页面弹确认框后再执行持久化删除。
        DeleteClickListener(RankRecord record) { this.record = record; }
        // 删除行监听：绑定具体成绩对象并交给页面确认，不在 Adapter 中直接删除数据库。
        @Override public void onClick(View view) { if (!busy) listener.onDelete(record); }
    }
    // 职责：缓存一行中的 TextView 和按钮引用；复用 convertView 时不用反复 findViewById。
    private static class Holder {
        final TextView position, name, date, score;
        final Button delete, upload;
        final View actions;
        // 构造时只查一次控件；之后 getView 从 tag 取回 Holder 直接使用。
        Holder(View view) {
            position = view.findViewById(R.id.item_rank_position);
            name = view.findViewById(R.id.item_rank_name);
            date = view.findViewById(R.id.item_rank_date);
            score = view.findViewById(R.id.item_rank_score);
            delete = view.findViewById(R.id.item_rank_delete);
            upload = view.findViewById(R.id.item_rank_upload);
            actions = view.findViewById(R.id.item_rank_actions);
        }
    }
}
