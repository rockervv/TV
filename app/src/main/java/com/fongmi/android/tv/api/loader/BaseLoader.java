package com.fongmi.android.tv.api.loader;

import android.text.TextUtils;

import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.bean.Live;
import com.fongmi.android.tv.bean.Site;
import com.fongmi.android.tv.utils.Task;
import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderNull;
import com.github.catvod.utils.Util;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dalvik.system.DexClassLoader;

public class BaseLoader {

    private final JarLoader jarLoader;
    private final PyLoader pyLoader;
    private final JsLoader jsLoader;
    private final Map<String, Spider> spiders;

    private BaseLoader() {
        jarLoader = new JarLoader();
        pyLoader = new PyLoader();
        jsLoader = new JsLoader();
        spiders = new ConcurrentHashMap<>();
    }

    public static BaseLoader get() {
        return Loader.INSTANCE;
    }

    private static boolean isJs(String api) {
        return api.contains(".js") || api.contains("drpy");
    }

    private static boolean isPy(String api) {
        return api.contains(".py");
    }

    private static boolean isCsp(String api) {
        return api.startsWith("csp_") || api.contains("js_");
    }

    public void clear() {
        Task.execute(() -> {
            spiders.values().forEach(Spider::destroy);
            spiders.clear();
            jarLoader.clear();
            pyLoader.clear();
            jsLoader.clear();
        });
    }

    public Spider getSpider(String key, String api, String ext, String jar) {
        if (com.github.catvod.spider.SpiderFactory.getKeys().contains(api)) {
            String spKey = api + "_" + key;
            if (spiders.containsKey(spKey)) return spiders.get(spKey);
            Spider spider = com.github.catvod.spider.SpiderFactory.get(api);
            if (spider != null) {
                try {
                    spider.init(com.fongmi.android.tv.App.get(), ext);
                    spiders.put(spKey, spider);
                    return spider;
                } catch (Throwable e) {
                    com.github.catvod.crawler.SpiderDebug.log(e);
                }
            }
            return new SpiderNull();
        }
        if (isPy(api)) return pyLoader.getSpider(key, api, ext);
        else if (isJs(api)) return jsLoader.getSpider(key, api, ext, jar);
        else if (isCsp(api)) {
            Spider spider = jarLoader.getSpider(key, api, ext, jar);
            String apiName = api.startsWith("csp_") ? api.substring(4) : api;
            String locApi = "loc_" + apiName;
            
            if (com.github.catvod.spider.SpiderFactory.getKeys().contains(locApi) || com.github.catvod.spider.SpiderFactory.getKeys().contains(apiName)) {
                Spider fallback = com.github.catvod.spider.SpiderFactory.get(locApi);
                if (fallback == null) {
                    fallback = com.github.catvod.spider.SpiderFactory.get(apiName);
                }
                if (fallback != null) {
                    try {
                        fallback.siteKey = key;
                        fallback.init(com.fongmi.android.tv.App.get(), ext);
                        if (spider == null || spider instanceof SpiderNull) {
                            return fallback;
                        } else {
                            return new com.github.catvod.crawler.FallbackSpider(spider, fallback);
                        }
                    } catch (Throwable e) {
                        com.github.catvod.crawler.SpiderDebug.log(e);
                    }
                }
            }
            return spider;
        }
        else return new SpiderNull();
    }

    public Spider getSpider(String key) {
        Site site = VodConfig.get().getSite(key);
        Live live = LiveConfig.get().getLive(key);
        if (!site.isEmpty()) return site.spider();
        if (!live.isEmpty()) return live.spider();
        return new SpiderNull();
    }

    public void setRecent(String key, String api, String jar) {
        if (isJs(api)) jsLoader.setRecent(key);
        else if (isPy(api)) pyLoader.setRecent(key);
        else if (isCsp(api)) jarLoader.setRecent(Util.md5(jar));
    }

    public Object[] proxy(Map<String, String> params) throws Exception {
        if (params.containsKey("siteKey")) return getSpider(params.get("siteKey")).proxy(params);
        if ("js".equals(params.get("do"))) return jsLoader.proxy(params);
        if ("py".equals(params.get("do"))) return pyLoader.proxy(params);
        return jarLoader.proxy(params);
    }

    public void parseJar(String jar, String json) {
        parseJar(jar, true);
    }

    public void parseJar(String jar, boolean recent) {
        if (TextUtils.isEmpty(jar)) return;
        String key = Util.md5(jar);
        jarLoader.parseJar(key, jar);
        if (recent) jarLoader.setRecent(key);
    }

    public void setFailure(String jar, Throwable e) {
        jarLoader.setFailure(jar, e);
    }

    public JarLoader getJarLoader() {
        return jarLoader;
    }

    public DexClassLoader dex(String jar) {
        return jarLoader.dex(jar);
    }

    public JSONObject jsonExt(String key, LinkedHashMap<String, String> jxs, String url) throws Throwable {
        return jarLoader.jsonExt(key, jxs, url);
    }

    public JSONObject jsonExtMix(String flag, String key, String name, LinkedHashMap<String, HashMap<String, String>> jxs, String url) throws Throwable {
        return jarLoader.jsonExtMix(flag, key, name, jxs, url);
    }

    private static class Loader {
        static volatile BaseLoader INSTANCE = new BaseLoader();
    }
}
