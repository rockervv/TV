package com.github.catvod.crawler;

import android.content.Context;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FallbackSpider extends Spider {

    private final Spider primary;
    private final Spider fallback;
    private boolean useFallback;

    public FallbackSpider(Spider primary, Spider fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override
    public void init(Context context, String extend) throws Exception {
        try {
            primary.init(context, extend);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
        }
        try {
            fallback.init(context, extend);
        } catch (Throwable e) {
            SpiderDebug.log(e);
        }
    }

    @Override
    public String homeContent(boolean filter) throws Exception {
        if (useFallback) return fallback.homeContent(filter);
        try {
            return primary.homeContent(filter);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.homeContent(filter);
        }
    }

    @Override
    public String homeVideoContent() throws Exception {
        if (useFallback) return fallback.homeVideoContent();
        try {
            return primary.homeVideoContent();
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.homeVideoContent();
        }
    }

    @Override
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception {
        if (useFallback) return fallback.categoryContent(tid, pg, filter, extend);
        try {
            return primary.categoryContent(tid, pg, filter, extend);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.categoryContent(tid, pg, filter, extend);
        }
    }

    @Override
    public String detailContent(List<String> ids) throws Exception {
        if (useFallback) return fallback.detailContent(ids);
        try {
            return primary.detailContent(ids);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.detailContent(ids);
        }
    }

    @Override
    public String searchContent(String key, boolean quick) throws Exception {
        if (useFallback) return fallback.searchContent(key, quick);
        try {
            return primary.searchContent(key, quick);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.searchContent(key, quick);
        }
    }

    @Override
    public String searchContent(String key, boolean quick, String pg) throws Exception {
        if (useFallback) return fallback.searchContent(key, quick, pg);
        try {
            return primary.searchContent(key, quick, pg);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.searchContent(key, quick, pg);
        }
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        if (useFallback) return fallback.playerContent(flag, id, vipFlags);
        try {
            return primary.playerContent(flag, id, vipFlags);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.playerContent(flag, id, vipFlags);
        }
    }

    @Override
    public String liveContent(String url) throws Exception {
        if (useFallback) return fallback.liveContent(url);
        try {
            return primary.liveContent(url);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.liveContent(url);
        }
    }

    @Override
    public boolean manualVideoCheck() throws Exception {
        if (useFallback) return fallback.manualVideoCheck();
        try {
            return primary.manualVideoCheck();
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.manualVideoCheck();
        }
    }

    @Override
    public boolean isVideoFormat(String url) throws Exception {
        if (useFallback) return fallback.isVideoFormat(url);
        try {
            return primary.isVideoFormat(url);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.isVideoFormat(url);
        }
    }

    @Override
    public Object[] proxy(Map<String, String> params) throws Exception {
        if (useFallback) return fallback.proxy(params);
        try {
            return primary.proxy(params);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.proxy(params);
        }
    }

    @Override
    public String action(String action) throws Exception {
        if (useFallback) return fallback.action(action);
        try {
            return primary.action(action);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            useFallback = true;
            return fallback.action(action);
        }
    }

    @Override
    public void destroy() {
        try { primary.destroy(); } catch (Throwable ignored) {}
        try { fallback.destroy(); } catch (Throwable ignored) {}
    }
}
