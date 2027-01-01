package com.fongmi.android.tv.ui.dialog;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.bean.Ad;
import com.fongmi.android.tv.databinding.DialogAdEditBinding;
import com.fongmi.android.tv.databinding.DialogAdManagerBinding;
import com.fongmi.android.tv.ui.adapter.AdAdapter;
import com.fongmi.android.tv.ui.custom.SpaceItemDecoration;
import com.fongmi.android.tv.utils.Notify;

import java.util.List;
import java.util.Locale;

public final class AdManagerDialog extends BaseBottomSheetDialog implements AdAdapter.OnClickListener {

    private AdAdapter adapter;
    private DialogAdManagerBinding binding;
    private String sourceId;

    public static AdManagerDialog create() {
        return new AdManagerDialog();
    }

    public AdManagerDialog sourceId(String sourceId) {
        this.sourceId = sourceId;
        return this;
    }

    public void show(FragmentActivity activity) {
        for (Fragment f : activity.getSupportFragmentManager().getFragments()) if (f instanceof AdManagerDialog) return;
        show(activity.getSupportFragmentManager(), null);
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return binding = DialogAdManagerBinding.inflate(inflater, container, false);
    }

    @Override
    protected void initView() {
        binding.recycler.setItemAnimator(null);
        binding.recycler.setHasFixedSize(true);
        binding.recycler.setAdapter(adapter = new AdAdapter(this));
        binding.recycler.addItemDecoration(new SpaceItemDecoration(1, 16));
        binding.add.setOnClickListener(v -> showEditDialog(null));
        loadAds();
    }

    private void loadAds() {
        App.execute(() -> {
            List<Ad> items = (sourceId == null || sourceId.isEmpty()) ? Ad.getAll() : Ad.get(sourceId);
            App.post(() -> {
                adapter.addAll(items);
                binding.empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    @Override
    public void onEdit(Ad item) {
        showEditDialog(item);
    }

    @Override
    public void onDelete(Ad item) {
        App.execute(() -> {
            item.delete();
            App.post(() -> {
                adapter.remove(item);
                if (adapter.getItemCount() == 0) binding.empty.setVisibility(View.VISIBLE);
            });
        });
    }

    private void showEditDialog(@Nullable Ad ad) {
        boolean isNew = (ad == null);
        Ad targetAd = isNew ? new Ad() : ad;

        DialogAdEditBinding editBinding = DialogAdEditBinding.inflate(LayoutInflater.from(requireContext()));
        editBinding.title.setText(isNew ? "手動新增廣告標記" : "編輯廣告標記");

        if (!isNew) {
            editBinding.nameInput.setText(targetAd.getAdName());
            List<Long> offsets = targetAd.getTimeOffsetList();
            long startMs = offsets.isEmpty() ? 0 : offsets.get(0);
            long endMs = startMs + targetAd.getDuration();
            editBinding.startInput.setText(String.format(Locale.US, "%.1f", startMs / 1000.0f));
            editBinding.endInput.setText(String.format(Locale.US, "%.1f", endMs / 1000.0f));
        } else {
            editBinding.nameInput.setText("手動標記廣告 " + (adapter.getItemCount() + 1));
            editBinding.startInput.setText("0.0");
            editBinding.endInput.setText("15.0");
        }

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateDurationHint(editBinding);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        };

        editBinding.startInput.addTextChangedListener(watcher);
        editBinding.endInput.addTextChangedListener(watcher);
        updateDurationHint(editBinding);

        new AlertDialog.Builder(requireContext())
                .setView(editBinding.getRoot())
                .setPositiveButton("儲存", (dialog, which) -> {
                    String name = editBinding.nameInput.getText() != null ? editBinding.nameInput.getText().toString().trim() : "";
                    String startStr = editBinding.startInput.getText() != null ? editBinding.startInput.getText().toString().trim() : "0";
                    String endStr = editBinding.endInput.getText() != null ? editBinding.endInput.getText().toString().trim() : "0";

                    try {
                        double startSec = Double.parseDouble(startStr);
                        double endSec = Double.parseDouble(endStr);
                        long startMs = (long) (startSec * 1000);
                        long endMs = (long) (endSec * 1000);
                        long duration = endMs - startMs;

                        if (duration <= 0) {
                            Notify.show("結束時間必須大於開始時間");
                            return;
                        }

                        targetAd.setAdName(name.isEmpty() ? "廣告" : name);
                        targetAd.setDuration(duration);

                        if (isNew) {
                            targetAd.setSourceId(sourceId != null ? sourceId : "");
                            targetAd.addTimeOffset(startMs);
                        } else {
                            // Update first offset time
                            List<Long> offsets = targetAd.getTimeOffsetList();
                            if (offsets.isEmpty()) {
                                targetAd.addTimeOffset(startMs);
                            } else {
                                offsets.set(0, startMs);
                                StringBuilder sb = new StringBuilder();
                                for (int i = 0; i < offsets.size(); i++) {
                                    sb.append(offsets.get(i)).append(i == offsets.size() - 1 ? "" : ",");
                                }
                                targetAd.setTimeOffsets(sb.toString());
                            }
                        }

                        App.execute(() -> {
                            targetAd.save();
                            App.post(this::loadAds);
                        });

                    } catch (NumberFormatException e) {
                        Notify.show("請輸入有效的秒數");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void updateDurationHint(DialogAdEditBinding editBinding) {
        try {
            String startStr = editBinding.startInput.getText() != null ? editBinding.startInput.getText().toString().trim() : "0";
            String endStr = editBinding.endInput.getText() != null ? editBinding.endInput.getText().toString().trim() : "0";
            double startSec = Double.parseDouble(startStr);
            double endSec = Double.parseDouble(endStr);
            double duration = endSec - startSec;
            if (duration > 0) {
                editBinding.durationHint.setText(String.format(Locale.US, "廣告長度: %.1f 秒", duration));
            } else {
                editBinding.durationHint.setText("結束時間必須大於開始時間");
            }
        } catch (Exception e) {
            editBinding.durationHint.setText("");
        }
    }
}
