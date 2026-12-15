package org.lingua.reader;

import org.json.*;
import org.jsoup.Jsoup;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Read-only exact headword lookup on English Wiktionary; never sends passage or keys. */
final class OnlineLexicalReference {
    static final class Evidence {final String text,url;Evidence(String t,String u){text=t;url=u;}}
    private static JSONObject get(String query)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("https://en.wiktionary.org/w/api.php?format=json&formatversion=2&maxlag=5&"+query).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(18000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","LinguaAndroid/1.0 (https://github.com/bhantetay/lingua-android; user-initiated dictionary lookup)");c.setRequestProperty("Accept","application/json");
        try{if(c.getResponseCode()!=200)throw new IOException("Wiktionary HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream()){JSONObject response=new JSONObject(new String(LocalDictionaries.readSmall(in,2_000_000),StandardCharsets.UTF_8));if(response.has("error"))throw new IOException("Wiktionary could not supply this entry");return response.getJSONObject("parse");}}finally{c.disconnect();}
    }
    static String section(JSONArray sections,String language){for(int n=0;n<sections.length();n++){JSONObject s=sections.optJSONObject(n);if(s!=null&&s.optString("level").equals("2")&&Jsoup.parse(s.optString("line")).text().equalsIgnoreCase(language)&&s.optString("index").matches("[0-9]+"))return s.optString("index");}return "";}
    static Evidence fetch(String word,String language)throws Exception{
        if(word.isEmpty()||word.length()>160)throw new IOException("Online lookup supports headwords up to 160 characters");
        JSONObject index=get("action=parse&prop=sections%7Crevid&page="+URLEncoder.encode(word,"UTF-8"));
        String s=section(index.getJSONArray("sections"),language);long revision=index.optLong("revid");if(s.isEmpty()||revision<=0)throw new IOException("No matching language section on English Wiktionary");
        JSONObject parsed=get("action=parse&prop=text&oldid="+revision+"&section="+s+"&disableeditsection=1");
        org.jsoup.nodes.Document doc=Jsoup.parse(parsed.getString("text"));doc.select("script,style,table,.navbox,.mw-editsection,.references,.reference,.sister-wikipedia,.metadata").remove();String text=doc.text().trim();if(text.isEmpty())throw new IOException("No readable reference text");
        if(text.length()>4500)text=text.substring(0,4500)+" … [excerpt]";
        return new Evidence(text,"https://en.wiktionary.org/w/index.php?oldid="+revision);
    }
}
