package com.github.catvod.spider;

import android.content.Context;
import com.github.catvod.crawler.Spider;
import org.json.JSONObject;
import java.util.List;

public class XBPQPlay extends Spider {

    @Override
    public void init(Context context, String extend) throws Exception {
        super.init(context, extend);
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        try {
            JSONObject result = new JSONObject();
            if (flag.equals("直连")) {
                result.put("parse", 0);
                result.put("url", id);
            } else if (flag.equals("解析")) {
                result.put("parse", 1);
                result.put("jx", 1);
                result.put("url", id);
            } else {
                result.put("parse", 1);
                result.put("url", id);
            }
            return result.toString();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "";
    }
}
