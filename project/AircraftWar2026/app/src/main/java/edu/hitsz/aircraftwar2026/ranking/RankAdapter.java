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

public final class RankAdapter extends BaseAdapter {
    public interface OnDeleteListener { void onDelete(RankRecord record); }
    private final LayoutInflater inflater;
    private final OnDeleteListener listener;
    private final List<RankRecord> records = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    private boolean busy;
    public RankAdapter(Context context, OnDeleteListener listener) {
        inflater = LayoutInflater.from(context);
        this.listener = listener;
    }
    public void replaceRecords(List<RankRecord> values) {
        records.clear();
        records.addAll(values);
        records.sort(RankRecord.ORDER);
        notifyDataSetChanged();
    }
    public void setBusy(boolean value) { busy = value; notifyDataSetChanged(); }
    @Override public int getCount() { return records.size(); }
    @Override public RankRecord getItem(int position) { return records.get(position); }
    @Override public long getItemId(int position) { return position; }
    @Override public View getView(int position, View convertView, ViewGroup parent) {
        Holder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_rank, parent, false);
            holder = new Holder(convertView);
            convertView.setTag(holder);
        } else holder = (Holder) convertView.getTag();
        RankRecord record = getItem(position);
        holder.position.setText(String.valueOf(position + 1));
        holder.name.setText(record.getPlayerName());
        holder.date.setText(dateFormat.format(new Date(record.getPlayedAt())));
        holder.score.setText(String.valueOf(record.getScore()));
        convertView.setBackgroundColor(ContextCompat.getColor(parent.getContext(), position == 0
                ? R.color.rank_first_background : android.R.color.transparent));
        holder.delete.setEnabled(!busy);
        holder.delete.setContentDescription(parent.getContext().getString(
                R.string.rank_delete_description, record.getPlayerName(), record.getScore()));
        holder.delete.setOnClickListener(new DeleteClickListener(record));
        return convertView;
    }
    private class DeleteClickListener implements View.OnClickListener {
        private final RankRecord record;
        DeleteClickListener(RankRecord record) { this.record = record; }
        @Override public void onClick(View view) { if (!busy) listener.onDelete(record); }
    }
    private static class Holder {
        final TextView position, name, date, score;
        final Button delete;
        Holder(View view) {
            position = view.findViewById(R.id.item_rank_position);
            name = view.findViewById(R.id.item_rank_name);
            date = view.findViewById(R.id.item_rank_date);
            score = view.findViewById(R.id.item_rank_score);
            delete = view.findViewById(R.id.item_rank_delete);
        }
    }
}
