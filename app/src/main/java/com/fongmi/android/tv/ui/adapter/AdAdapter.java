package com.fongmi.android.tv.ui.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.bean.Ad;
import com.fongmi.android.tv.databinding.AdapterAdBinding;
import com.fongmi.android.tv.utils.Util;

import java.util.ArrayList;
import java.util.List;

public class AdAdapter extends RecyclerView.Adapter<AdAdapter.ViewHolder> {

    private final OnClickListener mListener;
    private final List<Ad> mItems;

    public AdAdapter(OnClickListener listener) {
        this.mListener = listener;
        this.mItems = new ArrayList<>();
    }

    public interface OnClickListener {
        void onEdit(Ad item);
        void onDelete(Ad item);
    }

    public void addAll(List<Ad> items) {
        mItems.clear();
        mItems.addAll(items);
        notifyDataSetChanged();
    }

    public void remove(Ad item) {
        int index = mItems.indexOf(item);
        if (index != -1) {
            mItems.remove(index);
            // 刪除後流水號要連續，整列重新綁定名稱
            notifyDataSetChanged();
        }
    }

    public List<Ad> getItems() {
        return mItems;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterAdBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Ad item = mItems.get(position);
        List<Long> offsets = item.getTimeOffsetList();
        long durationSec = item.getDuration() / 1000;
        long endMs = offsets.isEmpty() ? durationSec * 1000 : offsets.get(0) + item.getDuration();
        String timeText = offsets.isEmpty() ? "0s ~ " + durationSec + "s" : Util.timeMs(offsets.get(0)) + " ~ " + Util.timeMs(endMs);
        if (offsets.size() > 1) timeText += " (+" + (offsets.size() - 1) + ")";
        // 名稱一律依區間順序自動編號：廣告1、廣告2、廣告3…
        holder.binding.name.setText(Ad.autoName(position));
        holder.binding.time.setText("區間: " + timeText + " (" + durationSec + "s)");
        holder.binding.hits.setText("跳過次數: " + item.getHitCount());
        holder.binding.edit.setOnClickListener(v -> mListener.onEdit(item));
        holder.binding.delete.setOnClickListener(v -> mListener.onDelete(item));
        // TV 遙控器：整列按確定進入調整，長按刪除
        holder.itemView.setOnClickListener(v -> mListener.onEdit(item));
        holder.itemView.setOnLongClickListener(v -> {
            mListener.onDelete(item);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        AdapterAdBinding binding;

        ViewHolder(@NonNull AdapterAdBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
