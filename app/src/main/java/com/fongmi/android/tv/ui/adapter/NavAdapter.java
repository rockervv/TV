package com.fongmi.android.tv.ui.adapter;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.AdapterNavBinding;
import com.fongmi.android.tv.utils.ResUtil;

import java.util.ArrayList;
import java.util.List;

public class NavAdapter extends RecyclerView.Adapter<NavAdapter.ViewHolder> {

    private final OnClickListener mListener;
    private final List<Integer> mItems;

    public NavAdapter(OnClickListener listener) {
        this.mListener = listener;
        this.mItems = new ArrayList<>();
        this.mItems.add(R.string.nav_source);
        this.mItems.add(R.string.nav_manage);
        this.mItems.add(R.string.nav_setting);
        this.mItems.add(R.string.nav_quit);
    }

    public interface OnClickListener {
        void onItemClick(int resId);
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
        holder.binding.name.setText(ResUtil.getString(resId));
        
        // 根據位置設定不同的方塊色彩
        int colorRes;
        if (resId == R.string.nav_source) {
            colorRes = R.color.nav_source;
        } else if (resId == R.string.nav_manage) {
            colorRes = R.color.nav_manage;
        } else if (resId == R.string.nav_setting) {
            colorRes = R.color.nav_setting;
        } else {
            colorRes = R.color.nav_quit;
        }
        ViewCompat.setBackgroundTintList(holder.binding.box, ColorStateList.valueOf(ResUtil.getColor(colorRes)));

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
