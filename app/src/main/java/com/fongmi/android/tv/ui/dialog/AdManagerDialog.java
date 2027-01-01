package com.fongmi.android.tv.ui.dialog;

import android.content.DialogInterface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.bean.Ad;
import com.fongmi.android.tv.databinding.DialogAdEditBinding;
import com.fongmi.android.tv.databinding.DialogAdManagerBinding;
import com.fongmi.android.tv.player.util.AdAudioDetector;
import com.fongmi.android.tv.ui.adapter.AdAdapter;
import com.fongmi.android.tv.ui.custom.SpaceItemDecoration;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.Util;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;
import java.util.Locale;

/**
 * 廣告管理介面：VOD 播放時長按「標記廣告」進入。
 * 名稱一律自動編號（廣告1、廣告2、廣告3…），使用者只需要調整開始 / 結束秒數，
 * 並可在此新增、刪除、調整已加入的標記區間。
 */
public final class AdManagerDialog extends BaseBottomSheetDialog implements AdAdapter.OnClickListener {

    private static final long DEFAULT_DURATION_MS = 15_000;

    private AdAdapter adapter;
    private DialogAdManagerBinding binding;
    private String sourceId;
    private long positionMs;
    private long durationMs;

    public static AdManagerDialog create() {
        return new AdManagerDialog();
    }

    public AdManagerDialog sourceId(String sourceId) {
        this.sourceId = sourceId;
        return this;
    }

    /** 目前播放位置，新增標記時以此為開始秒數預設值。 */
    public AdManagerDialog position(long positionMs) {
        this.positionMs = Math.max(0, positionMs);
        return this;
    }

    /** 影片總長度，用來限制結束秒數不超過片長。 */
    public AdManagerDialog duration(long durationMs) {
        this.durationMs = Math.max(0, durationMs);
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
        binding.recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recycler.setAdapter(adapter = new AdAdapter(this));
        binding.recycler.addItemDecoration(new SpaceItemDecoration(1, 16));
        binding.add.setOnClickListener(v -> showEditDialog(null));
        binding.emptyAdd.setOnClickListener(v -> showEditDialog(null));
        loadAds();
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        // 管理介面中的新增 / 刪除 / 調整要立刻反映到播放跳過邏輯
        AdAudioDetector.get().refreshCache();
    }

    private void loadAds() {
        App.execute(() -> {
            List<Ad> items = (sourceId == null || sourceId.isEmpty()) ? Ad.getAll() : Ad.get(sourceId);
            Ad.sortByOffset(items);
            // 依區間順序重新編號廣告1、廣告2…，有變更才寫回
            for (Ad changed : Ad.renumber(items)) changed.save();
            App.post(() -> {
                if (binding == null) return;
                adapter.addAll(items);
                binding.empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                binding.recycler.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
                if (!items.isEmpty()) binding.recycler.post(() -> binding.recycler.requestFocus());
            });
        });
    }

    @Override
    public void onEdit(Ad item) {
        showEditDialog(item);
    }

