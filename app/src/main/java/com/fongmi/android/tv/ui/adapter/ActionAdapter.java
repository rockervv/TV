package com.fongmi.android.tv.ui.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.databinding.AdapterNavBinding;
import com.fongmi.android.tv.utils.ResUtil;

import java.util.ArrayList;
import java.util.List;

public class ActionAdapter extends RecyclerView.Adapter<ActionAdapter.ViewHolder> {

    private final OnClickListener mListener;
    private final List<Integer> mItems;

    public ActionAdapter(OnClickListener listener) {
        this.mListener = listener;
        this.mItems = new ArrayList<>();
    }

    public interface OnClickListener {
        void onItemClick(int resId);
    }

    public void addAll(List<Integer> items) {
        mItems.clear();
        mItems.addAll(items);
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterNavBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        int resId = mItems.get(position);
        android.util.Log.d("ActionAdapter", "Binding item: " + ResUtil.getString(resId));
        holder.binding.name.setText(ResUtil.getString(resId));
        // 取消原先針對特定側邊欄按鈕的背景顏色渲染，讓一般長按選單恢復正常顯示
        holder.binding.box.setBackgroundResource(com.fongmi.android.tv.R.drawable.selector_item_round);
        holder.binding.name.setTextColor(ResUtil.getColor(com.fongmi.android.tv.R.color.white));
        holder.binding.getRoot().setOnClickListener(v -> mListener.onItemClick(resId));
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        public final AdapterNavBinding binding;

        public ViewHolder(@NonNull AdapterNavBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
