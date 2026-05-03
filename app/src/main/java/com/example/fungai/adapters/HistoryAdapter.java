package com.example.fungai.adapters;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.fungai.R;
import com.example.fungai.models.ScanResult;
import java.util.List;

public class HistoryAdapter extends
        RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    List<ScanResult> items;
    OnItemClickListener listener;

    public interface OnItemClickListener {
        void onClick(ScanResult item);
    }

    public HistoryAdapter(List<ScanResult> items, OnItemClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        ScanResult item = items.get(position);
        h.tvDate.setText(item.getDate());

        if (item.getDetections() == null || item.getDetections().isEmpty()) {
            h.tvDetections.setText("No fungi detected — healthy");
            h.tvDetections.setTextColor(
                    h.itemView.getContext().getResources()
                            .getColor(R.color.green_text));
        } else {
            h.tvDetections.setText(
                    String.join(", ", item.getDetections()));
            h.tvDetections.setTextColor(
                    h.itemView.getContext().getResources()
                            .getColor(R.color.black));
        }

        h.tvCount.setText(
                (item.getDetections() == null ? 0 :
                        item.getDetections().size()) + " detection(s)");

        if (item.getImage() != null && !item.getImage().isEmpty()) {
            try {
                byte[] bytes = Base64.decode(item.getImage(), Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(
                        bytes, 0, bytes.length);
                h.ivThumbnail.setImageBitmap(bmp);
            } catch (Exception ignored) {}
        }

        h.itemView.setOnClickListener(v -> listener.onClick(item));
    }

    @Override
    public int getItemCount() {
        return items == null ? 0 : items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumbnail;
        TextView tvDate, tvDetections, tvCount;

        ViewHolder(View v) {
            super(v);
            ivThumbnail = v.findViewById(R.id.ivThumbnail);
            tvDate = v.findViewById(R.id.tvDate);
            tvDetections = v.findViewById(R.id.tvDetections);
            tvCount = v.findViewById(R.id.tvCount);
        }
    }
}