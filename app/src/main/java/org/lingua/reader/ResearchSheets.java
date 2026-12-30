package org.lingua.reader;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Read the editorial prompt on request. Write only to the research inbox. Never send tokens to redirects or user-provided hosts. */
final class ResearchSheets {
    static final String TAB="Research inbox";
    private static final String RANGE="%27Research%20inbox%27%21A1%3AAJ5001";
    private final String root,token;
    static String id(String link){
        Matcher match=Pattern.compile("https://docs[.]google[.]com/spreadsheets/d/([a-zA-Z0-9_-]{20,120})(?:[/?#].*)?").matcher(link.trim());
        return match.matches()?match.group(1):"";
    }
    ResearchSheets(String link,String access)throws IOException{
        String id=id(link);
        if(id.isEmpty()||access==null||access.isEmpty())throw new IOException("Check the sheet link and sign in again.");
        root="https://sheets.googleapis.com/v4/spreadsheets/"+id;
        token=access;
    }
    private JSONObject request(String suffix,JSONObject payload)throws Exception{
        return send(root+suffix,token,payload);
    }
    static JSONObject pilot(String token,String id,JSONObject payload)throws Exception{
        if(token==null||token.isEmpty()||!id.matches("[a-zA-Z0-9_-]{20,120}|"))throw new IOException();
        String path=id.isEmpty()?"?fields=spreadsheetId":"/"+id+(payload==null?
            "/values/Dictionary%21A1%3AAL1501?valueRenderOption=FORMULA":"/values:batchUpdate");
        return send("https://sheets.googleapis.com/v4/spreadsheets"+path,token,payload);
    }
    static RemovalReasons removalReasons(String token,String id){
        try{
            if(token==null||token.isEmpty()||!id.matches("[a-zA-Z0-9_-]{20,120}"))throw new IOException();
            StringBuilder path=new StringBuilder("https://sheets.googleapis.com/v4/spreadsheets/").append(id)
                .append("?fields=sheets(data(startColumn,startRow,rowData(values(userEnteredValue(stringValue),note))))");
            for(String col:new String[]{"A","C","S","AK","AL"})
                path.append("&ranges=%27Lingua%20archive%27%21").append(col).append("2%3A").append(col);
            return RemovalReasons.read(send(path.toString(),token,null));
        }catch(IOException|JSONException unavailable){
            // An older workbook may have no archive. Keep restore and review available.
            return RemovalReasons.unavailable();
        }
    }
    // Preserve the verified cells before clearing a retired slot. A retry after
    // a lost response recognises the identical archived row, including its key.
    static void archive(String token,String id,JSONArray retired)throws Exception{
        if(retired.length()<2)return;
        if(token==null||token.isEmpty()||!id.matches("[a-zA-Z0-9_-]{20,120}"))throw new IOException();
        String root="https://sheets.googleapis.com/v4/spreadsheets/"+id;
        JSONArray tabs=send(root+"?fields=sheets(properties(sheetId,title))",token,null).getJSONArray("sheets");
        String title="Lingua archive";
        int tabId=-1;
        for(int i=0;i<tabs.length();i++){
            JSONObject tab=tabs.getJSONObject(i).getJSONObject("properties");
            if(title.equals(tab.getString("title")))tabId=tab.getInt("sheetId");
        }
        if(tabId<0){
            JSONObject sheet=DictionarySync.create(retired).getJSONArray("sheets").getJSONObject(0);
            JSONObject props=sheet.getJSONObject("properties").put("title",title);
            int fresh=new Random().nextInt(Integer.MAX_VALUE);
            props.put("sheetId",fresh);
            JSONArray requests=new JSONArray().put(new JSONObject().put("addSheet",new JSONObject().put("properties",props)))
                .put(new JSONObject().put("appendCells",new JSONObject().put("sheetId",fresh)
                    .put("rows",sheet.getJSONArray("data").getJSONObject(0).getJSONArray("rowData")).put("fields","userEnteredValue,userEnteredFormat")));
            send(root+":batchUpdate",token,new JSONObject().put("requests",requests));
        }else{
            JSONArray prior=archiveRows(root,token,retired);
            Set<String> seen=new HashSet<>();
            for(int i=1;i<prior.length();i++)seen.add(prior.getJSONArray(i).toString());
            JSONArray extra=new JSONArray().put(retired.getJSONArray(0));
            for(int i=1;i<retired.length();i++)if(!seen.contains(retired.getJSONArray(i).toString()))extra.put(retired.getJSONArray(i));
            if(extra.length()==1)return;
            JSONObject append=new JSONObject().put("sheetId",tabId).put("rows",DictionarySync.formatted(extra,1))
                .put("fields","userEnteredValue,userEnteredFormat");
            send(root+":batchUpdate",token,new JSONObject().put("requests",new JSONArray().put(new JSONObject().put("appendCells",append))));
        }
        JSONArray result=archiveRows(root,token,retired);
        Set<String> verified=new HashSet<>();
        for(int i=1;i<result.length();i++)verified.add(result.getJSONArray(i).toString());
        for(int i=1;i<retired.length();i++)if(!verified.contains(retired.getJSONArray(i).toString()))throw new IOException();
    }
    private static JSONArray archiveRows(String root,String token,JSONArray retired)throws Exception{
        JSONArray rows=send(root+"/values/%27Lingua%20archive%27%21A1%3AAL?valueRenderOption=FORMULA",token,null).getJSONArray("values");
        if(!rows.getJSONArray(0).toString().equals(retired.getJSONArray(0).toString()))throw new DictionarySync.Conflict();
        return rows;
    }
    static void prepareWorkbook(String token,String id)throws Exception{
        if(token==null||token.isEmpty()||!id.matches("[a-zA-Z0-9_-]{20,120}"))throw new IOException();
        String root="https://sheets.googleapis.com/v4/spreadsheets/"+id;
        JSONArray tabs=send(root+"?fields=sheets(properties(sheetId,title,gridProperties(columnCount)))",token,null).getJSONArray("sheets");
        boolean results=false;
        JSONArray requests=new JSONArray();
        for(int i=0;i<tabs.length();i++){
            JSONObject tab=tabs.getJSONObject(i).getJSONObject("properties");
            String title=tab.getString("title");
            if(title.equals(ResearchDelivery.TAB))results=true;
            if(!title.equals("Dictionary")&&!title.equals("Lingua archive"))continue;
            if(tab.getJSONObject("gridProperties").getInt("columnCount")!=35)continue;
            String path=title.equals("Dictionary")?"Dictionary":"%27Lingua%20archive%27";
            JSONArray header=send(root+"/values/"+path+"%21A1%3AAI1?valueRenderOption=FORMULA",token,null).getJSONArray("values");
            DictionarySync.upgrade(header);
            int sheet=tab.getInt("sheetId");
            JSONObject range=new JSONObject().put("sheetId",sheet).put("dimension","COLUMNS").put("startIndex",33).put("endIndex",36);
            requests.put(new JSONObject().put("insertDimension",new JSONObject().put("range",range).put("inheritFromBefore",true)));
            requests.put(headings(sheet,33,Arrays.copyOfRange(DictionarySync.HEADER,33,36)));
        }
        if(!results){
            int sheet=new Random().nextInt(Integer.MAX_VALUE);
            JSONObject grid=new JSONObject().put("columnCount",3).put("rowCount",5001).put("frozenRowCount",1);
            JSONObject props=new JSONObject().put("sheetId",sheet).put("title",ResearchDelivery.TAB).put("gridProperties",grid);
            requests.put(new JSONObject().put("addSheet",new JSONObject().put("properties",props)));
            requests.put(headings(sheet,0,ResearchDelivery.HEADER));
        }
        if(requests.length()>0)send(root+":batchUpdate",token,new JSONObject().put("requests",requests));
    }
    private static JSONObject headings(int sheet,int col,String[] names)throws Exception{
        JSONArray cells=new JSONArray();
        for(String name:names)cells.put(new JSONObject().put("userEnteredValue",new JSONObject().put("stringValue",name)));
        return new JSONObject().put("updateCells",new JSONObject().put("start",new JSONObject().put("sheetId",sheet)
            .put("rowIndex",0).put("columnIndex",col)).put("rows",new JSONArray().put(new JSONObject().put("values",cells))).put("fields","userEnteredValue"));
    }
    static JSONArray delivery(String token,String id)throws Exception{
        ResearchSheets sheet=new ResearchSheets("https://docs.google.com/spreadsheets/d/"+id+"/edit",token);
        return sheet.request("/values/%27Research%20results%27%21A1%3AC5001?valueRenderOption=FORMULA",null).getJSONArray("values");
    }
    static void appendDictionary(String token,String id,JSONArray rows,int start)throws Exception{
        DictionarySync.checkNewReadings(rows,start);
        if(token==null||token.isEmpty()||!id.matches("[a-zA-Z0-9_-]{20,120}"))throw new IOException();
        String root="https://sheets.googleapis.com/v4/spreadsheets/"+id;
        JSONArray tabs=send(root+"?fields=sheets(properties(sheetId,title))",token,null).getJSONArray("sheets");
        for(int i=0;i<tabs.length();i++){
            JSONObject tab=tabs.getJSONObject(i).getJSONObject("properties");
            if(!"Dictionary".equals(tab.optString("title")))continue;
            JSONObject append=new JSONObject().put("sheetId",tab.getInt("sheetId"))
                .put("rows",DictionarySync.formatted(rows,start)).put("fields","userEnteredValue,userEnteredFormat");
            send(root+":batchUpdate",token,new JSONObject().put("requests",new JSONArray()
                .put(new JSONObject().put("appendCells",append))));
            return;
        }
        throw new DictionarySync.Conflict();
    }
    private static JSONObject send(String url,String token,JSONObject payload)throws IOException,JSONException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        try{
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(12000);c.setReadTimeout(20000);
            c.setRequestProperty("Authorization","Bearer "+token);
            if(payload!=null){
                c.setDoOutput(true);c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type","application/json");
                try(OutputStream out=c.getOutputStream()){out.write(payload.toString().getBytes(StandardCharsets.UTF_8));}
            }
            int status=c.getResponseCode();
            if(status<200||status>=300)throw new IOException("Sheets returned "+status+". Check access and the sheet link.");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] block=new byte[8192];int n;
                while((n=in.read(block))!=-1){
                    if(data.size()+n>ResearchFile.LIMIT)throw new IOException("Archive older inbox rows first.");
                    data.write(block,0,n);
                }
                return new JSONObject(data.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
    String standard()throws Exception{
        JSONObject data=request("/values/%27Research%20prompt%27%21A1%3AB50?valueRenderOption=FORMULA",null);
        return ResearchStandard.fromRows(data.optJSONArray("values"));
    }
    static String decode(JSONArray values)throws Exception{
        if(values==null||values.length()==0)return "";
        StringBuilder result=new StringBuilder();
        int width=values.getJSONArray(0).length();
        if(!ResearchBatch.validWidth(width))throw new IOException("Check the inbox headings.");
        for(int i=0;i<values.length();i++){
            JSONArray row=values.getJSONArray(i);
            if(row.length()==0)continue;
            if(row.length()>width)throw new IOException("Check the inbox columns.");
            // Old results may remain under the extended headings.
            String[] cells=new String[i>0&&row.length()<=16?16:width];
            for(int j=0;j<cells.length;j++){
                cells[j]=row.optString(j,"").replaceAll("[\t\r\n]+"," ");
                if(i>0&&j>=16&&cells[j].trim().isEmpty())cells[j]="-";
            }
            String line=String.join("\t",cells);
            if(i==0&&!line.equals(ResearchBatch.HEADER)&&!line.equals(ResearchBatch.PREVIOUS_HEADER)&&!line.equals(ResearchBatch.LEGACY_HEADER))
                throw new IOException("Unexpected inbox headings. Nothing written.");
            if(result.length()>0)result.append('\n');
            result.append(line);
        }
        return result.toString();
    }
    String read()throws Exception{
        return decode(request("/values/"+RANGE+"?valueRenderOption=FORMULA",null).optJSONArray("values"));
    }
    int send(String table)throws Exception{
        JSONArray sheets=request("?fields=sheets(properties(title))",null).getJSONArray("sheets");
        boolean found=false;
        for(int i=0;i<sheets.length();i++)found|=TAB.equals(sheets.getJSONObject(i).getJSONObject("properties").getString("title"));
        if(!found){
            JSONObject add=new JSONObject().put("addSheet",new JSONObject().put("properties",new JSONObject().put("title",TAB).put("gridProperties",new JSONObject().put("columnCount",ResearchBatch.WIDTH).put("rowCount",5001))));
            request(":batchUpdate",new JSONObject().put("requests",new JSONArray().put(add)));
        }
        String existing=read();
        if(!existing.isEmpty()&&!existing.split("\\n",2)[0].equals(ResearchBatch.HEADER))
            throw new IOException("Update the inbox headings before sending. Existing results can still be read.");
        Set<String> keys=new HashSet<>();
        if(!existing.isEmpty())for(String row:ResearchBatch.lines(existing))keys.add(row.split("\t",2)[0]);
        JSONArray rows=new JSONArray();int count=0;
        Set<String> sent=new HashSet<>();
        for(String line:ResearchBatch.lines(table)){
            String[] fields=line.split("\t",-1);
            if(keys.contains(fields[0]))continue;
            rows.put(new JSONArray(Arrays.asList(fields)));
            if(!line.equals(ResearchBatch.HEADER)){count++;sent.add(line);}
        }
        if(count==0)return 0;
        if(existing.split("\n").length+rows.length()>5001)throw new IOException("Archive older inbox rows before sending.");
        request("/values/"+RANGE+":append?valueInputOption=RAW&insertDataOption=INSERT_ROWS",new JSONObject().put("values",rows));
        sent.removeAll(Arrays.asList(ResearchBatch.lines(read())));
        if(!sent.isEmpty())throw new IOException("Check the inbox. Some rows could not be verified.");
        return count;
    }
}
