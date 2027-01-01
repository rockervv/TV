package com.github.catvod.spider;

import android.content.Context;
import android.text.TextUtils;

import com.github.catvod.bean.Class;
import com.github.catvod.bean.Result;
import com.github.catvod.bean.Vod;
import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderDebug;
import com.github.catvod.net.OkHttp;

import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class loc_iMaple extends Spider {

    private String siteUrl = "https://imaple.tv";

    private Map<String, String> getHeaders() {
        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
        headers.put("Referer", siteUrl + "/");
        return headers;
    }

    @Override
    public void init(Context context, String extend) throws Exception {
        super.init(context, extend);
        if (!TextUtils.isEmpty(extend) && extend.startsWith("http")) {
            this.siteUrl = extend;
        }
    }

    @Override
    public String homeContent(boolean filter) throws Exception {
        List<Class> classes = new ArrayList<>();
        classes.add(new Class("series", "劇集"));
        classes.add(new Class("series?area=cn", "陸劇"));
        classes.add(new Class("series?area=kr", "韓劇"));
        classes.add(new Class("series?area=tw", "台劇"));
        classes.add(new Class("series?area=jp", "日劇"));
        classes.add(new Class("series?area=hk", "港劇"));
        classes.add(new Class("series?area=west", "美劇"));
        classes.add(new Class("series?area=th", "泰劇"));
        classes.add(new Class("movie", "電影"));
        classes.add(new Class("variety", "綜藝"));
        classes.add(new Class("anime", "動漫"));
        classes.add(new Class("short", "短劇"));
        classes.add(new Class("doc", "紀錄片"));
        classes.add(new Class("sports", "體育"));

        SpiderDebug.log(">>> [iMaple Jar] homeContent START: " + siteUrl);
        String html = OkHttp.string(siteUrl + "/", getHeaders());
        List<Vod> list = new ArrayList<>();
        if (!TextUtils.isEmpty(html)) {
            Document doc = Jsoup.parse(html);
            Elements cards = doc.select("a[href*=/title/], a.site-card");
            Set<String> parsedIds = new HashSet<>();
            for (Element card : cards) {
                Vod vod = parseVod(card);
                if (vod != null && !parsedIds.contains(vod.getVodId())) {
                    parsedIds.add(vod.getVodId());
                    list.add(vod);
                }
            }
        }

        SpiderDebug.log(">>> [iMaple Jar] homeContent END, vod list size: " + list.size());
        return Result.get().classes(classes).vod(list).string();
    }

    @Override
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception {
        if (TextUtils.isEmpty(pg)) pg = "1";
        String area = extend != null ? extend.get("area") : "";

        String url;
        if (tid.contains("?")) {
            url = siteUrl + "/" + tid + "&pg=" + pg;
        } else if (!TextUtils.isEmpty(area)) {
            url = siteUrl + "/" + tid + "?area=" + area + "&pg=" + pg;
        } else {
            url = siteUrl + "/" + tid + "?pg=" + pg;
        }

        String html = OkHttp.string(url, getHeaders());
        if (TextUtils.isEmpty(html)) return "";

        Document doc = Jsoup.parse(html);
        Elements cards = doc.select("a[href*=/title/], a.site-card");
        List<Vod> list = new ArrayList<>();
        Set<String> parsedIds = new HashSet<>();

        for (Element card : cards) {
            Vod vod = parseVod(card);
            if (vod != null && !parsedIds.contains(vod.getVodId())) {
                parsedIds.add(vod.getVodId());
                list.add(vod);
            }
        }

        return Result.string(list);
    }

    @Override
    public String detailContent(List<String> ids) throws Exception {
        if (ids == null || ids.isEmpty()) return "";
        String id = ids.get(0);
        String url = siteUrl + "/play/" + id + "/1";
        String html = OkHttp.string(url, getHeaders());

        if (TextUtils.isEmpty(html)) {
            return "";
        }

        String cleanHtml = html.replace("\\\"", "\"").replace("\\\\", "\\");
        int start = cleanHtml.indexOf("\"detail\":{");
        if (start != -1) {
            int jsonStart = start + "\"detail\":".length();
            int jsonEnd = findMatchingBrace(cleanHtml, jsonStart);
            if (jsonEnd != -1) {
                String detailJsonStr = cleanHtml.substring(jsonStart, jsonEnd + 1);
                JSONObject detail = new JSONObject(detailJsonStr);

                Vod vod = new Vod();
                vod.setVodId(id);
                vod.setVodName(detail.optString("name"));
                vod.setVodPic(fixPic(detail.optString("pic")));
                vod.setVodYear(detail.optString("year"));
                vod.setTypeName(detail.optString("typeName"));
                vod.setVodContent(detail.optString("content"));
                vod.setVodActor(detail.optString("actor"));
                vod.setVodDirector(detail.optString("director"));
                vod.setVodArea(detail.optString("area"));
                vod.setVodRemarks(detail.optString("remarks"));

                JSONArray playGroups = detail.optJSONArray("playGroups");
                List<String> playFromList = new ArrayList<>();
                List<String> playUrlList = new ArrayList<>();

                if (playGroups != null) {
                    for (int i = 0; i < playGroups.length(); i++) {
                        JSONObject group = playGroups.getJSONObject(i);
                        String groupName = group.optString("from", group.optString("sourceLabel", "線路 " + (i + 1)));
                        JSONArray episodes = group.optJSONArray("episodes");
                        if (episodes == null || episodes.length() == 0) continue;

                        List<String> epUrls = new ArrayList<>();
                        for (int j = 0; j < episodes.length(); j++) {
                            if (episodes.isNull(j)) continue;
                            JSONObject ep = episodes.optJSONObject(j);
                            if (ep == null) continue;
                            String epName = ep.optString("name", "第" + (j + 1) + "集");
                            String epUrl = ep.optString("url");
                            if (!TextUtils.isEmpty(epUrl)) {
                                epUrls.add(epName + "$" + epUrl);
                            }
                        }
                        if (!epUrls.isEmpty()) {
                            playFromList.add(groupName);
                            playUrlList.add(TextUtils.join("#", epUrls));
                        }
                    }
                }

                vod.setVodPlayFrom(TextUtils.join("$$$", playFromList));
                vod.setVodPlayUrl(TextUtils.join("$$$", playUrlList));

                return Result.string(Collections.singletonList(vod));
            }
        }

        return "";
    }

    @Override
    public String searchContent(String key, boolean quick) throws Exception {
        return searchContent(key, quick, "1");
    }

    @Override
    public String searchContent(String key, boolean quick, String pg) throws Exception {
        if (TextUtils.isEmpty(pg)) pg = "1";
        String url = siteUrl + "/search?wd=" + URLEncoder.encode(key, "UTF-8") + "&pg=" + pg;
        String html = OkHttp.string(url, getHeaders());
        if (TextUtils.isEmpty(html)) return "";

        Document doc = Jsoup.parse(html);
        Elements cards = doc.select("a[href*=/title/], a.site-card");
        List<Vod> list = new ArrayList<>();
        Set<String> parsedIds = new HashSet<>();

        for (Element card : cards) {
            Vod vod = parseVod(card);
            if (vod != null && !parsedIds.contains(vod.getVodId())) {
                parsedIds.add(vod.getVodId());
                list.add(vod);
            }
        }

        return Result.string(list);
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        return Result.get().url(id).header(getHeaders()).string();
    }

    private Vod parseVod(Element el) {
        String href = el.attr("href");
        if (TextUtils.isEmpty(href) || !href.contains("/title/")) return null;

        String id = href.substring(href.indexOf("/title/") + 7);
        if (id.contains("/")) {
            id = id.substring(0, id.indexOf("/"));
        }
        if (id.contains("?")) {
            id = id.substring(0, id.indexOf("?"));
        }
        if (TextUtils.isEmpty(id)) return null;

        Element h3 = el.selectFirst("h3");
        Element img = el.selectFirst("img");

        String name = "";
        if (h3 != null) {
            name = h3.text().trim();
        } else if (img != null) {
            name = img.attr("alt").trim();
        }
        if (TextUtils.isEmpty(name)) return null;

        String pic = "";
        if (img != null) {
            pic = img.hasAttr("src") ? img.attr("src") : img.attr("data-src");
            if (TextUtils.isEmpty(pic)) {
                pic = img.attr("srcSet");
            }
        }
        pic = fixPic(pic);

        Element ep = el.selectFirst(".site-card-episode, .site-card-meta, .site-card-score");
        String remark = ep != null ? ep.text().trim() : "";

        return new Vod(id, name, pic, remark);
    }

    private String fixPic(String pic) {
        if (TextUtils.isEmpty(pic)) return "";
        if (pic.contains(" ")) {
            pic = pic.split(" ")[0];
        }
        if (pic.startsWith("//")) {
            return "https:" + pic;
        } else if (pic.startsWith("/")) {
            return siteUrl + pic;
        }
        return pic;
    }

    private int findMatchingBrace(String str, int startIndex) {
        int depth = 0;
        boolean inString = false;
        boolean isEscaped = false;
        for (int i = startIndex; i < str.length(); i++) {
            char c = str.charAt(i);
            if (isEscaped) {
                isEscaped = false;
                continue;
            }
            if (c == '\\') {
                isEscaped = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                continue;
            }
            if (!inString) {
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) return i;
                }
            }
        }
        return -1;
    }
}