    @Override
    public void onDelete(Ad item) {
        int index = adapter.getItems().indexOf(item);
        String name = Ad.autoName(Math.max(0, index));
        new AlertDialog.Builder(requireContext())
                .setTitle("刪除" + name + "？")
                .setMessage("刪除後其餘廣告會自動重新編號。")
                .setPositiveButton("刪除", (dialog, which) -> App.execute(() -> {
                    item.delete();
                    App.post(this::loadAds);
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    private void showEditDialog(@Nullable Ad ad) {
        boolean isNew = (ad == null);
        Ad targetAd = isNew ? new Ad() : ad;

        DialogAdEditBinding editBinding = DialogAdEditBinding.inflate(LayoutInflater.from(requireContext()));
        if (isNew) {
            // 不需要輸入名稱，儲存後依區間順序自動編號
            editBinding.title.setText("新增廣告");
            long startMs = positionMs;
            long endMs = startMs + DEFAULT_DURATION_MS;
            if (durationMs > 0) endMs = Math.min(endMs, durationMs);
            if (endMs <= startMs) endMs = startMs + 1000;
            editBinding.startInput.setText(formatSeconds(startMs));
            editBinding.endInput.setText(formatSeconds(endMs));
        } else {
            int index = adapter.getItems().indexOf(targetAd);
            editBinding.title.setText("調整" + Ad.autoName(Math.max(0, index)));
            long startMs = targetAd.getFirstOffset() == Long.MAX_VALUE ? 0 : targetAd.getFirstOffset();
            long endMs = startMs + Math.max(1000, targetAd.getDuration());
            editBinding.startInput.setText(formatSeconds(startMs));
            editBinding.endInput.setText(formatSeconds(endMs));
        }

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateDurationHint(editBinding);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };
        editBinding.startInput.addTextChangedListener(watcher);
        editBinding.endInput.addTextChangedListener(watcher);

        // TV 遙控器友善的秒數步進，不必打字
        bindStep(editBinding.startMinus5, editBinding.startInput, -5);
        bindStep(editBinding.startMinus1, editBinding.startInput, -1);
        bindStep(editBinding.startPlus1, editBinding.startInput, 1);
        bindStep(editBinding.startPlus5, editBinding.startInput, 5);
        bindStep(editBinding.endMinus5, editBinding.endInput, -5);
        bindStep(editBinding.endMinus1, editBinding.endInput, -1);
        bindStep(editBinding.endPlus1, editBinding.endInput, 1);
        bindStep(editBinding.endPlus5, editBinding.endInput, 5);
        updateDurationHint(editBinding);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(editBinding.getRoot())
                .setPositiveButton("儲存", null)
                .setNegativeButton("取消", null)
                .create();
        dialog.setOnShowListener(d -> {
            Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setOnClickListener(v -> {
                if (saveEdit(targetAd, isNew, editBinding)) dialog.dismiss();
            });
            editBinding.startPlus1.requestFocus();
        });
        dialog.show();
    }

    private boolean saveEdit(Ad targetAd, boolean isNew, DialogAdEditBinding editBinding) {
        double startSec;
        double endSec;
        try {
            startSec = parseSeconds(editBinding.startInput);
            endSec = parseSeconds(editBinding.endInput);
        } catch (NumberFormatException e) {
            Notify.show("請輸入有效的秒數");
            return false;
        }
        long startMs = Math.round(startSec * 1000);
        long endMs = Math.round(endSec * 1000);
        if (startMs < 0) {
            Notify.show("開始時間不能小於 0 秒");
            return false;
        }
        if (endMs <= startMs) {
            Notify.show("結束時間必須大於開始時間");
            return false;
        }
        if (durationMs > 0 && endMs > durationMs) {
            Notify.show("結束時間不能超過影片長度 " + Util.timeMs(durationMs));
            return false;
        }
        Ad overlap = findOverlap(targetAd, startMs, endMs);
        if (overlap != null) {
            int index = adapter.getItems().indexOf(overlap);
            Notify.show("區間與" + Ad.autoName(Math.max(0, index)) + "重疊，請調整秒數");
            return false;
        }

        targetAd.setDuration(endMs - startMs);
        if (isNew) {
            targetAd.setSourceId(sourceId != null ? sourceId : "");
            targetAd.setAdName(Ad.nextAutoName(adapter.getItems()));
            targetAd.setTimeOffsets(null);
            targetAd.addTimeOffset(startMs);
        } else {
            List<Long> offsets = targetAd.getTimeOffsetList();
            if (offsets.isEmpty()) offsets.add(startMs);
            else offsets.set(0, startMs);
            targetAd.setTimeOffsetList(offsets);
        }
        App.execute(() -> {
            targetAd.save();
            App.post(this::loadAds);
        });
        return true;
    }

    @Nullable
    private Ad findOverlap(Ad targetAd, long startMs, long endMs) {
        for (Ad item : adapter.getItems()) {
            if (item == targetAd) continue;
            if (item.getId() != null && item.getId().equals(targetAd.getId())) continue;
            for (Long offset : item.getTimeOffsetList()) {
                long otherStart = offset;
                long otherEnd = offset + Math.max(0, item.getDuration());
                if (startMs < otherEnd && otherStart < endMs) return item;
            }
        }
        return null;
    }

    private void bindStep(View button, TextInputEditText input, int deltaSeconds) {
        button.setOnClickListener(v -> {
            double value;
            try {
                value = parseSeconds(input);
            } catch (NumberFormatException e) {
                value = 0;
            }
            value = Math.max(0, value + deltaSeconds);
            if (durationMs > 0) value = Math.min(value, durationMs / 1000.0);
            input.setText(formatSeconds(Math.round(value * 1000)));
        });
    }

    private double parseSeconds(TextInputEditText input) {
        String text = input.getText() != null ? input.getText().toString().trim() : "";
        if (text.isEmpty()) throw new NumberFormatException("empty");
        return Double.parseDouble(text);
    }

    private String formatSeconds(long ms) {
        return String.format(Locale.US, "%.1f", ms / 1000.0f);
    }

    private void updateDurationHint(DialogAdEditBinding editBinding) {
        try {
            double duration = parseSeconds(editBinding.endInput) - parseSeconds(editBinding.startInput);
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
