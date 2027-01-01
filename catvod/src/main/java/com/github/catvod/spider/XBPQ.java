package com.github.catvod.spider;

import android.content.Context;
import android.text.TextUtils;
import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderDebug;
import com.github.catvod.net.OkHttp;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class XBPQ extends Spider {

    protected JSONObject ext;
    private Context context;
    private XBPQPlay player;

    private String homeUrl = "";
    private String cateUrl = "";
    private String siteKey = "";
    private String flags = "";
    private boolean picProxy;
    private boolean debug;
    private boolean epiReverse;
    private int threadCount = 3;

    private String baseHost = "";

    @Override
    public void init(Context context, String extend) throws Exception {
        super.init(context, extend);
        this.context = context;
        try {
            if (extend != null) {
                if (extend.startsWith("http")) {
                    if (extend.contains("{cateId}")) {
                        this.ext = new JSONObject();
                        this.ext.put("分类url", extend);
                    } else {
                        String json = OkHttp.string(extend);
                        this.ext = new JSONObject(json);
                    }
                } else if (extend.startsWith("{")) {
                    this.ext = new JSONObject(extend);
                } else {
                    this.ext = new JSONObject();
                    String decoded = extend.replace("\\,", "逗号");
                    for (String item : decoded.split(",")) {
                        String[] split = item.split(":");
                        if (split.length > 1) {
                            this.ext.put(split[0].trim(), split[1].replace("逗号", ",").trim());
                        }
                    }
                }
                loadRule();
                this.player = new XBPQPlay();
                this.player.init(context, extend);
            }
        } catch (Exception e) {
            SpiderDebug.log(e);
        }
    }

    private void loadRule() {
        homeUrl = getRule("主页url", "首页推荐链接", "网站地址", "url", "homeUrl", "");
        if (homeUrl.isEmpty()) {
            String temp = getRule("分类url", "分类链接", "分类页", "class_url", "cateUrl", "搜索url", "搜索链接", "");
            if (!temp.isEmpty() && temp.startsWith("http")) {
                homeUrl = temp.replaceAll(".*(https?://[^/]+)/.*", "$1");
            }
        }
        
        if (!homeUrl.isEmpty()) {
            try {
                baseHost = homeUrl.replaceAll(".*(https?://[^/]+)/.*", "$1");
                siteKey = baseHost.split("://")[1].split("/")[0].replace(".", "_");
            } catch (Exception ignored) {}
        }

        cateUrl = getRule("分类url", "分类链接", "分类页", "class_url", "cateUrl", "");
        if (cateUrl.contains(";;")) {
            String[] split = cateUrl.split(";;");
            if (split.length > 1) flags = split[1];
            cateUrl = split[0];
        }

        picProxy = "1".equals(getRule("图片代理", "图片是否需要代理", "PicNeedProxy", "0")) || "是".equals(getRule("图片代理", "图片是否需要代理", "PicNeedProxy", "0")) || flags.contains("t");
        debug = "1".equals(getRule("调试", "debug", "")) || flags.contains("T");
        epiReverse = "1".equals(getRule("倒序", "倒序播放", "是否反转选集序列", "epi_reverse", "0")) || "是".equals(getRule("倒序", "倒序播放", "是否反转选集序列", "epi_reverse", "0")) || (flags.contains("d") && !flags.contains("d0"));
        
        if (flags.contains("o")) {
            Matcher m = Pattern.compile("o(\\d+)").matcher(flags);
            if (m.find()) threadCount = Integer.parseInt(m.group(1));
        }
    }

    private String getStr(String key, String defaultValue) {
        if (ext == null) return defaultValue;
        String val = ext.optString(key, "");
        if (val.isEmpty()) return defaultValue;
        return val;
    }

    private String getRule(String... keys) {
        String defaultValue = keys[keys.length - 1];
        for (int i = 0; i < keys.length - 1; i++) {
            String val = getStr(keys[i], "");
            if (!val.isEmpty()) return val;
        }
        return defaultValue;
    }

    private String fixUrl(String url) {
        if (url.isEmpty()) return "";
        if (url.startsWith("//")) return "http:" + url;
        if (url.startsWith("/")) return baseHost + url;
        if (!url.startsWith("http")) return baseHost + "/" + url;
        return url;
    }

    private String parse(String html, String rule) {
        ArrayList<String> results = parseList(html, rule);
        return results.isEmpty() ? "" : results.get(0);
    }

    private ArrayList<String> parseList(String html, String rule) {
        ArrayList<String> list = new ArrayList<>();
        if (TextUtils.isEmpty(rule) || "空".equals(rule)) {
            list.add(html);
            return list;
        }
        
        if (rule.contains("+")) {
            String[] rules = rule.split("\\+");
            StringBuilder sb = new StringBuilder();
            for (String r : rules) {
                if (r.startsWith("url:")) {
                    sb.append(r.substring(4));
                } else {
                    sb.append(parse(html, r));
                }
            }
            list.add(sb.toString());
            return list;
        }

        return parseSub(html, rule);
    }

    private ArrayList<String> parseSub(String html, String rule) {
        ArrayList<String> list = new ArrayList<>();
        if (TextUtils.isEmpty(rule)) {
            list.add(html);
            return list;
        }

        String r = rule;
        if (r.contains("$$")) {
            String[] split = r.split("\\$\\$");
            String blockRule = split[0];
            String itemRule = split.length > 1 ? split[1] : "";
            
            String block = parse(html, blockRule);
            if (itemRule.isEmpty()) {
                list.add(block);
            } else {
                return parseSub(block, itemRule);
            }
            return list;
        }

        if (r.contains("&&")) {
            String[] split = r.split("&&");
            String start = split[0];
            String end = split.length > 1 ? split[1] : "";
            
            int startIndex = 0;
            if (!start.isEmpty()) {
                if (start.startsWith("[") && start.endsWith("]")) {
                    startIndex = Integer.parseInt(start.substring(1, start.length() - 1));
                    if (startIndex < 0) startIndex = html.length() + startIndex;
                } else {
                    startIndex = html.indexOf(start);
                    if (startIndex == -1) return list;
                    startIndex += start.length();
                }
            }
            
            int endIndex = html.length();
            if (!end.isEmpty()) {
                if (end.startsWith("[") && end.endsWith("]")) {
                    endIndex = Integer.parseInt(end.substring(1, end.length() - 1));
                    if (endIndex < 0) endIndex = html.length() + endIndex;
                } else {
                    endIndex = html.indexOf(end, startIndex);
                    if (endIndex == -1) endIndex = html.length();
                }
            }
            
            if (startIndex < endIndex) {
                html = html.substring(startIndex, endIndex);
            } else {
                return list;
            }
        }
        
        if (r.contains("替换")) {
            html = replace(html, r);
        }
        
        list.add(html);
        return list;
    }

    private String replace(String text, String rule) {
        String r = rule.replace("替换", "");
        String[] split = r.split("#");
        for (String s : split) {
            if (s.contains(">>")) {
                String[] rs = s.split(">>");
                String from = rs[0];
                String to = rs.length > 1 ? rs[1] : "";
                if (to.equals("空")) to = "";
                
                if (from.contains("*")) {
                    text = text.replaceAll(from.replace("*", "[\\S\\s]*?"), to);
                } else {
                    text = text.replace(from, to);
                }
            }
        }
        return text;
    }

    @Override
    public String homeContent(boolean filter) throws Exception {
        try {
            JSONObject result = new JSONObject();
            JSONArray classes = new JSONArray();

            String classStr = getRule("分类", "分类名称", "class_name", "");
            String valueStr = getRule("分类值", "class_value", "");
            
            if (classStr.isEmpty()) {
                classStr = "全部";
                valueStr = "全部";
            }

            String[] names = classStr.split("&");
            String[] values = valueStr.split("&");

            for (int i = 0; i < names.length; i++) {
                JSONObject cls = new JSONObject();
                cls.put("type_name", names[i]);
                cls.put("type_id", values.length > i ? values[i] : names[i]);
                classes.put(cls);
            }
            result.put("class", classes);
            return result.toString();
        } catch (Exception e) {
            SpiderDebug.log(e);
        }
        return "";
    }

    @Override
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception {
        try {
            String url = cateUrl.replace("{cateId}", tid).replace("{catePg}", pg);
            String html = OkHttp.string(url);
            if (html.isEmpty()) return "";

            JSONObject result = new JSONObject();
            JSONArray list = new JSONArray();

            ArrayList<String> items = parseList(html, getRule("数组", "列表", "list", ""));
            String imgRule = getRule("图片", "pic", "");
            String titleRule = getRule("标题", "title", "");
            String remarkRule = getRule("副标题", "remark", "");
            String linkRule = getRule("链接", "link", "");

            for (String item : items) {
                JSONObject vod = new JSONObject();
                vod.put("vod_id", parse(item, linkRule));
                vod.put("vod_name", parse(item, titleRule));
                vod.put("vod_pic", fixUrl(parse(item, imgRule)));
                vod.put("vod_remarks", parse(item, remarkRule));
                list.put(vod);
            }

            result.put("page", pg);
            result.put("list", list);
            return result.toString();
        } catch (Exception e) {
            SpiderDebug.log(e);
        }
        return "";
    }

    @Override
    public String detailContent(List<String> ids) throws Exception {
        try {
            String url = fixUrl(ids.get(0));
            String html = OkHttp.string(url);
            if (html.isEmpty()) return "";

            JSONObject result = new JSONObject();
            JSONObject vod = new JSONObject();

            vod.put("vod_id", ids.get(0));
            vod.put("vod_name", parse(html, getRule("标题", "title", "")));
            vod.put("vod_pic", fixUrl(parse(html, getRule("图片", "pic", ""))));
            vod.put("type_name", parse(html, getRule("类型", "type", "")));
            vod.put("vod_year", parse(html, getRule("年份", "year", "")));
            vod.put("vod_area", parse(html, getRule("地区", "area", "")));
            vod.put("vod_director", parse(html, getRule("导演", "director", "")));
            vod.put("vod_actor", parse(html, getRule("主演", "actor", "")));
            vod.put("vod_content", parse(html, getRule("简介", "content", "")));

            ArrayList<String> playLists = parseList(html, getRule("播放数组", "播放列表", ""));
            StringBuilder playFlags = new StringBuilder();
            StringBuilder playUrls = new StringBuilder();

            for (int i = 0; i < playLists.size(); i++) {
                String flag = parse(playLists.get(i), getRule("播放标题", "线路", ""));
                if (flag.isEmpty()) flag = "线路" + (i + 1);
                if (i > 0) {
                    playFlags.append("$$$");
                    playUrls.append("$$$");
                }
                playFlags.append(flag);

                ArrayList<String> episodes = parseList(playLists.get(i), getRule("播放链接", "线路链接", ""));
                for (int j = 0; j < episodes.size(); j++) {
                    if (j > 0) playUrls.append("#");
                    playUrls.append(episodes.get(j));
                }
            }

            vod.put("vod_play_from", playFlags.toString());
            vod.put("vod_play_url", playUrls.toString());
            result.put("list", new JSONArray().put(vod));
            return result.toString();
        } catch (Exception e) {
            SpiderDebug.log(e);
        }
        return "";
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        return player.playerContent(flag, id, vipFlags);
    }

    @Override
    public String searchContent(String key, boolean quick) throws Exception {
        return searchContent(key, quick, "1");
    }

    @Override
    public String searchContent(String key, boolean quick, String pg) throws Exception {
        try {
            String searchUrlRule = getRule("搜索url", "搜索链接", "");
            if (searchUrlRule.isEmpty()) return "";
            
            String url = searchUrlRule.replace("{wd}", key).replace("{pg}", pg);
            String html = OkHttp.string(url);
            if (html.isEmpty()) return "";

            JSONObject result = new JSONObject();
            JSONArray list = new JSONArray();

            ArrayList<String> items = parseList(html, getRule("搜索数组", "搜索列表", "数组", "列表", ""));
            for (String item : items) {
                JSONObject vod = new JSONObject();
                vod.put("vod_id", parse(item, getRule("搜索链接", "搜索link", "链接", "link", "")));
                vod.put("vod_name", parse(item, getRule("搜索标题", "搜索title", "标题", "title", "")));
                vod.put("vod_pic", fixUrl(parse(item, getRule("搜索图片", "搜索pic", "图片", "pic", ""))));
                vod.put("vod_remarks", parse(item, getRule("搜索副标题", "搜索remark", "副标题", "remark", "")));
                list.put(vod);
            }

            result.put("page", pg);
            result.put("list", list);
            return result.toString();
        } catch (Exception e) {
            SpiderDebug.log(e);
        }
        return "";
    }

    @Override
    public Object[] proxy(Map<String, String> params) throws Exception {
        if ("pic".equals(params.get("do"))) {
            return loadPic(params);
        }
        return null;
    }

    public static Object[] loadPic(Map<String, String> params) {
        try {
            String pic = params.get("pic");
            String site = params.get("site");
            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/94.0.4606.54 Safari/537.36");
            headers.put("Referer", site);
            Response response = OkHttp.newCall(pic, headers).execute();
            String mime = (response.body() != null && response.body().contentType() != null) ? response.body().contentType().toString() : "image/jpeg";
            return new Object[]{response.code(), mime, response.body() != null ? response.body().byteStream() : null};
        } catch (Exception e) {
            return null;
        }
    }
}
