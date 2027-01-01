package com.fongmi.android.tv.bean;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.fongmi.android.tv.db.AppDatabase;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Entity
public class Ad {

    @PrimaryKey(autoGenerate = true)
    @SerializedName("id")
    private Long id;
    @SerializedName("fingerprint")
    private String fingerprint;
    @SerializedName("sourceId")
    private String sourceId;
    @SerializedName("seriesName")
    private String seriesName;
    @SerializedName("adName")
    private String adName;
    @SerializedName("urlPatterns")
    private String urlPatterns;
    @SerializedName("segmentDurations")
    private String segmentDurations;
    @SerializedName("timeOffsets")
    private String timeOffsets;
    @SerializedName("tsCount")
    private int tsCount;
    @SerializedName("duration")
    private long duration;
    @SerializedName("hitCount")
    private int hitCount;
    @SerializedName("lastHitTime")
    private long lastHitTime;

    public Ad() {
    }

    public static List<Ad> get(String sourceId) {
        return AppDatabase.get().getAdDao().findBySourceId(sourceId);
    }

    public static List<Ad> getAll() {
        return AppDatabase.get().getAdDao().findAll();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        this.fingerprint = fingerprint;
    }

    public String getSourceId() {
        return sourceId;
    }

    public void setSourceId(String sourceId) {
        this.sourceId = sourceId;
    }

    public String getSeriesName() {
        return seriesName;
    }

    public void setSeriesName(String seriesName) {
        this.seriesName = seriesName;
    }

    public String getAdName() {
        return adName;
    }

    public void setAdName(String adName) {
        this.adName = adName;
    }

    public String getUrlPatterns() {
        return urlPatterns;
    }

    public void setUrlPatterns(String urlPatterns) {
        this.urlPatterns = urlPatterns;
    }

    public String getSegmentDurations() {
        return segmentDurations;
    }

    public void setSegmentDurations(String segmentDurations) {
        this.segmentDurations = segmentDurations;
    }

    public String getTimeOffsets() {
        return timeOffsets;
    }

    public void setTimeOffsets(String timeOffsets) {
        this.timeOffsets = timeOffsets;
    }

    public int getTsCount() {
        return tsCount;
    }

    public void setTsCount(int tsCount) {
        this.tsCount = tsCount;
    }

    public long getDuration() {
        return duration;
    }

    public void setDuration(long duration) {
        this.duration = duration;
    }

    public List<Long> getTimeOffsetList() {
        List<Long> items = new ArrayList<>();
        if (timeOffsets == null || timeOffsets.isEmpty()) return items;
        for (String s : timeOffsets.split(",")) try { items.add(Long.parseLong(s)); } catch (Exception ignored) {}
        return items;
    }

    public void addTimeOffset(long offset) {
        List<Long> list = getTimeOffsetList();
        if (!list.contains(offset)) {
            list.add(offset);
            setTimeOffsetList(list);
        }
    }

    public void setTimeOffsetList(List<Long> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) sb.append(list.get(i)).append(i == list.size() - 1 ? "" : ",");
        this.timeOffsets = sb.toString();
    }

    public long getFirstOffset() {
        List<Long> list = getTimeOffsetList();
        return list.isEmpty() ? Long.MAX_VALUE : list.get(0);
    }

    /** 自動命名：廣告1、廣告2、廣告3…，使用者不需要輸入名稱。 */
    public static String autoName(int index) {
        return "廣告" + (index + 1);
    }

    /** 下一個流水號名稱，避免與既有「廣告N」重複。 */
    public static String nextAutoName(List<Ad> items) {
        int max = 0;
        if (items != null) {
            for (Ad item : items) {
                String name = item.getAdName();
                if (name == null) continue;
                String trimmed = name.trim().replace(" ", "");
                if (!trimmed.startsWith("廣告")) continue;
                try {
                    max = Math.max(max, Integer.parseInt(trimmed.substring(2)));
                } catch (Exception ignored) {
                }
            }
        }
        return autoName(Math.max(max, items == null ? 0 : items.size()));
    }

    /** 依標記區間開始時間排序，讓流水號與時間順序一致。 */
    public static void sortByOffset(List<Ad> items) {
        if (items == null) return;
        items.sort(Comparator.comparingLong(Ad::getFirstOffset)
                .thenComparing(item -> item.getId() == null ? Long.MAX_VALUE : item.getId()));
    }

    /**
     * 依目前順序重新編號為廣告1、廣告2、廣告3…。
     * 回傳名稱有變更、需要寫回資料庫的項目。
     */
    public static List<Ad> renumber(List<Ad> items) {
        List<Ad> changed = new ArrayList<>();
        if (items == null) return changed;
        for (int i = 0; i < items.size(); i++) {
            Ad item = items.get(i);
            String name = autoName(i);
            if (!name.equals(item.getAdName())) {
                item.setAdName(name);
                changed.add(item);
            }
        }
        return changed;
    }

    public int getHitCount() {
        return hitCount;
    }

    public void setHitCount(int hitCount) {
        this.hitCount = hitCount;
    }

    public long getLastHitTime() {
        return lastHitTime;
    }

    public void setLastHitTime(long lastHitTime) {
        this.lastHitTime = lastHitTime;
    }

    public void save() {
        AppDatabase.get().getAdDao().insertOrUpdate(this);
    }

    public void delete() {
        AppDatabase.get().getAdDao().delete(getId());
    }
}
